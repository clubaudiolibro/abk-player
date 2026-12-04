@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package voice.features.settings.views

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import java.time.LocalDate
import kotlinx.coroutines.launch
import voice.core.strings.R as StringsR
import voice.core.ui.R as UiR
import voice.core.ui.ShapedIcon
import voice.features.settings.backup.StatsBackup

@Composable
internal fun StatsBackupSection(
  backup: StatsBackup,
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
  val colors = MaterialTheme.colorScheme
  SettingsIsland(
    modifier = modifier,
    title = stringResource(StringsR.string.listening_stats_title),
    containerColor = colors.surfaceContainerHigh,
  ) {
    IslandRow(
      title = stringResource(StringsR.string.listening_stats_backup_export),
      onClick = { exportLauncher.launch("abk-player-statistiche-${LocalDate.now()}.json") },
      leading = {
        ShapedIcon(
          icon = UiR.drawable.ic_upload,
          shape = MaterialShapes.Cookie4Sided,
          containerColor = colors.primaryContainer,
          contentColor = colors.onPrimaryContainer,
        )
      },
    )
    IslandRow(
      title = stringResource(StringsR.string.listening_stats_backup_import),
      onClick = {
        importLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/plain"))
      },
      leading = {
        ShapedIcon(
          icon = UiR.drawable.ic_download,
          shape = MaterialShapes.Clover4Leaf,
          containerColor = colors.tertiaryContainer,
          contentColor = colors.onTertiaryContainer,
        )
      },
    )
  }
}
