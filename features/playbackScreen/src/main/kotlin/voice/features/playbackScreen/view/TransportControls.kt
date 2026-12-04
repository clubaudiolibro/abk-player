package voice.features.playbackScreen.view

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlin.time.Duration
import voice.core.data.BookId
import voice.core.ui.PlayButton
import voice.core.ui.playButtonSharedElementModifier

private val GAP = 8.dp
private const val SKIP_HEIGHT = 0.72F
private const val LONG_SKIP_HEIGHT = 0.5F

// The row width in play button heights, with room for a pressed skip button to stretch.
private const val ROW_WIDTH_IN_HEIGHTS = 1F + 2 * SKIP_HEIGHT * 1.15F + 2 * LONG_SKIP_HEIGHT

@Composable
internal fun TransportControls(
  bookId: BookId,
  playing: Boolean,
  skipAmount: Duration,
  longSkipAmount: Duration,
  onRewindClick: () -> Unit,
  onPlayClick: () -> Unit,
  onFastForwardClick: () -> Unit,
  onLongSkipClick: (forward: Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.shrinkToFitWidth(),
    horizontalArrangement = Arrangement.spacedBy(GAP, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    SkipButton(
      forward = false,
      long = true,
      amount = longSkipAmount,
      onClick = { onLongSkipClick(false) },
      modifier = Modifier.fillMaxHeight(LONG_SKIP_HEIGHT).testTag("long_rewind"),
    )
    SkipButton(
      forward = false,
      amount = skipAmount,
      onClick = onRewindClick,
      modifier = Modifier.fillMaxHeight(SKIP_HEIGHT).testTag("rewind"),
    )
    PlayButton(
      playing = playing,
      onClick = onPlayClick,
      modifier =
        Modifier.playButtonSharedElementModifier(bookId)
          .fillMaxHeight()
          .aspectRatio(1F, matchHeightConstraintsFirst = true),
    )
    SkipButton(
      forward = true,
      amount = skipAmount,
      onClick = onFastForwardClick,
      modifier = Modifier.fillMaxHeight(SKIP_HEIGHT).testTag("fast_forward"),
    )
    SkipButton(
      forward = true,
      long = true,
      amount = longSkipAmount,
      onClick = { onLongSkipClick(true) },
      modifier = Modifier.fillMaxHeight(LONG_SKIP_HEIGHT).testTag("long_fast_forward"),
    )
  }
}

// Five buttons don't fit next to a full size play button on narrow phones, so they all get smaller.
private fun Modifier.shrinkToFitWidth(): Modifier = layout { measurable, constraints ->
  val fittingHeight =
    ((constraints.maxWidth - 4 * GAP.roundToPx()) / ROW_WIDTH_IN_HEIGHTS).roundToInt()
  val height = minOf(constraints.maxHeight, fittingHeight).coerceAtLeast(0)
  val placeable =
    measurable.measure(
      Constraints(
        minWidth = constraints.minWidth,
        maxWidth = constraints.maxWidth,
        minHeight = height,
        maxHeight = height,
      ),
    )
  val outerHeight = if (constraints.hasBoundedHeight) constraints.maxHeight else height
  layout(placeable.width, outerHeight) {
    placeable.place(0, (outerHeight - placeable.height) / 2)
  }
}
