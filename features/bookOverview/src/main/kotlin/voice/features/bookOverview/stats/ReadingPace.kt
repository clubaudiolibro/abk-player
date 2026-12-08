package voice.features.bookOverview.stats

import androidx.compose.runtime.Immutable
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.math.roundToInt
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
}

// the local wall time, so that a day starts at a multiple of DAY_MILLIS
@Immutable
internal data class PacePoint(
  val atMillis: Long,
  val progress: Float,
)

@Immutable
internal data class PaceAxis(
  val startMillis: Long,
  val endMillis: Long,
  val hours: Boolean,
  val labels: List<PaceLabel>,
) {
  fun fraction(atMillis: Long): Float =
    ((atMillis - startMillis).toDouble() / (endMillis - startMillis)).toFloat().coerceIn(0F, 1F)
}

@Immutable
internal data class PaceLabel(
  val at: LocalDateTime,
  val fraction: Float,
)

internal fun readingPace(
  sessions: List<ListeningSession>,
  books: List<Book>,
): PaceViewState? {
  val byBook = sessions.groupBy { it.bookId }
  val lines =
    books
      .filter { it.category == BookCategory.CURRENT && !it.custom.hidden && it.duration > 0 }
      .mapNotNull { book ->
        val own = byBook[book.id]?.sortedBy { it.startedAtMillis } ?: return@mapNotNull null
        // a book heard again starts a new line after its last end
        val sinceEnd = own.drop(own.indexOfLast { it.reachedEnd } + 1)
        paceLine(book, sinceEnd, endPosition = book.position)
      }
      .sortedByDescending { it.progress }
  if (lines.isEmpty()) return null
  return PaceViewState(lines, paceAxis(lines.flatMap { it.points }))
}

internal fun finishedPace(
  book: Book,
  sessions: List<ListeningSession>,
  finishedAtMillis: Long,
): PaceViewState? {
  val own =
    sessions
      .filter { it.bookId == book.id && it.startedAtMillis < finishedAtMillis }
      .sortedBy { it.startedAtMillis }
  val sinceEnd = own.drop(own.dropLast(1).indexOfLast { it.reachedEnd } + 1)
  val line = paceLine(book, sinceEnd, endPosition = book.duration) ?: return null
  return PaceViewState(listOf(line), paceAxis(line.points))
}

// sessions keep how far each one moved the book, not where it was, so the line goes back from the
// place at the end of the last session
private fun paceLine(
  book: Book,
  sessions: List<ListeningSession>,
  endPosition: Long,
): BookPaceViewState? {
  val moving = sessions.filter { it.audioMillis > 0 }
  if (moving.isEmpty() || book.duration <= 0) return null
  var position = endPosition
  val points = ArrayList<PacePoint>(moving.size * 2)
  fun progress() = (position.toFloat() / book.duration).coerceIn(0F, 1F)
  moving.asReversed().forEach { session ->
    val offset = session.utcOffsetSeconds * 1000L
    points += PacePoint(session.endedAtMillis + offset, progress())
    position = (position - session.audioMillis).coerceAtLeast(0L)
    points += PacePoint(session.startedAtMillis + offset, progress())
  }
  return BookPaceViewState(book.toStatsBook(), points.asReversed())
}

internal fun paceAxis(points: List<PacePoint>): PaceAxis {
  val first = points.minOf { it.atMillis }
  val last = points.maxOf { it.atMillis }
  val firstDay = Math.floorDiv(first, DAY_MILLIS)
  val lastDay = Math.floorDiv(last, DAY_MILLIS)
  if (firstDay == lastDay) {
    val end = maxOf(last, first + MIN_SPAN_MILLIS)
    return PaceAxis(
      startMillis = first,
      endMillis = end,
      hours = true,
      labels =
        List(4) {
          val fraction = it / 3F
          PaceLabel((first + ((end - first) * fraction).toLong()).localDateTime(), fraction)
        },
    )
  }
  val start = firstDay * DAY_MILLIS
  val end = (lastDay + 1) * DAY_MILLIS
  val days = (lastDay - firstDay + 1).toInt()
  val picked =
    if (days <= 4) {
      (0 until days).toList()
    } else {
      listOf(0, ((days - 1) / 3F).roundToInt(), ((days - 1) * 2 / 3F).roundToInt(), days - 1)
    }
  return PaceAxis(
    startMillis = start,
    endMillis = end,
    hours = false,
    labels =
      picked.map { day ->
        val noon = start + day * DAY_MILLIS + DAY_MILLIS / 2
        PaceLabel(noon.localDateTime(), (noon - start).toFloat() / (end - start))
      },
  )
}

private fun Long.localDateTime(): LocalDateTime =
  LocalDateTime.ofEpochSecond(Math.floorDiv(this, 1000L), 0, ZoneOffset.UTC)
