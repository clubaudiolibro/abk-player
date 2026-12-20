package voice.features.bookOverview.stats.diario

import androidx.compose.runtime.Immutable
import java.text.Normalizer
import java.time.LocalDate
import java.time.Month
import kotlin.math.floor
import kotlin.math.roundToInt
import voice.core.data.store.DiarioRow

internal enum class DiarioStatus {
  Listened,
  Listening,
  Possible,
  Discarded,
}

internal enum class DiarioMetric {
  Books,
  Hours,
  Rating,
}

@Immutable
internal data class DiarioBook(
  val title: String,
  val authors: List<String>,
  val narrators: List<String>,
  val genres: List<String>,
  val recommendedBy: List<String>,
  val physical: String?,
  val status: DiarioStatus?,
  val otherStatus: String?,
  val minutes: Int?,
  val rating: Double?,
  val year: Int?,
  val month: Month?,
)

@Immutable
internal data class DiarioGroup(
  val label: String?,
  val books: List<DiarioBook>,
  val status: DiarioStatus? = null,
) {
  val count: Int
    get() = books.size

  val minutes: Long = books.sumOf { it.minutes?.toLong() ?: 0L }

  val ratings: Int = books.count { it.rating != null }

  val average: Double? = books.mapNotNull { it.rating }.takeIf { it.isNotEmpty() }?.average()

  fun value(metric: DiarioMetric): Double =
    when (metric) {
      DiarioMetric.Books -> count.toDouble()
      DiarioMetric.Hours -> minutes / 60.0
      DiarioMetric.Rating -> average ?: 0.0
    }
}

@Immutable internal data class DiarioYear(val year: Int, val group: DiarioGroup)

@Immutable internal data class DiarioRatingBin(val rating: Double, val group: DiarioGroup)

@Immutable internal data class DiarioHeatYear(val year: Int, val months: List<DiarioGroup>)

@Immutable
internal data class DiarioStats(
  val listened: DiarioGroup,
  val years: List<DiarioYear>,
  val genres: List<DiarioGroup>,
  val authors: List<DiarioGroup>,
  val narrators: List<DiarioGroup>,
  val ratings: List<DiarioRatingBin>,
  val ratingYears: List<DiarioYear>,
  val status: List<DiarioGroup>,
  val physical: List<DiarioGroup>,
  val sources: List<DiarioGroup>,
  val heat: List<DiarioHeatYear>,
)

internal const val MIN_RATINGS_FOR_AVERAGE = 2
internal const val MAX_RATING = 5.0

internal fun List<DiarioGroup>.ranked(metric: DiarioMetric): List<DiarioGroup> =
  when (metric) {
    DiarioMetric.Books ->
      sortedWith(
        compareByDescending<DiarioGroup> { it.count }
          .thenByDescending { it.minutes }
          .thenBy { it.label.orEmpty().lowercase() },
      )
    DiarioMetric.Hours ->
      sortedWith(compareByDescending<DiarioGroup> { it.minutes }.thenByDescending { it.count })
    DiarioMetric.Rating ->
      filter { it.ratings >= MIN_RATINGS_FOR_AVERAGE }
        .sortedWith(
          compareByDescending<DiarioGroup> { it.average }.thenByDescending { it.ratings },
        )
  }

// The rules follow the Diario degli Audiolibri of the Toolbox, so both show the same numbers.
private class CachedStats(
  val rows: List<DiarioRow>,
  val today: LocalDate,
  val stats: DiarioStats,
)

@Volatile private var cachedStats: CachedStats? = null

// kept for the whole app run, so opening the stats again needs no new pass over the rows
internal fun cachedDiarioStats(
  rows: List<DiarioRow>,
  today: LocalDate,
): DiarioStats? =
  cachedStats?.takeIf { it.today.isEqual(today) && (it.rows === rows || it.rows == rows) }?.stats

internal fun computeDiarioStats(
  rows: List<DiarioRow>,
  today: LocalDate,
): DiarioStats = diarioStats(rows, today).also { cachedStats = CachedStats(rows, today, it) }

