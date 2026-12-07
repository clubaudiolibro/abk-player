package voice.features.bookOverview.stats

import androidx.compose.runtime.Immutable
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import voice.core.data.Book
import voice.core.data.BookCategory
import voice.core.data.ListeningSession
import voice.core.data.category

internal const val PACE_DAYS = 60

@Immutable
internal data class PaceViewState(
  val start: LocalDate,
  val today: LocalDate,
  val books: List<BookPaceViewState>,
) {
  val days: Int
    get() = ChronoUnit.DAYS.between(start, today).toInt() + 1
}

@Immutable
internal data class BookPaceViewState(
  val book: StatsBookViewState,
  val from: Int,
  val progress: List<Float>,
)

// sessions keep how far each one moved the book, not where it was, so this goes back from where
// the book is now
internal fun readingPace(
  sessions: List<ListeningSession>,
  books: List<Book>,
  today: LocalDate,
): PaceViewState? {
  val earliest = today.minusDays(PACE_DAYS - 1L)
  val moved =
    sessions
      .filter { it.audioMillis > 0 }
      .groupBy { it.bookId }
      .mapValues { (_, own) ->
        own.groupBy { it.day() }.mapValues { (_, day) -> day.sumOf { it.audioMillis } }
      }
  val lines =
    books
      .filter { it.category == BookCategory.CURRENT && !it.custom.hidden && it.duration > 0 }
      .mapNotNull { book ->
        val days = moved[book.id] ?: return@mapNotNull null
        // the day before the first listening shows where the book started
        val first = maxOf(days.keys.min().minusDays(1), earliest)
        if (first > today) return@mapNotNull null
        val count = ChronoUnit.DAYS.between(first, today).toInt() + 1
        var position = book.position
        val progress = FloatArray(count)
        for (index in count - 1 downTo 0) {
          progress[index] = (position.toFloat() / book.duration).coerceIn(0F, 1F)
          position = (position - (days[first.plusDays(index.toLong())] ?: 0L)).coerceAtLeast(0L)
        }
        first to Pair(book, progress.toList())
      }
  if (lines.isEmpty()) return null
  val start = lines.minOf { it.first }
  return PaceViewState(
    start = start,
    today = today,
    books =
      lines
        .sortedByDescending { (_, line) -> line.first.position.toFloat() / line.first.duration }
        .map { (first, line) ->
          BookPaceViewState(
            book = line.first.toStatsBook(),
            from = ChronoUnit.DAYS.between(start, first).toInt(),
            progress = line.second,
          )
        },
  )
}
