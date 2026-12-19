@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package voice.features.settings.views

import android.net.Uri
import android.provider.DocumentsContract
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import java.time.LocalDate
import kotlinx.coroutines.launch
import voice.core.strings.R as StringsR
import voice.core.ui.R as UiR
import voice.core.ui.ShapedIcon
import voice.features.settings.backup.AutoBackups
import voice.features.settings.backup.DriveAuthorization
import voice.features.settings.backup.StatsBackup

@Composable
internal fun StatsBackupSection(
  backup: StatsBackup,
  autoBackups: AutoBackups,
  snackbarHostState: SnackbarHostState,
  modifier: Modifier = Modifier,
) {
  val scope = rememberCoroutineScope()
  val locale = LocalConfiguration.current.locales[0]
  val exported = stringResource(StringsR.string.listening_stats_backup_exported)
  val exportFailed = stringResource(StringsR.string.listening_stats_backup_export_failed)
  val imported = stringResource(StringsR.string.listening_stats_backup_imported)
  val importFailed = stringResource(StringsR.string.listening_stats_backup_import_failed)
  val exportLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
      uri ->
      if (uri != null) {
        scope.launch {
          snackbarHostState.showSnackbar(if (backup.export(uri)) exported else exportFailed)
        }
      }
    }
  val importLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        scope.launch {
          val sessions = backup.import(uri)
          snackbarHostState.showSnackbar(
            if (sessions != null) String.format(locale, imported, sessions) else importFailed,
          )
        }
      }
    }
  val autoBackup by autoBackups.state.collectAsState(initial = null)
  val folderSync by autoBackups.folderSyncEnabled.collectAsState(initial = false)
  val backedUp = stringResource(StringsR.string.auto_backup_done)
  val backupFailed = stringResource(StringsR.string.auto_backup_failed)
  val folderLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
      if (uri != null) {
        scope.launch {
          snackbarHostState.showSnackbar(if (autoBackups.setFolder(uri)) backedUp else backupFailed)
        }
      }
    }
  val driveFailed = stringResource(StringsR.string.auto_backup_drive_failed)
  val drive = autoBackups.drive
  suspend fun connectDrive(authorization: DriveAuthorization) {
    val message =
      when (authorization) {
        is DriveAuthorization.Granted ->
          if (drive.connect(authorization.token)) backedUp else backupFailed
        else -> driveFailed
      }
    snackbarHostState.showSnackbar(message)
  }
  val consentLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result
      ->
      scope.launch { connectDrive(drive.consentResult(result.data)) }
    }
  var showImportHelp by remember { mutableStateOf(false) }
  if (showImportHelp) {
    ImportHelpDialog(
      onConfirm = {
        showImportHelp = false
        importLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/plain"))
      },
      onDismiss = { showImportHelp = false },
    )
  }
  val colors = MaterialTheme.colorScheme
  SettingsIsland(
    modifier = modifier,
    title = stringResource(StringsR.string.listening_stats_title),
    containerColor = colors.surfaceContainerHigh,
  ) {
    IslandRow(
      title = stringResource(StringsR.string.listening_stats_backup_export),
      onClick = { exportLauncher.launch("abk-player-backup-${LocalDate.now()}.json") },
      leading = {
        ShapedIcon(
          icon = UiR.drawable.ic_upload,
          shape = MaterialShapes.Cookie4Sided,
          containerColor = colors.primaryContainer,
          contentColor = colors.onPrimaryContainer,
          size = IslandIconSize,
        )
      },
    )
    IslandRow(
      title = stringResource(StringsR.string.listening_stats_backup_import),
      onClick = { showImportHelp = true },
      leading = {
        ShapedIcon(
          icon = UiR.drawable.ic_download,
          shape = MaterialShapes.Clover4Leaf,
          containerColor = colors.tertiaryContainer,
          contentColor = colors.onTertiaryContainer,
          size = IslandIconSize,
        )
      },
    )
    val folder = autoBackup?.folder?.toUri()
    IslandRow(
      title = stringResource(StringsR.string.auto_backup_folder),
      onClick = { folderLauncher.launch(folder) },
      summary = {
        Text(
          if (folder != null) {
            folderName(folder)
          } else {
            stringResource(StringsR.string.auto_backup_folder_summary)
          },
        )
      },
      leading = {
        ShapedIcon(
          icon = UiR.drawable.ic_folder,
          shape = MaterialShapes.Pill,
          containerColor = colors.secondaryContainer,
          contentColor = colors.onSecondaryContainer,
          size = IslandIconSize,
        )
      },
    )
    if (folder != null) {
      val lastBackup = autoBackup?.lastBackupMillis
      IslandRow(
        title = stringResource(StringsR.string.auto_backup_now),
        onClick = {
          scope.launch {
            snackbarHostState.showSnackbar(
              if (autoBackups.backUp(automatic = false)) backedUp else backupFailed,
            )
          }
        },
        summary =
          if (lastBackup != null) {
            { Text(stringResource(StringsR.string.auto_backup_last, formatDate(lastBackup))) }
          } else {
            null
          },
        leading = {
          ShapedIcon(
            icon = UiR.drawable.ic_history,
            shape = MaterialShapes.Sunny,
            containerColor = colors.primaryContainer,
            contentColor = colors.onPrimaryContainer,
            size = IslandIconSize,
          )
        },
      )
    }
    val driveOn = autoBackup?.drive == true
    IslandSwitchRow(
      title = stringResource(StringsR.string.auto_backup_drive),
      checked = driveOn,
      onCheckedChange = { on ->
        scope.launch {
          if (!on) {
            drive.disconnect()
          } else {
            when (val authorization = drive.authorize()) {
              is DriveAuthorization.NeedsConsent ->
                consentLauncher.launch(
                  IntentSenderRequest.Builder(authorization.intent.intentSender).build(),
                )
              else -> connectDrive(authorization)
            }
          }
        }
      },
      summary = { Text(stringResource(StringsR.string.auto_backup_drive_summary)) },
      leading = {
        ShapedIcon(
          icon = UiR.drawable.ic_cloud,
          shape = MaterialShapes.Cookie6Sided,
          containerColor = colors.secondaryContainer,
          contentColor = colors.onSecondaryContainer,
          size = IslandIconSize,
        )
      },
    )
    if (driveOn) {
      val lastDriveBackup = autoBackup?.lastDriveBackupMillis
      IslandRow(
        title = stringResource(StringsR.string.auto_backup_drive_now),
        onClick = {
          scope.launch {
            snackbarHostState.showSnackbar(if (drive.backUpNow()) backedUp else backupFailed)
          }
        },
        summary =
          if (lastDriveBackup != null) {
            { Text(stringResource(StringsR.string.auto_backup_last, formatDate(lastDriveBackup))) }
          } else {
            null
          },
        leading = {
          ShapedIcon(
            icon = UiR.drawable.ic_cloud_done,
            shape = MaterialShapes.Sunny,
            containerColor = colors.primaryContainer,
            contentColor = colors.onPrimaryContainer,
            size = IslandIconSize,
          )
        },
      )
    }
    IslandSwitchRow(
      title = stringResource(StringsR.string.folder_sync_title),
      checked = folderSync,
      onCheckedChange = { scope.launch { autoBackups.setFolderSync(it) } },
      summary = { Text(stringResource(StringsR.string.folder_sync_summary)) },
      leading = {
        ShapedIcon(
          icon = UiR.drawable.ic_sync,
          shape = MaterialShapes.Cookie9Sided,
          containerColor = colors.tertiaryContainer,
          contentColor = colors.onTertiaryContainer,
          size = IslandIconSize,
        )
      },
    )
  }
}

// the places and bookmarks in a backup can only find books that are already in the library
@Composable
private fun ImportHelpDialog(
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(StringsR.string.listening_stats_backup_import_help_title)) },
    text = { Text(stringResource(StringsR.string.listening_stats_backup_import_help_message)) },
    confirmButton = {
      TextButton(onClick = onConfirm) {
        Text(stringResource(StringsR.string.listening_stats_backup_import_help_action))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(StringsR.string.common_dialog_cancel))
      }
    },
  )
}

@Composable
private fun formatDate(millis: Long): String =
  DateUtils.formatDateTime(
    LocalContext.current,
    millis,
    DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME,
  )

// "primary:Documents/Backup" reads as "Documents/Backup"
private fun folderName(folder: Uri): String =
  try {
    DocumentsContract.getTreeDocumentId(folder).substringAfter(':').ifEmpty { "/" }
  } catch (_: IllegalArgumentException) {
    folder.toString()
  }
