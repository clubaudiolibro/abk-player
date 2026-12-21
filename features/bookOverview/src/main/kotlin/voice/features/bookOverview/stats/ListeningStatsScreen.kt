@file:OptIn(
  ExperimentalMaterial3Api::class,
  ExperimentalMaterial3ExpressiveApi::class,
  ExperimentalLayoutApi::class,
)

package voice.features.bookOverview.stats

import android.content.res.Configuration
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavEntry
import coil3.compose.AsyncImage
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.delay
import voice.core.common.FeedbackLinks
import voice.core.common.rootGraphAs
import voice.core.data.BookId
import voice.core.data.supporter.SupporterBadge
import voice.core.strings.R as StringsR
import voice.core.ui.AuroraBackground
import voice.core.ui.CenteredContent
import voice.core.ui.R as UiR
import voice.core.ui.SupporterBadgeIcon
import voice.core.ui.VoiceTheme
import voice.core.ui.animationsEnabled
import voice.core.ui.label
import voice.core.ui.rememberCoverThumbnailRequest
import voice.features.bookOverview.R
import voice.features.bookOverview.stats.diario.DiarioPanelSheet
import voice.features.bookOverview.stats.diario.DiarioZoom
import voice.features.bookOverview.stats.diario.diarioArchive
import voice.features.bookOverview.stats.diario.diarioPanel
import voice.features.bookOverview.stats.diario.rememberDiarioArchiveState
import voice.features.bookOverview.views.CoverShape
import voice.navigation.Destination
import voice.navigation.NavEntryProvider

@BindingContainer
@ContributesTo(AppScope::class)
object ListeningStatsProvider {

  @Provides
  @IntoSet
  fun listeningStatsNavEntryProvider(): NavEntryProvider<*> =
    NavEntryProvider<Destination.ListeningStats> { key ->
      NavEntry(key) {
        ListeningStatsScreen()
      }
    }
}

@Composable
fun ListeningStatsScreen() {
  val viewModel = retain {
    rootGraphAs<ListeningStatsViewModel.Provider>().listeningStatsViewModel
  }
  val viewState = viewModel.viewState() ?: return
  ListeningStatsScreen(
    viewState = viewState,
    onCloseClick = viewModel::onCloseClick,
    onKindClick = viewModel::onKindClick,
    onEarlierClick = viewModel::onEarlierClick,
    onLaterClick = viewModel::onLaterClick,
    onBookClick = viewModel::onBookClick,
    onSupportClick = viewModel::onSupportClick,
    onDayClick = viewModel::onDayClick,
    onBarClick = viewModel::onBarClick,
    onJournalClick = viewModel::onJournalClick,
  )
}

@Composable
internal fun ListeningStatsScreen(
  viewState: ListeningStatsViewState,
  onCloseClick: () -> Unit,
  onKindClick: (PeriodKind) -> Unit,
  onEarlierClick: () -> Unit,
  onLaterClick: () -> Unit,
  onBookClick: (BookId) -> Unit,
  onSupportClick: () -> Unit,
  onDayClick: (LocalDate) -> Unit,
  onBarClick: (Int?) -> Unit,
  onJournalClick: () -> Unit = {},
) {
  Box(Modifier.fillMaxSize()) {
    // the same colors as the other screens, held still: here the numbers matter, not motion
    AuroraBackground(clock = { 0F }, showStars = false, modifier = Modifier.fillMaxSize())
    Scaffold(
      containerColor = Color.Transparent,
      topBar = {
        TopAppBar(
          title = { Text(stringResource(StringsR.string.listening_stats_title)) },
          colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
          navigationIcon = {
            IconButton(onClick = onCloseClick) {
              Icon(
                painterResource(UiR.drawable.ic_arrow_back),
                contentDescription = stringResource(StringsR.string.common_action_back),
              )
            }
          },
        )
      },
    ) { padding ->
      val archive = rememberDiarioArchiveState()
      CenteredContent(Modifier.padding(padding)) { horizontalPadding ->
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding =
            PaddingValues(start = horizontalPadding, end = horizontalPadding, bottom = 16.dp),
        ) {
          item(key = "tabs") {
            PeriodTabs(
              journal = viewState.diario != null,
              selected = viewState.period.kind,
              onJournalClick = onJournalClick,
              onKindClick = onKindClick,
            )
          }
          val diario = viewState.diario
          if (diario != null) {
            diarioArchive(diario, archive)
          } else {
            playerStats(
              viewState,
              onEarlierClick,
              onLaterClick,
              onBarClick,
              onBookClick,
              onDayClick,
            )
            if (!viewState.empty && FeedbackLinks.showSupport) {
              item(key = "support") {
                Column {
                  Spacer(Modifier.height(8.dp))
                  SupportLine(viewState.supporterBadge, onSupportClick)
                }
              }
            }
          }
          item(key = "end") { Spacer(Modifier.navigationBarsPadding()) }
        }
      }
      viewState.diario?.let { DiarioZoom(it, archive) }
    }
    viewState.diario?.stats?.let { stats ->
      DiarioPanelSheet(
        panel = diarioPanel(stats, archive),
        onClose = archive::clearPick,
        modifier = Modifier.align(Alignment.BottomCenter).widthIn(max = 640.dp),
      )
    }
  }
}

