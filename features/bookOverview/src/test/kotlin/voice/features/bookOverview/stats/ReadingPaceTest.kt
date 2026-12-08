package voice.features.bookOverview.stats

import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import voice.core.data.BookId
import voice.core.data.ListeningSession
import voice.features.bookOverview.book
import voice.features.bookOverview.chapter

class ReadingPaceTest {

  private val day = LocalDate.of(2026, 11, 20)

  @Test
  fun `listening on one day from 8_00 to 11_00, the axis, 4 times, from 8_00 to 11_00`() {
    val axis = paceAxis(listOf(point(day, 8, 0F), point(day, 11, 0.5F)))

    assertEquals(expected = true, actual = axis.hours)
    assertEquals(
      expected = listOf(8, 9, 10, 11).map { day.atTime(it, 0) },
      actual = axis.labels.map { it.at },
    )
    assertEquals(
      expected = listOf(0F, 1 / 3F, 2 / 3F, 1F),
      actual = axis.labels.map { it.fraction },
    )
  }

  @Test
  fun `listening on 2 days, the axis, both days`() {
    val axis = paceAxis(listOf(point(day, 8, 0F), point(day.plusDays(1), 21, 0.5F)))

    assertEquals(expected = false, actual = axis.hours)
    assertEquals(
      expected = listOf(day, day.plusDays(1)),
      actual = axis.labels.map { it.at.toLocalDate() },
    )
    assertEquals(expected = listOf(0.25F, 0.75F), actual = axis.labels.map { it.fraction })
  }

  @Test
  fun `listening over 60 days, the axis, 4 days at the same distance`() {
    val axis = paceAxis(listOf(point(day, 8, 0F), point(day.plusDays(59), 21, 0.5F)))

    assertEquals(
      expected = listOf(0L, 20L, 39L, 59L).map { day.plusDays(it) },
      actual = axis.labels.map { it.at.toLocalDate() },
    )
  }

  @Test
  fun `a book heard twice to its end, the chart of the second time, from its start to 100 percent`() {
    val book = book(chapters = listOf(chapter(duration = 2.hours.inWholeMilliseconds)), time = 0)
    val second = session(day.plusDays(5), 8, 2.hours, book.id, reachedEnd = true)
    val sessions =
      listOf(
        session(day, 8, 1.hours, book.id),
        session(day.plusDays(1), 8, 1.hours, book.id, reachedEnd = true),
        session(day.plusDays(4), 8, 1.hours, book.id),
        second,
      )

    val line = assertNotNull(finishedPace(book, sessions, second.endedAtMillis)).books.single()

    assertEquals(expected = millis(day.plusDays(4), 8), actual = line.points.first().atMillis)
    assertEquals(expected = 1F, actual = line.progress)
    assertEquals(expected = 0F, actual = line.points.first().progress)
  }

  @Test
  fun `a book that played to its end after the last seen time, the latest finish, that book`() {
    val old = session(day, 8, 1.hours, BookId("old"), reachedEnd = true)
    val new = session(day.plusDays(1), 8, 1.hours, BookId("new"), reachedEnd = true)

    assertEquals(
      expected = BookId("new") to new.endedAtMillis,
      actual = latestFinish(listOf(old, new), emptyList(), after = old.endedAtMillis),
    )
    assertNull(latestFinish(listOf(old, new), emptyList(), after = new.endedAtMillis))
  }

  private fun millis(
    day: LocalDate,
    hour: Int,
  ): Long = day.atTime(hour, 0).toEpochSecond(ZoneOffset.UTC) * 1000

  private fun point(
    day: LocalDate,
    hour: Int,
    progress: Float,
  ) = PacePoint(millis(day, hour), progress)

  private fun session(
    day: LocalDate,
    hour: Int,
    listened: Duration,
    bookId: BookId,
    reachedEnd: Boolean = false,
  ) =
    ListeningSession(
      bookId = bookId,
      startedAtMillis = millis(day, hour),
      endedAtMillis = millis(day, hour) + listened.inWholeMilliseconds,
      listenedMillis = listened.inWholeMilliseconds,
      audioMillis = listened.inWholeMilliseconds,
      utcOffsetSeconds = 0,
      reachedEnd = reachedEnd,
    )
}
