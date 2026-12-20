package voice.features.bookOverview.stats.diario

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import voice.core.strings.R as StringsR
import voice.core.ui.R as UiR
import voice.features.bookOverview.R
import voice.features.bookOverview.stats.StatDivider
import voice.features.bookOverview.stats.StatRow
import voice.features.bookOverview.stats.countText

@Immutable
internal data class DiarioViewState(
  val stats: DiarioStats?,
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

@Composable
internal fun DiarioArchive(state: DiarioViewState) {
  val stats = state.stats
  if (stats == null) {
    Text(
      text = stringResource(R.string.diario_connect),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(vertical = 8.dp),
    )
    return
  }
  var zoomed by rememberSaveable { mutableStateOf<DiarioChart?>(null) }
  var metrics by rememberSaveable { mutableStateOf(mapOf<DiarioChart, DiarioMetric>()) }
  fun metricOf(chart: DiarioChart) = metrics[chart] ?: DiarioMetric.Books
  fun setMetric(
    chart: DiarioChart,
    metric: DiarioMetric,
  ) {
    metrics = metrics + (chart to metric)
  }
  Column(Modifier.fillMaxWidth()) {
    Text(
      text = stringResource(R.string.diario_archive),
      style = MaterialTheme.typography.titleMedium,
      modifier = Modifier.semantics { heading() },
    )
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
    DiarioChart.entries
      .filter { it.hasData(stats) }
      .forEach { chart ->
        ChartCard(
          chart = chart,
          metric = metricOf(chart),
          onMetric = { setMetric(chart, it) },
          onZoom = { zoomed = chart },
        ) {
          ChartContent(chart, stats, metricOf(chart), expanded = false, onMore = { zoomed = chart })
        }
        Spacer(Modifier.height(8.dp))
      }
  }
  zoomed?.let { chart ->
    ZoomDialog(
      chart = chart,
      metric = metricOf(chart),
      onMetric = { setMetric(chart, it) },
      onDismiss = { zoomed = null },
    ) {
      ChartContent(chart, stats, metricOf(chart), expanded = true, onMore = {})
    }
  }
}

@Composable
private fun ChartContent(
  chart: DiarioChart,
  stats: DiarioStats,
  metric: DiarioMetric,
  expanded: Boolean,
  onMore: () -> Unit,
) {
  when (chart) {
    DiarioChart.Years -> YearsChart(stats.years, metric, expanded)
    DiarioChart.Genres -> RankChart(stats.genres, metric, expanded, onMore)
    DiarioChart.Authors -> RankChart(stats.authors, metric, expanded, onMore)
    DiarioChart.Narrators -> RankChart(stats.narrators, metric, expanded, onMore)
    DiarioChart.Ratings -> RatingsChart(stats.ratings, expanded)
    DiarioChart.RatingYears -> RatingYearsChart(stats.ratingYears, expanded)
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
      )
    }
    DiarioChart.Sources -> SourcesChart(stats.sources, expanded, onMore)
    DiarioChart.Heat -> HeatChart(stats.heat, metric, expanded)
  }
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
  content: @Composable () -> Unit,
) {
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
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
    }
  }
}
