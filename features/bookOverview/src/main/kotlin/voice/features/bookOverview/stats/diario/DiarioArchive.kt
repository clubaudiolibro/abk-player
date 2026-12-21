package voice.features.bookOverview.stats.diario

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.time.Month
import voice.core.strings.R as StringsR
import voice.core.ui.R as UiR
import voice.features.bookOverview.R
import voice.features.bookOverview.stats.StatDivider
import voice.features.bookOverview.stats.StatRow
import voice.features.bookOverview.stats.countText

@Immutable
internal data class DiarioViewState(
  val stats: DiarioStats?,
  val loading: Boolean,
  val copiedAt: String?,
)

internal enum class DiarioChart(
  val title: Int,
  val metrics: List<DiarioMetric>,
) {
  Years(R.string.diario_by_year, listOf(DiarioMetric.Books, DiarioMetric.Hours)),
  Genres(R.string.diario_genres, DiarioMetric.entries),
  Authors(R.string.diario_authors, DiarioMetric.entries),
  Narrators(R.string.diario_narrators, DiarioMetric.entries),
  Ratings(R.string.diario_ratings, emptyList()),
  RatingYears(R.string.diario_rating_years, emptyList()),
  Status(R.string.diario_status, emptyList()),
  Physical(R.string.diario_physical, emptyList()),
  Sources(R.string.diario_sources, emptyList()),
  Heat(R.string.diario_heat, listOf(DiarioMetric.Books, DiarioMetric.Hours)),
}

private fun DiarioChart.hasData(stats: DiarioStats): Boolean =
  when (this) {
    DiarioChart.Years -> stats.years.isNotEmpty()
    DiarioChart.Genres -> stats.genres.isNotEmpty()
    DiarioChart.Authors -> stats.authors.isNotEmpty()
    DiarioChart.Narrators -> stats.narrators.isNotEmpty()
    DiarioChart.Ratings -> stats.ratings.isNotEmpty()
    DiarioChart.RatingYears -> stats.ratingYears.isNotEmpty()
    DiarioChart.Status -> stats.status.isNotEmpty()
    DiarioChart.Physical -> stats.physical.isNotEmpty()
    DiarioChart.Sources -> stats.sources.isNotEmpty()
    DiarioChart.Heat -> stats.heat.isNotEmpty()
  }

@Stable
internal class DiarioArchiveState(
  private val zoomedChart: MutableState<DiarioChart?>,
  private val chosenMetrics: MutableState<Map<DiarioChart, DiarioMetric>>,
  private val pickedChart: MutableState<DiarioChart?>,
  private val pickedKey: MutableState<Int?>,
) {
  // one pick for all charts: its books show in the shared panel
  val picked: DiarioChart?
    get() = pickedChart.value

  fun pickIn(chart: DiarioChart): Int? = if (pickedChart.value == chart) pickedKey.value else null

  fun pick(
    chart: DiarioChart,
    key: Int?,
  ) {
    pickedChart.value = chart.takeIf { key != null }
    pickedKey.value = key
  }

  fun clearPick() {
    pickedChart.value = null
    pickedKey.value = null
  }

  var zoomed: DiarioChart?
    get() = zoomedChart.value
    set(value) {
      zoomedChart.value = value
    }

  fun metricOf(chart: DiarioChart): DiarioMetric = chosenMetrics.value[chart] ?: DiarioMetric.Books

  fun setMetric(
    chart: DiarioChart,
    metric: DiarioMetric,
  ) {
    chosenMetrics.value += chart to metric
    if (pickedChart.value == chart) clearPick()
  }
}

@Composable
internal fun rememberDiarioArchiveState(): DiarioArchiveState {
  val zoomed = rememberSaveable { mutableStateOf<DiarioChart?>(null) }
  val metrics = rememberSaveable { mutableStateOf(mapOf<DiarioChart, DiarioMetric>()) }
  val pickedChart = rememberSaveable { mutableStateOf<DiarioChart?>(null) }
  val pickedKey = rememberSaveable { mutableStateOf<Int?>(null) }
  return remember(zoomed, metrics, pickedChart, pickedKey) {
    DiarioArchiveState(zoomed, metrics, pickedChart, pickedKey)
  }
}

