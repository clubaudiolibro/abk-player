package voice.features.bookOverview.stats

import io.mockk.every
import io.mockk.mockk
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import voice.core.data.BookId
import voice.core.data.ListeningSession
import voice.core.data.StatsBook
import voice.core.data.repo.FinishedCurve

class FinishedCurvesTest {

  private val day = LocalDate.of(2026, 12, 5)

  @Test
  fun `a finished book without files and a book in progress, only the curve of the finished one`() =
    runTest {
      val finished = BookId("finished")
      val current = BookId("current")
      val curves =
        FinishedCurvesImpl(
          statsRepo =
            mockk {
              every { sessions() } returns
                flowOf(
                  listOf(
                    session(finished, day.minusDays(1), reachedEnd = false),
                    session(finished, day, reachedEnd = true),
                    session(current, day, reachedEnd = false),
                  ),
                )
            },
          bookRepo = mockk { every { flow() } returns flowOf(emptyList()) },
          contentRepo = mockk { every { flow() } returns flowOf(emptyList()) },
          archive =
            mockk(relaxed = true) {
              every { books() } returns
                flowOf(
                  listOf(finished, current).map {
                    StatsBook(it, it.value, cover = null, durationMillis = 4 * HOUR)
                  },
                )
            },
          zone = { ZoneOffset.UTC },
        )

      assertEquals(
        expected =
          listOf(
            FinishedCurve(
              bookId = finished,
              name = "finished",
              durationMillis = 4 * HOUR,
              finishDay = day,
              hours = false,
              points =
                listOf(0F, 0.5F, 1F).mapIndexed { index, progress ->
                  FinishedCurve.Point(day.plusDays(index - 2L).atTime(12, 0), progress)
                },
            ),
          ),
        actual = curves.all(),
      )
    }

  private fun session(
    id: BookId,
    day: LocalDate,
    reachedEnd: Boolean,
  ): ListeningSession {
    val start = day.atTime(8, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
    return ListeningSession(
      bookId = id,
      startedAtMillis = start,
      endedAtMillis = start + 2 * HOUR,
      listenedMillis = 2 * HOUR,
      audioMillis = 2 * HOUR,
      utcOffsetSeconds = 0,
      reachedEnd = reachedEnd,
    )
  }

  private companion object {
    val HOUR = 1.hours.inWholeMilliseconds
  }
}
