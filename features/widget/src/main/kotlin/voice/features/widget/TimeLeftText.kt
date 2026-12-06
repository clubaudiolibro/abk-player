package voice.features.widget

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.SystemClock
import android.text.format.DateUtils
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.TextUnit
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import kotlin.time.Clock

/**
 * Only the time left in the book, as H:MM:SS or MM:SS. While playing a chronometer counts it down,
 * so it moves every second without updating the widget.
 */
@Composable
internal fun TimeLeftText(
  timeLeft: TimeLeft,
  fontSize: TextUnit,
  color: ColorProvider,
  modifier: GlanceModifier = GlanceModifier,
  bold: Boolean = false,
) {
  when (timeLeft) {
    is TimeLeft.Paused ->
      Text(
        text = DateUtils.formatElapsedTime(timeLeft.left.inWholeSeconds),
        modifier = modifier,
        style =
          TextStyle(
            color = color,
            fontSize = fontSize,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
          ),
        maxLines = 1,
      )
    is TimeLeft.Counting -> {
      val context = LocalContext.current
      AndroidRemoteViews(
        remoteViews = countdown(context, timeLeft, fontSize, color, bold),
        modifier = modifier,
      )
    }
  }
}

private fun countdown(
  context: Context,
  timeLeft: TimeLeft.Counting,
  fontSize: TextUnit,
  color: ColorProvider,
  bold: Boolean,
): RemoteViews {
  val layout = if (bold) R.layout.widget_time_left_bold else R.layout.widget_time_left
  val id = R.id.widget_time_left
  val left = timeLeft.endsAt - Clock.System.now()
  return RemoteViews(context.packageName, layout).apply {
    setChronometer(id, SystemClock.elapsedRealtime() + left.inWholeMilliseconds, null, true)
    setChronometerCountDown(id, true)
    setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, fontSize.value)
    if (Build.VERSION.SDK_INT >= 31) {
      // the launcher switches between light and dark without updating the widget
      setColorInt(
        id,
        "setTextColor",
        color.getColor(context.inNightMode(false)).toArgb(),
        color.getColor(context.inNightMode(true)).toArgb(),
      )
    } else {
      setTextColor(id, color.getColor(context).toArgb())
    }
  }
}

private fun Context.inNightMode(night: Boolean): Context {
  val configuration = Configuration(resources.configuration)
  configuration.uiMode =
    (configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
      if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
  return createConfigurationContext(configuration)
}
