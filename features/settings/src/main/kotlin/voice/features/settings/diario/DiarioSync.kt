package voice.features.settings.diario

import android.app.Application
import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import java.io.IOException
import java.time.Instant
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.coroutines.executeAsync
import voice.core.common.DispatcherProvider
import voice.core.common.rootGraphAs
import voice.core.data.repo.FinishedCurve
import voice.core.data.repo.FinishedCurves
import voice.core.data.store.Diario
import voice.core.data.store.DiarioRow
import voice.core.data.store.DiarioStore
import voice.core.logging.api.Logger

internal enum class DiarioSignIn {
  Done,
  WrongCredentials,
  Failed,
}

// the Toolbox's public project address and publishable key: the table itself needs a signed-in user
private const val SUPABASE_URL = "https://yyivynlfghqhhyukzbzv.supabase.co"
private const val SUPABASE_KEY = "sb_publishable_d1v7v0HJ154SINK-WZA0GQ_hD6rVPLZ"
private const val PAGE_SIZE = 1000
private val nightlyCopyZone = ZoneId.of("Europe/Rome")
private val nightlyCopyTime = LocalTime.of(3, 0)

@SingleIn(AppScope::class)
@Inject
class DiarioSync(
  private val application: Application,
  private val store: DiarioStore,
  private val okHttpClient: OkHttpClient,
  private val finishedCurves: FinishedCurves,
  private val dispatcherProvider: DispatcherProvider,
) {

  private val mutex = Mutex()
  private val json = Json {
    ignoreUnknownKeys = true
    // an empty cell comes as null
    coerceInputValues = true
  }

  internal val state: Flow<Diario> = store.data

  internal suspend fun signIn(
    email: String,
    password: String,
  ): DiarioSignIn =
    withContext(dispatcherProvider.io) { mutex.withLock { signInLocked(email, password) } }

  private suspend fun signInLocked(
    email: String,
    password: String,
  ): DiarioSignIn {
    val address = email.trim()
    val body = buildJsonObject {
      put("email", address)
      put("password", password)
    }
    val session =
      try {
        token("password", body)
      } catch (_: IOException) {
        return DiarioSignIn.Failed
      } catch (_: IllegalArgumentException) {
        return DiarioSignIn.Failed
      } ?: return DiarioSignIn.WrongCredentials
    store.updateData {
      it.copy(email = address, refreshToken = session.refreshToken, signedOut = false)
    }
    val downloaded = download(session.accessToken)
    sendCurves(session.accessToken)
    return if (downloaded) DiarioSignIn.Done else DiarioSignIn.Failed
  }

  internal suspend fun updateNow(): Boolean =
    withContext(dispatcherProvider.io) { mutex.withLock { update(onlyIfChanged = false) } }

  internal suspend fun disconnect() {
    mutex.withLock { store.updateData { Diario() } }
  }

  suspend fun onAppOpened() {
    if (!store.data.first().isCheckDue(System.currentTimeMillis())) return
    WorkManager.getInstance(application)
      .enqueueUniqueWork(
        "diarioSync",
        ExistingWorkPolicy.KEEP,
        OneTimeWorkRequestBuilder<DiarioWorker>()
          .setConstraints(
            Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build(),
          )
          .build(),
      )
  }

  internal suspend fun updateIfDue() {
    mutex.withLock {
      if (store.data.first().isCheckDue(System.currentTimeMillis())) {
        val _ = update(onlyIfChanged = true)
      }
    }
  }

  private suspend fun update(onlyIfChanged: Boolean): Boolean {
    val diario = store.data.first()
    val refreshToken = diario.refreshToken ?: return false
    store.updateData { it.copy(checkedAtMillis = System.currentTimeMillis()) }
    return try {
      val body = buildJsonObject { put("refresh_token", refreshToken) }
      val session = token("refresh_token", body)
      if (session == null) {
        store.updateData { it.copy(refreshToken = null, signedOut = true) }
        return false
      }
      store.updateData { it.copy(refreshToken = session.refreshToken) }
      sendCurves(session.accessToken)
      if (
        onlyIfChanged &&
          diario.syncedAt != null &&
          latestCopy(session.accessToken) == diario.syncedAt
      ) {
        true
      } else {
        download(session.accessToken)
      }
    } catch (_: IOException) {
      false
    } catch (_: IllegalArgumentException) {
      false
    }
  }

  // null when Supabase turns the credentials or the refresh token down
  private suspend fun token(
    grantType: String,
    body: JsonObject,
  ): AuthSession? {
    val request =
      Request.Builder()
        .url("$SUPABASE_URL/auth/v1/token?grant_type=$grantType")
        .header("apikey", SUPABASE_KEY)
        .post(body.toString().toRequestBody(jsonType))
        .build()
    return okHttpClient.newCall(request).executeAsync().use { response ->
      when {
        response.isSuccessful -> json.decodeFromString<AuthSession>(response.body.string())
        response.code == 400 || response.code == 401 -> null
        else -> throw IOException("token request failed with ${response.code}")
      }
    }
  }

  private suspend fun latestCopy(accessToken: String): String? =
    rows(accessToken, select = "synced_at", order = "synced_at.desc", limit = 1, offset = 0)
      .firstOrNull()
      ?.syncedAt()

  private suspend fun download(accessToken: String): Boolean {
    val all = mutableListOf<JsonObject>()
    val books =
      try {
        while (true) {
          val page =
            rows(accessToken, select = "*", order = "pos.asc", limit = PAGE_SIZE, offset = all.size)
          all += page
          if (page.size < PAGE_SIZE) break
        }
        all.map { json.decodeFromJsonElement(DiarioRow.serializer(), it) }
      } catch (_: IOException) {
        return false
      } catch (_: IllegalArgumentException) {
        return false
      }
    // an empty table means a broken nightly copy: keep the books from before
    if (books.isEmpty()) return false
    val now = System.currentTimeMillis()
    store.updateData {
      it.copy(
        rows = books,
        syncedAt = all.mapNotNull { row -> row.syncedAt() }.maxOrNull(),
        fetchedAtMillis = now,
        checkedAtMillis = now,
      )
    }
    return true
  }

  // the charts of the finished books, for the Toolbox to draw them. Only new and changed ones go
  // out, and what fails goes with the next check.
  private suspend fun sendCurves(accessToken: String) {
    val sent = store.data.first().sentCurves
    val rows = finishedCurves.all().associate { it.bookId.value to it.toRow() }
    val hashes = rows.mapValues { (_, row) -> row.toString().hashCode() }
    val changed = rows.filter { (id, _) -> hashes[id] != sent[id] }.values
    if (changed.isEmpty()) return
    val now = JsonPrimitive(Instant.now().toString())
    val body = JsonArray(changed.map { JsonObject(it + ("aggiornato_il" to now)) })
    val request =
      Request.Builder()
        .url("$SUPABASE_URL/rest/v1/andamento_letture?on_conflict=user_id,libro")
        .header("apikey", SUPABASE_KEY)
        .header("Authorization", "Bearer $accessToken")
        .header("Prefer", "resolution=merge-duplicates,return=minimal")
        .post(body.toString().toRequestBody(jsonType))
        .build()
    try {
      okHttpClient.newCall(request).executeAsync().use { response ->
        if (response.isSuccessful) {
          val _ = store.updateData { it.copy(sentCurves = hashes) }
        } else {
          Logger.w("Could not send ${changed.size} reading charts: HTTP ${response.code}")
        }
      }
    } catch (e: IOException) {
      Logger.w(e, "Could not send ${changed.size} reading charts")
    }
  }

  private suspend fun rows(
    accessToken: String,
    select: String,
    order: String,
    limit: Int,
    offset: Int,
  ): List<JsonObject> {
    val url =
      "$SUPABASE_URL/rest/v1/audiolibri"
        .toHttpUrl()
        .newBuilder()
        .addQueryParameter("select", select)
        .addQueryParameter("order", order)
        .addQueryParameter("limit", limit.toString())
        .addQueryParameter("offset", offset.toString())
        .build()
    val request =
      Request.Builder()
        .url(url)
        .header("apikey", SUPABASE_KEY)
        .header("Authorization", "Bearer $accessToken")
        .build()
    return okHttpClient.newCall(request).executeAsync().use { response ->
      if (!response.isSuccessful) throw IOException("rows request failed with ${response.code}")
      json.parseToJsonElement(response.body.string()).jsonArray.map {
        it as? JsonObject ?: throw SerializationException("row is no object")
      }
    }
  }

  private fun JsonObject.syncedAt(): String? = (get("synced_at") as? JsonPrimitive)?.content

  private companion object {
    val jsonType = "application/json; charset=UTF-8".toMediaType()
  }
}

