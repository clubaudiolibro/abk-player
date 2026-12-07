@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package voice.features.bookOverview.stats

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import voice.core.data.BookId
import voice.core.strings.R as StringsR
import voice.core.ui.animationsEnabled
import voice.core.ui.bookText

@Composable
internal fun ReadingPaceTile(
  pace: PaceViewState,
  onBookClick: (BookId) -> Unit,
) {
  val colors = paceColors()
  Surface(
    shape = MaterialTheme.shapes.extraLargeIncreased,
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(Modifier.padding(vertical = 16.dp)) {
      Text(
        text = stringResource(StringsR.string.listening_stats_pace),
        style = MaterialTheme.typography.titleMediumEmphasized,
        modifier = Modifier.padding(horizontal = 20.dp).semantics { heading() },
      )
      Spacer(Modifier.height(12.dp))
      PaceChart(pace, colors, Modifier.padding(horizontal = 20.dp))
      Spacer(Modifier.height(8.dp))
      pace.books.forEachIndexed { index, line ->
        PaceLegend(line, colors[index % colors.size], onBookClick)
      }
    }
  }
}

@Composable
private fun paceColors(): List<Color> {
  val scheme = MaterialTheme.colorScheme
  return listOf(
    scheme.primary,
    Color(0xFFE2A33B),
    Color(0xFFD45D79),
    Color(0xFF7C6BD6),
    scheme.tertiary,
    Color(0xFF5B9BD5),
  )
}

@Composable
private fun PaceChart(
  pace: PaceViewState,
  colors: List<Color>,
  modifier: Modifier = Modifier,
) {
  val quiet = MaterialTheme.colorScheme.onSurfaceVariant
  val grid = MaterialTheme.colorScheme.outlineVariant
  val animate = animationsEnabled()
  val reveal = remember(pace.start, pace.books.size) { Animatable(if (animate) 0F else 1F) }
  LaunchedEffect(reveal) { reveal.animateTo(1F, tween(durationMillis = 900)) }
  Column(modifier.clearAndSetSemantics {}) {
    Row(Modifier.height(140.dp)) {
      Column(
        Modifier.fillMaxHeight().padding(end = 8.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.End,
      ) {
        listOf(100, 50, 0).forEach {
          Text(
            text = percentText(it),
            style = MaterialTheme.typography.labelSmall,
            color = quiet,
          )
        }
      }
      Canvas(Modifier.weight(1F).fillMaxHeight().padding(vertical = 8.dp)) {
        val gridStroke = 1.dp.toPx()
        listOf(0F, 0.5F, 1F).forEach { y ->
          drawLine(
            grid,
            Offset(0F, size.height * y),
            Offset(size.width, size.height * y),
            gridStroke,
          )
        }
        val step = size.width / (pace.days - 1).coerceAtLeast(1)
        fun point(
          day: Int,
          progress: Float,
        ) = Offset(day * step, size.height * (1F - progress))
        clipRect(right = size.width * reveal.value + 8.dp.toPx()) {
          pace.books.forEachIndexed { index, line ->
            val color = colors[index % colors.size]
            val path = Path()
            line.progress.forEachIndexed { at, progress ->
              val offset = point(line.from + at, progress)
              if (at == 0) path.moveTo(offset.x, offset.y) else path.lineTo(offset.x, offset.y)
            }
            drawPath(
              path,
              color,
              style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawCircle(
              color,
              radius = 4.dp.toPx(),
              center = point(line.from + line.progress.lastIndex, line.progress.last()),
            )
          }
        }
      }
    }
    Row(Modifier.fillMaxWidth()) {
      Text(
        text = shortDayText(pace.start),
        style = MaterialTheme.typography.labelSmall,
        color = quiet,
        modifier = Modifier.weight(1F).padding(start = 32.dp),
      )
      Text(
        text = shortDayText(pace.today),
        style = MaterialTheme.typography.labelSmall,
        color = quiet,
      )
    }
  }
}

@Composable
private fun PaceLegend(
  line: BookPaceViewState,
  color: Color,
  onBookClick: (BookId) -> Unit,
) {
  val book = line.book
  Row(
    Modifier.fillMaxWidth()
      .then(
        if (book.inLibrary) {
          Modifier.clickable(role = Role.Button) { onBookClick(book.id) }
        } else {
          Modifier
        },
      )
      .padding(horizontal = 20.dp, vertical = 6.dp)
      .semantics(mergeDescendants = true) {},
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(Modifier.size(12.dp).clip(CircleShape).background(color))
    Spacer(Modifier.width(12.dp))
    BookCover(book, Modifier.size(36.dp))
    Spacer(Modifier.width(12.dp))
    Text(
      text = book.name,
      style = MaterialTheme.typography.titleSmall.bookText(),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1F),
    )
    Spacer(Modifier.width(12.dp))
    Text(
      text = percentText((line.progress.last() * 100).roundToInt()),
      style = MaterialTheme.typography.titleSmall,
    )
  }
}
