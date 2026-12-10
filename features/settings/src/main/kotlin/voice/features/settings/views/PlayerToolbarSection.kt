@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package voice.features.settings.views

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import voice.core.playback.MAX_TOOLBAR_ACTIONS
import voice.core.playback.PlayerToolbarAction
import voice.core.strings.R as StringsR
import voice.core.ui.R as UiR
import voice.core.ui.ShapedIcon

@Composable
internal fun PlayerToolbarSection(
  actions: List<PlayerToolbarAction>,
  hiddenActions: Set<PlayerToolbarAction>,
  onToggle: (PlayerToolbarAction) -> Unit,
  onReorder: (List<PlayerToolbarAction>) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = MaterialTheme.colorScheme
  val haptics = LocalHapticFeedback.current
  val currentOnReorder by rememberUpdatedState(onReorder)
  // while a row is dragged the local order leads, the saved one catches up once it's dropped
  var order by remember { mutableStateOf(actions) }
  var dragged by remember { mutableStateOf<PlayerToolbarAction?>(null) }
  var dragOffset by remember { mutableFloatStateOf(0F) }
  val rowHeights = remember { mutableStateMapOf<PlayerToolbarAction, Int>() }
  LaunchedEffect(actions) {
    if (dragged == null) order = actions
  }

  fun move(from: Int, to: Int) {
    order = order.toMutableList().apply { add(to, removeAt(from)) }
  }

  SettingsIsland(
    modifier = modifier,
    title = stringResource(StringsR.string.settings_player_toolbar_title),
    containerColor = colors.surfaceContainerHigh,
  ) {
    val limit = stringResource(StringsR.string.settings_player_toolbar_limit, MAX_TOOLBAR_ACTIONS)
    val summary = stringResource(StringsR.string.settings_player_toolbar_summary)
    val full = order.count { it !in hiddenActions } >= MAX_TOOLBAR_ACTIONS
    Text(
      modifier = Modifier.padding(horizontal = IslandContentPadding),
      text =
        buildAnnotatedString {
          withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(limit) }
          append(" ")
          append(summary)
        },
      style = MaterialTheme.typography.bodyMedium,
      color = colors.onSurfaceVariant,
    )
    Spacer(Modifier.height(8.dp))
    order.forEachIndexed { index, action ->
      key(action) {
        val isDragged = action == dragged
        val lift by animateFloatAsState(targetValue = if (isDragged) 1F else 0F, label = "lift")
        val moveUpLabel = stringResource(StringsR.string.settings_player_toolbar_move_up)
        val moveDownLabel = stringResource(StringsR.string.settings_player_toolbar_move_down)
        Row(
          modifier =
            Modifier.onSizeChanged { rowHeights[action] = it.height }
              .zIndex(if (isDragged) 1F else 0F)
              .graphicsLayer {
                translationY = if (isDragged) dragOffset else 0F
                scaleX = 1F + 0.02F * lift
                scaleY = 1F + 0.02F * lift
                shadowElevation = 6.dp.toPx() * lift
                shape = RowShape
                clip = lift > 0F
              }
              .background(colors.surfaceContainerHighest.copy(alpha = lift), RowShape),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IslandCheckboxRow(
            modifier = Modifier.weight(1F),
            title = stringResource(action.title),
            checked = action !in hiddenActions,
            enabled = !full || action !in hiddenActions,
            onCheckedChange = { onToggle(action) },
            leading = {
              ShapedIcon(
                icon = action.icon,
                shape = MaterialShapes.Cookie4Sided,
                containerColor = colors.primaryContainer,
                contentColor = colors.onPrimaryContainer,
                size = IslandIconSize,
              )
            },
          )
          Icon(
            painter = painterResource(UiR.drawable.ic_drag_handle),
            contentDescription = stringResource(StringsR.string.settings_player_toolbar_reorder),
            tint = colors.onSurfaceVariant,
            modifier =
              Modifier.padding(end = 4.dp)
                .size(48.dp)
                .semantics {
                  customActions =
                    listOfNotNull(
                      CustomAccessibilityAction(moveUpLabel) {
                          move(index, index - 1)
                          currentOnReorder(order)
                          true
                        }
                        .takeIf { index > 0 },
                      CustomAccessibilityAction(moveDownLabel) {
                          move(index, index + 1)
                          currentOnReorder(order)
                          true
                        }
                        .takeIf { index < order.lastIndex },
                    )
                }
                .pointerInput(action) {
                  detectDragGestures(
                    onDragStart = {
                      haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                      dragged = action
                      dragOffset = 0F
                    },
                    onDragEnd = {
                      dragged = null
                      dragOffset = 0F
                      currentOnReorder(order)
                    },
                    onDragCancel = {
                      dragged = null
                      dragOffset = 0F
                      currentOnReorder(order)
                    },
                    onDrag = { change, amount ->
                      change.consume()
                      dragOffset += amount.y
                      val current = order.indexOf(action)
                      val below = order.getOrNull(current + 1)
                      val above = order.getOrNull(current - 1)
                      val belowHeight = below?.let { rowHeights[it] }
                      val aboveHeight = above?.let { rowHeights[it] }
                      // the row swaps places once it covers half of its neighbor
                      if (belowHeight != null && dragOffset > belowHeight / 2F) {
                        move(current, current + 1)
                        dragOffset -= belowHeight
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      } else if (aboveHeight != null && dragOffset < -aboveHeight / 2F) {
                        move(current, current - 1)
                        dragOffset += aboveHeight
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      }
                    },
                  )
                }
                .padding(12.dp),
          )
        }
      }
    }
  }
}

private val RowShape = RoundedCornerShape(20.dp)

private val PlayerToolbarAction.title: Int
  @StringRes
  get() =
    when (this) {
      PlayerToolbarAction.SleepTimer -> StringsR.string.sleep_timer_action_open
      PlayerToolbarAction.Speed -> StringsR.string.playback_speed_title
      PlayerToolbarAction.Bookmarks -> StringsR.string.bookmark_title
      PlayerToolbarAction.SkipSilence -> StringsR.string.playback_option_skip_silence
      PlayerToolbarAction.VolumeBoost -> StringsR.string.playback_option_volume_boost
      PlayerToolbarAction.Notes -> StringsR.string.notes_title
      PlayerToolbarAction.KeepScreenOn -> StringsR.string.playback_option_keep_screen_on
    }

private val PlayerToolbarAction.icon: Int
  @DrawableRes
  get() =
    when (this) {
      PlayerToolbarAction.SleepTimer -> UiR.drawable.ic_bedtime
      PlayerToolbarAction.Speed -> UiR.drawable.ic_speed
      PlayerToolbarAction.Bookmarks -> UiR.drawable.ic_collections_bookmark
      PlayerToolbarAction.SkipSilence -> UiR.drawable.ic_content_cut
      PlayerToolbarAction.VolumeBoost -> UiR.drawable.ic_volume_up
      PlayerToolbarAction.Notes -> UiR.drawable.ic_edit_note
      PlayerToolbarAction.KeepScreenOn -> UiR.drawable.ic_lightbulb
    }