// one list item per chart, so a chart is only drawn once it scrolls into view
internal fun LazyListScope.diarioArchive(
  state: DiarioViewState,
  archive: DiarioArchiveState,
) {
  val stats = state.stats
  if (stats == null && !state.loading) {
    item(key = "diario_connect") {
      Text(
        text = stringResource(R.string.diario_connect),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
      )
    }
    return
  }
  item(key = "diario_head") {
    Column(Modifier.fillMaxWidth()) {
      Spacer(Modifier.height(8.dp))
      state.copiedAt
        ?.let { copiedText(it) }
        ?.let {
          Text(
            text = stringResource(R.string.diario_copied, it),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      Spacer(Modifier.height(4.dp))
      if (stats != null) {
        StatRow(
          title = stringResource(R.string.diario_listened_books),
          value = countText(stats.listened.count),
        )
        StatDivider()
        StatRow(
          title = stringResource(R.string.diario_listened_hours),
          value = hoursText(stats.listened.minutes),
        )
        Spacer(Modifier.height(8.dp))
      }
    }
  }
  if (stats == null) return
  items(DiarioChart.entries.filter { it.hasData(stats) }, key = { "diario_${it.name}" }) { chart ->
    Column(Modifier.fillMaxWidth()) {
      ChartCard(
        chart = chart,
        metric = archive.metricOf(chart),
        onMetric = { archive.setMetric(chart, it) },
        onZoom = { archive.zoomed = chart },
      ) {
        ChartContent(chart, stats, archive, expanded = false, onMore = { archive.zoomed = chart })
      }
      Spacer(Modifier.height(8.dp))
    }
  }
}

@Composable
internal fun DiarioZoom(
  state: DiarioViewState,
  archive: DiarioArchiveState,
) {
  val stats = state.stats ?: return
  val chart = archive.zoomed ?: return
  ZoomDialog(
    chart = chart,
    metric = archive.metricOf(chart),
    onMetric = { archive.setMetric(chart, it) },
    onDismiss = { archive.zoomed = null },
    panel = { DiarioPanelSheet(diarioPanel(stats, archive), onClose = archive::clearPick) },
  ) {
    ChartContent(chart, stats, archive, expanded = true, onMore = {})
  }
}

@Composable
private fun ChartContent(
  chart: DiarioChart,
  stats: DiarioStats,
  archive: DiarioArchiveState,
  expanded: Boolean,
  onMore: () -> Unit,
) {
  val metric = archive.metricOf(chart)
  val selected = archive.pickIn(chart)
  val onSelect: (Int?) -> Unit = { archive.pick(chart, it) }
  when (chart) {
    DiarioChart.Years -> YearsChart(stats.years, metric, expanded, selected, onSelect)
    DiarioChart.Genres -> RankChart(stats.genres, metric, expanded, onMore, selected, onSelect)
    DiarioChart.Authors -> RankChart(stats.authors, metric, expanded, onMore, selected, onSelect)
    DiarioChart.Narrators ->
      RankChart(stats.narrators, metric, expanded, onMore, selected, onSelect)
    DiarioChart.Ratings -> RatingsChart(stats.ratings, expanded, selected, onSelect)
    DiarioChart.RatingYears -> RatingYearsChart(stats.ratingYears, expanded, selected, onSelect)
    DiarioChart.Status ->
      DonutChart(
        groups = stats.status,
        colors =
          stats.status.map {
            if (it.status == null && it.label == null) MaterialTheme.colorScheme.outlineVariant
            else statusColor(it.status)
          },
        labels = stats.status.map { sliceLabel(it, R.string.diario_status_none) },
        expanded = expanded,
        selected = selected,
        onSelect = onSelect,
      )
    DiarioChart.Physical -> {
      val palette = physicalPalette()
      var named = 0
      DonutChart(
        groups = stats.physical,
        colors =
          stats.physical.map {
            if (it.label == null) MaterialTheme.colorScheme.outlineVariant
            else palette[named++ % palette.size]
          },
        labels = stats.physical.map { sliceLabel(it, R.string.diario_not_given) },
        expanded = expanded,
        selected = selected,
        onSelect = onSelect,
      )
    }
    DiarioChart.Sources -> SourcesChart(stats.sources, expanded, onMore, selected, onSelect)
    DiarioChart.Heat -> HeatChart(stats.heat, metric, expanded, selected, onSelect)
  }
}

@Immutable
internal data class DiarioPanel(
  val title: String,
  val group: DiarioGroup,
)

// what the shared panel lists for the current pick, worked out from the same lists the charts draw
@Composable
internal fun diarioPanel(
  stats: DiarioStats,
  archive: DiarioArchiveState,
): DiarioPanel? {
  val chart = archive.picked ?: return null
  val key = archive.pickIn(chart) ?: return null
  val metric = archive.metricOf(chart)
  val group: DiarioGroup?
  val title: String?
  when (chart) {
    DiarioChart.Years,
    DiarioChart.RatingYears -> {
      val year = (if (chart == DiarioChart.Years) stats.years else stats.ratingYears).getOrNull(key)
      group = year?.group
      title = year?.let { stringResource(R.string.diario_panel_year, it.year) }
    }
    DiarioChart.Ratings -> {
      val bin = stats.ratings.getOrNull(key)
      group = bin?.group
      title = bin?.let { stringResource(R.string.diario_panel_rating, numberText(it.rating)) }
    }
    DiarioChart.Genres,
    DiarioChart.Authors,
    DiarioChart.Narrators -> {
      val groups =
        when (chart) {
          DiarioChart.Genres -> stats.genres
          DiarioChart.Authors -> stats.authors
          else -> stats.narrators
        }
      group = remember(groups, metric) { groups.ranked(metric) }.getOrNull(key)
      title = group?.label
    }
    DiarioChart.Sources -> {
      group = stats.sources.getOrNull(key)
      title = group?.label
    }
    DiarioChart.Status -> {
      group = stats.status.getOrNull(key)
      title = group?.let { sliceLabel(it, R.string.diario_status_none) }
    }
    DiarioChart.Physical -> {
      group = stats.physical.getOrNull(key)
      title = group?.let { sliceLabel(it, R.string.diario_not_given) }
    }
    DiarioChart.Heat -> {
      val year = key / 12
      val month = key % 12
      group = stats.heat.firstOrNull { it.year == year }?.months?.getOrNull(month)
      title = group?.let { monthYearText(Month.of(month + 1), year) }
    }
  }
  if (group == null || title == null || group.books.isEmpty()) return null
  return DiarioPanel(title, group)
}

@Composable
private fun physicalPalette() =
  with(MaterialTheme.colorScheme) { listOf(primary, tertiary, secondary, error, inversePrimary) }

@Composable
private fun ChartCard(
  chart: DiarioChart,
  metric: DiarioMetric,
  onMetric: (DiarioMetric) -> Unit,
  onZoom: () -> Unit,
  content: @Composable () -> Unit,
) {
  Surface(
    shape = MaterialTheme.shapes.extraLarge,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(Modifier.padding(start = 18.dp, end = 6.dp, top = 4.dp, bottom = 14.dp)) {
      Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = stringResource(chart.title),
          style = MaterialTheme.typography.titleSmall,
          modifier = Modifier.weight(1F).semantics { heading() },
        )
        IconButton(onClick = onZoom) {
          Icon(
            painterResource(UiR.drawable.ic_search),
            contentDescription = stringResource(R.string.diario_full_screen),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45F),
            modifier = Modifier.size(18.dp),
          )
        }
      }
      Column(Modifier.padding(end = 12.dp)) {
        if (chart.metrics.isNotEmpty()) {
          MetricTabs(chart.metrics, metric, onMetric)
          Spacer(Modifier.height(8.dp))
        }
        content()
      }
    }
  }
}

