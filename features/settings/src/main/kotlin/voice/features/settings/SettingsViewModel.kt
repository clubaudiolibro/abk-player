package voice.features.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import dev.zacsweers.metro.Inject
import java.time.Instant
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import voice.core.analytics.api.Analytics
import voice.core.analytics.api.AnalyticsConsentStore
import voice.core.audiobookshelf.ServerAccount
import voice.core.common.AppInfoProvider
import voice.core.common.DispatcherProvider
import voice.core.common.FeedbackLinks
import voice.core.common.MainScope
import voice.core.data.folders.AudiobookFolders
import voice.core.data.supporter.SupporterStatusStore
import voice.core.documentfile.nameWithoutExtension
import voice.core.kioskmode.KioskModeDemoData
import voice.core.kioskmode.KioskModeFeatureFlag
import voice.core.playback.AutoRewindAmountStore
import voice.core.playback.BookProgressDecimalsStore
import voice.core.playback.ChapterRemainingAtSpeedStore
import voice.core.playback.HiddenToolbarActionsStore
import voice.core.playback.LockScreenSliderStore
import voice.core.playback.LongSeekTimeStore
import voice.core.playback.MAX_TOOLBAR_ACTIONS
import voice.core.playback.PlayerToolbarAction
import voice.core.playback.SeekTimeStore
import voice.core.playback.ToolbarActionOrderStore
import voice.core.playback.effectiveHiddenToolbarActions
import voice.core.playback.orderedToolbarActions
import voice.core.sleeptimer.SleepTimerPreferenceStore
import voice.core.ui.AmbientCoverColorsStore
import voice.core.ui.AmbientStyle
import voice.core.ui.AmbientStyleStore
import voice.core.ui.CoverColorsStore
import voice.core.ui.DynamicColorAvailability
import voice.core.ui.GridCount
import voice.core.ui.GridMode
import voice.core.ui.GridModeStore
import voice.core.ui.PureBlackStore
import voice.core.ui.ThemeColorScheme
import voice.core.ui.ThemeColorSchemeStore
import voice.core.ui.ThemeMode
import voice.core.ui.ThemeModeStore
import voice.navigation.Destination
import voice.navigation.Navigator
import voice.navigation.Origin

