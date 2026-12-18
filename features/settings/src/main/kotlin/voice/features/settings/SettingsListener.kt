package voice.features.settings

import java.time.LocalTime
import kotlin.time.Duration
import voice.core.playback.PlayerToolbarAction
import voice.core.ui.AmbientStyle
import voice.core.ui.ThemeColorScheme
import voice.core.ui.ThemeMode

interface SettingsListener {
  fun close()

  fun setThemeMode(themeMode: ThemeMode)

  fun setThemeColorScheme(themeColorScheme: ThemeColorScheme)

  fun togglePureBlack()

  fun toggleCoverColors()

  fun toggleAmbientCoverColors()

  fun setAmbientStyle(style: AmbientStyle)

  fun setUseGrid(useGrid: Boolean)

  fun seekAmountChanged(amount: Duration)

  fun longSeekAmountChanged(amount: Duration)

  fun autoRewindAmountChanged(amount: Duration)

  fun toggleLockScreenSlider()

  fun toggleChapterRemainingAtSpeed()

  fun setBookProgressDecimals(decimals: Int)

  fun toggleToolbarAction(action: PlayerToolbarAction)

  fun reorderToolbarActions(order: List<PlayerToolbarAction>)

  fun getSupport()

  fun suggestIdea()

  fun openBugReport()

  fun openFaq()

  fun openSupportVoice()

  fun setAutoSleepTimer(checked: Boolean)

  fun setAutoSleepTimerStart(time: LocalTime)

  fun setAutoSleepTimerEnd(time: LocalTime)

  fun toggleAnalytics()

  fun openFolderPicker()

  fun openAudiobookshelf()

  fun onAppVersionClick()

  fun openDeveloperMenu()

  companion object {
    fun noop() =
      object : SettingsListener {
        override fun close() {}

        override fun setThemeMode(themeMode: ThemeMode) {}

        override fun setThemeColorScheme(themeColorScheme: ThemeColorScheme) {}

        override fun togglePureBlack() {}

        override fun toggleCoverColors() {}

        override fun toggleAmbientCoverColors() {}

        override fun setAmbientStyle(style: AmbientStyle) {}

        override fun setUseGrid(useGrid: Boolean) {}

        override fun seekAmountChanged(amount: Duration) {}

        override fun longSeekAmountChanged(amount: Duration) {}

        override fun autoRewindAmountChanged(amount: Duration) {}

        override fun toggleLockScreenSlider() {}

        override fun toggleChapterRemainingAtSpeed() {}

        override fun setBookProgressDecimals(decimals: Int) {}

        override fun toggleToolbarAction(action: PlayerToolbarAction) {}

        override fun reorderToolbarActions(order: List<PlayerToolbarAction>) {}

        override fun getSupport() {}

        override fun suggestIdea() {}

        override fun openBugReport() {}

        override fun openFaq() {}

        override fun openSupportVoice() {}

        override fun setAutoSleepTimer(checked: Boolean) {}

        override fun setAutoSleepTimerStart(time: LocalTime) {}

        override fun setAutoSleepTimerEnd(time: LocalTime) {}

        override fun toggleAnalytics() {}

        override fun openFolderPicker() {}

        override fun openAudiobookshelf() {}

        override fun onAppVersionClick() {}

        override fun openDeveloperMenu() {}
      }
  }
}
