package voice.features.notes

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import voice.core.common.DispatcherProvider
import voice.core.common.MainScope
import voice.core.data.store.NotesStore
import voice.core.playback.PlayerController
import voice.core.playback.playstate.PlayStateManager
import voice.navigation.Navigator

@Inject
class NotesViewModel(
  private val notesStore: NotesStore,
  private val navigator: Navigator,
  private val player: PlayerController,
  private val playStateManager: PlayStateManager,
  dispatcherProvider: DispatcherProvider,
) {

  private val scope = MainScope(dispatcherProvider)

  private var textFieldState by mutableStateOf<TextFieldState?>(null)

  init {
    scope.launch { textFieldState = TextFieldState(notesStore.data.first()) }
  }

  @Composable
  internal fun textFieldState(): TextFieldState? {
    val state = textFieldState ?: return null
    LaunchedEffect(state) {
      snapshotFlow { state.text.toString() }
        .drop(1)
        .collectLatest { text ->
          // waits for a pause in typing, so that not every letter writes the file
          delay(SAVE_DELAY_MS)
          save(text)
        }
    }
    // the scope outlives the screen, so the last words get saved after it closes
    DisposableEffect(state) { onDispose { scope.launch { save(state.text.toString()) } } }
    return state
  }

  private suspend fun save(text: String) {
    notesStore.updateData { text }
  }

  @Composable
  internal fun playing(): Boolean {
    val playState by playStateManager.playStateFlow.collectAsState()
    return playState is PlayStateManager.PlayState.Playing
  }

  internal fun playPause() {
    player.playPause()
  }

  internal fun skip(
    forward: Boolean,
    long: Boolean,
  ) {
    when {
      long -> player.longSkip(forward)
      forward -> player.fastForward()
      else -> player.rewind()
    }
  }

  internal fun onCloseClick() {
    navigator.goBack()
  }

  @ContributesTo(AppScope::class)
  interface Provider {
    val notesViewModel: NotesViewModel
  }

  private companion object {
    const val SAVE_DELAY_MS = 300L
  }
}