internal fun FinishedCurve.toRow(): JsonObject = buildJsonObject {
  // the id of a book holds the path of its folder, which stays on the phone
  put("libro", UUID.nameUUIDFromBytes(bookId.value.toByteArray()).toString())
  put("titolo", name)
  put("durata_min", (durationMillis / 60_000F).roundToInt())
  put("fine", finishDay.toString())
  put("a_ore", hours)
  putJsonArray("punti") {
    points.forEach { point ->
      addJsonArray {
        add(point.at.truncatedTo(ChronoUnit.MINUTES).toString())
        add((point.progress * 1000).roundToInt() / 10.0)
      }
    }
  }
}

// The nightly copy runs at 03:00 in Rome. Until a newer copy shows up, the app asks once an hour.
internal fun Diario.isCheckDue(nowMillis: Long): Boolean {
  if (!connected) return false
  val checked = checkedAtMillis
  if (checked != null && nowMillis - checked < 1.hours.inWholeMilliseconds) return false
  val copied = syncedAt?.let(::parseInstantMillis) ?: return true
  val now = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), nightlyCopyZone)
  var lastCopy = now.with(nightlyCopyTime)
  if (lastCopy.isAfter(now)) lastCopy = lastCopy.minusDays(1)
  return copied < lastCopy.toInstant().toEpochMilli()
}

private fun parseInstantMillis(text: String): Long? =
  try {
    OffsetDateTime.parse(text).toInstant().toEpochMilli()
  } catch (_: DateTimeParseException) {
    null
  }

@Serializable
private data class AuthSession(
  @SerialName("access_token") val accessToken: String,
  @SerialName("refresh_token") val refreshToken: String,
)

class DiarioWorker(
  context: Context,
  params: WorkerParameters,
) : CoroutineWorker(context, params) {

  override suspend fun doWork(): Result {
    rootGraphAs<DiarioGraph>().diarioSync.updateIfDue()
    return Result.success()
  }
}

@ContributesTo(AppScope::class)
interface DiarioGraph {
  val diarioSync: DiarioSync
}
