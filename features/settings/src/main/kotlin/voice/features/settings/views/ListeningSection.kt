@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package voice.features.settings.views

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import voice.core.playback.BookProgressDecimalsStore
import voice.core.strings.R as StringsR
import voice.core.ui.R as UiR
import voice.core.ui.ShapedIcon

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
    containerColor = MaterialTheme.colorScheme.secondaryContainer,
  ) {
    SecondsSetting(
      title = stringResource(StringsR.string.settings_playback_seek_time_title),
      summary = stringResource(StringsR.string.settings_playback_seek_time_summary),
      value = seekTime,
      presets = SEEK_TIME_PRESETS,
      onValueChange = onSeekTimeChange,
    )
    Spacer(Modifier.height(SettingGap))
    LongSeekTimeSetting(
      value = longSeekTime,
      onValueChange = onLongSeekTimeChange,
    )
    Spacer(Modifier.height(SettingGap))
    SecondsSetting(
      title = stringResource(StringsR.string.settings_playback_auto_rewind_title),
      summary = stringResource(StringsR.string.settings_playback_auto_rewind_summary),
      value = autoRewind,
      presets = AUTO_REWIND_PRESETS,
      onValueChange = onAutoRewindChange,
    )
    Spacer(Modifier.height(SettingGap))
    BookProgressDecimalsSetting(
      value = bookProgressDecimals,
      onValueChange = onBookProgressDecimalsChange,
    )
    Spacer(Modifier.height(8.dp))
    IslandSwitchRow(
      title = stringResource(StringsR.string.settings_playback_lock_screen_slider_title),
      checked = lockScreenSlider,
      onCheckedChange = { onLockScreenSliderToggle() },
      leading = {
        ShapedIcon(
          icon = UiR.drawable.ic_touch_app,
          shape = MaterialShapes.Cookie4Sided,
          containerColor = MaterialTheme.colorScheme.secondary,
          contentColor = MaterialTheme.colorScheme.onSecondary,
          size = IslandIconSize,
        )
      },
      summary = {
        Text(stringResource(StringsR.string.settings_playback_lock_screen_slider_summary))
      },
    )
    IslandSwitchRow(
      title = stringResource(StringsR.string.settings_playback_chapter_remaining_at_speed_title),
      checked = chapterRemainingAtSpeed,
      onCheckedChange = { onChapterRemainingAtSpeedToggle() },
      leading = {
        ShapedIcon(
          icon = UiR.drawable.ic_speed,
          shape = MaterialShapes.Cookie9Sided,
          containerColor = MaterialTheme.colorScheme.secondary,
          contentColor = MaterialTheme.colorScheme.onSecondary,
          size = IslandIconSize,
        )
      },
      summary = {
        Text(stringResource(StringsR.string.settings_playback_chapter_remaining_at_speed_summary))
      },
    )
  }
}

private val SettingGap = 16.dp

@Composable
private fun SettingHeader(
  title: String,
  summary: String?,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier) {
    Text(
      modifier = Modifier.semantics { heading() },
      text = title,
      style = MaterialTheme.typography.titleMedium,
    )
    if (summary != null) {
      Text(
        text = summary,
        style = MaterialTheme.typography.bodySmall,
        color = LocalContentColor.current.copy(alpha = 0.8F),
      )
    }
  }
}

/** 17%, 17.2% or 17.23% on the playback screen, in the decimal style of the language. */
@Composable
private fun BookProgressDecimalsSetting(
  value: Int,
  onValueChange: (Int) -> Unit,
) {
  Column {
    SettingHeader(
      modifier = Modifier.padding(horizontal = IslandContentPadding),
      title = stringResource(StringsR.string.settings_playback_book_progress_decimals_title),
      summary = null,
    )
    Spacer(Modifier.height(8.dp))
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
    IslandChoices(
      options = options,
      selectedIndex = value - BookProgressDecimalsStore.RANGE.first,
      onSelect = { onValueChange(BookProgressDecimalsStore.RANGE.first + it) },
    )
  }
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
  Column {
    SettingHeader(
      modifier = Modifier.padding(horizontal = IslandContentPadding),
      title = title,
      summary = summary,
    )
    Spacer(Modifier.height(8.dp))
    SecondsPresets(
      value = value,
      presets = presets,
      onValueChange = onValueChange,
    )
  }
}

