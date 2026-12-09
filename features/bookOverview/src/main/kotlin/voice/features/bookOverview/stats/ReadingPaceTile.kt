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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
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
  val frame = rememberExportFrame()
  Box {
    PaceCard(
      pace = pace,
      title = stringResource(StringsR.string.listening_stats_pace),
      onBookClick = onBookClick,
      modifier = Modifier.recordInto(layer, frame),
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

internal class ExportFrame(
  val background: Color,
  val margin: Float,
  val footer: TextLayoutResult,
)

@Composable
internal fun rememberExportFrame(): ExportFrame {
  val measurer = rememberTextMeasurer()
  val footer = "ABK Player · ${longDayText(LocalDate.now())}"
  val style =
    MaterialTheme.typography.labelLarge.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
  val background = MaterialTheme.colorScheme.surface
  val margin = with(LocalDensity.current) { 16.dp.toPx() }
  return remember(footer, style, background, margin) {
    ExportFrame(background, margin, measurer.measure(footer, style))
  }
}

// the saved image gets a margin, a plain background and a footer that the screen does not show
internal fun Modifier.recordInto(
  layer: GraphicsLayer,
  frame: ExportFrame,
): Modifier = drawWithContent {
  drawContent()
  val content = size
  val margin = frame.margin
  val footer = frame.footer.size
  val whole =
    IntSize(
      (content.width + margin * 2).roundToInt(),
      (content.height + margin * 3 + footer.height).roundToInt(),
    )
  layer.record(size = whole) {
    drawRect(frame.background, size = whole.toSize())
    translate(margin, margin) { this@drawWithContent.drawContent() }
    drawText(
      frame.footer,
      topLeft = Offset(whole.width - margin - footer.width, margin * 2 + content.height),
    )
  }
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
  var selected by remember(axis) { mutableStateOf<Float?>(null) }
  val haptics = LocalHapticFeedback.current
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
      Box(Modifier.weight(1F).fillMaxHeight()) {
        Canvas(
          Modifier.fillMaxSize()
            .pointerInput(axis) {
              detectTapGestures { offset ->
                selected = if (selected == null) offset.x / size.width else null
              }
            }
            .pointerInput(axis) {
              fun select(x: Float) {
                val fraction = (x / size.width).coerceIn(0F, 1F)
                val before = selected?.let { axis.at(it) }
                selected = fraction
                if (before != null && axis.at(fraction) != before) {
                  haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                }
              }
              // the chart takes sideways drags, which elsewhere turn to the period before
              detectHorizontalDragGestures(onDragStart = { select(it.x) }) { change, _ ->
                change.consume()
                select(change.position.x)
              }
            }
            .padding(vertical = 8.dp),
        ) {
          val gridStroke = 1.dp.toPx()
          listOf(0F, 0.5F, 1F).forEach { y ->
            drawLine(
              grid,
              Offset(0F, size.height * y),
              Offset(size.width, size.height * y),
              gridStroke,
            )
          }
          if (!axis.hours) {
            val tick = 4.dp.toPx()
            axis.days.indices.forEach { index ->
              val x = size.width * index / axis.days.lastIndex
              drawLine(grid, Offset(x, size.height), Offset(x, size.height + tick), gridStroke)
            }
          }
          fun offset(at: PacePoint) =
            Offset(axis.fraction(at.atMillis) * size.width, size.height * (1F - at.progress))
          // dots on each day help count the days, until they crowd
          val dots = !axis.hours && size.width / axis.days.size >= 6.dp.toPx()
          clipRect(right = size.width * reveal.value + 8.dp.toPx()) {
            val lines =
              pace.books.map { line ->
                Path().apply {
                  line.points.forEachIndexed { at, point ->
                    val offset = offset(point)
                    if (at == 0) moveTo(offset.x, offset.y) else lineTo(offset.x, offset.y)
                  }
                }
              }
            pace.books.forEachIndexed { index, line ->
              val color = colors[index % colors.size]
              val area =
                Path().apply {
                  addPath(lines[index])
                  lineTo(offset(line.points.last()).x, size.height)
                  lineTo(offset(line.points.first()).x, size.height)
                  close()
                }
              drawPath(
                area,
                Brush.verticalGradient(
                  listOf(color.copy(alpha = 0.22F), color.copy(alpha = 0F)),
                  startY = 0F,
                  endY = size.height,
                ),
              )
            }
            pace.books.forEachIndexed { index, line ->
              val color = colors[index % colors.size]
              line.finish?.let { finish ->
                val dash = 5.dp.toPx()
                drawLine(
                  color.copy(alpha = 0.7F),
                  offset(line.points.last()),
                  offset(finish),
                  strokeWidth = 2.dp.toPx(),
                  cap = StrokeCap.Round,
                  pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)),
                )
                drawCircle(
                  color,
                  radius = 4.dp.toPx(),
                  center = offset(finish),
                  style = Stroke(2.dp.toPx()),
                )
              }
              if (dots) {
                line.points.forEach {
                  drawCircle(color, radius = 2.5.dp.toPx(), center = offset(it))
                }
              }
              drawPath(
                lines[index],
                color,
                style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
              )
              drawCircle(color, radius = 4.dp.toPx(), center = offset(line.points.last()))
            }
          }
          selected?.let { fraction ->
            val at = axis.at(fraction)
            val x = axis.fraction(at) * size.width
            drawLine(quiet, Offset(x, 0F), Offset(x, size.height), gridStroke)
            pace.books.forEachIndexed { index, line ->
              line.progressAt(at)?.let { progress ->
                drawCircle(
                  colors[index % colors.size],
                  radius = 5.dp.toPx(),
                  center = Offset(x, size.height * (1F - progress)),
                )
              }
            }
          }
        }
        selected?.let { fraction ->
          val at = axis.at(fraction)
          Layout(
            content = { PaceTooltip(pace, at, colors) },
            modifier = Modifier.matchParentSize(),
          ) { measurables, constraints ->
            val tooltip =
              measurables.single().measure(constraints.copy(minWidth = 0, minHeight = 0))
            val x =
              (axis.fraction(at) * constraints.maxWidth - tooltip.width / 2F)
                .roundToInt()
                .coerceIn(0, (constraints.maxWidth - tooltip.width).coerceAtLeast(0))
            layout(constraints.maxWidth, constraints.maxHeight) { tooltip.place(x, 0) }
          }
        }
      }
    }
    Row(Modifier.fillMaxWidth()) {
      Spacer(Modifier.width(yWidth))
      if (axis.hours) {
        AxisLabels(
          texts = axis.hourLabels.map { timeText(it.toLocalTime()) },
          fractions = List(4) { it / 3F },
          color = quiet,
          modifier = Modifier.weight(1F),
        )
      } else {
        BoxWithConstraints(Modifier.weight(1F)) {
          val texts = axis.days.map { shortDayText(it) }
          val widest =
            with(LocalDensity.current) {
              texts.maxOf { measurer.measure(it, labelStyle).size.width }.toDp() + 8.dp
            }
          val gaps = axis.days.lastIndex.coerceAtLeast(1)
          val step =
            LABEL_STEPS.firstOrNull { maxWidth * it / gaps >= widest } ?: LABEL_STEPS.last()
          val shown = labelledDays(axis.days.size, step)
          AxisLabels(
            texts = shown.map { texts[it] },
            fractions = shown.map { it.toFloat() / gaps },
            color = quiet,
          )
        }
      }
    }
  }
}

