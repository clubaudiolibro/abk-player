package voice.features.notes

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import voice.core.strings.R as StringsR
import voice.core.ui.R as UiR

/** Small player controls, so a passage can be heard again while writing about it. */
@Composable
internal fun NotesPlayerBar(
  playing: Boolean,
  onPlayPauseClick: () -> Unit,
  onSkipClick: (forward: Boolean, long: Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    SkipButton(
      icon = UiR.drawable.ic_fast_rewind,
      description = StringsR.string.playback_action_long_rewind,
      onClick = { onSkipClick(false, true) },
    )
    SkipButton(
      icon = UiR.drawable.ic_replay,
      description = StringsR.string.playback_action_rewind,
      onClick = { onSkipClick(false, false) },
    )
    FilledIconButton(
      onClick = onPlayPauseClick,
      modifier = Modifier.size(width = 56.dp, height = 40.dp),
    ) {
      Icon(
        painter =
          painterResource(if (playing) UiR.drawable.ic_pause else UiR.drawable.ic_play_arrow),
        contentDescription =
          stringResource(
            if (playing) StringsR.string.playback_action_pause
            else StringsR.string.playback_action_play,
          ),
      )
    }
    SkipButton(
      icon = UiR.drawable.ic_replay,
      description = StringsR.string.playback_action_fast_forward,
      onClick = { onSkipClick(true, false) },
      // forward is the mirrored replay symbol, as on the playback screen
      mirrored = true,
    )
    SkipButton(
      icon = UiR.drawable.ic_fast_forward,
      description = StringsR.string.playback_action_long_fast_forward,
      onClick = { onSkipClick(true, true) },
    )
  }
}

@Composable
private fun SkipButton(
  @DrawableRes icon: Int,
  @StringRes description: Int,
  onClick: () -> Unit,
  mirrored: Boolean = false,
) {
  FilledTonalIconButton(
    onClick = onClick,
    modifier = Modifier.size(40.dp),
  ) {
    Icon(
      modifier = Modifier.size(20.dp).graphicsLayer { if (mirrored) scaleX = -1F },
      painter = painterResource(icon),
      contentDescription = stringResource(description),
    )
  }
}