@Composable
private fun LongSeekTimeSetting(
  value: Duration,
  onValueChange: (Duration) -> Unit,
) {
  Column {
    SettingHeader(
      modifier = Modifier.padding(horizontal = IslandContentPadding),
      title = stringResource(StringsR.string.settings_playback_long_seek_time_title),
      summary = stringResource(StringsR.string.settings_playback_long_seek_time_summary),
    )
    Spacer(Modifier.height(8.dp))
    val minutesShort = stringResource(StringsR.string.sleep_timer_dialog_minutes_short)
    Row(
      modifier =
        Modifier.fillMaxWidth().padding(horizontal = IslandContentPadding).selectableGroup(),
      horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
      LONG_SEEK_TIME_PRESETS.forEachIndexed { index, preset ->
        val minutes = preset.inWholeMinutes.toInt()
        val description =
          if (minutes == 0) secondsText(preset)
          else pluralStringResource(StringsR.plurals.duration_minutes, minutes, minutes)
        ToggleButton(
          checked = value == preset,
          onCheckedChange = { onValueChange(preset) },
          modifier =
            Modifier.weight(1F).semantics {
              role = Role.RadioButton
              contentDescription = description
            },
          shapes =
            when (index) {
              0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
              LONG_SEEK_TIME_PRESETS.lastIndex ->
                ButtonGroupDefaults.connectedTrailingButtonShapes()
              else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            },
          colors =
            ToggleButtonDefaults.colors(
              containerColor = MaterialTheme.colorScheme.surfaceBright,
              contentColor = MaterialTheme.colorScheme.onSurface,
              checkedContainerColor = MaterialTheme.colorScheme.secondary,
              checkedContentColor = MaterialTheme.colorScheme.onSecondary,
            ),
          contentPadding = PaddingValues(horizontal = 4.dp),
        ) {
          Text(
            text = if (minutes == 0) "${preset.inWholeSeconds} s" else "$minutes $minutesShort",
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            softWrap = false,
          )
        }
      }
    }
  }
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

@Composable
private fun SecondsPresets(
  value: Duration,
  presets: List<Duration>,
  onValueChange: (Duration) -> Unit,
) {
  val numberFormat = remember { NumberFormat.getIntegerInstance() }
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = IslandContentPadding).selectableGroup(),
    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
  ) {
    presets.forEachIndexed { index, preset ->
      val description = secondsText(preset)
      val labelStyle = MaterialTheme.typography.labelLarge
      // "Off" is a long word in some languages. When it doesn't fit, the number says the same.
      var wordFits by remember(description, LocalDensity.current.fontScale) { mutableStateOf(true) }
      ToggleButton(
        checked = value == preset,
        onCheckedChange = { onValueChange(preset) },
        modifier =
          Modifier.weight(1F).semantics {
            role = Role.RadioButton
            contentDescription = description
          },
        shapes =
          when (index) {
            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
            presets.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
          },
        colors =
          ToggleButtonDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceBright,
            contentColor = MaterialTheme.colorScheme.onSurface,
            checkedContainerColor = MaterialTheme.colorScheme.secondary,
            checkedContentColor = MaterialTheme.colorScheme.onSecondary,
          ),
        contentPadding = PaddingValues(horizontal = 4.dp),
      ) {
        Text(
          text =
            if (preset == Duration.ZERO && wordFits) description
            else numberFormat.format(preset.inWholeSeconds),
          style = labelStyle,
          maxLines = 1,
          softWrap = false,
          autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = labelStyle.fontSize),
          onTextLayout = { layout ->
            if (preset == Duration.ZERO && layout.hasVisualOverflow) wordFits = false
          },
        )
      }
    }
  }
}
