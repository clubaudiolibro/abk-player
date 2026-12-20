package voice.features.bookOverview.stats

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import voice.core.data.BookId
import voice.core.strings.R as StringsR
import voice.core.ui.R as UiR
import voice.core.ui.bookText

@Composable
internal fun StatDivider() {
  HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6F))
}

@Composable
internal fun StatRow(
  title: String,
  value: String,
  modifier: Modifier = Modifier,
  detail: String? = null,
) {
  Row(
    modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 8.dp).semantics(
      mergeDescendants = true,
    ) {},
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1F)) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      if (detail != null) {
        Text(
          text = detail,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.outline,
        )
      }
    }
    Spacer(Modifier.width(16.dp))
    Text(text = value, style = MaterialTheme.typography.titleMedium)
  }
}

@Composable
internal fun SmallFactRow(
  fact: SmallFact,
  kind: PeriodKind,
  current: Boolean,
) {
  val label = fact.label(kind, current)
  val (title, detail) =
    when (fact) {
      is SmallFact.LongestDay ->
        stringResource(StringsR.string.listening_stats_row_longest_day) to label
      is SmallFact.LongestMonth ->
        stringResource(StringsR.string.listening_stats_row_longest_month) to label
      is SmallFact.Streak -> stringResource(StringsR.string.listening_stats_row_streak) to label
      is SmallFact.Change,
      is SmallFact.Saved,
      is SmallFact.LongestStretch -> sentenceCase(label) to null
    }
  StatRow(title = title, value = fact.value(), detail = detail)
}

@Composable
private fun sentenceCase(text: String): String {
  val locale = LocalConfiguration.current.locales[0]
  return text.replaceFirstChar { it.titlecase(locale) }
}

@Composable
internal fun WideFactRow(
  fact: WideFact,
  onBookClick: (BookId) -> Unit,
) {
  when (fact) {
    is WideFact.WhenYouListen -> WhenYouListenRow(fact)
    is WideFact.MostListened ->
      BookRow(
        book = fact.book,
        label = stringResource(StringsR.string.listening_stats_most_listened),
        line = null,
        value = listenedText(fact.listened),
        onBookClick = onBookClick,
      )
    is WideFact.Forecast ->
      BookRow(
        book = fact.book,
        label =
          stringResource(StringsR.string.listening_stats_forecast_left, listenedText(fact.left)),
        line = fact.dayText(),
        value = null,
        onBookClick = onBookClick,
      )
  }
}

private const val FIRST_HOUR = 5

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WhenYouListenRow(fact: WideFact.WhenYouListen) {
  val hours = List(24) { (it + FIRST_HOUR) % 24 }
  val top = fact.top
  Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        text = stringResource(StringsR.string.listening_stats_when),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.weight(1F).semantics { heading() },
      )
      Text(
        text = "${top.label()} ${percentText(fact.percent(top))}",
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.clearAndSetSemantics {},
      )
    }
    Spacer(Modifier.height(8.dp))
    Bars(
      bars = hours.map { fact.hours[it] },
      labels = hourLabels(hours),
      color = {
        if (hours[it] in top.hours) {
          MaterialTheme.colorScheme.primary
        } else {
          MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3F)
        }
      },
      modifier = Modifier.height(40.dp),
    )
    Spacer(Modifier.height(4.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      DayPart.entries.forEach { part ->
        val color =
          if (part == top) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.onSurfaceVariant
        Row(Modifier.semantics(mergeDescendants = true) {}) {
          Text(text = part.label(), style = MaterialTheme.typography.labelMedium, color = color)
          Spacer(Modifier.width(4.dp))
          Text(
            text = percentText(fact.percent(part)),
            style = MaterialTheme.typography.labelMedium,
            color = color,
          )
        }
      }
    }
  }
}

@Composable
private fun BookRow(
  book: StatsBookViewState,
  label: String,
  line: String?,
  value: String?,
  onBookClick: (BookId) -> Unit,
) {
  Row(
    Modifier.fillMaxWidth()
      .then(
        if (book.inLibrary) {
          Modifier.clickable(role = Role.Button) { onBookClick(book.id) }
        } else {
          Modifier.semantics(mergeDescendants = true) {}
        },
      )
      .padding(vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    BookCover(book, Modifier.size(40.dp))
    Spacer(Modifier.width(12.dp))
    Column(Modifier.weight(1F)) {
      Text(
        text = label,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = book.name,
        style = MaterialTheme.typography.bodyLarge.bookText(),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (line != null) {
        Text(
          text = line,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    if (value != null) {
      Spacer(Modifier.width(16.dp))
      Text(text = value, style = MaterialTheme.typography.titleMedium)
    }
  }
}

private const val STACKED_COVERS = 3

@Composable
internal fun FinishedRow(
  finished: List<FinishedBookViewState>,
  kind: PeriodKind,
  onBookClick: (BookId) -> Unit,
) {
  var expanded by remember { mutableStateOf(false) }
  var opened by remember { mutableStateOf<PaceViewState?>(null) }
  opened?.let { chart ->
    FinishedChartDialog(
      pace = chart,
      title = null,
      message = null,
      dismissText = stringResource(StringsR.string.common_action_close),
      onDismiss = { opened = null },
      onBookClick = {
        opened = null
        onBookClick(it)
      },
    )
  }
  Column {
    Row(
      Modifier.fillMaxWidth()
        .then(
          if (finished.isNotEmpty()) {
            Modifier.clickable(role = Role.Button) { expanded = !expanded }
          } else {
            Modifier.semantics(mergeDescendants = true) {}
          },
        )
        .heightIn(min = 56.dp)
        .padding(vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = stringResource(StringsR.string.listening_stats_books_finished),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.weight(1F).semantics { heading() },
      )
      if (!expanded) {
        val stacked = finished.take(STACKED_COVERS)
        Box(Modifier.clearAndSetSemantics {}) {
          stacked.forEachIndexed { index, book ->
            BookCover(book.book, Modifier.offset(x = 22.dp * index).size(32.dp))
          }
          Spacer(Modifier.width(32.dp + 22.dp * (stacked.size - 1).coerceAtLeast(0)))
        }
        Spacer(Modifier.width(12.dp))
      }
      Text(text = countText(finished.size), style = MaterialTheme.typography.titleMedium)
      if (finished.isNotEmpty()) {
        Spacer(Modifier.width(4.dp))
        Icon(
          painterResource(UiR.drawable.ic_chevron_right),
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.rotate(if (expanded) 90F else 0F),
        )
      }
    }
    AnimatedVisibility(expanded) {
      Column {
        finished.forEach { FinishedBookRow(it, kind, onBookClick, onChartClick = { opened = it }) }
      }
    }
  }
}

@Composable
private fun FinishedBookRow(
  finished: FinishedBookViewState,
  kind: PeriodKind,
  onBookClick: (BookId) -> Unit,
  onChartClick: (PaceViewState) -> Unit,
) {
  val book = finished.book
  val chart = finished.chart
  Row(
    Modifier.fillMaxWidth()
      .then(
        when {
          chart != null -> Modifier.clickable(role = Role.Button) { onChartClick(chart) }
          book.inLibrary -> Modifier.clickable(role = Role.Button) { onBookClick(book.id) }
          else -> Modifier.semantics(mergeDescendants = true) {}
        },
      )
      .padding(vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    BookCover(book, Modifier.size(36.dp))
    Spacer(Modifier.width(12.dp))
    Text(
      text = book.name,
      style = MaterialTheme.typography.bodyMedium.bookText(),
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1F),
    )
    Spacer(Modifier.width(12.dp))
    Text(
      text = finishedDayText(finished.day, kind),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
