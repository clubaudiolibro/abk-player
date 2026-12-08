package voice.features.bookOverview.stats

import androidx.compose.runtime.Immutable
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import voice.core.data.Book
import voice.core.data.BookCategory
import voice.core.data.ListeningSession
import voice.core.data.category

private const val DAY_MILLIS = 86_400_000L
private const val MIN_SPAN_MILLIS = 60_000L

@Immutable
internal data class PaceViewState(
  val books: List<BookPaceViewState>,
  val axis: PaceAxis,
)

@Immutable
internal data class BookPaceViewState(
  val book: StatsBookViewState,
  val points: List<PacePoint>,
) {
  val progress: Float
    get() = points.last().progress

  fun progressAt(atMillis: Long): Float? {
    if (atMillis < points.first().atMillis) return null
    return points.last { it.atMillis <= atMillis }.progress
  }
}

// the local wall time, so that a day starts at a multiple of DAY_MILLIS
@Immutable
internal data class PacePoint(
  val atMillis: Long,
  val progress: Float,
)

// with hours, the chart shows one day by the time, else it has a point for each day
@Immutable
internal data class PaceAxis(
  val startMillis: Long,
  val endMillis: Long,
  val hours: Boolean,
  val days: List<LocalDate>,
) {
  fun fraction(atMillis: Long): Float =
    ((atMillis - startMillis).toDouble() / (endMillis - startMillis)).toFloat().coerceIn(0F, 1F)

  fun at(fraction: Float): Long =
    if (hours) {
      startMillis + ((endMillis - startMillis) * fraction).toLong()
    } else {
      days[Math.round(fraction * days.lastIndex).coerceIn(0, days.lastIndex)].noon()
    }

  val hourLabels: List<LocalDateTime>
    get() = List(4) { (startMillis + (endMillis - startMillis) * it / 3).localDateTime() }
}

private class Run(
  val book: Book,
  val sessions: List<ListeningSession>,
  val endPosition: Long,
)

internal fun readingPace(
  sessions: List<ListeningSession>,
  books: List<Book>,
  today: LocalDate,
): PaceViewState? {
  val byBook = sessions.groupBy { it.bookId }
  val runs =
    books
      .filter { it.category == BookCategory.CURRENT && !it.custom.hidden && it.duration > 0 }
      .mapNotNull { book ->
        val own = byBook[book.id]?.sortedBy { it.startedAtMillis } ?: return@mapNotNull null
        // a book heard again starts a new line after its last end
        val moving = own.drop(own.indexOfLast { it.reachedEnd } + 1).filter { it.audioMillis > 0 }
        Run(book, moving, book.position).takeIf { moving.isNotEmpty() }
      }
      .sortedByDescending { it.endPosition.toFloat() / it.book.duration }
  return pace(runs, endDay = today)
}

internal fun finishedPace(
  book: Book,
  sessions: List<ListeningSession>,
  finishedAtMillis: Long,
): PaceViewState? {
  if (book.duration <= 0) return null
  val own =
    sessions
      .filter { it.bookId == book.id && it.startedAtMillis < finishedAtMillis }
      .sortedBy { it.startedAtMillis }
  val moving =
    own.drop(own.dropLast(1).indexOfLast { it.reachedEnd } + 1).filter { it.audioMillis > 0 }
  if (moving.isEmpty()) return null
  return pace(listOf(Run(book, moving, book.duration)), endDay = null)
}

private fun pace(
  runs: List<Run>,
  endDay: LocalDate?,
): PaceViewState? {
  if (runs.isEmpty()) return null
  val listenedDays = runs.flatMap { run -> run.sessions.map { it.day() } }.toSet()
  val lastDay = maxOf(listenedDays.max(), endDay ?: listenedDays.max())
  if (listenedDays.size == 1 && listenedDays.single() == lastDay) {
    val lines = runs.map { it.sessionLine() }
    val points = lines.flatMap { it.points }
    val start = points.minOf { it.atMillis }
    val end = maxOf(points.maxOf { it.atMillis }, start + MIN_SPAN_MILLIS)
    return PaceViewState(lines, PaceAxis(start, end, hours = true, days = listOf(lastDay)))
  }
  // the first point shows where the book was before its first day
  val firstDay = listenedDays.min().minusDays(1)
  val days = generateSequence(firstDay) { it.plusDays(1) }.takeWhile { it <= lastDay }.toList()
  return PaceViewState(
    runs.map { it.dayLine(lastDay) },
    PaceAxis(firstDay.noon(), lastDay.noon(), hours = false, days = days),
  )
}

private fun Run.progress(position: Long): Float =
  (position.toFloat() / book.duration).coerceIn(0F, 1F)

// sessions keep how far each one moved the book, not where it was, so the line goes back from the
// place at the end
private fun Run.dayLine(lastDay: LocalDate): BookPaceViewState {
  val moved = sessions.groupBy { it.day() }.mapValues { (_, day) -> day.sumOf { it.audioMillis } }
  val firstDay = moved.keys.min().minusDays(1)
  var position = endPosition
  val points = ArrayList<PacePoint>()
  var day = lastDay
  while (day >= firstDay) {
    points += PacePoint(day.noon(), progress(position))
    position = (position - (moved[day] ?: 0L)).coerceAtLeast(0L)
    day = day.minusDays(1)
  }
  return BookPaceViewState(book.toStatsBook(), points.asReversed())
}

private fun Run.sessionLine(): BookPaceViewState {
  var position = endPosition
  val points = ArrayList<PacePoint>(sessions.size * 2)
  sessions.asReversed().forEach { session ->
    val offset = session.utcOffsetSeconds * 1000L
    points += PacePoint(session.endedAtMillis + offset, progress(position))
    position = (position - session.audioMillis).coerceAtLeast(0L)
    points += PacePoint(session.startedAtMillis + offset, progress(position))
  }
  return BookPaceViewState(book.toStatsBook(), points.asReversed())
}

private fun LocalDate.noon(): Long = toEpochDay() * DAY_MILLIS + DAY_MILLIS / 2

private fun Long.localDateTime(): LocalDateTime =
  LocalDateTime.ofEpochSecond(Math.floorDiv(this, 1000L), 0, ZoneOffset.UTC)

// from the last day, so that it always has its label
internal fun labelledDays(
  days: Int,
  step: Int,
): List<Int> = (days - 1 downTo 0 step step).toList().asReversed()

internal val LABEL_STEPS = listOf(1, 2, 3, 7, 14, 30, 60, 90, 180, 365)
