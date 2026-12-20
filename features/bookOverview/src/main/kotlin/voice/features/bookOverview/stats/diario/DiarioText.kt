package voice.features.bookOverview.stats.diario

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.time.Month
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale
import kotlin.time.Duration.Companion.minutes
import voice.features.bookOverview.R
import voice.features.bookOverview.stats.listenedText

@Composable internal fun locale(): Locale = LocalConfiguration.current.locales[0]

@Composable
internal fun booksText(count: Int): String {
  val locale = locale()
  val number = remember(count, locale) { NumberFormat.getIntegerInstance(locale).format(count) }
  return pluralStringResource(R.plurals.diario_books, count, number)
}

@Composable internal fun hoursText(minutes: Long): String = listenedText(minutes.minutes)

@Composable
internal fun numberText(
  value: Double,
  pattern: String = "0.#",
): String {
  val locale = locale()
  return remember(value, pattern, locale) {
    DecimalFormat(pattern, DecimalFormatSymbols.getInstance(locale)).format(value)
  }
}

@Composable
internal fun groupText(group: DiarioGroup): String {
  val average = group.average
  val parts = buildList {
    add(booksText(group.count))
    if (group.minutes > 0) add(hoursText(group.minutes))
    if (average != null) {
      add(
        pluralStringResource(
          R.plurals.diario_average,
          group.ratings,
          numberText(average, "0.##"),
          group.ratings,
        ),
      )
    }
  }
  return parts.joinToString(" · ")
}

@Composable
internal fun metricText(
  group: DiarioGroup,
  metric: DiarioMetric,
): String =
  when (metric) {
    DiarioMetric.Books -> booksText(group.count)
    DiarioMetric.Hours -> hoursText(group.minutes)
    DiarioMetric.Rating ->
      group.average?.let { numberText(it, "0.##") } ?: stringResource(R.string.diario_not_given)
  }

@Composable
internal fun metricLabel(metric: DiarioMetric): String =
  stringResource(
    when (metric) {
      DiarioMetric.Books -> R.string.diario_metric_books
      DiarioMetric.Hours -> R.string.diario_metric_hours
      DiarioMetric.Rating -> R.string.diario_metric_rating
    },
  )

@Composable
internal fun statusLabel(status: DiarioStatus): String =
  stringResource(
    when (status) {
      DiarioStatus.Listened -> R.string.diario_status_listened
      DiarioStatus.Listening -> R.string.diario_status_listening
      DiarioStatus.Possible -> R.string.diario_status_possible
      DiarioStatus.Discarded -> R.string.diario_status_discarded
    },
  )

@Composable
internal fun sliceLabel(
  group: DiarioGroup,
  missing: Int,
): String = group.status?.let { statusLabel(it) } ?: group.label ?: stringResource(missing)

// years read as '19 when the bars get narrow
internal fun yearLabels(
  years: List<Int>,
  short: Boolean,
): List<String> = years.map { if (short) "’" + (it % 100).toString().padStart(2, '0') else "$it" }

@Composable
internal fun monthLabels(): List<String> {
  val locale = locale()
  return remember(locale) {
    Month.entries.map { it.getDisplayName(TextStyle.NARROW_STANDALONE, locale) }
  }
}

@Composable
internal fun monthYearText(
  month: Month,
  year: Int,
): String {
  val locale = locale()
  return remember(month, year, locale) {
    month.getDisplayName(TextStyle.FULL_STANDALONE, locale) + " $year"
  }
}

@Composable
internal fun copiedText(copiedAt: String): String? {
  val locale = locale()
  return remember(copiedAt, locale) {
    try {
      OffsetDateTime.parse(copiedAt)
        .atZoneSameInstant(ZoneId.systemDefault())
        .format(
          DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
            .withLocale(locale),
        )
    } catch (_: DateTimeParseException) {
      null
    }
  }
}