@Composable
private fun MetricTabs(
  metrics: List<DiarioMetric>,
  selected: DiarioMetric,
  onSelect: (DiarioMetric) -> Unit,
) {
  val colors = MaterialTheme.colorScheme
  Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
    metrics.forEach { metric ->
      val on = metric == selected
      Text(
        text = metricLabel(metric),
        style = MaterialTheme.typography.labelLarge,
        color = if (on) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.7F),
        modifier =
          Modifier.selectable(selected = on, role = Role.Tab) { onSelect(metric) }
            .drawBehind {
              if (on) {
                val stroke = 2.dp.toPx()
                drawRect(
                  color = colors.primary,
                  topLeft = Offset(0F, size.height - stroke),
                  size = Size(size.width, stroke),
                )
              }
            }
            .padding(vertical = 6.dp),
      )
    }
  }
}

@Composable
private fun ZoomDialog(
  chart: DiarioChart,
  metric: DiarioMetric,
  onMetric: (DiarioMetric) -> Unit,
  onDismiss: () -> Unit,
  panel: @Composable () -> Unit,
  content: @Composable () -> Unit,
) {
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
      Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
          Row(Modifier.heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = stringResource(chart.title),
              style = MaterialTheme.typography.titleLarge,
              modifier = Modifier.weight(1F).semantics { heading() },
            )
            IconButton(onClick = onDismiss) {
              Icon(
                painterResource(UiR.drawable.ic_close),
                contentDescription = stringResource(StringsR.string.common_action_close),
              )
            }
          }
          if (chart.metrics.isNotEmpty()) {
            MetricTabs(chart.metrics, metric, onMetric)
            Spacer(Modifier.height(12.dp))
          }
          Column(Modifier.weight(1F).verticalScroll(rememberScrollState())) {
            content()
            Spacer(Modifier.height(24.dp))
          }
        }
        panel()
      }
    }
  }
}