internal fun diarioStats(
  rows: List<DiarioRow>,
  today: LocalDate,
): DiarioStats {
  val all = rows.withoutDuplicates().map { it.toBook(today) }
  val listened = all.filter { it.status == DiarioStatus.Listened }
  val listenedRated = listened.filter { it.rating != null }
  return DiarioStats(
    listened = DiarioGroup(label = null, books = listened),
    years = listened.byYear(),
    genres = listened.groupsOf { it.genres },
    authors = listened.groupsOf { it.authors },
    narrators = listened.groupsOf { it.narrators },
    ratings = listenedRated.ratingBins(),
    ratingYears = listenedRated.byYear(),
    status = all.statusGroups(),
    physical = all.physicalGroups(),
    sources = all.groupsOf { it.recommendedBy }.ranked(DiarioMetric.Books),
    heat = listened.heat(),
  )
}

private fun List<DiarioBook>.byYear(): List<DiarioYear> {
  val byYear = filter { it.year != null }.groupBy { it.year!! }
  if (byYear.isEmpty()) return emptyList()
  return (byYear.keys.min()..byYear.keys.max()).map { year ->
    DiarioYear(year, DiarioGroup(label = null, books = byYear[year].orEmpty()))
  }
}

private fun List<DiarioBook>.groupsOf(values: (DiarioBook) -> List<String>): List<DiarioGroup> {
  val labels = LinkedHashMap<String, String>()
  val books = LinkedHashMap<String, MutableList<DiarioBook>>()
  forEach { book ->
    values(book).forEach { value ->
      val key = groupKey(value)
      if (key !in labels) labels[key] = value
      books.getOrPut(key) { mutableListOf() } += book
    }
  }
  return books.map { (key, items) -> DiarioGroup(labels.getValue(key), items) }
}

private fun List<DiarioBook>.ratingBins(): List<DiarioRatingBin> {
  if (isEmpty()) return emptyList()
  val lowest = floor(minOf { it.rating!! } * 2).toInt()
  return (lowest..(MAX_RATING * 2).toInt()).map { half ->
    DiarioRatingBin(
      rating = half / 2.0,
      group = DiarioGroup(label = null, books = filter { (it.rating!! * 2).roundToInt() == half }),
    )
  }
}

private fun List<DiarioBook>.statusGroups(): List<DiarioGroup> {
  val known =
    DiarioStatus.entries.mapNotNull { status ->
      filter { it.status == status }
        .takeIf { it.isNotEmpty() }
        ?.let { DiarioGroup(label = null, books = it, status = status) }
    }
  val others = filter {
    it.status == null && it.otherStatus != null
  }
    .groupBy { it.otherStatus!! }
    .map { (label, books) -> DiarioGroup(label, books) }
  val missing = filter { it.status == null && it.otherStatus == null }
  return known +
    others +
    listOfNotNull(missing.takeIf { it.isNotEmpty() }?.let { DiarioGroup(null, it) })
}

private fun List<DiarioBook>.physicalGroups(): List<DiarioGroup> {
  val named = filter { it.physical != null }.groupsOf { listOf(it.physical!!) }
  val missing = filter { it.physical == null }
  return (named + listOfNotNull(missing.takeIf { it.isNotEmpty() }?.let { DiarioGroup(null, it) }))
    .sortedByDescending { it.count }
}

private fun List<DiarioBook>.heat(): List<DiarioHeatYear> {
  val dated = filter { it.year != null && it.month != null }
  if (dated.isEmpty()) return emptyList()
  val years = dated.map { it.year!! }
  return (years.max() downTo years.min()).map { year ->
    DiarioHeatYear(
      year = year,
      months =
        Month.entries.map { month ->
          DiarioGroup(label = null, books = dated.filter { it.year == year && it.month == month })
        },
    )
  }
}

