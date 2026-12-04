package voice.features.bookOverview.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import voice.core.data.BookId
import voice.core.data.ListeningSession
import voice.core.strings.R as StringsR
import voice.core.ui.bookText

@Immutable
internal data class CalendarViewState(
  val month: LocalDate,
  val days: List<Duration>,
  val weekStart: DayOfWeek,
  val today: LocalDate,
  val selected: LocalDate?,
  val books: List<DayBookViewState>,
)

@Immutable
internal data class DayBookViewState(
  val book: StatsBookViewState,
  val listened: Duration,
)

internal fun calendar(
  period: Period,
  days: List<Duration>,
  sessions: List<ListeningSession>,
  selectedDay: LocalDate?,
  today: LocalDate,
  weekStart: DayOfWeek,
  book: (BookId) -> StatsBookViewState?,
): CalendarViewState {
  val selected =
    selectedDay?.takeIf { it in period }
      ?: today.takeIf { it in period }
      ?: days
        .indexOfLast { it > Duration.ZERO }
        .takeIf { it >= 0 }
        ?.let { period.start.plusDays(it.toLong()) }
  return CalendarViewState(
    month = period.start,
    days = days,
    weekStart = weekStart,
    today = today,
    selected = selected,
    books =
      if (selected == null) {
        emptyList()
      } else {
        sessions
          .filter { it.day() == selected }
          .groupBy { it.bookId }
          .mapValues { it.value.listened() }
          .filterValues { it >= 1.minutes }
          .entries
          .sortedByDescending { it.value }
          .mapNotNull { (id, listened) -> book(id)?.let { DayBookViewState(it, listened) } }
      },
  )
}

@Composable
internal fun CalendarTile(
  calendar: CalendarViewState,
  onDayClick: (LocalDate) -> Unit,
  onBookClick: (BookId) -> Unit,
) {
  Surface(
    shape = MaterialTheme.shapes.extraLargeIncreased,
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(Modifier.padding(vertical = 20.dp)) {
      Text(
        text = stringResource(StringsR.string.listening_stats_calendar),
        style = MaterialTheme.typography.titleLargeEmphasized,
        modifier = Modifier.padding(horizontal = 24.dp).semantics { heading() },
      )
      Spacer(Modifier.height(16.dp))
      MonthGrid(calendar, onDayClick, Modifier.padding(horizontal = 16.dp))
      val selected = calendar.selected
      if (selected != null) {
        Spacer(Modifier.height(16.dp))
        Text(
          text = calendarDayText(selected),
          style = MaterialTheme.typography.titleMedium,
          modifier = Modifier.padding(horizontal = 24.dp),
        )
        Spacer(Modifier.height(8.dp))
        if (calendar.books.isEmpty()) {
          Text(
            text = stringResource(StringsR.string.listening_stats_calendar_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp),
          )
        } else {
          calendar.books.forEach { DayBook(it, onBookClick) }
        }
      }
    }
  }
}

@Composable
private fun MonthGrid(
  calendar: CalendarViewState,
  onDayClick: (LocalDate) -> Unit,
  modifier: Modifier = Modifier,
) {
  val weeks =
    remember(calendar.month, calendar.days.size, calendar.weekStart) {
      val lead = (calendar.month.dayOfWeek.value - calendar.weekStart.value + 7) % 7
      val cells =
        List(lead) { null } + List(calendar.days.size) { calendar.month.plusDays(it.toLong()) }
      cells.chunked(7).map { week -> week + List(7 - week.size) { null } }
    }
  val max = calendar.days.maxOrNull()?.coerceAtLeast(1.minutes) ?: 1.minutes
  Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Row(Modifier.clearAndSetSemantics {}) {
      weekdayLabels(calendar.weekStart).forEach { label ->
        Text(
          text = label,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
          modifier = Modifier.weight(1F),
        )
      }
    }
    weeks.forEach { week ->
      Row {
        week.forEach { day ->
          Box(Modifier.weight(1F).aspectRatio(1F).padding(2.dp)) {
            if (day != null) {
              val listened = calendar.days[day.dayOfMonth - 1]
              CalendarDay(
                day = day,
                fraction = (listened / max).toFloat(),
                listened = listened,
                selected = day == calendar.selected,
                today = day == calendar.today,
                future = day > calendar.today,
                onClick = { onDayClick(day) },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CalendarDay(
  day: LocalDate,
  fraction: Float,
  listened: Duration,
  selected: Boolean,
  today: Boolean,
  future: Boolean,
  onClick: () -> Unit,
) {
  val colors = MaterialTheme.colorScheme
  val background =
    if (listened > Duration.ZERO) {
      lerp(colors.primaryContainer, colors.primary, fraction.coerceIn(0F, 1F))
    } else {
      Color.Transparent
    }
  val content =
    when {
      listened > Duration.ZERO && fraction > 0.5F -> colors.onPrimary
      listened > Duration.ZERO -> colors.onPrimaryContainer
      future -> colors.onSurface.copy(alpha = 0.38F)
      else -> colors.onSurface
    }
  val description = "${calendarDayText(day)}, ${listenedText(listened)}"
  Box(
    Modifier.fillMaxSize()
      .clip(CircleShape)
      .background(background)
      .then(if (selected) Modifier.border(2.dp, colors.onSurface, CircleShape) else Modifier)
      .selectable(
        selected = selected,
        enabled = !future,
        role = Role.RadioButton,
        onClick = onClick,
      )
      .semantics { contentDescription = description },
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = dayNumberText(day),
      style = MaterialTheme.typography.bodyMedium,
      fontWeight = if (today) FontWeight.Bold else null,
      color = content,
      modifier = Modifier.clearAndSetSemantics {},
    )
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