@Inject
class SettingsViewModel(
  private val themeModeStore: ThemeModeStore,
  private val themeColorSchemeStore: ThemeColorSchemeStore,
  private val pureBlackStore: PureBlackStore,
  private val coverColorsStore: CoverColorsStore,
  private val ambientCoverColorsStore: AmbientCoverColorsStore,
  private val ambientStyleStore: AmbientStyleStore,
  private val autoRewindAmountStore: AutoRewindAmountStore,
  private val seekTimeStore: SeekTimeStore,
  private val longSeekTimeStore: LongSeekTimeStore,
  private val lockScreenSliderStore: LockScreenSliderStore,
  private val chapterRemainingAtSpeedStore: ChapterRemainingAtSpeedStore,
  private val bookProgressDecimalsStore: BookProgressDecimalsStore,
  private val hiddenToolbarActionsStore: HiddenToolbarActionsStore,
  private val toolbarActionOrderStore: ToolbarActionOrderStore,
  private val navigator: Navigator,
  private val appInfoProvider: AppInfoProvider,
  private val gridModeStore: GridModeStore,
  private val sleepTimerPreferenceStore: SleepTimerPreferenceStore,
  private val analyticsConsentStore: AnalyticsConsentStore,
  private val gridCount: GridCount,
  private val kioskModeFeatureFlag: KioskModeFeatureFlag,
  private val developerMenuUnlockedStore: DeveloperMenuUnlockedStore,
  private val dynamicColorAvailability: DynamicColorAvailability,
  private val audiobookFolders: AudiobookFolders,
  private val supporterStatusStore: SupporterStatusStore,
  private val zone: () -> ZoneId,
  private val dispatcherProvider: DispatcherProvider,
  private val serverAccount: ServerAccount,
  private val analytics: Analytics,
) : SettingsListener {

  private val mainScope = MainScope(dispatcherProvider)
  internal val viewEffects: SharedFlow<SettingsViewEffect>
    field = MutableSharedFlow<SettingsViewEffect>(extraBufferCapacity = 1)
  private var appVersionTapCount = 0

  /**
   * Null until every setting is read. Placeholder values would show for a moment and then animate
   * over to the real ones, as if they had just been changed.
   */
  @Composable
  fun viewState(): SettingsViewState? {
    val themeMode = remember { themeModeStore.data }.collectAsState(initial = null).value
    val themeColorScheme = remember {
      themeColorSchemeStore.data
    }
      .collectAsState(initial = null)
      .value
    val pureBlack = remember { pureBlackStore.data }.collectAsState(initial = null).value
    val coverColors = remember { coverColorsStore.data }.collectAsState(initial = null).value
    val ambientCoverColors = remember {
      ambientCoverColorsStore.data
    }
      .collectAsState(initial = null)
      .value
    val ambientStyle = remember { ambientStyleStore.data }.collectAsState(initial = null).value
    val autoRewindAmount = remember {
      autoRewindAmountStore.data
    }
      .collectAsState(initial = null)
      .value
    val seekTime = remember { seekTimeStore.data }.collectAsState(initial = null).value
    val longSeekTime = remember { longSeekTimeStore.data }.collectAsState(initial = null).value
    val lockScreenSlider = remember {
      lockScreenSliderStore.data
    }
      .collectAsState(initial = null)
      .value
    val chapterRemainingAtSpeed = remember {
      chapterRemainingAtSpeedStore.data
    }
      .collectAsState(initial = null)
      .value
    val bookProgressDecimals = remember {
      bookProgressDecimalsStore.data
    }
      .collectAsState(initial = null)
      .value
    val hiddenToolbarActions = remember {
      hiddenToolbarActionsStore.data
    }
      .collectAsState(initial = null)
      .value
    val toolbarActionOrder = remember {
      toolbarActionOrderStore.data
    }
      .collectAsState(initial = null)
      .value
    val gridMode = remember { gridModeStore.data }.collectAsState(initial = null).value
    val autoSleepTimer = remember {
      sleepTimerPreferenceStore.data
    }
      .collectAsState(initial = null)
      .value
    val analyticsEnabled = remember {
      analyticsConsentStore.data
    }
      .collectAsState(initial = null)
      .value
    // reading the folders and their names asks other processes, so that's kept off the main thread
    val folderNames = remember {
      folderNames()
    }
      .collectAsState(initial = null, context = dispatcherProvider.io)
      .value
    val foldersWithoutAccess = remember {
      foldersWithoutAccess()
    }
      .collectAsState(initial = null, context = dispatcherProvider.io)
      .value
    val showDeveloperMenu = remember {
      developerMenuUnlockedStore.data
    }
      .collectAsState(initial = null)
      .value
    val supporterStatus = remember {
      supporterStatusStore.data
    }
      .collectAsState(initial = null)
      .value
    val audiobookshelfServer = remember {
      serverAccount.serverName.map(::AudiobookshelfServerName)
    }
      .collectAsState(initial = null)
      .value
    val dynamicColorAvailable = remember {
      dynamicColorAvailability.isSupported()
    }
    if (
      themeMode == null ||
        themeColorScheme == null ||
        pureBlack == null ||
        coverColors == null ||
        ambientCoverColors == null ||
        ambientStyle == null ||
        autoRewindAmount == null ||
        seekTime == null ||
        longSeekTime == null ||
        lockScreenSlider == null ||
        chapterRemainingAtSpeed == null ||
        bookProgressDecimals == null ||
        hiddenToolbarActions == null ||
        toolbarActionOrder == null ||
        gridMode == null ||
        autoSleepTimer == null ||
        analyticsEnabled == null ||
        folderNames == null ||
        foldersWithoutAccess == null ||
        showDeveloperMenu == null ||
        supporterStatus == null ||
        audiobookshelfServer == null
    ) {
      return null
    }
    return SettingsViewState(
      themeMode = themeMode,
      themeColorScheme = themeColorScheme,
      pureBlack = pureBlack,
      coverColors = coverColors,
      ambientCoverColors = ambientCoverColors,
      ambientStyle = ambientStyle,
      dynamicColorAvailable = dynamicColorAvailable,
      seekTime = seekTime,
      longSeekTime = longSeekTime,
      autoRewind = autoRewindAmount,
      lockScreenSlider = lockScreenSlider,
      chapterRemainingAtSpeed = chapterRemainingAtSpeed,
      bookProgressDecimals = bookProgressDecimals,
      hiddenToolbarActions =
        effectiveHiddenToolbarActions(toolbarActionOrder, hiddenToolbarActions),
      toolbarActions = orderedToolbarActions(toolbarActionOrder),
      appVersion = appInfoProvider.versionName,
      useGrid =
        when (gridMode) {
          GridMode.LIST -> false
          GridMode.GRID -> true
          GridMode.FOLLOW_DEVICE -> gridCount.useGridAsDefault()
        },
      autoSleepTimer =
        SettingsViewState.AutoSleepTimerViewState(
          enabled = autoSleepTimer.autoSleepTimerEnabled,
          startTime = autoSleepTimer.autoSleepStartTime,
          endTime = autoSleepTimer.autoSleepEndTime,
        ),
      analyticsEnabled = analyticsEnabled,
      showAnalyticSetting = appInfoProvider.analyticsIncluded,
      showDeveloperMenu = showDeveloperMenu,
      supporterBadge = supporterStatus.badge,
      supporterSince =
        supporterStatus.supporterSince?.let {
          YearMonth.from(Instant.ofEpochMilli(it).atZone(zone()))
        },
      folderNames = folderNames,
      foldersWithoutAccess = foldersWithoutAccess,
      audiobookshelfServer = audiobookshelfServer.name,
    )
  }

  /** Tells a server that is still loading apart from no server at all. */
  private data class AudiobookshelfServerName(val name: String?)

  private fun folderNames(): Flow<List<String>> {
    if (kioskModeFeatureFlag.get()) {
      return flowOf(KioskModeDemoData.folderNames)
    }
    return audiobookFolders.all().map { folders ->
      folders.values
        .flatten()
        .map { it.documentFile.nameWithoutExtension() }
        .sortedWith(String.CASE_INSENSITIVE_ORDER)
    }
  }

  private fun foldersWithoutAccess(): Flow<Boolean> {
    if (kioskModeFeatureFlag.get()) {
      return flowOf(false)
    }
    return audiobookFolders.withoutAccess().map { folders ->
      folders.values.any { it.isNotEmpty() }
    }
  }

  override fun close() {
    navigator.goBack()
  }

  override fun setThemeMode(themeMode: ThemeMode) {
    mainScope.launch {
      themeModeStore.updateData { themeMode }
    }
  }

  override fun setThemeColorScheme(themeColorScheme: ThemeColorScheme) {
    mainScope.launch {
      themeColorSchemeStore.updateData { themeColorScheme }
    }
  }

  override fun togglePureBlack() {
    mainScope.launch {
      pureBlackStore.updateData { !it }
    }
  }

  override fun toggleCoverColors() {
    mainScope.launch {
      coverColorsStore.updateData { !it }
    }
  }

  override fun toggleAmbientCoverColors() {
    mainScope.launch {
      ambientCoverColorsStore.updateData { !it }
    }
  }

  override fun setAmbientStyle(style: AmbientStyle) {
    mainScope.launch {
      ambientStyleStore.updateData { style }
    }
  }

  override fun setUseGrid(useGrid: Boolean) {
    mainScope.launch {
      gridModeStore.updateData {
        if (useGrid) GridMode.GRID else GridMode.LIST
      }
    }
  }

  override fun seekAmountChanged(amount: Duration) {
    mainScope.launch {
      seekTimeStore.updateData { amount.coerceIn(SEEK_TIME_RANGE) }
    }
  }

  override fun longSeekAmountChanged(amount: Duration) {
    mainScope.launch {
      longSeekTimeStore.updateData { amount }
    }
  }

  override fun autoRewindAmountChanged(amount: Duration) {
    mainScope.launch {
      autoRewindAmountStore.updateData { amount.coerceIn(AUTO_REWIND_RANGE) }
    }
  }

  override fun toggleLockScreenSlider() {
    mainScope.launch {
      lockScreenSliderStore.updateData { !it }
    }
  }

  override fun toggleChapterRemainingAtSpeed() {
    mainScope.launch {
      chapterRemainingAtSpeedStore.updateData { !it }
    }
  }

  override fun setBookProgressDecimals(decimals: Int) {
    mainScope.launch {
      bookProgressDecimalsStore.updateData {
        decimals.coerceIn(BookProgressDecimalsStore.RANGE)
      }
    }
  }

  override fun toggleToolbarAction(action: PlayerToolbarAction) {
    mainScope.launch {
      val order = toolbarActionOrderStore.data.first()
      hiddenToolbarActionsStore.updateData { saved ->
        val hidden = effectiveHiddenToolbarActions(order, saved)
        val shown = PlayerToolbarAction.entries.size - hidden.size
        when {
          action !in hidden -> hidden + action
          shown < MAX_TOOLBAR_ACTIONS -> hidden - action
          else -> hidden
        }
      }
    }
  }

  override fun reorderToolbarActions(order: List<PlayerToolbarAction>) {
    mainScope.launch {
      toolbarActionOrderStore.updateData { order }
    }
  }

  override fun getSupport() {
    navigator.goTo(Destination.Website(FeedbackLinks.QUESTIONS))
  }

  override fun suggestIdea() {
    navigator.goTo(Destination.Website(FeedbackLinks.IDEAS))
  }

  override fun openBugReport() {
    navigator.goTo(Destination.Website(FeedbackLinks.bugReport(appInfoProvider.versionName)))
  }

  override fun openFaq() {
    navigator.goTo(Destination.Website(FeedbackLinks.FAQ))
  }

  override fun openSupportVoice() {
    analytics.event("support_open", mapOf("from" to "settings"))
    navigator.goTo(Destination.SupportVoice)
  }

  override fun openFolderPicker() {
    navigator.goTo(Destination.FolderPicker)
  }

  override fun openAudiobookshelf() {
    mainScope.launch {
      navigator.goTo(
        if (serverAccount.isConnected()) {
          Destination.AudiobookshelfSettings
        } else {
          Destination.AudiobookshelfLogin(Origin.Default)
        },
      )
    }
  }

  override fun setAutoSleepTimer(checked: Boolean) {
    mainScope.launch {
      sleepTimerPreferenceStore.updateData { currentPrefs ->
        currentPrefs.copy(autoSleepTimerEnabled = checked)
      }
    }
  }

  override fun setAutoSleepTimerStart(time: LocalTime) {
    mainScope.launch {
      sleepTimerPreferenceStore.updateData { currentPrefs ->
        currentPrefs.copy(autoSleepStartTime = time)
      }
    }
  }

  override fun setAutoSleepTimerEnd(time: LocalTime) {
    mainScope.launch {
      sleepTimerPreferenceStore.updateData { currentPrefs ->
        currentPrefs.copy(autoSleepEndTime = time)
      }
    }
  }

  override fun toggleAnalytics() {
    mainScope.launch {
      analyticsConsentStore.updateData { !it }
    }
  }

  override fun onAppVersionClick() {
    mainScope.launch {
      if (developerMenuUnlockedStore.data.first()) {
        return@launch
      }
      if (++appVersionTapCount >= 13) {
        developerMenuUnlockedStore.updateData { true }
        viewEffects.emit(SettingsViewEffect.DeveloperMenuUnlocked)
      }
    }
  }

  override fun openDeveloperMenu() {
    navigator.goTo(Destination.DeveloperSettings)
  }
}

internal val SEEK_TIME_RANGE = 3.seconds..60.seconds
internal val AUTO_REWIND_RANGE = 0.seconds..20.seconds
