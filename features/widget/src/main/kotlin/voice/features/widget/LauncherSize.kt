package voice.features.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.appwidget.LocalAppWidgetOptions

/**
 * Nova and Microsoft Launcher report widgets taller than they lay them out. Then none of the sizes
 * fits, and Android shows the one with the smallest area, often the landscape one in portrait. So
 * on these every size is laid out for the current orientation, a bit shorter than they report, so
 * nothing gets cut off.
 */
@Composable
internal fun ProvideLauncherSize(content: @Composable () -> Unit) {
  val context = LocalContext.current
  val homePackage = remember { homePackage(context) }
  val size =
    launcherSize(
      LocalAppWidgetOptions.current,
      context.resources.configuration.orientation,
      homePackage,
    )
  if (size == null) {
    content()
  } else {
    CompositionLocalProvider(LocalSize provides size, content = content)
  }
}

private fun homePackage(context: Context): String? {
  val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
  return context.packageManager
    .resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
    ?.activityInfo
    ?.packageName
}

internal fun launcherSize(
  options: Bundle,
  orientation: Int,
  homePackage: String?,
): DpSize? {
  // before Android 12, Android itself shows the layout for the orientation
  if (Build.VERSION.SDK_INT < 31) return null
  val heightFactor =
    when {
      options.keySet().any { it.startsWith(NOVA_OPTION_PREFIX) } -> NOVA_HEIGHT_FACTOR
      homePackage == MICROSOFT_LAUNCHER -> MICROSOFT_HEIGHT_FACTOR
      else -> return null
    }
  val landscape = orientation == Configuration.ORIENTATION_LANDSCAPE
  val width =
    options.getInt(
      if (landscape) AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH
      else AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,
    )
  val height =
    options.getInt(
      if (landscape) AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT
      else AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT,
    )
  if (width <= 0 || height <= 0) return null
  return DpSize(width.dp, height.dp * heightFactor)
}

private const val NOVA_OPTION_PREFIX = "com.teslacoilsw.launcher."

// measured 12 to 21% too tall
private const val NOVA_HEIGHT_FACTOR = 0.8F

private const val MICROSOFT_LAUNCHER = "com.microsoft.launcher"

// measured 15% too tall on a widget of one row
private const val MICROSOFT_HEIGHT_FACTOR = 0.84F
