package voice.features.bookOverview.stats

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import voice.core.data.BookId
import voice.core.data.ListeningSession
import voice.core.strings.R as StringsR
import voice.core.ui.bookText

@Immutable
internal data class BarSelectionViewState(
  val start: LocalDate,
  val wholeMonth: Boolean,
  val listened: Duration,
  val books: List<DayBookViewState>,
)

@Immutable
internal data class DayBookViewState(
  val book: StatsBookViewState,
  val listened: Duration,
)

internal fun barSelection(
  period: Period,
  index: Int,
  bars: List<Duration>,
  sessions: List<ListeningSession>,
  book: (BookId) -> StatsBookViewState?,
): BarSelectionViewState? {
  if (index !in bars.indices) return null
  val wholeMonth = period.kind == PeriodKind.Year
  val start =
    if (wholeMonth) period.start.plusMonths(index.toLong())
    else period.start.plusDays(index.toLong())
  val end = if (wholeMonth) start.plusMonths(1) else start.plusDays(1)
  return BarSelectionViewState(
    start = start,
    wholeMonth = wholeMonth,
    listened = bars[index],
    books =
      sessions
        .filter { it.day() >= start && it.day() < end }
        .groupBy { it.bookId }
        .mapValues { it.value.listened() }
        .filterValues { it >= 1.minutes }
        .entries
        .sortedByDescending { it.value }
        .mapNotNull { (id, listened) -> book(id)?.let { DayBookViewState(it, listened) } },
  )
}

@Composable
internal fun BarSelectionTile(
  selection: BarSelectionViewState,
  onBookClick: (BookId) -> Unit,
) {
  Surface(
    shape = MaterialTheme.shapes.extraLargeIncreased,
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(Modifier.padding(vertical = 20.dp)) {
      Row(Modifier.padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
          text =
            if (selection.wholeMonth) {
              monthText(selection.start)
            } else {
              calendarDayText(selection.start)
            },
          style = MaterialTheme.typography.titleMedium,
          modifier = Modifier.weight(1F).semantics { heading() },
        )
        Spacer(Modifier.width(16.dp))
        Text(
          text = listenedText(selection.listened),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.primary,
        )
      }
      if (selection.books.isNotEmpty()) {
        Spacer(Modifier.height(8.dp))
        selection.books.forEach { DayBook(it, onBookClick) }
      } else if (!selection.wholeMonth) {
        Spacer(Modifier.height(8.dp))
        Text(
          text = stringResource(StringsR.string.listening_stats_calendar_empty),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = 24.dp),
        )
      }
    }
  }
}

@Composable
private fun DayBook(
  item: DayBookViewState,
  onBookClick: (BookId) -> Unit,
) {
  val book = item.book
  Row(
    Modifier.fillMaxWidth()
      .then(
        if (book.inLibrary) {
          Modifier.clickable(role = Role.Button) { onBookClick(book.id) }
        } else {
          Modifier
        },
      )
      .padding(horizontal = 24.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    BookCover(book, Modifier.size(48.dp))
    Spacer(Modifier.width(16.dp))
    Text(
      text = book.name,
      style = MaterialTheme.typography.titleSmall.bookText(),
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1F),
    )
    Spacer(Modifier.width(16.dp))
    Text(
      text = listenedText(item.listened),
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.primary,
    )
  }
}
