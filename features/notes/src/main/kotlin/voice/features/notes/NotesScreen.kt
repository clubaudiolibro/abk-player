@file:OptIn(ExperimentalMaterial3Api::class)

package voice.features.notes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.retain.retain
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
import voice.core.common.rootGraphAs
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
  NotesScreen(
    state = state,
    onCloseClick = viewModel::onCloseClick,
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
) {
  Scaffold(
    topBar = {
      Column {
        TopAppBar(
          title = { Text(stringResource(StringsR.string.notes_title)) },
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
