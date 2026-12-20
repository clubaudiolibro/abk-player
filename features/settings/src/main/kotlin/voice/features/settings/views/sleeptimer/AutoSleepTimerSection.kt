@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package voice.features.settings.views.sleeptimer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import java.time.LocalTime
import voice.core.strings.R as StringsR
import voice.core.ui.R as UiR
import voice.core.ui.VoiceTheme
import voice.features.settings.SettingsViewState
import voice.features.settings.views.IslandSwitchRow
import voice.features.settings.views.IslandValueRow
import voice.features.settings.views.TimePickerDialog

@Composable
internal fun AutoSleepTimerSection(
  viewState: SettingsViewState.AutoSleepTimerViewState,
  onEnabledChange: (Boolean) -> Unit,
  onStartChange: (LocalTime) -> Unit,
  onEndChange: (LocalTime) -> Unit,
  modifier: Modifier = Modifier,
) {
  val on = viewState.enabled
  val timeFormatter = rememberLocalTimeFormatter()
  Column(modifier.fillMaxWidth()) {
    IslandSwitchRow(
      title = stringResource(StringsR.string.settings_auto_sleep_timer_title),
      checked = on,
      onCheckedChange = onEnabledChange,
      summary = {
        Text(
          stringResource(
            StringsR.string.settings_auto_sleep_timer_summary,
            timeFormatter.format(viewState.startTime),
            timeFormatter.format(viewState.endTime),
          ),
        )
      },
    )
    AnimatedVisibility(visible = on) {
      Column {
        TimeRow(
          label = stringResource(StringsR.string.settings_auto_sleep_timer_start_label),
          time = viewState.startTime,
          onTimeChange = onStartChange,
        )
        TimeRow(
          label = stringResource(StringsR.string.settings_auto_sleep_timer_end_label),
          time = viewState.endTime,
          onTimeChange = onEndChange,
        )
        ShakeHint()
      }
    }
  }
}

@Composable
private fun TimeRow(
  label: String,
  time: LocalTime,
  onTimeChange: (LocalTime) -> Unit,
) {
  var showTimePicker by remember { mutableStateOf(false) }
  val timeFormatter = rememberLocalTimeFormatter()
  IslandValueRow(
    title = label,
    value = timeFormatter.format(time),
    onClick = { showTimePicker = true },
  )
  if (showTimePicker) {
    TimePickerDialog(
      initialHour = time.hour,
      initialMinute = time.minute,
      onConfirm = { timePickerState ->
        onTimeChange(LocalTime.of(timePickerState.hour, timePickerState.minute))
        showTimePicker = false
      },
      onDismiss = { showTimePicker = false },
    )
  }
}

/** Restarting the timer by shaking the phone is easy to miss, so it's pointed out here. */
@Composable
private fun ShakeHint() {
  Row(
    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      modifier = Modifier.size(18.dp),
      painter = painterResource(UiR.drawable.ic_vibration),
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      contentDescription = null,
    )
    Text(
      text = stringResource(StringsR.string.sleep_timer_dialog_shake_hint),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
@Preview
private fun AutoSleepTimerSectionPreview() {
  VoiceTheme {
    AutoSleepTimerSection(
      viewState = SettingsViewState.AutoSleepTimerViewState.preview().copy(enabled = true),
      onEnabledChange = {},
      onStartChange = {},
      onEndChange = {},
    )
  }
}
