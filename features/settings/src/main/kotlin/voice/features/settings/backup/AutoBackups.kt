package voice.features.settings.backup

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import java.time.LocalDate
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import voice.core.common.DispatcherProvider
import voice.core.data.store.AutoBackup
import voice.core.data.store.AutoBackupStore
import voice.core.foldersync.FolderSyncEnabledStore

@SingleIn(AppScope::class)
@Inject
class AutoBackups(
  private val application: Application,
  private val store: AutoBackupStore,
  private val statsBackup: StatsBackup,
  private val dispatcherProvider: DispatcherProvider,
  private val folderSyncEnabledStore: FolderSyncEnabledStore,
  internal val drive: DriveBackups,
) {

  private val mutex = Mutex()

  internal val state: Flow<AutoBackup> = store.data

  internal val folderSyncEnabled: Flow<Boolean> = folderSyncEnabledStore.data

  internal suspend fun setFolderSync(enabled: Boolean) {
    folderSyncEnabledStore.updateData { enabled }
  }

  internal suspend fun setFolder(folder: Uri): Boolean {
    val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    try {
      application.contentResolver.takePersistableUriPermission(folder, flags)
    } catch (_: SecurityException) {
      return false
    }
    store.updateData { it.copy(folder = folder.toString()) }
    return backUp(automatic = false)
  }

  suspend fun backUpIfDue() {
    val last = store.data.first().lastBackupMillis
    // the daily check runs at no fixed hour, so a backup is due some hours early, not a day late
    if (
      last == null || System.currentTimeMillis() - last >= (7.days - 6.hours).inWholeMilliseconds
    ) {
      val _ = backUp(automatic = true)
    }
  }

  internal suspend fun backUp(automatic: Boolean): Boolean {
    mutex.withLock {
      val settings = store.data.first()
      val folder = settings.folder?.toUri() ?: return false
      val name = "abk-player-backup-${LocalDate.now()}.json"
      val existing = withContext(dispatcherProvider.io) { findFile(folder, name) }
      val file =
        existing ?: withContext(dispatcherProvider.io) { createFile(folder, name) } ?: return false
      if (!statsBackup.export(file)) {
        if (existing == null) delete(file)
        return false
      }
      val previous = settings.lastFile?.toUri()
      if (previous != null && previous != file) delete(previous)
      store.updateData {
        it.copy(
          lastFile = file.toString(),
          lastBackupMillis = System.currentTimeMillis(),
          showNotice = it.showNotice || automatic,
        )
      }
      return true
    }
  }

  private fun findFile(
    folder: Uri,
    name: String,
  ): Uri? =
    try {
      DocumentFile.fromTreeUri(application, folder)?.findFile(name)?.uri
    } catch (_: Exception) {
      null
    }

  private fun createFile(
    folder: Uri,
    name: String,
  ): Uri? =
    try {
      val parent =
        DocumentsContract.buildDocumentUriUsingTree(
          folder,
          DocumentsContract.getTreeDocumentId(folder),
        )
      DocumentsContract.createDocument(
        application.contentResolver,
        parent,
        "application/json",
        name,
      )
    } catch (_: Exception) {
      null
    }

  private suspend fun delete(file: Uri) {
    withContext(dispatcherProvider.io) {
      try {
        DocumentsContract.deleteDocument(application.contentResolver, file)
      } catch (_: Exception) {
        // the listener may have moved or deleted it
      }
    }
  }
}
