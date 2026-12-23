package voice.features.bookOverview.stats

import androidx.compose.runtime.Immutable
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.math.roundToInt
import voice.core.data.Book
import voice.core.data.BookCategory
import voice.core.data.ListeningSession
import voice.core.data.category

private const val DAY_MILLIS = 86_400_000L
private const val MIN_SPAN_MILLIS = 60_000L
private const val FORECAST_DAYS = 60L

@Immutable
internal data class PaceViewState(
  val books: List<BookPaceViewState>,
  val axis: PaceAxis,
)

@Immutable
internal data class BookPaceViewState(
  val book: StatsBookViewState,
  val points: List<PacePoint>,
  val finish: PacePoint? = null,
) {
  val progress: Float
    get() = points.last().progress

  val finishDay: LocalDate?
    get() = finish?.let { LocalDate.ofEpochDay(Math.floorDiv(it.atMillis, DAY_MILLIS)) }

  fun progressAt(atMillis: Long): Float? {
    val last = points.last()
    if (atMillis < points.first().atMillis) return null
    if (atMillis <= last.atMillis) return points.last { it.atMillis <= atMillis }.progress
    if (finish == null || atMillis > finish.atMillis) return null
    val share = (atMillis - last.atMillis).toFloat() / (finish.atMillis - last.atMillis)
    return last.progress + (finish.progress - last.progress) * share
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
  val book: StatsBookViewState,
  val duration: Long,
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
        Run(book.toStatsBook(), book.duration, moving, book.position).takeIf { moving.isNotEmpty() }
      }
      .sortedByDescending { it.endPosition.toFloat() / it.duration }
  return pace(runs, endDay = today, forecast = true)
}

// the line of a book up to the day it finished, also after its files are gone
internal fun finishedPace(
  book: StatsBookViewState,
  durationMillis: Long,
  sessions: List<ListeningSession>,
  finishDay: LocalDate,
): PaceViewState? {
  if (durationMillis <= 0) return null
  val own =
    sessions
      .filter { it.bookId == book.id && it.day() <= finishDay }
      .sortedBy { it.startedAtMillis }
  val moving =
    own.drop(own.dropLast(1).indexOfLast { it.reachedEnd } + 1).filter { it.audioMillis > 0 }
  if (moving.isEmpty()) return null
  return pace(
    listOf(Run(book, durationMillis, moving, durationMillis)),
    endDay = null,
    forecast = false,
  )
}

private fun pace(
  runs: List<Run>,
  endDay: LocalDate?,
  forecast: Boolean,
): PaceViewState? {
  if (runs.isEmpty()) return null
  val listenedDays = runs.flatMap { run -> run.sessions.map { it.day() } }.toSet()
  val today = maxOf(listenedDays.max(), endDay ?: listenedDays.max())
  if (listenedDays.size == 1 && listenedDays.single() == today) {
    val lines = runs.map { it.sessionLine() }
    val points = lines.flatMap { it.points }
    val start = points.minOf { it.atMillis }
    val end = maxOf(points.maxOf { it.atMillis }, start + MIN_SPAN_MILLIS)
    return PaceViewState(lines, PaceAxis(start, end, hours = true, days = listOf(today)))
  }
  val finishes = runs.map { if (forecast) it.finishDay(today) else null }
  val lastDay = (finishes.filterNotNull() + today).max()
  // the first point shows where the book was before its first day
  val firstDay = listenedDays.min().minusDays(1)
  val days = generateSequence(firstDay) { it.plusDays(1) }.takeWhile { it <= lastDay }.toList()
  return PaceViewState(
    runs.mapIndexed { index, run ->
      run.dayLine(today).copy(finish = finishes[index]?.let { PacePoint(it.noon(), 1F) })
    },
    PaceAxis(firstDay.noon(), lastDay.noon(), hours = false, days = days),
  )
}

// at the pace of the last 14 days, as the forecast in the facts
private fun Run.finishDay(today: LocalDate): LocalDate? {
  val left = duration - endPosition
  if (left <= 0) return null
  val from = maxOf(sessions.minOf { it.day() }, today.minusDays(13))
  val days = ChronoUnit.DAYS.between(from, today) + 1
  val moved = sessions.filter { it.day() >= from }.sumOf { it.audioMillis }
  if (moved <= 0) return null
  val away = ceil(left / (moved.toDouble() / days)).toLong()
  return today.plusDays(away).takeIf { away in 1..FORECAST_DAYS }
}

private fun Run.progress(position: Long): Float = (position.toFloat() / duration).coerceIn(0F, 1F)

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
  return BookPaceViewState(book, points.asReversed())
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
  return BookPaceViewState(book, points.asReversed())
}

private fun LocalDate.noon(): Long = toEpochDay() * DAY_MILLIS + DAY_MILLIS / 2

private fun Long.localDateTime(): LocalDateTime =
  LocalDateTime.ofEpochSecond(Math.floorDiv(this, 1000L), 0, ZoneOffset.UTC)

// from the last day, so that it always has its label
/** The days that get a date on the axis: the first, the last and evenly spaced ones between. */
internal fun labelledDays(
  days: Int,
  labels: Int = 4,
): List<Int> =
  if (days <= labels) {
    List(days) { it }
  } else {
    List(labels) { (it * (days - 1).toFloat() / (labels - 1)).roundToInt() }.distinct()
  }

internal fun labelCandidates(count: Int): List<List<Int>> =
  listOf(4, 3, 2).map { labelledDays(count, labels = it) }.distinct()

/** The start of each label, by index, for the first of [candidates] whose labels don't touch. */
internal fun labelStarts(
  candidates: List<List<Int>>,
  count: Int,
  width: Int,
  gap: Int,
  labelWidth: (Int) -> Int,
): Map<Int, Int> {
  val steps = (count - 1).coerceAtLeast(1)
  val placed =
    candidates.map { indices ->
      indices.associateWith { index ->
        val label = labelWidth(index)
        (width * index.toFloat() / steps - label / 2F)
          .roundToInt()
          .coerceIn(0, (width - label).coerceAtLeast(0))
      }
    }
  return placed.firstOrNull { starts ->
    starts.entries.zipWithNext().all { (left, right) ->
      left.value + labelWidth(left.key) + gap <= right.value
    }
  } ?: placed.last()
}
