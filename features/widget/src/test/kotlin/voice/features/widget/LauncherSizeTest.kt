package voice.features.widget

import android.appwidget.AppWidgetManager
import android.content.res.Configuration
import android.os.Bundle
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LauncherSizeTest {

  @Test
  fun `on nova portrait lays out for the portrait size a bit shorter`() {
    val size = launcherSize(options(nova = true), Configuration.ORIENTATION_PORTRAIT, PIXEL)

    assertEquals(DpSize(313.dp, 236.dp * 0.8F), size)
  }

  @Test
  fun `on nova landscape lays out for the landscape size a bit shorter`() {
    val size = launcherSize(options(nova = true), Configuration.ORIENTATION_LANDSCAPE, PIXEL)

    assertEquals(DpSize(538.dp, 118.dp * 0.8F), size)
  }

  @Test
  fun `on microsoft launcher lays out a bit shorter`() {
    val size =
      launcherSize(
        options(nova = false),
        Configuration.ORIENTATION_PORTRAIT,
        "com.microsoft.launcher",
      )

    assertEquals(DpSize(313.dp, 236.dp * 0.84F), size)
  }

  @Test
  fun `other launchers keep the sizes they report`() {
    assertNull(launcherSize(options(nova = false), Configuration.ORIENTATION_PORTRAIT, PIXEL))
  }

  private fun options(nova: Boolean) =
    Bundle().apply {
      putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 313)
      putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 538)
      putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 118)
      putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 236)
      if (nova) {
        putInt("com.teslacoilsw.launcher.appWidgetCornerRadius", 16)
      }
    }

  private companion object {
    const val PIXEL = "com.google.android.apps.nexuslauncher"
  }
}