// the same title by the same first author is one book: the row with the most fields wins
private fun List<DiarioRow>.withoutDuplicates(): List<DiarioRow> {
  val kept = LinkedHashMap<String, DiarioRow>()
  val untitled = mutableListOf<DiarioRow>()
  forEach { row ->
    val title = cleanValue(row.titolo)
    if (title.isEmpty()) {
      untitled += row
      return@forEach
    }
    val key = groupKey(title) + "||" + groupKey(splitList(row.autore).firstOrNull().orEmpty())
    val before = kept[key]
    if (before == null || row.filled() > before.filled()) kept[key] = row
  }
  return (kept.values + untitled).sortedBy { it.pos }
}

private fun DiarioRow.filled(): Int =
  listOf(
      titolo,
      annoAscolto,
      autore,
      consigliatoDa,
      durata,
      fineAscolto,
      fisico,
      genere,
      narratore,
      stato,
      voto,
    )
    .count { value(it) != null }

internal fun DiarioRow.toBook(today: LocalDate): DiarioBook {
  val statusText = value(stato)
  val status = statusText?.let(::status)
  val end = value(fineAscolto)?.let(::parseDate)?.takeIf { it <= today }
  val listeningYear = value(annoAscolto)?.let { parseYear(it, today) }
  val listened = status == DiarioStatus.Listened
  return DiarioBook(
    title = value(titolo) ?: "",
    authors = splitList(autore),
    narrators = splitList(narratore),
    genres = splitList(genere),
    recommendedBy = splitList(consigliatoDa),
    physical = value(fisico),
    status = status,
    otherStatus = statusText.takeIf { status == null },
    minutes = value(durata)?.let(::parseMinutes),
    rating = value(voto)?.let(::parseRating),
    year = if (!listened) null else end?.year ?: listeningYear,
    month = if (listened) end?.month else null,
  )
}

private val nullTokens =
  setOf(
    "",
    "/",
    "-",
    "—",
    "–",
    "n/a",
    "na",
    "n.a.",
    "null",
    "none",
    "nil",
    "undefined",
    "nd",
    "n.d.",
    "?",
    "nan",
    "#n/a",
  )

private val statusWords =
  mapOf(
    DiarioStatus.Listened to
      listOf(
        "ascoltato",
        "ascoltati",
        "letto",
        "completato",
        "finito",
        "terminato",
        "done",
        "completed",
        "read",
        "listened",
        "finished",
      ),
    DiarioStatus.Listening to
      listOf(
        "in ascolto",
        "in corso",
        "in lettura",
        "reading",
        "listening",
        "in progress",
        "currently reading",
        "currently listening",
      ),
    DiarioStatus.Possible to
      listOf(
        "possibile ascolto",
        "possibili ascolti",
        "da ascoltare",
        "to read",
        "to listen",
        "backlog",
        "in programma",
        "possibile",
        "wishlist",
        "want to read",
      ),
    DiarioStatus.Discarded to
      listOf("scartato", "scartati", "abbandonato", "abandoned", "dnf", "discarded", "dropped"),
  )

private val markdownEscape = Regex("""\\([_*\[\]()#`~>|\\!])""")
private val notionLink = Regex("""\s*\((?:https?://|www\.notion\.so)[^)]*\)""")
private val spaces = Regex("""\s+""")
private val listSeparator = Regex("""\s*[,;]\s*""")
private val quotes = Regex("[’‘`´]")
private val accents = Regex("\\p{Mn}+")
private val degrees = Regex("[°º]")
private val punctuation = Regex("""[_\-.:;,'’`"“”()\[\]#/\\]+""")
private val rangeArrow = Regex("""\s*(?:→|->)\s*""")
private val yearOnly = Regex("""^(\d{4})(?:\.0+)?$""")
private val ratingScale = Regex("""\s*/\s*(5|10)\s*$""")

internal fun cleanValue(raw: String): String =
  raw.replace(markdownEscape, "$1").replace(notionLink, "").replace(spaces, " ").trim()

private fun value(raw: String): String? =
  cleanValue(raw).takeUnless { it.lowercase() in nullTokens }

