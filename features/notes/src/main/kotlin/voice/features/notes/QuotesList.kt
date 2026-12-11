@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package voice.features.notes

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import voice.core.data.store.Quote
import voice.core.strings.R as StringsR
import voice.core.ui.R as UiR

/** A checklist of quotes to look up and mark in the printed book. */
@Composable
internal fun QuotesList(
  quotes: List<Quote>,
  onAdd: (String) -> Unit,
  onToggle: (Long) -> Unit,
  onEdit: (Long, String) -> Unit,
  onDelete: (Quote) -> Unit,
  modifier: Modifier = Modifier,
  contentPadding: PaddingValues = PaddingValues(),
) {
  val (marked, open) =
    remember(quotes) { quotes.sortedByDescending { it.id }.partition { it.marked } }
  var editing by remember { mutableStateOf<Quote?>(null) }
  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = contentPadding,
  ) {
    item(key = "input") { QuoteInput(onAdd) }
    if (quotes.isEmpty()) {
      item(key = "empty") {
        Text(
          text = stringResource(StringsR.string.quotes_empty),
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
        )
      }
    }
    items(open, key = { it.id }) { quote ->
      QuoteRow(
        quote = quote,
        onToggle = onToggle,
        onClick = { editing = quote },
        onDelete = onDelete,
        modifier = Modifier.animateItem(),
      )
    }
    if (marked.isNotEmpty()) {
      item(key = "marked") {
        Text(
          text = stringResource(StringsR.string.quotes_marked, marked.size),
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.primary,
          modifier =
            Modifier.animateItem()
              .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 4.dp)
              .semantics { heading() },
        )
      }
      items(marked, key = { it.id }) { quote ->
        QuoteRow(
          quote = quote,
          onToggle = onToggle,
          onClick = { editing = quote },
          onDelete = onDelete,
          modifier = Modifier.animateItem(),
        )
      }
    }
  }
  editing?.let { quote ->
    EditQuoteDialog(
      quote = quote,
      onSave = { text ->
        onEdit(quote.id, text)
        editing = null
      },
      onDismiss = { editing = null },
    )
  }
}

@Composable
private fun QuoteInput(onAdd: (String) -> Unit) {
  var text by rememberSaveable { mutableStateOf("") }
  val add = {
    if (text.isNotBlank()) {
      onAdd(text)
      text = ""
    }
  }
  OutlinedTextField(
    value = text,
    onValueChange = { text = it },
    placeholder = { Text(stringResource(StringsR.string.quotes_hint)) },
    trailingIcon = {
      IconButton(onClick = add, enabled = text.isNotBlank()) {
        Icon(
          painterResource(UiR.drawable.ic_add),
          contentDescription = stringResource(StringsR.string.common_action_add),
        )
      }
    },
    keyboardOptions =
      KeyboardOptions(
        capitalization = KeyboardCapitalization.Sentences,
        imeAction = ImeAction.Done,
      ),
    keyboardActions = KeyboardActions(onDone = { add() }),
    shape = MaterialTheme.shapes.large,
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
  )
}

@Composable
private fun QuoteRow(
  quote: Quote,
  onToggle: (Long) -> Unit,
  onClick: () -> Unit,
  onDelete: (Quote) -> Unit,
  modifier: Modifier = Modifier,
) {
  // Not saveable: a row brought back by undo would come back swiped away and be deleted again.
  val positionalThreshold = SwipeToDismissBoxDefaults.positionalThreshold
  val dismissState = remember {
    SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, positionalThreshold)
  }
  val currentOnDelete by rememberUpdatedState(onDelete)
  val currentQuote by rememberUpdatedState(quote)
  val onDismiss =
    remember(quote.id) { { _: SwipeToDismissBoxValue -> currentOnDelete(currentQuote) } }
  SwipeToDismissBox(
    state = dismissState,
    modifier = modifier,
    onDismiss = onDismiss,
    backgroundContent = {
      DeleteBackground(progress = dismissState.progress, direction = dismissState.dismissDirection)
    },
  ) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .background(MaterialTheme.colorScheme.surface)
          .padding(horizontal = 12.dp, vertical = 2.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Checkbox(checked = quote.marked, onCheckedChange = { onToggle(quote.id) })
      Column(
        modifier =
          Modifier.weight(1F)
            .clickable(onClickLabel = stringResource(StringsR.string.common_action_edit)) {
              onClick()
            }
            .padding(vertical = 10.dp, horizontal = 4.dp)
            .alpha(if (quote.marked) 0.6F else 1F),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = quote.text,
          style = MaterialTheme.typography.bodyLarge,
          textDecoration = if (quote.marked) TextDecoration.LineThrough else null,
        )
        quoteSource(quote)?.let {
          Text(
            text = it,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
private fun quoteSource(quote: Quote): String? {
  val chapter = quote.chapter?.let { stringResource(StringsR.string.quotes_chapter, it) }
  return listOfNotNull(quote.bookName, chapter).joinToString(" · ").ifEmpty { null }
}

@Composable
private fun EditQuoteDialog(
  quote: Quote,
  onSave: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var text by rememberSaveable(quote.id) { mutableStateOf(quote.text) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(StringsR.string.common_action_edit)) },
    text = {
      OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth(),
      )
    },
    confirmButton = {
      TextButton(onClick = { onSave(text) }, enabled = text.isNotBlank()) {
        Text(stringResource(StringsR.string.common_action_save))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(StringsR.string.common_dialog_cancel)) }
    },
  )
}

@Composable
private fun DeleteBackground(
  progress: Float,
  direction: SwipeToDismissBoxValue,
) {
  val colors = MaterialTheme.colorScheme
  val scale by
    animateFloatAsState(
      targetValue = if (progress > 0.35F) 1.15F else (progress / 0.35F).coerceIn(0.3F, 1F),
      animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
      label = "deleteScale",
    )
  Box(
    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
    contentAlignment =
      if (direction == SwipeToDismissBoxValue.EndToStart) Alignment.CenterEnd
      else Alignment.CenterStart,
  ) {
    Box(
      modifier =
        Modifier.size(44.dp)
          .graphicsLayer {
            scaleX = scale
            scaleY = scale
          }
          .background(colors.errorContainer, MaterialShapes.Cookie6Sided.toShape()),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        painter = painterResource(UiR.drawable.ic_delete),
        contentDescription = null,
        tint = colors.onErrorContainer,
      )
    }
  }
}
