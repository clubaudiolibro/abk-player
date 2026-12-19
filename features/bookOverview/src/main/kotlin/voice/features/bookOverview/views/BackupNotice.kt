package voice.features.bookOverview.views

import androidx.annotation.StringRes
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import kotlinx.coroutines.launch
import voice.core.data.store.AutoBackupStore
import voice.core.strings.R as StringsR
import voice.core.ui.R as UiR
import voice.core.ui.VoiceTheme

@Composable
internal fun BackupNotice(store: AutoBackupStore) {
  val backup by store.data.collectAsState(initial = null)
  val scope = rememberCoroutineScope()
  when {
    backup?.showNotice == true ->
      BackupNoticeDialog(
        message = StringsR.string.auto_backup_notice_message,
        onDismiss = { scope.launch { store.updateData { it.copy(showNotice = false) } } },
      )
    backup?.showDriveNotice == true ->
      BackupNoticeDialog(
        message = StringsR.string.auto_backup_drive_notice_message,
        onDismiss = { scope.launch { store.updateData { it.copy(showDriveNotice = false) } } },
      )
  }
}

@Composable
private fun BackupNoticeDialog(
  @StringRes message: Int,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    icon = { Icon(painterResource(UiR.drawable.ic_cloud_done), contentDescription = null) },
    title = { Text(stringResource(StringsR.string.auto_backup_notice_title)) },
    text = { Text(stringResource(message)) },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(StringsR.string.auto_backup_notice_ok))
      }
    },
  )
}

@Composable
@Preview
private fun BackupNoticeDialogPreview() {
  VoiceTheme {
    BackupNoticeDialog(message = StringsR.string.auto_backup_drive_notice_message, onDismiss = {})
  }
}
