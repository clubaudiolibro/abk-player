package voice.features.bookOverview.stats.diario

import java.time.LocalDate
import java.time.Month
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import voice.core.data.store.DiarioRow

class DiarioStatsTest {

  private val today = LocalDate.of(2026, 12, 20)

  @Test
  fun `a listened book with an end day, it counts in its year and month`() {
    val stats = stats(row(1, "Dune", fine = "2024-03-05", durata = "21:02", voto = "4.5"))

    assertEquals(expected = 1, actual = stats.listened.count)
    assertEquals(expected = 21 * 60 + 2L, actual = stats.listened.minutes)
    assertEquals(expected = listOf(2024), actual = stats.years.map { it.year })
    assertEquals(expected = 1, actual = stats.heat.single().months[Month.MARCH.ordinal].count)
  }

  @Test
  fun `a listened book with only a year, it counts in the year but not in a month`() {
    val stats = stats(row(1, "Emma", fine = "", anno = "2022"))

    assertEquals(expected = listOf(2022), actual = stats.years.map { it.year })
    assertEquals(expected = emptyList(), actual = stats.heat)
  }

  @Test
  fun `years without books between two years, they show as empty years`() {
    val stats = stats(row(1, "A", fine = "2020-01-01"), row(2, "B", fine = "2023-01-01"))

    assertEquals(
      expected = listOf(1, 0, 0, 1),
      actual = stats.years.map { it.group.count },
    )
  }

  @Test
  fun `the same title by the same author twice, the row with more fields counts`() {
    val stats =
      stats(row(1, "Dune", fine = "2024-03-05", voto = "4"), row(2, "Dune", fine = "", voto = ""))

    assertEquals(expected = 1, actual = stats.listened.count)
    assertEquals(expected = 4.0, actual = stats.listened.average)
  }

  @Test
  fun `genres split at commas, each counts the book once`() {
    val stats = stats(row(1, "Dune", genere = "Fantascienza, Classici, fantascienza"))

    assertEquals(
      expected = listOf("Fantascienza" to 1, "Classici" to 1),
      actual = stats.genres.map { it.label to it.count },
    )
  }

  @Test
  fun `an average rating, it needs 2 ratings to rank`() {
    val stats =
      stats(
        row(1, "A", autore = "Solo", voto = "5"),
        row(2, "B", autore = "Due", voto = "4"),
        row(3, "C", autore = "Due", voto = "3"),
      )

    assertEquals(
      expected = listOf("Due"),
      actual = stats.authors.ranked(DiarioMetric.Rating).map { it.label },
    )
  }

  @Test
  fun `ratings, the bins go in half steps from the lowest rating to 5`() {
    val stats = stats(row(1, "A", voto = "3.5"), row(2, "B", voto = "⭐⭐⭐⭐"))

    assertEquals(
      expected = listOf(3.5 to 1, 4.0 to 1, 4.5 to 0, 5.0 to 0),
      actual = stats.ratings.map { it.rating to it.group.count },
    )
  }

  @Test
  fun `the catalog, every status counts, the listened ones first`() {
    val stats =
      stats(
        row(1, "A", stato = "Possibile ascolto"),
        row(2, "B"),
        row(3, "C", stato = "Riletto"),
        row(4, "D", stato = ""),
      )

    assertEquals(
      expected =
        listOf(
          Triple(DiarioStatus.Listened, null, 1),
          Triple(DiarioStatus.Possible, null, 1),
          Triple(null, "Riletto", 1),
          Triple(null, null, 1),
        ),
      actual = stats.status.map { Triple(it.status, it.label, it.count) },
    )
  }

  @Test
  fun `an end day in the future, the book counts in its listening year`() {
    val book = row(1, "A", fine = "2027-01-02", anno = "2026").toBook(today)

    assertEquals(expected = 2026, actual = book.year)
    assertNull(book.month)
  }

  @Test
  fun `durations, clock and words, both read`() {
    assertEquals(expected = 754, actual = parseMinutes("12:34"))
    assertEquals(expected = 750, actual = parseMinutes("12h 30m"))
    assertEquals(expected = 90, actual = parseMinutes("1,5 ore"))
    assertNull(parseMinutes("lunga"))
  }

  @Test
  fun `a Notion link after a name, it goes away`() {
    assertEquals(
      expected = listOf("Mario"),
      actual = splitList("Mario (https://www.notion.so/abc)"),
    )
  }

  private fun stats(vararg rows: DiarioRow) = diarioStats(rows.toList(), today)

  private fun row(
    pos: Int,
    titolo: String,
    stato: String = "Ascoltato",
    fine: String = "2025-06-01",
    anno: String = "",
    durata: String = "",
    voto: String = "",
    genere: String = "",
    autore: String = "Autore",
  ) =
    DiarioRow(
      pos = pos,
      titolo = titolo,
      stato = stato,
      fineAscolto = fine,
      annoAscolto = anno,
      durata = durata,
      voto = voto,
      genere = genere,
      autore = autore,
    )
}
