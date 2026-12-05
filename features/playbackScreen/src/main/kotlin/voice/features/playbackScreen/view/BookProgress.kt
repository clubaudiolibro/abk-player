@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package voice.features.playbackScreen.view

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.text.NumberFormat
import kotlin.math.floor
import kotlin.math.pow
import kotlin.time.Duration
import voice.core.strings.R
import voice.core.ui.BookBar
import voice.core.ui.formatTime
import voice.features.playbackScreen.BookPlayViewState

@Composable
internal fun BookProgress(
  viewState: BookPlayViewState,
  modifier: Modifier = Modifier,
) {
  val progress by
    animateFloatAsState(
      targetValue = viewState.bookProgress,
      animationSpec = spring(stiffness = Spring.StiffnessLow),
      label = "bookProgress",
    )
  val listened =
    if (viewState.bookDuration > Duration.ZERO) {
      (viewState.bookPlayedTime / viewState.bookDuration).coerceIn(0.0, 1.0)
    } else {
      0.0
    }
  val percent = listenedPercent(listened, viewState.bookProgressDecimals)
  // the time it really takes at the current speed
  val remaining =
    (viewState.bookDuration - viewState.bookPlayedTime) /
      viewState.playbackSpeed.coerceAtLeast(0.1F).toDouble()
  val colors = MaterialTheme.colorScheme
  val segments = viewState.chapterSegments
  val currentSegment = viewState.chapterNumber - 1

  Column(
    modifier =
      modifier.semantics(mergeDescendants = true) {
        progressBarRangeInfo =
          ProgressBarRangeInfo(current = viewState.bookProgress, range = 0F..1F)
      },
  ) {
    BookBar(
      segments = segments,
      currentSegment = currentSegment,
      progress = progress,
    )
    Spacer(Modifier.height(6.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        text = stringResource(R.string.playback_book_progress_read, percent),
        style = MaterialTheme.typography.labelLargeEmphasized.copy(fontFeatureSettings = "tnum"),
        color = colors.primary,
      )
      Spacer(Modifier.weight(1F))
      Text(
        text =
          stringResource(
            R.string.playback_book_progress_remaining,
            formatTime(remaining.inWholeMilliseconds),
          ),
        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
        color = colors.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

/**
 * Rounds down, so a book only shows 100% once it's really over. The tiny nudge keeps a value like
 * 0.29, which a double stores as 0.28999…, from showing as 28%.
 */
internal fun listenedPercent(
  progress: Double,
  decimals: Int,
): String {
  val scale = 10.0.pow(decimals + 2)
  val truncated = floor(progress * scale + 1e-6) / scale
  return NumberFormat.getPercentInstance()
    .apply {
      minimumFractionDigits = decimals
      maximumFractionDigits = decimals
    }
    .format(truncated)
}
