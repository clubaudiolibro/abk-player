package voice.features.settings.backup

import android.app.Application
import android.net.Uri
import dev.zacsweers.metro.Inject
import java.io.IOException
import java.time.LocalDate
import java.time.format.DateTimeParseException
import kotlin.io.encoding.Base64
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import voice.core.common.DispatcherProvider
import voice.core.data.BookId
import voice.core.data.ListeningSession
import voice.core.data.ListeningTally
import voice.core.data.StatsBook
import voice.core.data.repo.ListeningArchive
import voice.core.data.repo.ListeningStatsRepo
import voice.core.data.store.NotesStore
import voice.core.data.store.Quote
import voice.core.data.store.QuotesStore
import voice.core.data.store.mergeQuotes
import voice.core.foldersync.FolderSync

@Inject
class StatsBackup(
  private val application: Application,
  private val statsRepo: ListeningStatsRepo,
  private val archive: ListeningArchive,
  private val notesStore: NotesStore,
  private val quotesStore: QuotesStore,
  private val folderSync: FolderSync,
  private val dispatcherProvider: DispatcherProvider,
) {

  private val json = Json { ignoreUnknownKeys = true }

  internal suspend fun export(uri: Uri): Boolean {
    val bytes = encode()
    return withContext(dispatcherProvider.io) {
      try {
        val stream =
          application.contentResolver.openOutputStream(uri, "wt") ?: return@withContext false
        stream.use { it.write(bytes) }
        true
      } catch (_: IOException) {
        false
      } catch (_: SecurityException) {
        false
      }
    }
  }

  internal suspend fun encode(): ByteArray =
    withContext(dispatcherProvider.default) {
      archive.keepBooks()
      val sessions = statsRepo.sessions().first()
      val bookIds = sessions.mapTo(mutableSetOf()) { it.bookId }
      val file =
        StatsBackupFile(
          sessions = sessions.map { it.toEntry() },
          tallies = archive.tallies().map { it.toEntry() },
          books = archive.books().first().filter { it.bookId in bookIds }.map { it.toEntry() },
          notes = notesStore.data.first().ifBlank { null },
          quotes = quotesStore.data.first().ifEmpty { null },
          library = folderSync.backup(),
        )
      json.encodeToString(file).toByteArray()
    }

  // null when the file is no stats backup
  internal suspend fun import(uri: Uri): Int? {
    val file =
      withContext(dispatcherProvider.io) {
        try {
          val text =
            application.contentResolver.openInputStream(uri)?.use {
              it.readBytes().decodeToString()
            } ?: return@withContext null
          json.decodeFromString<StatsBackupFile>(text)
        } catch (_: IOException) {
          null
        } catch (_: SecurityException) {
          null
        } catch (_: SerializationException) {
          null
        } catch (_: IllegalArgumentException) {
          null
        }
      } ?: return null
    return withContext(dispatcherProvider.default) { merge(file) }
  }

  private suspend fun merge(file: StatsBackupFile): Int? {
    val _ = file.library?.let { folderSync.restore(it) }
    file.notes?.let { imported ->
      notesStore.updateData { current -> mergeNotes(current, imported) }
    }
    file.quotes?.let { imported ->
      quotesStore.updateData { current -> mergeQuotes(current, imported) }
    }
    return try {
      archive.merge(
        sessions = file.sessions.map { it.toSession() },
        tallies = file.tallies.map { it.toTally() },
        books = file.books.map { it.toBook() },
      )
    } catch (_: IllegalArgumentException) {
      null
    } catch (_: DateTimeParseException) {
      null
    }
  }
}

@Serializable
internal data class StatsBackupFile(
  val version: Int = 1,
  val sessions: List<SessionEntry>,
  val tallies: List<TallyEntry>,
  val books: List<BookEntry>,
  val notes: String? = null,
  val quotes: List<Quote>? = null,
  // places, names, hidden books and bookmarks, so a new phone continues where the old one was
  val library: JsonElement? = null,
)

// adds the imported notes below the current ones, so that importing never loses what is written
internal fun mergeNotes(
  current: String,
  imported: String,
): String =
  when {
    imported in current -> current
    current.isBlank() -> imported
    else -> current.trimEnd() + "\n\n" + imported
  }

@Serializable
internal data class SessionEntry(
  val bookId: String,
  val startedAtMillis: Long,
  val endedAtMillis: Long,
  val listenedMillis: Long,
  val audioMillis: Long,
  val utcOffsetSeconds: Int,
  val reachedEnd: Boolean,
)

@Serializable
internal data class TallyEntry(
  val day: String,
  val bookId: String,
  val name: String,
  val number: Long,
)

@Serializable
internal data class BookEntry(
  val bookId: String,
  val name: String,
  val cover: String? = null,
  val durationMillis: Long? = null,
)

private fun ListeningSession.toEntry() =
  SessionEntry(
    bookId = bookId.value,
    startedAtMillis = startedAtMillis,
    endedAtMillis = endedAtMillis,
    listenedMillis = listenedMillis,
    audioMillis = audioMillis,
    utcOffsetSeconds = utcOffsetSeconds,
    reachedEnd = reachedEnd,
  )

private fun SessionEntry.toSession() =
  ListeningSession(
    bookId = BookId(bookId),
    startedAtMillis = startedAtMillis,
    endedAtMillis = endedAtMillis,
    listenedMillis = listenedMillis,
    audioMillis = audioMillis,
    utcOffsetSeconds = utcOffsetSeconds,
    reachedEnd = reachedEnd,
  )

private fun ListeningTally.toEntry() = TallyEntry(day.toString(), bookId.value, name, number)

private fun TallyEntry.toTally() =
  ListeningTally(LocalDate.parse(day), BookId(bookId), name, number)

private fun StatsBook.toEntry() =
  BookEntry(bookId.value, name, cover?.let { Base64.encode(it) }, durationMillis)

private fun BookEntry.toBook() =
  StatsBook(BookId(bookId), name, cover?.let { Base64.decode(it) }, durationMillis)
