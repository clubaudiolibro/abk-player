package voice.features.bookOverview.stats.diario

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Month
import kotlin.math.atan2
import kotlin.math.roundToInt
import voice.core.ui.bookText
import voice.features.bookOverview.R
import voice.features.bookOverview.stats.BarTooltip
import voice.features.bookOverview.stats.TooltipHeight
import voice.features.bookOverview.stats.barInput
import voice.features.bookOverview.stats.percentText

private const val TOP = 10
private const val LIST_CAP = 30
private val MinSlot = 26.dp
private val ScrollSlot = 40.dp
private val ShortLabelSlot = 38.dp

@Composable
private fun fade(faded: Boolean): Float {
  val alpha by animateFloatAsState(if (faded) 0.35F else 1F)
  return alpha
}

// a slot per bar or point: tap or drag to read one, and scroll sideways when there are many
@Composable
private fun SlotChart(
  count: Int,
  labels: (short: Boolean) -> List<String>,
  tooltips: List<String>,
  selected: Int?,
  onSelect: (Int?) -> Unit,
  plotHeight: Dp,
  plot: @Composable (shown: Int?, gap: Dp) -> Unit,
) {
  BoxWithConstraints(Modifier.fillMaxWidth()) {
    val gap = if (count > 12) 2.dp else 6.dp
    val scroll = maxWidth / count < MinSlot
    val width = if (scroll) ScrollSlot * count else maxWidth
    val short = width / count < ShortLabelSlot
    var scrub by remember(count) { mutableStateOf<Int?>(null) }
    val shown = scrub ?: selected
    Box(if (scroll) Modifier.horizontalScroll(rememberScrollState()) else Modifier) {
      Column(Modifier.width(width)) {
        if (shown != null && shown in tooltips.indices) {
          BarTooltip(
            text = tooltips[shown],
            index = shown,
            count = count,
            gap = gap,
            textColor = MaterialTheme.colorScheme.surfaceContainerLow,
          )
        } else {
          Spacer(Modifier.height(TooltipHeight))
        }
        Spacer(Modifier.height(4.dp))
        Box(
          Modifier.fillMaxWidth()
            .height(plotHeight)
            .barInput(count, selected, onSelect, onScrub = { scrub = it }, scrub = !scroll),
        ) {
          plot(shown, gap)
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
          labels(short).forEach {
            Text(
              text = it,
              style = MaterialTheme.typography.labelSmall,
              color = LocalContentColor.current.copy(alpha = 0.8F),
              textAlign = TextAlign.Center,
              maxLines = 1,
              softWrap = false,
              modifier = Modifier.weight(1F),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun BarsPlot(
  values: List<Double>,
  shown: Int?,
  gap: Dp,
) {
  val max = values.maxOrNull()?.takeIf { it > 0 } ?: 1.0
  Row(
    Modifier.fillMaxSize(),
    horizontalArrangement = Arrangement.spacedBy(gap),
    verticalAlignment = Alignment.Bottom,
  ) {
    values.forEachIndexed { index, value ->
      val alpha = fade(shown != null && shown != index)
      Box(
        Modifier.weight(1F)
          .fillMaxHeight((value / max).toFloat().coerceIn(0.03F, 1F))
          .graphicsLayer { this.alpha = alpha }
          .clip(MaterialTheme.shapes.extraSmall)
          .background(
            if (value > 0) MaterialTheme.colorScheme.primary
            else LocalContentColor.current.copy(alpha = 0.16F),
          ),
      )
    }
  }
}

@Composable
private fun LinePlot(
  values: List<Double?>,
  shown: Int?,
  gap: Dp,
) {
  val line = MaterialTheme.colorScheme.primary
  val grid = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6F)
  Canvas(Modifier.fillMaxSize().padding(vertical = 6.dp)) {
    val gapPx = gap.toPx()
    val slot = (size.width - gapPx * (values.size - 1)) / values.size
    fun x(index: Int) = index * (slot + gapPx) + slot / 2
    fun y(value: Double) = size.height * (1F - (value / MAX_RATING).toFloat())
    for (rating in 0..MAX_RATING.toInt()) {
      val at = y(rating.toDouble())
      drawLine(grid, Offset(0F, at), Offset(size.width, at), strokeWidth = 1.dp.toPx())
    }
    shown?.let {
      drawLine(line.copy(alpha = 0.4F), Offset(x(it), 0F), Offset(x(it), size.height), 1.dp.toPx())
    }
    val points = values.mapIndexedNotNull { index, value -> value?.let { Offset(x(index), y(it)) } }
    if (points.size > 1) {
      val path = Path()
      path.moveTo(points.first().x, points.first().y)
      points.drop(1).forEach { path.lineTo(it.x, it.y) }
      val area = Path()
      area.addPath(path)
      area.lineTo(points.last().x, size.height)
      area.lineTo(points.first().x, size.height)
      area.close()
      drawPath(area, Brush.verticalGradient(listOf(line.copy(alpha = 0.25F), Color.Transparent)))
      drawPath(
        path,
        line,
        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
      )
    }
    values.forEachIndexed { index, value ->
      if (value != null) {
        val radius = if (index == shown) 6.dp else 3.5.dp
        drawCircle(line, radius = radius.toPx(), center = Offset(x(index), y(value)))
      }
    }
  }
}

@Composable
internal fun YearsChart(
  years: List<DiarioYear>,
  metric: DiarioMetric,
  expanded: Boolean,
) {
  var selected by rememberSaveable(metric) { mutableStateOf<Int?>(null) }
  val values = years.map { it.group.value(metric) }
  val tooltips = years.map { metricText(it.group, metric) }
  SlotChart(
    count = years.size,
    labels = { short -> yearLabels(years.map { it.year }, short) },
    tooltips = tooltips,
    selected = selected,
    onSelect = { selected = it },
    plotHeight = if (expanded) 260.dp else 120.dp,
  ) { shown, gap ->
    BarsPlot(values, shown, gap)
  }
  SelectedBooks(selected?.let { years.getOrNull(it)?.group }, expanded)
}

@Composable
internal fun RatingsChart(
  bins: List<DiarioRatingBin>,
  expanded: Boolean,
) {
  var selected by rememberSaveable { mutableStateOf<Int?>(null) }
  val total = bins.sumOf { it.group.count }.coerceAtLeast(1)
  val labels = bins.map { numberText(it.rating) }
  val tooltips = bins.map {
    booksText(it.group.count) + " · " + percentText((it.group.count * 100F / total).roundToInt())
  }
  SlotChart(
    count = bins.size,
    labels = { labels },
    tooltips = tooltips,
    selected = selected,
    onSelect = { selected = it },
    plotHeight = if (expanded) 260.dp else 120.dp,
  ) { shown, gap ->
    BarsPlot(bins.map { it.group.count.toDouble() }, shown, gap)
  }
  SelectedBooks(selected?.let { bins.getOrNull(it)?.group }, expanded)
}

@Composable
internal fun RatingYearsChart(
  years: List<DiarioYear>,
  expanded: Boolean,
) {
  var selected by rememberSaveable { mutableStateOf<Int?>(null) }
  val notGiven = stringResource(R.string.diario_not_given)
  val tooltips = years.map { year ->
    val average = year.group.average
    if (average != null) {
      numberText(average, "0.##") + " · " + booksText(year.group.count)
    } else {
      notGiven
    }
  }
  SlotChart(
    count = years.size,
    labels = { short -> yearLabels(years.map { it.year }, short) },
    tooltips = tooltips,
    selected = selected,
    onSelect = { selected = it },
    plotHeight = if (expanded) 260.dp else 140.dp,
  ) { shown, gap ->
    LinePlot(years.map { it.group.average }, shown, gap)
  }
  SelectedBooks(selected?.let { years.getOrNull(it)?.group }, expanded)
}

@Composable
private fun BarRow(
  label: String,
  faded: Boolean,
  detail: String?,
  onClick: () -> Unit,
  bar: @Composable BoxScope.() -> Unit,
) {
  val alpha = fade(faded)
  Column(
    Modifier.fillMaxWidth()
      .clickable(role = Role.Button, onClick = onClick)
      .graphicsLayer { this.alpha = alpha }
      .padding(vertical = 5.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        text = label,
        style = MaterialTheme.typography.bodySmall,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(0.4F),
      )
      Spacer(Modifier.width(8.dp))
      Box(Modifier.weight(0.6F).height(14.dp), content = bar)
    }
    if (detail != null) {
      Text(
        text = detail,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 2.dp),
      )
    }
  }
}

@Composable
private fun MoreLine(
  more: Int,
  onClick: () -> Unit,
) {
  Text(
    text = pluralStringResource(R.plurals.diario_more, more, more),
    style = MaterialTheme.typography.labelLarge,
    color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.clickable(role = Role.Button, onClick = onClick).padding(vertical = 8.dp),
  )
}

@Composable
internal fun RankChart(
  groups: List<DiarioGroup>,
  metric: DiarioMetric,
  expanded: Boolean,
  onMore: () -> Unit,
) {
  val ranked = remember(groups, metric) { groups.ranked(metric) }
  var selected by rememberSaveable(metric) { mutableStateOf<Int?>(null) }
  val shown = if (expanded) ranked else ranked.take(TOP)
  val max =
    if (metric == DiarioMetric.Rating) MAX_RATING
    else shown.maxOfOrNull { it.value(metric) }?.takeIf { it > 0 } ?: 1.0
  Column(Modifier.animateContentSize()) {
    shown.forEachIndexed { index, group ->
      BarRow(
        label = group.label.orEmpty(),
        faded = selected != null && selected != index,
        detail = if (selected == index) groupText(group) else null,
        onClick = { selected = index.takeIf { it != selected } },
      ) {
        Box(
          Modifier.fillMaxWidth((group.value(metric) / max).toFloat().coerceIn(0.02F, 1F))
            .fillMaxHeight()
            .clip(MaterialTheme.shapes.extraSmall)
            .background(MaterialTheme.colorScheme.primary),
        )
      }
    }
    if (!expanded && ranked.size > TOP) MoreLine(ranked.size - TOP, onMore)
    SelectedBooks(selected?.let { shown.getOrNull(it) }, expanded, showHeader = false)
  }
}

private val sourceStatuses = listOf(*DiarioStatus.entries.toTypedArray(), null)

@Composable
internal fun statusColor(status: DiarioStatus?): Color {
  val colors = MaterialTheme.colorScheme
  return when (status) {
    DiarioStatus.Listened -> colors.primary
    DiarioStatus.Listening -> colors.tertiary
    DiarioStatus.Possible -> colors.secondary
    DiarioStatus.Discarded -> colors.error
    null -> colors.outline
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SourcesChart(
  sources: List<DiarioGroup>,
  expanded: Boolean,
  onMore: () -> Unit,
) {
  var selected by rememberSaveable { mutableStateOf<Int?>(null) }
  val shown = if (expanded) sources else sources.take(TOP)
  val max = shown.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1
  val colors = sourceStatuses.map { statusColor(it) }
  Column(Modifier.animateContentSize()) {
    shown.forEachIndexed { index, group ->
      val counts = sourceStatuses.map { status -> group.books.count { it.status == status } }
      val detail =
        if (selected == index) {
          val listened = counts.first() * 100F / group.count
          sourceStatuses
            .mapIndexedNotNull { at, status ->
              counts[at]
                .takeIf { it > 0 }
                ?.let {
                  (status?.let { statusLabel(it) } ?: stringResource(R.string.diario_status_none)) +
                    " $it"
                }
            }
            .plus(
              stringResource(R.string.diario_listened_share, percentText(listened.roundToInt())),
            )
            .joinToString(" · ")
        } else {
          null
        }
      BarRow(
        label = group.label.orEmpty(),
        faded = selected != null && selected != index,
        detail = detail,
        onClick = { selected = index.takeIf { it != selected } },
      ) {
        Row(
          Modifier.fillMaxWidth(group.count.toFloat() / max)
            .fillMaxHeight()
            .clip(MaterialTheme.shapes.extraSmall),
        ) {
          counts.forEachIndexed { at, count ->
            if (count > 0) {
              Box(Modifier.weight(count.toFloat()).fillMaxHeight().background(colors[at]))
            }
          }
        }
      }
    }
    if (!expanded && sources.size > TOP) MoreLine(sources.size - TOP, onMore)
    Spacer(Modifier.height(8.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      DiarioStatus.entries.forEachIndexed { at, status -> Legend(colors[at], statusLabel(status)) }
    }
    SelectedBooks(selected?.let { shown.getOrNull(it) }, expanded, showHeader = false)
  }
}

@Composable
private fun Legend(
  color: Color,
  label: String,
) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(10.dp).background(color, CircleShape))
    Spacer(Modifier.width(6.dp))
    Text(text = label, style = MaterialTheme.typography.labelMedium)
  }
}

@Composable
internal fun DonutChart(
  groups: List<DiarioGroup>,
  colors: List<Color>,
  labels: List<String>,
  expanded: Boolean,
) {
  var selected by rememberSaveable { mutableStateOf<Int?>(null) }
  val total = groups.sumOf { it.count }.coerceAtLeast(1)
  val currentGroups by rememberUpdatedState(groups)
  val currentSelected by rememberUpdatedState(selected)
  fun percent(group: DiarioGroup) = (group.count * 100F / total).roundToInt()
  Column(Modifier.fillMaxWidth().animateContentSize()) {
    Box(
      Modifier.align(Alignment.CenterHorizontally)
        .size(if (expanded) 240.dp else 168.dp)
        .pointerInput(total) {
          detectTapGestures { offset ->
            val dx = offset.x - size.width / 2F
            val dy = offset.y - size.height / 2F
            // 0° at the top, clockwise, as the slices are drawn
            val angle = (Math.toDegrees(atan2(dy, dx).toDouble()) + 450) % 360
            var start = 0.0
            val index = currentGroups.indexOfFirst {
              start += 360.0 * it.count / total
              angle < start
            }
            selected = index.takeIf { it >= 0 && it != currentSelected }
          }
        },
      contentAlignment = Alignment.Center,
    ) {
      val gapColor = MaterialTheme.colorScheme.surfaceContainerLow
      Canvas(Modifier.fillMaxSize()) {
        val stroke = size.minDimension * 0.17F
        val arcSize = Size(size.width - stroke, size.height - stroke)
        var start = -90F
        groups.forEachIndexed { index, group ->
          val sweep = 360F * group.count / total
          val faded = selected != null && selected != index
          drawArc(
            color = colors[index].copy(alpha = if (faded) 0.3F else 1F),
            startAngle = start,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = Offset(stroke / 2, stroke / 2),
            size = arcSize,
            style = Stroke(stroke),
          )
          if (groups.size > 1) {
            drawArc(
              color = gapColor,
              startAngle = start - 0.8F,
              sweepAngle = 1.6F,
              useCenter = false,
              topLeft = Offset(stroke / 2, stroke / 2),
              size = arcSize,
              style = Stroke(stroke + 2F),
            )
          }
          start += sweep
        }
      }
      val shown = selected?.let { groups.getOrNull(it) }
      if (shown != null) {
        Column(Modifier.width(96.dp), horizontalAlignment = Alignment.CenterHorizontally) {
          Text(
            text = labels[selected!!],
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          Text(text = "${shown.count}", style = MaterialTheme.typography.titleMedium)
          Text(text = percentText(percent(shown)), style = MaterialTheme.typography.labelMedium)
        }
      } else {
        Text(text = "${groups.sumOf { it.count }}", style = MaterialTheme.typography.titleLarge)
      }
    }
    Spacer(Modifier.height(10.dp))
    groups.forEachIndexed { index, group ->
      val alpha = fade(selected != null && selected != index)
      Row(
        Modifier.fillMaxWidth()
          .clickable(role = Role.Button) { selected = index.takeIf { it != selected } }
          .graphicsLayer { this.alpha = alpha }
          .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(Modifier.size(10.dp).background(colors[index], CircleShape))
        Spacer(Modifier.width(10.dp))
        Text(
          text = labels[index],
          style = MaterialTheme.typography.bodyMedium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1F),
        )
        Spacer(Modifier.width(8.dp))
        Text(
          text = "${group.count} · ${percentText(percent(group))}",
          style = MaterialTheme.typography.labelLarge,
        )
      }
    }
    SelectedBooks(selected?.let { groups.getOrNull(it) }, expanded, showHeader = false)
  }
}

@Composable
internal fun HeatChart(
  heat: List<DiarioHeatYear>,
  metric: DiarioMetric,
  expanded: Boolean,
) {
  var selected by rememberSaveable(metric) { mutableStateOf<Pair<Int, Int>?>(null) }
  val max = heat.maxOf { year -> year.months.maxOf { it.value(metric) } }.takeIf { it > 0 } ?: 1.0
  val colors = MaterialTheme.colorScheme
  val months = monthLabels()
  val yearWidth = 36.dp
  val totalWidth = 34.dp
  Column(Modifier.fillMaxWidth().animateContentSize()) {
    Row {
      Spacer(Modifier.width(yearWidth))
      months.forEach {
        Text(
          text = it,
          style = MaterialTheme.typography.labelSmall,
          textAlign = TextAlign.Center,
          modifier = Modifier.weight(1F),
        )
      }
      Text(
        text = "Σ",
        style = MaterialTheme.typography.labelSmall,
        textAlign = TextAlign.End,
        modifier = Modifier.width(totalWidth),
      )
    }
    heat.forEach { year ->
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = "${year.year}",
          style = MaterialTheme.typography.labelSmall,
          modifier = Modifier.width(yearWidth),
        )
        year.months.forEachIndexed { month, group ->
          val value = group.value(metric)
          val share = (value / max).toFloat()
          val on = selected == year.year to month
          Box(
            Modifier.weight(1F)
              .aspectRatio(1F)
              .padding(1.dp)
              .clip(RoundedCornerShape(4.dp))
              .background(
                if (value > 0) colors.primary.copy(alpha = 0.15F + share * 0.85F)
                else colors.surfaceContainerHighest,
              )
              .then(
                if (on) Modifier.border(2.dp, colors.onSurface, RoundedCornerShape(4.dp))
                else Modifier,
              )
              .clickable(role = Role.Button) {
                selected = (year.year to month).takeIf { it != selected }
              },
            contentAlignment = Alignment.Center,
          ) {
            if (value > 0) {
              Text(
                text = heatText(value, metric),
                fontSize = if (expanded) 12.sp else 9.sp,
                maxLines = 1,
                softWrap = false,
                color = if (share > 0.55F) colors.onPrimary else colors.onSurface,
              )
            }
          }
        }
        Text(
          text = heatText(year.months.sumOf { it.value(metric) }, metric),
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.SemiBold,
          textAlign = TextAlign.End,
          maxLines = 1,
          modifier = Modifier.width(totalWidth),
        )
      }
    }
    val cell = selected?.let { (year, month) ->
      heat.firstOrNull { it.year == year }?.let { it to month }
    }
    if (cell != null) {
      val (year, month) = cell
      val group = year.months[month]
      Spacer(Modifier.height(10.dp))
      Text(
        text = monthYearText(Month.of(month + 1), year.year),
        style = MaterialTheme.typography.titleSmall,
      )
      SelectedBooks(group, expanded)
    }
  }
}

@Composable
private fun heatText(
  value: Double,
  metric: DiarioMetric,
): String =
  if (metric == DiarioMetric.Hours && value < 10) numberText(value) else numberText(value, "0")

@Composable
private fun SelectedBooks(
  group: DiarioGroup?,
  expanded: Boolean,
  showHeader: Boolean = true,
) {
  if (group == null || group.books.isEmpty()) return
  Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
    if (showHeader) {
      Text(
        text = groupText(group),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
      )
      Spacer(Modifier.height(4.dp))
    }
    val shown = if (expanded) group.books else group.books.take(LIST_CAP)
    shown.forEach { DiarioBookRow(it) }
    if (group.books.size > shown.size) {
      Text(
        text =
          (group.books.size - shown.size).let {
            pluralStringResource(R.plurals.diario_more, it, it)
          },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 4.dp),
      )
    }
  }
}

@Composable
private fun DiarioBookRow(book: DiarioBook) {
  Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
    Text(
      text = book.title,
      style = MaterialTheme.typography.bodyMedium.bookText(),
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
    val rating = book.rating?.let { "★ " + numberText(it) }
    val line = listOfNotNull(book.authors.joinToString(", ").ifEmpty { null }, rating)
    if (line.isNotEmpty()) {
      Text(
        text = line.joinToString(" · "),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
