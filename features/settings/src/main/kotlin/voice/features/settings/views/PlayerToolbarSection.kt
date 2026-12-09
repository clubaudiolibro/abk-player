@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package voice.features.settings.views

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import voice.core.playback.PlayerToolbarAction
import voice.core.strings.R as StringsR
import voice.core.ui.R as UiR
import voice.core.ui.ShapedIcon

@Composable
internal fun PlayerToolbarSection(
  hiddenActions: Set<PlayerToolbarAction>,
  onToggle: (PlayerToolbarAction) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = MaterialTheme.colorScheme
  SettingsIsland(
    modifier = modifier,
    title = stringResource(StringsR.string.settings_player_toolbar_title),
    containerColor = colors.surfaceContainerHigh,
  ) {
    Text(
      modifier = Modifier.padding(horizontal = IslandContentPadding),
      text = stringResource(StringsR.string.settings_player_toolbar_summary),
      style = MaterialTheme.typography.bodyMedium,
      color = colors.onSurfaceVariant,
    )
    Spacer(Modifier.height(8.dp))
    PlayerToolbarAction.entries.forEach { action ->
      IslandCheckboxRow(
        title = stringResource(action.title),
        checked = action !in hiddenActions,
        onCheckedChange = { onToggle(action) },
        leading = {
          ShapedIcon(
            icon = action.icon,
            shape = MaterialShapes.Cookie4Sided,
            containerColor = colors.primaryContainer,
            contentColor = colors.onPrimaryContainer,
            size = IslandIconSize,
          )
        },
      )
    }
  }
}

private val PlayerToolbarAction.title: Int
  @StringRes
  get() =
    when (this) {
      PlayerToolbarAction.SleepTimer -> StringsR.string.sleep_timer_action_open
      PlayerToolbarAction.Speed -> StringsR.string.playback_speed_title
      PlayerToolbarAction.Bookmarks -> StringsR.string.bookmark_title
      PlayerToolbarAction.SkipSilence -> StringsR.string.playback_option_skip_silence
      PlayerToolbarAction.VolumeBoost -> StringsR.string.playback_option_volume_boost
      PlayerToolbarAction.Notes -> StringsR.string.notes_title
      PlayerToolbarAction.KeepScreenOn -> StringsR.string.playback_option_keep_screen_on
    }

private val PlayerToolbarAction.icon: Int
  @DrawableRes
  get() =
    when (this) {
      PlayerToolbarAction.SleepTimer -> UiR.drawable.ic_bedtime
      PlayerToolbarAction.Speed -> UiR.drawable.ic_speed
      PlayerToolbarAction.Bookmarks -> UiR.drawable.ic_collections_bookmark
      PlayerToolbarAction.SkipSilence -> UiR.drawable.ic_content_cut
      PlayerToolbarAction.VolumeBoost -> UiR.drawable.ic_volume_up
      PlayerToolbarAction.Notes -> UiR.drawable.ic_edit_note
      PlayerToolbarAction.KeepScreenOn -> UiR.drawable.ic_lightbulb
    }
