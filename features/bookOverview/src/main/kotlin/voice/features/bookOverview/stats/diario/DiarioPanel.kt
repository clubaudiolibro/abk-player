package voice.features.bookOverview.stats.diario

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import voice.core.strings.R as StringsR
import voice.core.ui.R as UiR

// the books of the picked bar or slice, in one panel shared by every chart, shown only after a tap
@Composable
internal fun DiarioPanelSheet(
  panel: DiarioPanel?,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  // keeps the last panel on screen while it slides away
  var last by remember { mutableStateOf(panel) }
  LaunchedEffect(panel) { if (panel != null) last = panel }
  BackHandler(enabled = panel != null, onBack = onClose)
  AnimatedVisibility(
    visible = panel != null,
    enter = slideInVertically { it },
    exit = slideOutVertically { it },
    modifier = modifier,
  ) {
    (panel ?: last)?.let { PanelCard(it, onClose) }
  }
}

@Composable
private fun PanelCard(
  panel: DiarioPanel,
  onClose: () -> Unit,
) {
  val currentOnClose by rememberUpdatedState(onClose)
  val maxHeight =
    with(LocalDensity.current) { (LocalWindowInfo.current.containerSize.height * 0.45F).toDp() }
  Surface(
    shape = MaterialTheme.shapes.extraLarge,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    shadowElevation = 8.dp,
    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp).navigationBarsPadding(),
  ) {
    Column(Modifier.heightIn(max = maxHeight)) {
      Row(
        Modifier.fillMaxWidth()
          .pointerInput(Unit) {
            var dragged = 0F
            detectVerticalDragGestures(
              onDragStart = { dragged = 0F },
              onDragEnd = { if (dragged > 48.dp.toPx()) currentOnClose() },
            ) { change, amount ->
              change.consume()
              dragged += amount
            }
          }
          .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(Modifier.weight(1F)) {
          Text(
            text = panel.title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() },
          )
          Text(
            text = groupText(panel.group),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(onClick = onClose) {
          Icon(
            painterResource(UiR.drawable.ic_close),
            contentDescription = stringResource(StringsR.string.common_action_close),
          )
        }
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 12.dp),
      ) {
        items(panel.group.books) { DiarioBookRow(it) }
      }
    }
  }
}
