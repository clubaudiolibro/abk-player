@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package voice.features.playbackScreen.view

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import voice.core.strings.R
import voice.core.ui.R as UiR

@Composable
internal fun PlaybackTopBar(
  onCloseClick: () -> Unit,
  onBookActionsClick: () -> Unit,
  onStatsClick: () -> Unit,
  onAmbientClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .windowInsetsPadding(
          WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        )
        .padding(horizontal = 12.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    CloseButton(onClick = onCloseClick)
    Spacer(Modifier.weight(1F))
    AmbientButton(onClick = onAmbientClick)
    StatsButton(onClick = onStatsClick)
    BookActionsButton(onClick = onBookActionsClick)
  }
}

@Composable
internal fun ChaptersButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  TopBarButton(
    icon = UiR.drawable.ic_view_list,
    contentDescription = stringResource(R.string.playback_chapters_title),
    onClick = onClick,
    modifier = modifier.testTag("chapters"),
  )
}

@Composable
internal fun StatsButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  TopBarButton(
    icon = UiR.drawable.ic_bar_chart,
    contentDescription = stringResource(R.string.listening_stats_title),
    onClick = onClick,
    modifier = modifier.testTag("stats"),
  )
}

@Composable
internal fun AmbientButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  TopBarButton(
    icon = UiR.drawable.ic_wallpaper,
    contentDescription = stringResource(R.string.playback_ambient_title),
    onClick = onClick,
    modifier = modifier.testTag("ambient"),
  )
}

@Composable
internal fun BookActionsButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  TopBarButton(
    icon = UiR.drawable.ic_more_vert,
    contentDescription = stringResource(R.string.common_action_more),
    onClick = onClick,
    modifier = modifier,
  )
}

@Composable
internal fun CloseButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  TopBarButton(
    icon = UiR.drawable.ic_keyboard_arrow_down,
    contentDescription = stringResource(R.string.common_action_close),
    onClick = onClick,
    modifier = modifier.testTag("close"),
  )
}

@Composable
private fun TopBarButton(
  @DrawableRes icon: Int,
  contentDescription: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  FilledTonalIconButton(
    onClick = onClick,
    modifier = modifier,
    shapes = IconButtonDefaults.shapes(),
    colors = topBarButtonColors(),
  ) {
    Icon(
      painter = painterResource(icon),
      contentDescription = contentDescription,
    )
  }
}

@Composable
private fun topBarButtonColors(): IconButtonColors =
  IconButtonDefaults.filledTonalIconButtonColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.9F),
  )
