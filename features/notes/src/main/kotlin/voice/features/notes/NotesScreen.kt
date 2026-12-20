@file:OptIn(ExperimentalMaterial3Api::class)

package voice.features.notes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import kotlinx.coroutines.launch
import voice.core.common.rootGraphAs
import voice.core.data.store.Quote
import voice.core.strings.R as StringsR
import voice.core.ui.R as UiR
import voice.core.ui.VoiceTheme
import voice.navigation.Destination
import voice.navigation.NavEntryProvider

@BindingContainer
@ContributesTo(AppScope::class)
object NotesProvider {

  @Provides
  @IntoSet
  fun notesNavEntryProvider(): NavEntryProvider<*> =
    NavEntryProvider<Destination.Notes> { key -> NavEntry(key) { NotesScreen() } }
}

@Composable
fun NotesScreen() {
  val viewModel = retain { rootGraphAs<NotesViewModel.Provider>().notesViewModel }
  val state = viewModel.textFieldState() ?: return
  val quotes = viewModel.quotes() ?: return
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  val deleted = stringResource(StringsR.string.quotes_deleted)
  val undo = stringResource(StringsR.string.common_action_undo)
  NotesScreen(
    state = state,
    onCloseClick = viewModel::onCloseClick,
    snackbarHostState = snackbarHostState,
    onRestoreQuoteClick =
      if (viewModel.canRestoreQuote) viewModel::restoreLastDeletedQuote else null,
    quotes = { padding ->
      QuotesList(
        quotes = quotes,
        onAdd = viewModel::addQuote,
        onToggle = viewModel::toggleQuote,
        onEdit = viewModel::editQuote,
        onDelete = { quote ->
          viewModel.deleteQuote(quote)
          scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result =
              snackbarHostState.showSnackbar(
                message = deleted,
                actionLabel = undo,
                duration = SnackbarDuration.Short,
              )
            if (result == SnackbarResult.ActionPerformed) viewModel.restoreQuote(quote)
          }
        },
        contentPadding = padding,
      )
    },
    playerBar = {
      NotesPlayerBar(
        playing = viewModel.playing(),
        onPlayPauseClick = viewModel::playPause,
        onSkipClick = viewModel::skip,
      )
    },
  )
}

@Composable
private fun NotesScreen(
  state: TextFieldState,
  onCloseClick: () -> Unit,
  playerBar: @Composable () -> Unit,
  snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
  quotes: @Composable (PaddingValues) -> Unit = {},
  initiallyShowQuotes: Boolean = false,
  onRestoreQuoteClick: (() -> Unit)? = null,
) {
  var showQuotes by rememberSaveable { mutableStateOf(initiallyShowQuotes) }
  Scaffold(
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      Column {
        TopAppBar(
          title = {
            Text(
              stringResource(
                if (showQuotes) StringsR.string.quotes_title else StringsR.string.notes_title,
              ),
            )
          },
          actions = {
            val onUndoClick =
              if (showQuotes) {
                onRestoreQuoteClick
              } else {
                state.undoState.takeIf { it.canUndo }?.let { it::undo }
              }
            if (onUndoClick != null) {
              IconButton(onClick = onUndoClick) {
                Icon(
                  painterResource(UiR.drawable.ic_undo),
                  contentDescription = stringResource(StringsR.string.common_action_undo),
                )
              }
            }
            // switches between the free notes and the checklist of quotes
            IconButton(onClick = { showQuotes = !showQuotes }) {
              Icon(
                painterResource(
                  if (showQuotes) UiR.drawable.ic_edit_note else UiR.drawable.ic_format_quote,
                ),
                contentDescription =
                  stringResource(
                    if (showQuotes) StringsR.string.notes_title else StringsR.string.quotes_title,
                  ),
              )
            }
          },
          navigationIcon = {
            IconButton(onClick = onCloseClick) {
              Icon(
                painterResource(UiR.drawable.ic_arrow_back),
                contentDescription = stringResource(StringsR.string.common_action_back),
              )
            }
          },
        )
        playerBar()
      }
    },
  ) { padding ->
    if (showQuotes) {
      Box(Modifier.fillMaxSize().consumeWindowInsets(padding).imePadding()) { quotes(padding) }
    } else {
      val hint = stringResource(StringsR.string.notes_hint)
      BasicTextField(
        state = state,
        modifier =
          Modifier.fillMaxSize()
            .padding(padding)
            .consumeWindowInsets(padding)
            .imePadding()
            .padding(horizontal = 24.dp, vertical = 8.dp),
        textStyle =
          MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        decorator = { innerTextField ->
          Box {
            if (state.text.isEmpty()) {
              Text(
                text = hint,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            innerTextField()
          }
        },
      )
    }
  }
}

@Preview
@Composable
private fun NotesScreenPreview() {
  VoiceTheme {
    NotesScreen(
      state = rememberTextFieldState("1929. William lives on an island in Mexico with his mother."),
      onCloseClick = {},
      playerBar = {
        NotesPlayerBar(playing = true, onPlayPauseClick = {}, onSkipClick = { _, _ -> })
      },
    )
  }
}

@Preview
@Composable
private fun NotesScreenEmptyPreview() {
  VoiceTheme {
    NotesScreen(
      state = rememberTextFieldState(),
      onCloseClick = {},
      playerBar = {
        NotesPlayerBar(playing = false, onPlayPauseClick = {}, onSkipClick = { _, _ -> })
      },
    )
  }
}

@Preview
@Composable
private fun QuotesPreview() {
  VoiceTheme {
    NotesScreen(
      state = rememberTextFieldState(),
      onCloseClick = {},
      playerBar = {
        NotesPlayerBar(playing = false, onPlayPauseClick = {}, onSkipClick = { _, _ -> })
      },
      initiallyShowQuotes = true,
      quotes = { padding ->
        QuotesList(
          quotes =
            listOf(
              Quote(2, "Il diario continua", "Un mondo altrove", chapter = 12),
              Quote(1, "A malincuore decide", "Un mondo altrove", chapter = 11, marked = true),
            ),
          onAdd = {},
          onToggle = {},
          onEdit = { _, _ -> },
          onDelete = {},
          contentPadding = padding,
        )
      },
    )
  }
}
