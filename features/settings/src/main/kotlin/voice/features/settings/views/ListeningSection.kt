@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package voice.features.settings.views

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import java.text.NumberFormat
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import voice.core.playback.BookProgressDecimalsStore
import voice.core.strings.R as StringsR

private val SEEK_TIME_PRESETS = listOf(10, 15, 20, 30, 60).map { it.seconds }
private val LONG_SEEK_TIME_PRESETS = listOf(15.seconds, 30.seconds, 1.minutes, 2.minutes)
private val AUTO_REWIND_PRESETS = listOf(0, 2, 5, 10, 20).map { it.seconds }

@Composable
internal fun ListeningSection(
  seekTime: Duration,
  autoRewind: Duration,
  onSeekTimeChange: (Duration) -> Unit,
  longSeekTime: Duration,
  onLongSeekTimeChange: (Duration) -> Unit,
  onAutoRewindChange: (Duration) -> Unit,
  lockScreenSlider: Boolean,
  onLockScreenSliderToggle: () -> Unit,
  chapterRemainingAtSpeed: Boolean,
  onChapterRemainingAtSpeedToggle: () -> Unit,
  bookProgressDecimals: Int,
  onBookProgressDecimalsChange: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  SettingsIsland(
    modifier = modifier,
    title = stringResource(StringsR.string.settings_listening_title),
  ) {
    SecondsSetting(
      title = stringResource(StringsR.string.settings_playback_seek_time_title),
      summary = stringResource(StringsR.string.settings_playback_seek_time_summary),
      value = seekTime,
      presets = SEEK_TIME_PRESETS,
      onValueChange = onSeekTimeChange,
    )
    LongSeekTimeSetting(
      value = longSeekTime,
      onValueChange = onLongSeekTimeChange,
    )
    SecondsSetting(
      title = stringResource(StringsR.string.settings_playback_auto_rewind_title),
      summary = stringResource(StringsR.string.settings_playback_auto_rewind_summary),
      value = autoRewind,
      presets = AUTO_REWIND_PRESETS,
      onValueChange = onAutoRewindChange,
    )
    BookProgressDecimalsSetting(
      value = bookProgressDecimals,
      onValueChange = onBookProgressDecimalsChange,
    )
    IslandSwitchRow(
      title = stringResource(StringsR.string.settings_playback_lock_screen_slider_title),
      checked = lockScreenSlider,
      onCheckedChange = { onLockScreenSliderToggle() },
      summary = {
        Text(stringResource(StringsR.string.settings_playback_lock_screen_slider_summary))
      },
    )
    IslandSwitchRow(
      title = stringResource(StringsR.string.settings_playback_chapter_remaining_at_speed_title),
      checked = chapterRemainingAtSpeed,
      onCheckedChange = { onChapterRemainingAtSpeedToggle() },
      summary = {
        Text(stringResource(StringsR.string.settings_playback_chapter_remaining_at_speed_summary))
      },
    )
  }
}

/** 17%, 17.2% or 17.23% on the playback screen, in the decimal style of the language. */
@Composable
private fun BookProgressDecimalsSetting(
  value: Int,
  onValueChange: (Int) -> Unit,
) {
  val options = remember {
    BookProgressDecimalsStore.RANGE.map { decimals ->
      NumberFormat.getPercentInstance()
        .apply {
          minimumFractionDigits = decimals
          maximumFractionDigits = decimals
        }
        .format(EXAMPLE_PROGRESS)
    }
  }
  IslandDropdownRow(
    title = stringResource(StringsR.string.settings_playback_book_progress_decimals_title),
    options = options,
    selectedIndex = value - BookProgressDecimalsStore.RANGE.first,
    onSelect = { onValueChange(BookProgressDecimalsStore.RANGE.first + it) },
  )
}

private const val EXAMPLE_PROGRESS = 0.1723

@Composable
private fun SecondsSetting(
  title: String,
  summary: String,
  value: Duration,
  presets: List<Duration>,
  onValueChange: (Duration) -> Unit,
) {
  DurationSetting(title, summary, value, presets, onValueChange) { secondsText(it) }
}

@Composable
private fun LongSeekTimeSetting(
  value: Duration,
  onValueChange: (Duration) -> Unit,
) {
  DurationSetting(
    title = stringResource(StringsR.string.settings_playback_long_seek_time_title),
    summary = stringResource(StringsR.string.settings_playback_long_seek_time_summary),
    value = value,
    presets = LONG_SEEK_TIME_PRESETS,
    onValueChange = onValueChange,
  ) { preset ->
    val minutes = preset.inWholeMinutes.toInt()
    if (minutes == 0) secondsText(preset)
    else pluralStringResource(StringsR.plurals.duration_minutes, minutes, minutes)
  }
}

@Composable
private fun DurationSetting(
  title: String,
  summary: String,
  value: Duration,
  presets: List<Duration>,
  onValueChange: (Duration) -> Unit,
  label: @Composable (Duration) -> String,
) {
  // a value from before the presets still shows, as the last option
  val options = if (value in presets) presets else presets + value
  IslandDropdownRow(
    title = title,
    options = options.map { label(it) },
    selectedIndex = options.indexOf(value),
    onSelect = { onValueChange(options[it]) },
    summary = { Text(summary) },
  )
}

@Composable
private fun secondsText(value: Duration): String {
  val seconds = value.inWholeSeconds.toInt()
  return if (seconds == 0) {
    stringResource(StringsR.string.settings_playback_auto_rewind_off)
  } else {
    pluralStringResource(StringsR.plurals.duration_seconds, seconds, seconds)
  }
}
