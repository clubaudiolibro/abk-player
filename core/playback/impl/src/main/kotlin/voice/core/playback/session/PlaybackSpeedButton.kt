package voice.core.playback.session

import android.content.Context
import android.os.Bundle
import androidx.media3.common.Player
import androidx.media3.session.CommandButton
import androidx.media3.session.SessionCommand
import java.text.DecimalFormat
import kotlin.math.abs
import voice.core.playback.impl.R
import voice.core.strings.R as StringsR

internal object PlaybackSpeedButton {

  // Android Auto shows no speed controls of its own, so a button steps through these speeds.
  private val speeds =
    listOf(
      1.0F to R.drawable.ic_speed_1_0,
      1.1F to R.drawable.ic_speed_1_1,
      1.25F to R.drawable.ic_speed_1_25,
      1.5F to R.drawable.ic_speed_1_5,
      1.75F to R.drawable.ic_speed_1_75,
      2.0F to R.drawable.ic_speed_2_0,
    )

  val command = SessionCommand("voiceCycleSpeed", Bundle.EMPTY)

  fun next(current: Float): Float =
    speeds.firstOrNull { (speed, _) -> speed > current + 0.01F }?.first ?: speeds.first().first

  fun button(
    context: Context,
    speed: Float,
  ): CommandButton {
    val icon = speeds.firstOrNull { (preset, _) -> abs(preset - speed) < 0.01F }?.second
    val name =
      "${context.getString(StringsR.string.playback_speed_title)} " +
        "${DecimalFormat("0.0#").format(speed)}×"
    return CommandButton.Builder(
        if (icon == null) CommandButton.ICON_PLAYBACK_SPEED else CommandButton.ICON_UNDEFINED,
      )
      .apply { if (icon != null) setCustomIconResId(icon) }
      .setDisplayName(name)
      .setSessionCommand(command)
      .setSlots(CommandButton.SLOT_OVERFLOW)
      .build()
  }

  fun mediaButtonPreferences(
    context: Context,
    speed: Float,
  ): List<CommandButton> =
    listOf(
      CommandButton.Builder(CommandButton.ICON_SKIP_BACK)
        .setDisplayName(context.getString(StringsR.string.playback_action_rewind))
        .setPlayerCommand(Player.COMMAND_SEEK_BACK)
        .setSlots(CommandButton.SLOT_BACK)
        .build(),
      CommandButton.Builder(CommandButton.ICON_SKIP_FORWARD)
        .setDisplayName(context.getString(StringsR.string.playback_action_fast_forward))
        .setPlayerCommand(Player.COMMAND_SEEK_FORWARD)
        .setSlots(CommandButton.SLOT_FORWARD)
        .build(),
      button(context, speed),
    )
}
