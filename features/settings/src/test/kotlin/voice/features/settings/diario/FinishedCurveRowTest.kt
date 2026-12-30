package voice.features.settings.diario

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import voice.core.data.BookId
import voice.core.data.repo.FinishedCurve

class FinishedCurveRowTest {

  @Test
  fun `the row has the points by local time, and no folder path`() {
    val day = LocalDate.of(2026, 12, 5)
    val curve =
      FinishedCurve(
        bookId = BookId("content://books/Dune"),
        name = "Dune",
        durationMillis = 90 * 60_000L,
        finishDay = day,
        hours = false,
        points =
          listOf(
            FinishedCurve.Point(day.minusDays(1).atTime(12, 0), 0F),
            FinishedCurve.Point(day.atTime(12, 0), 0.3333F),
          ),
      )

    val row = curve.toRow().toString()

    assertFalse("content" in row)
    assertEquals(
      expected =
        """"titolo":"Dune","durata_min":90,"fine":"2026-12-05","a_ore":false,"punti":[["2026-12-04T12:00",0.0],["2026-12-05T12:00",33.3]]}""",
      actual = row.substringAfter(","),
    )
  }
}