private fun LazyListScope.playerStats(
  viewState: ListeningStatsViewState,
  onEarlierClick: () -> Unit,
  onLaterClick: () -> Unit,
  onBarClick: (Int?) -> Unit,
  onBookClick: (BookId) -> Unit,
  onDayClick: (LocalDate) -> Unit,
) {
  item(key = "period") {
    Column(Modifier.fillMaxWidth()) {
      Spacer(Modifier.height(12.dp))
      Hero(viewState, onEarlierClick, onLaterClick, onBarClick)
      if (!viewState.empty) {
        viewState.selection?.let {
          Spacer(Modifier.height(8.dp))
          BarSelectionTile(it, onBookClick)
        }
        viewState.calendar?.let {
          Spacer(Modifier.height(8.dp))
          StatDivider()
          CalendarTile(it, onDayClick)
        }
        Spacer(Modifier.height(8.dp))
        viewState.smallFacts.forEach {
          SmallFactRow(it, viewState.period.kind, viewState.current)
          StatDivider()
        }
      }
      viewState.pace?.let {
        ReadingPaceTile(it, onBookClick)
        StatDivider()
      }
      if (!viewState.empty) {
        viewState.wideFacts.forEach {
          WideFactRow(it, onBookClick)
          StatDivider()
        }
        FinishedRow(viewState.finished, viewState.period.kind, onBookClick)
      }
    }
  }
}

@Composable
private fun PeriodTabs(
  journal: Boolean,
  selected: PeriodKind,
  onJournalClick: () -> Unit,
  onKindClick: (PeriodKind) -> Unit,
) {
  val colors = MaterialTheme.colorScheme
  Row(
    Modifier.horizontalScroll(rememberScrollState()).selectableGroup(),
    horizontalArrangement = Arrangement.spacedBy(20.dp),
  ) {
    // the Journal tab keeps the theme color, so the Diario archive reads apart from the player's
    // own numbers
    PeriodTab(
      label = stringResource(R.string.diario_tab),
      on = journal,
      color = colors.primary,
      onClick = onJournalClick,
    )
    PeriodKind.entries.forEach { kind ->
      val on = !journal && kind == selected
      PeriodTab(
        label = kind.label(),
        on = on,
        color = if (on) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.7F),
        onClick = { onKindClick(kind) },
      )
    }
  }
}

@Composable
private fun PeriodTab(
  label: String,
  on: Boolean,
  color: Color,
  onClick: () -> Unit,
) {
  val indicator = MaterialTheme.colorScheme.primary
  Box(
    Modifier.heightIn(min = 40.dp).selectable(selected = on, role = Role.Tab, onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.titleSmall,
      color = color,
      modifier =
        Modifier.drawBehind {
            if (on) {
              val stroke = 2.dp.toPx()
              drawRect(
                color = indicator,
                topLeft = Offset(0F, size.height + 4.dp.toPx()),
                size = Size(size.width, stroke),
              )
            }
          }
          .padding(vertical = 4.dp),
    )
  }
}

