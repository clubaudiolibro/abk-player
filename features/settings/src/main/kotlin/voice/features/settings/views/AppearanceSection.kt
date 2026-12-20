@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package voice.features.settings.views

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import voice.core.strings.R as StringsR
import voice.core.ui.AmbientStyle
import voice.core.ui.ThemeColorScheme
import voice.core.ui.ThemeMode

@Composable
internal fun AppearanceSection(
  themeMode: ThemeMode,
  themeColorScheme: ThemeColorScheme,
  coverColors: Boolean,
  ambientCoverColors: Boolean,
  ambientStyle: AmbientStyle,
  dynamicColorAvailable: Boolean,
  onThemeModeSelect: (ThemeMode) -> Unit,
  onThemeColorSchemeSelect: (ThemeColorScheme) -> Unit,
  onCoverColorsToggle: () -> Unit,
  onAmbientCoverColorsToggle: () -> Unit,
  onAmbientStyleSelect: (AmbientStyle) -> Unit,
  modifier: Modifier = Modifier,
) {
  SettingsIsland(
    modifier = modifier,
    title = stringResource(StringsR.string.settings_appearance_title),
  ) {
    IslandDropdownRow(
      title = stringResource(StringsR.string.settings_appearance_theme_title),
      options = ThemeMode.entries.map { it.label() },
      selectedIndex = ThemeMode.entries.indexOf(themeMode),
      onSelect = { onThemeModeSelect(ThemeMode.entries[it]) },
    )
    if (dynamicColorAvailable) {
      val schemes = listOf(ThemeColorScheme.VoiceBlue, ThemeColorScheme.Dynamic)
      IslandDropdownRow(
        title = stringResource(StringsR.string.settings_appearance_color_scheme_title),
        options = schemes.map { it.label() },
        selectedIndex = schemes.indexOf(themeColorScheme).coerceAtLeast(0),
        onSelect = { onThemeColorSchemeSelect(schemes[it]) },
      )
    }
    IslandSwitchRow(
      title = stringResource(StringsR.string.settings_appearance_cover_colors_title),
      checked = coverColors,
      onCheckedChange = { onCoverColorsToggle() },
      summary = {
        Text(stringResource(StringsR.string.settings_appearance_cover_colors_summary))
      },
    )
    IslandSwitchRow(
      title = stringResource(StringsR.string.settings_appearance_ambient_cover_colors_title),
      checked = ambientCoverColors,
      onCheckedChange = { onAmbientCoverColorsToggle() },
      summary = {
        Text(stringResource(StringsR.string.settings_appearance_ambient_cover_colors_summary))
      },
    )
    IslandDropdownRow(
      title = stringResource(StringsR.string.settings_appearance_ambient_style_title),
      options = AmbientStyle.entries.map { it.label() },
      selectedIndex = AmbientStyle.entries.indexOf(ambientStyle),
      onSelect = { onAmbientStyleSelect(AmbientStyle.entries[it]) },
    )
  }
}

@Composable
private fun AmbientStyle.label(): String =
  stringResource(
    when (this) {
      AmbientStyle.Wave -> StringsR.string.settings_appearance_ambient_style_wave
      AmbientStyle.Nebula -> StringsR.string.settings_appearance_ambient_style_nebula
    },
  )

@Composable
private fun ThemeMode.label(): String {
  return when (this) {
    ThemeMode.FollowSystem ->
      stringResource(StringsR.string.settings_appearance_theme_follow_system)
    ThemeMode.Light -> stringResource(StringsR.string.settings_appearance_theme_light)
    ThemeMode.Dark -> stringResource(StringsR.string.settings_appearance_theme_dark)
  }
}

@Composable
private fun ThemeColorScheme.label(): String {
  return stringResource(
    when (this) {
      ThemeColorScheme.Dynamic -> StringsR.string.settings_appearance_color_scheme_dynamic
      else -> StringsR.string.settings_appearance_color_scheme_voice_blue
    },
  )
}
