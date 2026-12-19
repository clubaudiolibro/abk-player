package voice.features.settings.backup

import android.app.Application
import android.app.PendingIntent
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.core.content.getSystemService
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import java.io.IOException
import java.time.LocalDate
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.coroutines.executeAsync
import voice.core.data.store.AutoBackup
import voice.core.data.store.AutoBackupStore

// the drive.file scope only reaches the files the app created itself
private val driveScope = Scope("https://www.googleapis.com/auth/drive.file")
private const val FOLDER_NAME = "ABK Player backup"
private const val FOLDER_MIME = "application/vnd.google-apps.folder"
private const val KEPT_BACKUPS = 4

internal sealed interface DriveAuthorization {
  data class Granted(val token: String) : DriveAuthorization

  data class NeedsConsent(val intent: PendingIntent) : DriveAuthorization

  data object Failed : DriveAuthorization
}

@SingleIn(AppScope::class)
@Inject
class DriveBackups(
  private val application: Application,
  private val store: AutoBackupStore,
  private val statsBackup: StatsBackup,
  private val okHttpClient: OkHttpClient,
) {

  private val mutex = Mutex()
  private val json = Json { ignoreUnknownKeys = true }
  private val authorizationClient
    get() = Identity.getAuthorizationClient(application)

  internal suspend fun authorize(): DriveAuthorization =
    try {
      val request = AuthorizationRequest.builder().setRequestedScopes(listOf(driveScope)).build()
      authorizationClient.authorize(request).await().toAuthorization()
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      DriveAuthorization.Failed
    }

  internal fun consentResult(data: Intent?): DriveAuthorization =
    try {
      authorizationClient.getAuthorizationResultFromIntent(data).toAuthorization()
    } catch (_: Exception) {
      DriveAuthorization.Failed
    }

  internal suspend fun connect(token: String): Boolean {
    store.updateData { it.copy(drive = true) }
    return backUp(token, automatic = false)
  }

  internal suspend fun disconnect() {
    store.updateData { it.copy(drive = false, driveFolderId = null) }
  }

  internal suspend fun backUpNow(): Boolean {
    val token = (authorize() as? DriveAuthorization.Granted)?.token ?: return false
    return backUp(token, automatic = false)
  }

  suspend fun onAppOpened() {
    if (!store.data.first().isDriveBackupDue() || !onWifi()) return
    WorkManager.getInstance(application)
      .enqueueUniqueWork(
        "driveBackup",
        ExistingWorkPolicy.KEEP,
        OneTimeWorkRequestBuilder<DriveBackupWorker>()
          .setConstraints(
            Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).build(),
          )
          .build(),
      )
  }

  suspend fun backUpIfDue() {
    if (!store.data.first().isDriveBackupDue()) return
    // without a token granted before, the consent screen needs the listener
    val token = (authorize() as? DriveAuthorization.Granted)?.token ?: return
    val _ = backUp(token, automatic = true)
  }

  private suspend fun backUp(
    token: String,
    automatic: Boolean,
  ): Boolean = mutex.withLock {
    val bytes = statsBackup.encode()
    val uploaded =
      try {
        upload(token, bytes)
      } catch (_: IOException) {
        false
      } catch (_: SerializationException) {
        false
      } catch (_: UnauthorizedException) {
        // a token the cache still held but Google no longer takes
        clearToken(token)
        false
      }
    if (uploaded) {
      store.updateData {
        it.copy(
          lastDriveBackupMillis = System.currentTimeMillis(),
          showDriveNotice = it.showDriveNotice || automatic,
        )
      }
    }
    uploaded
  }

  private suspend fun upload(
    token: String,
    bytes: ByteArray,
  ): Boolean {
    val folder = folderId(token) ?: return false
    val metadata =
      json.encodeToString(
        DriveFileMetadata(
          name = "abk-player-backup-${LocalDate.now()}.json",
          mimeType = "application/json",
          parents = listOf(folder),
        ),
      )
    val body =
      MultipartBody.Builder()
        .setType("multipart/related".toMediaType())
        .addPart(metadata.toRequestBody(jsonType))
        .addPart(bytes.toRequestBody(jsonType))
        .build()
    val uploaded =
      call(
        token,
        Request.Builder()
          .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart")
          .post(body)
          .build(),
      ) {
        it.isSuccessful
      }
    if (uploaded) deleteOldBackups(token, folder)
    return uploaded
  }

  private suspend fun folderId(token: String): String? {
    val known = store.data.first().driveFolderId
    if (known != null && exists(token, known)) return known
    val created =
      call(
        token,
        Request.Builder()
          .url(FILES_URL)
          .post(
            json
              .encodeToString(DriveFileMetadata(name = FOLDER_NAME, mimeType = FOLDER_MIME))
              .toRequestBody(jsonType),
          )
          .build(),
      ) {
        if (it.isSuccessful) json.decodeFromString<DriveFile>(it.body.string()).id else null
      } ?: return null
    store.updateData { it.copy(driveFolderId = created) }
    return created
  }

  // the listener may have deleted the folder in Drive
  private suspend fun exists(
    token: String,
    id: String,
  ): Boolean =
    call(token, Request.Builder().url("$FILES_URL/$id?fields=id,trashed").build()) {
      it.isSuccessful && !json.decodeFromString<DriveFile>(it.body.string()).trashed
    }

  private suspend fun deleteOldBackups(
    token: String,
    folder: String,
  ) {
    val url =
      FILES_URL.toHttpUrl()
        .newBuilder()
        .addQueryParameter("q", "'$folder' in parents and trashed = false")
        .addQueryParameter("orderBy", "createdTime desc")
        .addQueryParameter("fields", "files(id)")
        .addQueryParameter("pageSize", "100")
        .build()
    val files =
      call(token, Request.Builder().url(url).build()) {
        if (it.isSuccessful) json.decodeFromString<DriveFileList>(it.body.string()).files
        else emptyList()
      }
    files.drop(KEPT_BACKUPS).forEach { file ->
      call(token, Request.Builder().url("$FILES_URL/${file.id}").delete().build()) {}
    }
  }

  private suspend fun <T> call(
    token: String,
    request: Request,
    block: (Response) -> T,
  ): T {
    val authorized = request.newBuilder().header("Authorization", "Bearer $token").build()
    return okHttpClient.newCall(authorized).executeAsync().use { response ->
      if (response.code == 401) throw UnauthorizedException()
      block(response)
    }
  }

  private suspend fun clearToken(token: String) {
    try {
      authorizationClient.clearToken(ClearTokenRequest.builder().setToken(token).build()).await()
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      // the next authorization asks Google again anyway
    }
  }

  private fun onWifi(): Boolean {
    val connectivity = application.getSystemService<ConnectivityManager>() ?: return false
    val capabilities =
      connectivity.getNetworkCapabilities(connectivity.activeNetwork) ?: return false
    return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
      capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
  }

  private class UnauthorizedException : Exception()

  private companion object {
    const val FILES_URL = "https://www.googleapis.com/drive/v3/files"
    val jsonType = "application/json; charset=UTF-8".toMediaType()
  }
}

private fun AutoBackup.isDriveBackupDue(): Boolean {
  val last = lastDriveBackupMillis
  return drive && (last == null || System.currentTimeMillis() - last >= 7.days.inWholeMilliseconds)
}

private fun AuthorizationResult.toAuthorization(): DriveAuthorization {
  val consent = pendingIntent
  val token = accessToken
  return when {
    hasResolution() && consent != null -> DriveAuthorization.NeedsConsent(consent)
    token != null -> DriveAuthorization.Granted(token)
    else -> DriveAuthorization.Failed
  }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
  addOnSuccessListener { continuation.resume(it) }
  addOnFailureListener { continuation.resumeWithException(it) }
  addOnCanceledListener { continuation.cancel() }
}

@Serializable
private data class DriveFileMetadata(
  val name: String,
  val mimeType: String,
  val parents: List<String>? = null,
)

@Serializable
private data class DriveFile(
  val id: String,
  val trashed: Boolean = false,
)

@Serializable private data class DriveFileList(val files: List<DriveFile> = emptyList())
