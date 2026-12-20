package voice.features.notes

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Inject
import kotlin.time.Clock
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import voice.core.common.DispatcherProvider
import voice.core.common.MainScope
import voice.core.data.Book
import voice.core.data.store.CurrentBookStore
import voice.core.data.store.NotesStore
import voice.core.data.store.Quote
import voice.core.data.store.QuotesStore
import voice.core.playback.CurrentBookResolver
import voice.core.playback.PlayerController
import voice.core.playback.playstate.PlayStateManager
import voice.navigation.Navigator

@Inject
class NotesViewModel(
  private val notesStore: NotesStore,
  private val quotesStore: QuotesStore,
  private val currentBookStore: CurrentBookStore,
  private val currentBookResolver: CurrentBookResolver,
  private val clock: Clock,
  private val navigator: Navigator,
  private val player: PlayerController,
  private val playStateManager: PlayStateManager,
  dispatcherProvider: DispatcherProvider,
) {

  private val scope = MainScope(dispatcherProvider)

  private var textFieldState by mutableStateOf<TextFieldState?>(null)

  private val deletedQuotes = mutableStateListOf<Quote>()

  internal val canRestoreQuote: Boolean
    get() = deletedQuotes.isNotEmpty()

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
  internal fun quotes(): List<Quote>? = remember {
    quotesStore.data
  }
    .collectAsState(initial = null)
    .value

  internal fun addQuote(text: String) {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return
    scope.launch {
      val book = currentBookStore.data.first()?.let { currentBookResolver.book(it) }
      val quote =
        Quote(
          id = clock.now().toEpochMilliseconds(),
          text = trimmed,
          bookName = book?.name,
          chapter = book?.chapterNumber(),
        )
      quotesStore.updateData { it + quote }
    }
  }

  internal fun toggleQuote(id: Long) {
    scope.launch {
      quotesStore.updateData { quotes ->
        quotes.map { if (it.id == id) it.copy(marked = !it.marked) else it }
      }
    }
  }

  internal fun editQuote(
    id: Long,
    text: String,
  ) {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return
    scope.launch {
      quotesStore.updateData { quotes ->
        quotes.map { if (it.id == id) it.copy(text = trimmed) else it }
      }
    }
  }

  internal fun deleteQuote(quote: Quote) {
    deletedQuotes += quote
    scope.launch { quotesStore.updateData { quotes -> quotes.filter { it.id != quote.id } } }
  }

  internal fun restoreLastDeletedQuote() {
    deletedQuotes.lastOrNull()?.let(::restoreQuote)
  }

  internal fun restoreQuote(quote: Quote) {
    deletedQuotes.remove(quote)
    scope.launch {
      quotesStore.updateData { quotes ->
        if (quotes.any { it.id == quote.id }) quotes else quotes + quote
      }
    }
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

// the number counts the chapter marks, as the player shows it
private fun Book.chapterNumber(): Int? {
  val count = chapters.sumOf { it.chapterMarks.count() }
  if (count <= 1) return null
  return chapters.take(content.currentChapterIndex).sumOf { it.chapterMarks.count() } +
    currentChapter.chapterMarks.indexOf(currentMark) +
    1
}
