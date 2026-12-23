package voice.features.bookOverview.stats

import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import voice.core.data.BookId
import voice.core.data.ListeningSession
import voice.features.bookOverview.book
import voice.features.bookOverview.chapter

class ReadingPaceTest {

  private val today = LocalDate.of(2026, 11, 20)
  private val book =
    book(
      chapters = listOf(chapter(duration = 10.hours.inWholeMilliseconds)),
      time = 1.hours.inWholeMilliseconds,
    )

  @Test
  fun `30 min 2 days ago and 30 min today, one point for each day, with the progress at its end`() {
    val sessions =
      listOf(
        session(today.minusDays(2), 8, 30.minutes, book.id),
        session(today, 8, 30.minutes, book.id),
      )

    val pace = assertNotNull(readingPace(sessions, listOf(book), today))

    assertEquals(
      expected = (3L downTo 0L).map { today.minusDays(it) },
      actual = pace.axis.days.take(4),
    )
    assertEquals(
      expected = listOf(0F, 0.05F, 0.05F, 0.1F),
      actual = pace.books.single().points.map { it.progress },
    )
  }

  @Test
  fun `1 h a day in the last 3 days and 9 h left, the finish in 9 days, and the axis goes on to it`() {
    val sessions = List(3) { session(today.minusDays(it.toLong()), 8, 1.hours, book.id) }
    val book = book.update { it.copy(positionInChapter = 3.hours.inWholeMilliseconds) }

    val pace = assertNotNull(readingPace(sessions, listOf(book), today))
    val line = pace.books.single()

    assertEquals(expected = today.plusDays(7), actual = line.finishDay)
    assertEquals(expected = today.plusDays(7), actual = pace.axis.days.last())
    val halfway = (today.toEpochDay() * 2 + 7) * 43_200_000L + 43_200_000L
    assertEquals(expected = 0.65F, actual = assertNotNull(line.progressAt(halfway)), 0.001F)
  }

  @Test
  fun `31 min in the last 14 days and 9 h left, no finish, the axis ends today`() {
    val sessions =
      listOf(
        session(today.minusDays(13), 8, 30.minutes, book.id),
        session(today, 8, 1.minutes, book.id),
      )

    val pace = assertNotNull(readingPace(sessions, listOf(book), today))

    assertNull(pace.books.single().finish)
    assertEquals(expected = today, actual = pace.axis.days.last())
  }

  @Test
  fun `30 min 5 days ago only, the line goes on to today`() {
    val sessions = listOf(session(today.minusDays(5), 8, 30.minutes, book.id))

    val pace = assertNotNull(readingPace(sessions, listOf(book), today))

    assertEquals(expected = today, actual = pace.axis.days.last())
    assertEquals(expected = 0.1F, actual = pace.books.single().progress)
    assertEquals(expected = 0.05F, actual = pace.books.single().points.first().progress)
  }

  @Test
  fun `listening only today, from 8_00 and from 10_00, the chart by the time`() {
    val sessions =
      listOf(
        session(today, 8, 30.minutes, book.id),
        session(today, 10, 30.minutes, book.id),
      )

    val pace = assertNotNull(readingPace(sessions, listOf(book), today))

    assertTrue(pace.axis.hours)
    assertEquals(expected = millis(today, 8), actual = pace.axis.startMillis)
    assertEquals(
      expected = listOf(0F, 0.05F, 0.05F, 0.1F),
      actual = pace.books.single().points.map { it.progress },
    )
  }

  @Test
  fun `a book heard twice to its end, the chart of the second time, from the day before it to 100 percent`() {
    val book = book(chapters = listOf(chapter(duration = 2.hours.inWholeMilliseconds)), time = 0)
    val second = session(today.plusDays(5), 8, 1.hours, book.id, reachedEnd = true)
    val sessions =
      listOf(
        session(today, 8, 1.hours, book.id),
        session(today.plusDays(1), 8, 1.hours, book.id, reachedEnd = true),
        session(today.plusDays(4), 8, 1.hours, book.id),
        second,
      )

    val pace =
      assertNotNull(finishedPace(book.toStatsBook(), book.duration, sessions, second.day()))

    assertEquals(
      expected = (3L..5L).map { today.plusDays(it) },
      actual = pace.axis.days,
    )
    assertEquals(
      expected = listOf(0F, 0.5F, 1F),
      actual = pace.books.single().points.map { it.progress },
    )
  }

  @Test
  fun `a deleted book with its kept length, its chart to 100 percent`() {
    val gone = StatsBookViewState(BookId("gone"), "Gone", cover = null, inLibrary = false)
    val sessions =
      listOf(
        session(today, 8, 1.hours, gone.id),
        session(today.plusDays(1), 8, 1.hours, gone.id, reachedEnd = true),
      )

    val pace =
      assertNotNull(
        finishedPace(gone, 2.hours.inWholeMilliseconds, sessions, today.plusDays(1)),
      )

    assertEquals(
      expected = listOf(0F, 0.5F, 1F),
      actual = pace.books.single().points.map { it.progress },
    )
    assertNull(finishedPace(gone, durationMillis = 0, sessions, today.plusDays(1)))
  }

  @Test
  fun `30 days, 4 evenly spaced labels, the first and the last day have one`() {
    assertEquals(expected = listOf(0, 10, 19, 29), actual = labelledDays(days = 30))
  }

  @Test
  fun `3 days, every day has a label`() {
    assertEquals(expected = listOf(0, 1, 2), actual = labelledDays(days = 3))
  }

  @Test
  fun `5 days, 4 labels would touch, the first, the middle and the last day have one`() {
    assertEquals(expected = mapOf(0 to 0, 2 to 255, 4 to 509), actual = starts(count = 5))
  }

  @Test
  fun `4 days, all labels fit, every day has one`() {
    assertEquals(expected = setOf(0, 1, 2, 3), actual = starts(count = 4).keys)
  }

  @Test
  fun `5 days on a narrow axis, only the first and the last day have a label`() {
    assertEquals(expected = setOf(0, 4), actual = starts(count = 5, width = 300).keys)
  }

  @Test
  fun `1 day, one label at the start`() {
    assertEquals(expected = mapOf(0 to 0), actual = starts(count = 1))
  }

  private fun starts(
    count: Int,
    width: Int = 626,
  ): Map<Int, Int> = labelStarts(labelCandidates(count), count, width, gap = 26) { 117 }

  @Test
  fun `5 days, touch the middle, the third day`() {
    val days = List(5) { today.plusDays(it.toLong()) }
    val axis = PaceAxis(0, 1, hours = false, days = days)

    assertEquals(
      expected = today.plusDays(2).toEpochDay() * 86_400_000L + 43_200_000L,
      actual = axis.at(0.5F),
    )
  }

  @Test
  fun `a book that played to its end after the last seen time, the latest finish, that book`() {
    val old = session(today, 8, 1.hours, BookId("old"), reachedEnd = true)
    val new = session(today.plusDays(1), 8, 1.hours, BookId("new"), reachedEnd = true)

    assertEquals(
      expected = FinishEvent(BookId("new"), new.endedAtMillis, new.day()),
      actual =
        latestFinish(listOf(old, new), emptyList(), ZoneOffset.UTC, after = old.endedAtMillis),
    )
    assertNull(latestFinish(listOf(old, new), emptyList(), ZoneOffset.UTC, new.endedAtMillis))
  }

  private fun millis(
    day: LocalDate,
    hour: Int,
  ): Long = day.atTime(hour, 0).toEpochSecond(ZoneOffset.UTC) * 1000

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