@Composable
private fun PaceTooltip(
  pace: PaceViewState,
  at: Long,
  colors: List<Color>,
) {
  Surface(
    shape = MaterialTheme.shapes.small,
    color = MaterialTheme.colorScheme.inverseSurface,
    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
  ) {
    Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
      val time = LocalDateTime.ofEpochSecond(Math.floorDiv(at, 1000L), 0, ZoneOffset.UTC)
      Text(
        text =
          if (pace.axis.hours) timeText(time.toLocalTime()) else shortDayText(time.toLocalDate()),
        style = MaterialTheme.typography.labelMedium,
      )
      pace.books.forEachIndexed { index, line ->
        val progress = line.progressAt(at) ?: return@forEachIndexed
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(Modifier.size(8.dp).clip(CircleShape).background(colors[index % colors.size]))
          Spacer(Modifier.width(6.dp))
          Text(
            text = percentText((progress * 100).roundToInt()),
            style = MaterialTheme.typography.labelMedium,
          )
        }
      }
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
    modifier = modifier.padding(top = 6.dp),
  ) { measurables, constraints ->
    val width = constraints.maxWidth
    val labels = measurables.map { it.measure(Constraints()) }
    layout(width, labels.maxOfOrNull { it.height } ?: 0) {
      labels.forEachIndexed { index, label ->
        val left =
          (fractions[index] * width - label.width / 2F)
            .coerceIn(0F, (width - label.width).toFloat().coerceAtLeast(0F))
            .roundToInt()
        label.place(left, 0)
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
    Column(Modifier.weight(1F)) {
      Text(
        text = book.name,
        style = MaterialTheme.typography.titleSmall.bookText(),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      line.finishDay?.let {
        Text(
          text = stringResource(StringsR.string.listening_stats_pace_finish, shortDayText(it)),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    Spacer(Modifier.width(12.dp))
    Text(
      text = percentText((line.progress * 100).roundToInt()),
      style = MaterialTheme.typography.titleSmall,
    )
  }
}
