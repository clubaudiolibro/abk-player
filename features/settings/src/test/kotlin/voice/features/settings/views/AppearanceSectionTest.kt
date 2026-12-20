package voice.features.settings.views

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlin.test.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import voice.core.ui.AmbientStyle
import voice.core.ui.ThemeColorScheme
import voice.core.ui.ThemeMode
import voice.core.ui.VoiceTheme

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w1400dp-h1400dp")
class AppearanceSectionTest {

  @get:Rule val compose = createComposeRule()

  @Test
  fun `the color scheme row, tap it, pick dynamic color, dynamic color is chosen`() {
    var chosen: ThemeColorScheme? = null
    compose.setContent {
      VoiceTheme {
        AppearanceSection(
          themeMode = ThemeMode.FollowSystem,
          themeColorScheme = ThemeColorScheme.VoiceBlue,
          coverColors = false,
          ambientCoverColors = true,
          ambientStyle = AmbientStyle.Wave,
          dynamicColorAvailable = true,
          onThemeModeSelect = {},
          onThemeColorSchemeSelect = { chosen = it },
          onCoverColorsToggle = {},
          onAmbientCoverColorsToggle = {},
          onAmbientStyleSelect = {},
        )
      }
    }

    compose.onNodeWithText("ABK Player").performClick()
    compose.onNodeWithText("Dynamic color").performClick()

    assertEquals(expected = ThemeColorScheme.Dynamic, actual = chosen)
  }
}