@Composable
private fun Hero(
  viewState: ListeningStatsViewState,
  onEarlierClick: () -> Unit,
  onLaterClick: () -> Unit,
  onBarClick: (Int?) -> Unit,
) {
  val background = MaterialTheme.colorScheme.surfaceContainerLow
  Surface(
    shape = MaterialTheme.shapes.extraLarge,
    color = background,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(Modifier.padding(start = 18.dp, end = 6.dp, top = 4.dp, bottom = 14.dp)) {
      val quiet = MaterialTheme.colorScheme.onSurfaceVariant
      Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = periodText(viewState.period, viewState.current),
          style = MaterialTheme.typography.bodyMedium,
          color = quiet,
          modifier = Modifier.weight(1F),
        )
        if (viewState.period.kind != PeriodKind.AllTime) {
          val colors =
            IconButtonDefaults.iconButtonColors(
              contentColor = quiet,
              disabledContentColor = quiet.copy(alpha = 0.38F),
            )
          IconButton(onClick = onEarlierClick, enabled = viewState.canGoBack, colors = colors) {
            Icon(
              painterResource(UiR.drawable.ic_chevron_left),
              contentDescription = stringResource(StringsR.string.listening_stats_earlier),
            )
          }
          IconButton(onClick = onLaterClick, enabled = viewState.canGoForward, colors = colors) {
            Icon(
              painterResource(UiR.drawable.ic_chevron_right),
              contentDescription = stringResource(StringsR.string.listening_stats_later),
            )
          }
        }
      }
      Column(Modifier.padding(end = 12.dp)) {
        if (viewState.empty) {
          Text(
            text = stringResource(StringsR.string.listening_stats_empty),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
          )
        } else {
          FlowRow {
            ListenedTime(viewState.listened, Modifier.alignByBaseline())
            Spacer(Modifier.width(10.dp))
            Text(
              text = daysText(viewState),
              style = MaterialTheme.typography.bodyMedium,
              color = quiet,
              modifier = Modifier.alignByBaseline(),
            )
          }
          if (viewState.countsSince != null) {
            Text(
              text = countsSinceText(viewState.countsSince),
              style = MaterialTheme.typography.bodySmall,
              color = quiet,
            )
          }
          if (viewState.bars.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Bars(
              bars = viewState.bars,
              labels = barLabels(viewState.period),
              color = { MaterialTheme.colorScheme.primary },
              modifier = Modifier.height(64.dp + TooltipHeight + 4.dp),
              selected = viewState.selectedBar,
              onSelect = onBarClick,
              tooltipTextColor = background,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun daysText(viewState: ListeningStatsViewState): String =
  when (viewState.period.kind) {
    PeriodKind.Week,
    PeriodKind.Month ->
      pluralStringResource(
        StringsR.plurals.listening_stats_days_of,
        viewState.period.days,
        viewState.days,
        viewState.period.days,
      )
    PeriodKind.Year,
    PeriodKind.AllTime ->
      pluralStringResource(StringsR.plurals.listening_stats_days, viewState.days, viewState.days)
  }

@Composable
private fun ListenedTime(
  listened: Duration,
  modifier: Modifier = Modifier,
) {
  val minutes = listened.inWholeMinutes.toFloat()
  val animate = animationsEnabled()
  val animated = remember { Animatable(if (animate) 0F else minutes) }
  LaunchedEffect(minutes) {
    animated.animateTo(minutes, tween(durationMillis = 900))
  }
  Text(
    text = listenedText(animated.value.toLong().minutes),
    style = MaterialTheme.typography.displaySmall.copy(fontFamily = FontFamily.Default),
    fontWeight = FontWeight.SemiBold,
    maxLines = 1,
    autoSize =
      TextAutoSize.StepBased(
        minFontSize = 24.sp,
        maxFontSize = MaterialTheme.typography.displaySmall.fontSize,
      ),
    modifier = modifier,
  )
}

internal val TooltipHeight = 28.dp

@Composable
internal fun Bars(
  bars: List<Duration>,
  labels: List<String>,
  color: @Composable (Int) -> Color,
  modifier: Modifier = Modifier,
  selected: Int? = null,
  onSelect: ((Int?) -> Unit)? = null,
  tooltipTextColor: Color = Color.Unspecified,
) {
  val max = bars.max().coerceAtLeast(1.minutes)
  val animate = animationsEnabled()
  val gap = if (bars.size > 12) 2.dp else 8.dp
  var scrub by remember(bars.size) { mutableStateOf<Int?>(null) }
  val shown = scrub ?: selected
  Column(modifier.fillMaxWidth().clearAndSetSemantics {}) {
    if (onSelect != null) {
      if (shown != null && shown in bars.indices) {
        BarTooltip(
          text = listenedText(bars[shown]),
          index = shown,
          count = bars.size,
          gap = gap,
          textColor = tooltipTextColor,
        )
      } else {
        Spacer(Modifier.height(TooltipHeight))
      }
      Spacer(Modifier.height(4.dp))
    }
    Row(
      Modifier.weight(1F)
        .fillMaxWidth()
        .then(
          if (onSelect != null) {
            Modifier.barInput(bars.size, selected, onSelect, onScrub = { scrub = it })
          } else {
            Modifier
          },
        ),
      horizontalArrangement = Arrangement.spacedBy(gap),
      verticalAlignment = Alignment.Bottom,
    ) {
      bars.forEachIndexed { index, bar ->
        val target = (bar / max).toFloat()
        val height = remember(bars.size, index) { Animatable(if (animate) 0F else target) }
        LaunchedEffect(height, target) {
          if (height.value == 0F && animate) delay(index * 40L)
          height.animateTo(
            target,
            spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
          )
        }
        val alpha by animateFloatAsState(if (shown != null && shown != index) 0.35F else 1F)
        Column(
          Modifier.weight(1F).fillMaxHeight(),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Box(Modifier.weight(1F).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
            Box(
              Modifier.fillMaxWidth()
                .fillMaxHeight(height.value.coerceIn(0.04F, 1F))
                .graphicsLayer { this.alpha = alpha }
                .clip(MaterialTheme.shapes.extraSmall)
                .background(
                  if (bar > Duration.ZERO) color(index)
                  else LocalContentColor.current.copy(alpha = 0.16F),
                ),
            )
          }
          Spacer(Modifier.height(4.dp))
          Text(
            text = labels[index],
            style = MaterialTheme.typography.labelSmall,
            color = LocalContentColor.current.copy(alpha = 0.8F),
            maxLines = 1,
            softWrap = false,
            // a day like 29 is wider than the bar of a month
            modifier = Modifier.wrapContentWidth(unbounded = true),
          )
        }
      }
    }
  }
}

@Composable
internal fun Modifier.barInput(
  count: Int,
  selected: Int?,
  onSelect: (Int?) -> Unit,
  onScrub: (Int?) -> Unit,
  scrub: Boolean = true,
): Modifier {
  val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
  val haptics = LocalHapticFeedback.current
  val currentSelected by rememberUpdatedState(selected)
  val currentOnSelect by rememberUpdatedState(onSelect)
  val currentOnScrub by rememberUpdatedState(onScrub)
  return pointerInput(count, rtl) {
      detectTapGestures { offset ->
        val index = barAt(offset.x, size.width, count, rtl)
        currentOnSelect(index.takeIf { it != currentSelected })
      }
    }
    .pointerInput(count, rtl, scrub) {
      // in a chart that scrolls sideways, the drag scrolls
      if (!scrub) return@pointerInput
      var scrubbed: Int? = null
      fun scrubTo(x: Float) {
        val index = barAt(x, size.width, count, rtl)
        if (scrubbed != null && index != scrubbed) {
          haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
        }
        scrubbed = index
        currentOnScrub(index)
      }
      detectHorizontalDragGestures(
        onDragStart = { scrubTo(it.x) },
        onDragEnd = {
          scrubbed?.let(currentOnSelect)
          scrubbed = null
          currentOnScrub(null)
        },
        onDragCancel = {
          scrubbed = null
          currentOnScrub(null)
        },
      ) { change, _ ->
        change.consume()
        scrubTo(change.position.x)
      }
    }
}

private fun barAt(
  x: Float,
  width: Int,
  count: Int,
  rtl: Boolean,
): Int {
  val index = (x / width * count).toInt().coerceIn(0, count - 1)
  return if (rtl) count - 1 - index else index
}

@Composable
internal fun BarTooltip(
  text: String,
  index: Int,
  count: Int,
  gap: Dp,
  textColor: Color,
) {
  Layout(
    content = {
      Surface(
        shape = MaterialTheme.shapes.small,
        color = LocalContentColor.current,
        contentColor = textColor,
      ) {
        Text(
          text = text,
          style = MaterialTheme.typography.labelLarge,
          maxLines = 1,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
      }
    },
    modifier = Modifier.fillMaxWidth().height(TooltipHeight),
  ) { measurables, constraints ->
    val tooltip = measurables.single().measure(constraints.copy(minWidth = 0, minHeight = 0))
    val gapPx = gap.toPx()
    val barWidth = (constraints.maxWidth - gapPx * (count - 1)) / count
    val center = index * (barWidth + gapPx) + barWidth / 2
    val x =
      (center - tooltip.width / 2F)
        .roundToInt()
        .coerceIn(0, (constraints.maxWidth - tooltip.width).coerceAtLeast(0))
    layout(constraints.maxWidth, constraints.maxHeight) {
      tooltip.placeRelative(x, constraints.maxHeight - tooltip.height)
    }
  }
}

@Composable
internal fun BookCover(
  book: StatsBookViewState,
  modifier: Modifier = Modifier,
) {
  if (book.inLibrary) {
    AsyncImage(
      model = rememberCoverThumbnailRequest(book.cover),
      placeholder = ColorPainter(MaterialTheme.colorScheme.surfaceContainerHighest),
      error = painterResource(UiR.drawable.album_art),
      contentScale = ContentScale.Crop,
      contentDescription = null,
      modifier = modifier.clip(CoverShape),
    )
  } else if (book.thumbnail != null) {
    AsyncImage(
      model = book.thumbnail,
      placeholder = ColorPainter(MaterialTheme.colorScheme.surfaceContainerHighest),
      error = ColorPainter(MaterialTheme.colorScheme.outlineVariant),
      contentScale = ContentScale.Crop,
      contentDescription = null,
      modifier = modifier.clip(CoverShape),
    )
  } else {
    Box(modifier.clip(CoverShape).background(MaterialTheme.colorScheme.outlineVariant))
  }
}

@Composable
private fun SupportLine(
  badge: SupporterBadge?,
  onClick: () -> Unit,
) {
  Surface(
    onClick = onClick,
    shape = MaterialTheme.shapes.largeIncreased,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
      if (badge != null) {
        SupporterBadgeIcon(badge = badge, size = 40.dp, contentDescription = badge.label())
      } else {
        Box(
          Modifier.size(40.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            painterResource(UiR.drawable.ic_favorite),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.size(20.dp),
          )
        }
      }
      Column(Modifier.padding(horizontal = 16.dp).weight(1F)) {
        if (badge != null) {
          Text(
            text = stringResource(StringsR.string.settings_support_supporter_title),
            style = MaterialTheme.typography.titleSmall,
          )
        } else {
          Text(
            text = stringResource(StringsR.string.settings_support_support_voice_title),
            style = MaterialTheme.typography.titleSmall,
          )
          Text(
            text = stringResource(StringsR.string.settings_support_support_voice_summary),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      Icon(
        painterResource(UiR.drawable.ic_chevron_right),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

private val previewToday = LocalDate.of(2026, 11, 20)

private val previewPace: PaceViewState
  get() {
    val day = 86_400_000L
    val days = List(14) { previewToday.minusDays(13L - it) }
    fun noon(index: Int) = days[index].toEpochDay() * day + day / 2
    val books =
      listOf(
        BookPaceViewState(
          StatsBookViewState(BookId("1"), "Long Way North", null, inLibrary = true),
          List(14) { PacePoint(noon(it), 0.2F + it * 0.045F) },
        ),
        BookPaceViewState(
          StatsBookViewState(BookId("4"), "Paper Moons", null, inLibrary = true),
          listOf(0F, 0.05F, 0.05F, 0.12F, 0.2F, 0.2F, 0.24F, 0.31F).mapIndexed { index, progress ->
            PacePoint(noon(index + 6), progress)
          },
        ),
      )
    return PaceViewState(books, PaceAxis(noon(0), noon(13), hours = false, days = days))
  }

private val previewWeek =
  ListeningStatsViewState(
    period = PeriodKind.Week.period(previewToday, back = 0, DayOfWeek.MONDAY),
    current = true,
    canGoBack = true,
    canGoForward = false,
    listened = 6.hours + 40.minutes,
    days = 5,
    bars = listOf(60, 95, 0, 120, 45, 80, 0).map { it.minutes },
    countsSince = null,
    wideFacts =
      listOf(
        WideFact.Forecast(
          StatsBookViewState(BookId("1"), "Long Way North", null, inLibrary = true),
          left = 9.hours,
          day = previewToday.plusDays(4),
          today = previewToday,
        ),
      ),
    smallFacts =
      listOf(
        SmallFact.Change(80.minutes),
        SmallFact.LongestDay(2.hours, previewToday.minusDays(3)),
        SmallFact.Saved(saved = 1.hours + 10.minutes, speed = 1.25F),
        SmallFact.Streak(current = 4, longest = 9),
      ),
    pace = previewPace,
    finished =
      listOf(
        FinishedBookViewState(
          StatsBookViewState(BookId("1"), "Long Way North", null, inLibrary = true),
          previewToday.minusDays(1),
        ),
        FinishedBookViewState(
          StatsBookViewState(
            BookId("2"),
            "The Unlikely Pilgrimage of the Lighthouse Keeper",
            null,
            inLibrary = true,
          ),
          previewToday.minusDays(2),
        ),
        FinishedBookViewState(
          StatsBookViewState(BookId("3"), "Paper Moons", null, inLibrary = false),
          previewToday.minusDays(3),
        ),
      ),
    supporterBadge = null,
  )

@Composable
@Preview(heightDp = 1400)
@Preview(heightDp = 1400, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "dark")
@Preview(heightDp = 2500, fontScale = 2F, name = "large text")
private fun ListeningStatsWeekPreview() {
  StatsPreview(previewWeek)
}

@Composable
@Preview(heightDp = 1700)
private fun ListeningStatsMonthPreview() {
  StatsPreview(
    previewWeek.copy(
      period = PeriodKind.Month.period(previewToday, back = 1, DayOfWeek.MONDAY),
      current = false,
      canGoForward = true,
      listened = 71.hours + 5.minutes,
      days = 28,
      bars = List(31) { (it * 37 % 190).minutes },
      wideFacts =
        listOf(
          WideFact.MostListened(
            StatsBookViewState(
              BookId("2"),
              "The Unlikely Pilgrimage of the Lighthouse Keeper",
              null,
              inLibrary = true,
            ),
            listened = 31.hours + 20.minutes,
          ),
        ),
      smallFacts = listOf(SmallFact.LongestDay(5.hours + 10.minutes, LocalDate.of(2026, 10, 14))),
      pace = null,
      finished = previewWeek.finished.take(1),
      calendar =
        CalendarViewState(
          month = LocalDate.of(2026, 10, 1),
          days = List(31) { (it * 37 % 190).minutes },
          weekStart = DayOfWeek.MONDAY,
          today = previewToday,
          selected = LocalDate.of(2026, 10, 14),
        ),
      selectedBar = 13,
      selection =
        BarSelectionViewState(
          start = LocalDate.of(2026, 10, 14),
          wholeMonth = false,
          listened = 5.hours + 10.minutes,
          books =
            listOf(
              DayBookViewState(previewWeek.finished[1].book, 3.hours + 5.minutes),
              DayBookViewState(previewWeek.finished[0].book, 2.hours + 5.minutes),
            ),
        ),
    ),
  )
}

@Composable
@Preview(heightDp = 1050)
private fun ListeningStatsYearPreview() {
  StatsPreview(
    previewWeek.copy(
      period = PeriodKind.Year.period(previewToday, back = 0, DayOfWeek.MONDAY),
      listened = 212.hours + 30.minutes,
      days = 143,
      bars = listOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 62, 97, 53).map { it.hours },
      wideFacts = previewWeek.wideFacts.drop(1),
      smallFacts =
        listOf(
          SmallFact.LongestMonth(97.hours, Month.NOVEMBER),
          SmallFact.Saved(saved = 43.hours + 10.minutes, speed = 1.25F),
        ),
      finished = emptyList(),
    ),
  )
}

@Composable
@Preview
private fun ListeningStatsEmptyPreview() {
  StatsPreview(
    previewWeek.copy(
      period = PeriodKind.Month.period(previewToday, back = 1, DayOfWeek.MONDAY),
      current = false,
      canGoBack = false,
      canGoForward = true,
      listened = Duration.ZERO,
      days = 0,
      bars = List(31) { Duration.ZERO },
      wideFacts = emptyList(),
      smallFacts = emptyList(),
      pace = null,
      finished = emptyList(),
    ),
  )
}

@Composable
@Preview(heightDp = 900)
private fun ListeningStatsAllTimeSupporterPreview() {
  StatsPreview(
    previewWeek.copy(
      period = PeriodKind.AllTime.period(previewToday, back = 0, DayOfWeek.MONDAY),
      canGoBack = false,
      listened = 52.hours + 5.minutes,
      days = 31,
      bars = emptyList(),
      countsSince = LocalDate.of(2026, 10, 8),
      wideFacts = emptyList(),
      pace = null,
      smallFacts = listOf(SmallFact.LongestStretch(2.hours + 15.minutes)),
      finished = emptyList(),
      supporterBadge = SupporterBadge.ThreeMonths,
    ),
  )
}

@Composable
private fun StatsPreview(viewState: ListeningStatsViewState) {
  VoiceTheme {
    ListeningStatsScreen(
      viewState = viewState,
      onCloseClick = {},
      onKindClick = {},
      onEarlierClick = {},
      onLaterClick = {},
      onBookClick = {},
      onSupportClick = {},
      onDayClick = {},
      onBarClick = {},
    )
  }
}