internal fun groupKey(text: String): String =
  Normalizer.normalize(text, Normalizer.Form.NFC)
    .replace(quotes, "'")
    .replace(spaces, " ")
    .trim()
    .lowercase()

private fun normKey(text: String): String =
  Normalizer.normalize(text, Normalizer.Form.NFD)
    .replace(accents, "")
    .lowercase()
    .replace(degrees, "")
    .replace(punctuation, " ")
    .replace(spaces, " ")
    .trim()

internal fun splitList(raw: String): List<String> {
  val text = value(raw) ?: return emptyList()
  val seen = mutableSetOf<String>()
  return text
    .split(listSeparator)
    .map { it.trim() }
    .filter { part ->
      part.lowercase() !in nullTokens && seen.add(groupKey(part))
    }
}

private val statusKeys: Map<String, DiarioStatus> by lazy {
  buildMap {
    statusWords.forEach { (status, words) ->
      words.forEach { word ->
        val key = normKey(word)
        if (key !in this) put(key, status)
      }
    }
  }
}

private fun status(text: String): DiarioStatus? = statusKeys[normKey(text)]

private val isoDate = Regex("""^(\d{4})[/.\-](\d{1,2})[/.\-](\d{1,2})(?:[ T].*)?$""")
private val dayFirstDate = Regex("""^(\d{1,2})[/.\-](\d{1,2})[/.\-](\d{4})(?:[ T].*)?$""")

// a Notion range "A → B" counts from its first day
internal fun parseDate(text: String): LocalDate? {
  val first = text.split(rangeArrow).first().trim()
  val (year, month, day) =
    isoDate.matchEntire(first)?.destructured?.let { (y, m, d) -> Triple(y, m, d) }
      ?: dayFirstDate.matchEntire(first)?.destructured?.let { (d, m, y) -> Triple(y, m, d) }
      ?: return null
  return try {
    LocalDate.of(year.toInt(), month.toInt(), day.toInt()).takeIf { it.year in 1900..2100 }
  } catch (_: java.time.DateTimeException) {
    null
  }
}

private fun parseYear(
  text: String,
  today: LocalDate,
): Int? {
  val year = yearOnly.matchEntire(text)?.groupValues?.get(1)?.toInt()
  return year?.takeIf { it in 1900..today.year }
}

private val clockDuration = Regex("""^(\d{1,4}):(\d{1,2})(?::(\d{1,2}))?$""")
private val wordDuration =
  Regex(
    """^(?:(\d+(?:[.,]\d+)?)\s*(?:h|hr|hrs|ore|ora|hours?)\.?)?\s*(?:(\d+)\s*(?:m|min|mins|minuti|minutes?)\.?)?$""",
  )

internal fun parseMinutes(text: String): Int? {
  val clean = text.replace(spaces, " ").trim().lowercase()
  clockDuration.matchEntire(clean)?.let { match ->
    val (hours, minutes, seconds) = match.destructured
    val secondsValue = seconds.toIntOrNull() ?: 0
    if (minutes.toInt() > 59 || secondsValue > 59) return null
    return hours.toInt() * 60 + minutes.toInt() + (secondsValue / 60.0).roundToInt()
  }
  val match = wordDuration.matchEntire(clean) ?: return null
  val (hours, minutes) = match.destructured
  if (hours.isEmpty() && minutes.isEmpty()) return null
  val fromHours = ((hours.ifEmpty { "0" }.replace(',', '.').toDouble()) * 60).roundToInt()
  return fromHours + (minutes.toIntOrNull() ?: 0)
}

internal fun parseRating(text: String): Double? {
  val stars = text.count { it == '⭐' || it == '★' }
  if (stars > 0 && text.none { it.isDigit() }) return stars + if ('½' in text) 0.5 else 0.0
  val number = text.trim().replace(ratingScale, "").replace(',', '.').toDoubleOrNull()
  return number?.takeIf { it in 0.0..MAX_RATING }
}
