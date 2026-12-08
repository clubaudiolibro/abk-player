@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package voice.features.bookOverview.stats

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import voice.core.data.BookId
import voice.core.strings.R as StringsR
import voice.core.ui.R as UiR
import voice.core.ui.animationsEnabled
import voice.core.ui.bookText

@Composable
internal fun ReadingPaceTile(
  pace: PaceViewState,
  onBookClick: (BookId) -> Unit,
) {
  val layer = rememberGraphicsLayer()
  val save = rememberChartSaver()
  Box {
    PaceCard(
      pace = pace,
      title = stringResource(StringsR.string.listening_stats_pace),
      onBookClick = onBookClick,
      modifier = Modifier.recordInto(layer),
    )
    IconButton(
      onClick = { save(layer, "abk-player-libri-in-corso") },
      modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
    ) {
      Icon(
        painterResource(UiR.drawable.ic_image),
        contentDescription = stringResource(StringsR.string.listening_stats_pace_export),
      )
    }
  }
}

internal fun Modifier.recordInto(layer: GraphicsLayer): Modifier = drawWithContent {
  layer.record { this@drawWithContent.drawContent() }
  drawLayer(layer)
}

@Composable
internal fun rememberChartSaver(onDone: () -> Unit = {}): (GraphicsLayer, String) -> Unit {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  return { layer, name ->
    val _ = scope.launch {
      val saved = savePng(context, layer.toImageBitmap().asAndroidBitmap(), name)
      Toast.makeText(
          context,
          if (saved) StringsR.string.listening_stats_pace_saved
          else StringsR.string.listening_stats_pace_save_failed,
          Toast.LENGTH_SHORT,
        )
        .show()
      onDone()
    }
  }
}

private suspend fun savePng(
  context: Context,
  bitmap: Bitmap,
  name: String,
): Boolean =
  withContext(Dispatchers.IO) {
    // before Android 10, writing to Pictures needs a storage permission
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@withContext false
    val resolver = context.contentResolver
    val values =
      ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "$name-${LocalDate.now()}.png")
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/ABK Player")
        put(MediaStore.Images.Media.IS_PENDING, 1)
      }
    val uri =
      resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        ?: return@withContext false
    val written = runCatching {
      resolver.openOutputStream(uri)!!.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
      .getOrDefault(false)
    if (written) {
      val _ =
        resolver.update(
          uri,
          ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) },
          null,
          null,
        )
    } else {
      val _ = resolver.delete(uri, null, null)
    }
    written
  }

@Composable
internal fun PaceCard(
  pace: PaceViewState,
  title: String,
  onBookClick: ((BookId) -> Unit)?,
  modifier: Modifier = Modifier,
) {
  val colors = paceColors()
  Surface(
    shape = MaterialTheme.shapes.extraLargeIncreased,
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(Modifier.padding(vertical = 16.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMediumEmphasized,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = 20.dp, end = 56.dp).semantics { heading() },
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
  val axis = pace.axis
  val animate = animationsEnabled()
  val reveal = remember(axis) { Animatable(if (animate) 0F else 1F) }
  LaunchedEffect(reveal) { reveal.animateTo(1F, tween(durationMillis = 900)) }
  val labelStyle = MaterialTheme.typography.labelSmall
  val measurer = rememberTextMeasurer()
  val percents = listOf(100, 50, 0).map { percentText(it) }
  val yWidth =
    with(LocalDensity.current) {
      percents.maxOf { measurer.measure(it, labelStyle).size.width }.toDp() + 8.dp
    }
  Column(modifier.clearAndSetSemantics {}) {
    Row(Modifier.height(140.dp)) {
      Column(
        Modifier.width(yWidth).fillMaxHeight().padding(end = 8.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.End,
      ) {
        percents.forEach { Text(text = it, style = labelStyle, color = quiet) }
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
        fun point(at: PacePoint) =
          Offset(axis.fraction(at.atMillis) * size.width, size.height * (1F - at.progress))
        clipRect(right = size.width * reveal.value + 8.dp.toPx()) {
          pace.books.forEachIndexed { index, line ->
            val color = colors[index % colors.size]
            val path = Path()
            line.points.forEachIndexed { at, point ->
              val offset = point(point)
              if (at == 0) path.moveTo(offset.x, offset.y) else path.lineTo(offset.x, offset.y)
            }
            drawPath(
              path,
              color,
              style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawCircle(color, radius = 4.dp.toPx(), center = point(line.points.last()))
          }
        }
      }
    }
    Row(Modifier.fillMaxWidth()) {
      Spacer(Modifier.width(yWidth))
      AxisLabels(
        texts =
          axis.labels.map {
            if (axis.hours) timeText(it.at.toLocalTime()) else shortDayText(it.at.toLocalDate())
          },
        fractions = axis.labels.map { it.fraction },
        color = quiet,
        modifier = Modifier.weight(1F),
      )
    }
  }
}

@Composable
private fun AxisLabels(
  texts: List<String>,
  fractions: List<Float>,
  color: Color,
  modifier: Modifier = Modifier,
) {
  Layout(
    content = {
      texts.forEach {
        Text(
          text = it,
          style = MaterialTheme.typography.labelSmall,
          color = color,
          maxLines = 1,
          softWrap = false,
        )
      }
    },
    modifier = modifier.padding(top = 4.dp),
  ) { measurables, constraints ->
    val width = constraints.maxWidth
    val labels = measurables.map { it.measure(Constraints()) }
    val centers = fractions.map { it * width }
    val lefts = labels.mapIndexed { index, label ->
      (centers[index] - label.width / 2F)
        .coerceIn(0F, (width - label.width).toFloat().coerceAtLeast(0F))
        .roundToInt()
    }
    val gap = 6.dp.roundToPx()
    val crowded =
      (1 until labels.size).any { lefts[it] < lefts[it - 1] + labels[it - 1].width + gap }
    if (!crowded) {
      layout(width, labels.maxOf { it.height }) {
        labels.forEachIndexed { index, label -> label.place(lefts[index], 0) }
      }
    } else {
      // slanted labels end at their point, so they need no room to the side
      val height = labels.maxOf { ((it.width + it.height) * 0.71F).roundToInt() }
      layout(width, height) {
        labels.forEachIndexed { index, label ->
          label.placeWithLayer(centers[index].roundToInt() - label.width, 0) {
            rotationZ = -45F
            transformOrigin = TransformOrigin(1F, 0F)
          }
        }
      }
    }
  }
}

@Composable
private fun PaceLegend(
  line: BookPaceViewState,
  color: Color,
  onBookClick: ((BookId) -> Unit)?,
) {
  val book = line.book
  Row(
    Modifier.fillMaxWidth()
      .then(
        if (book.inLibrary && onBookClick != null) {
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
      text = percentText((line.progress * 100).roundToInt()),
      style = MaterialTheme.typography.titleSmall,
    )
  }
}
