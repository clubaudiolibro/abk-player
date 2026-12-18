package voice.features.playbackScreen.view

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil3.compose.AsyncImage
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import voice.core.strings.R
import voice.core.ui.AmbientCoverTheme
import voice.core.ui.AmbientStyle
import voice.core.ui.AuroraBackground
import voice.core.ui.LocalAmbientStyle
import voice.core.ui.R as UiR
import voice.core.ui.formatTime
import voice.core.ui.rememberFullSizeCoverRequest
import voice.features.playbackScreen.BookPlayViewState

internal const val DIM_ALPHA = 0.35F
internal const val MAX_SHIFT_DP = 6

@Composable
internal fun AmbientScreen(
  viewState: BookPlayViewState,
  onDismiss: () -> Unit,
) {
  BackHandler(onBack = onDismiss)
  KeepScreenOnImmersive()
  when (LocalAmbientStyle.current) {
    AmbientStyle.Wave -> WaveAmbient(viewState, onDismiss)
    AmbientStyle.Nebula -> NebulaAmbient(viewState, onDismiss)
  }
}

@Composable
private fun WaveAmbient(
  viewState: BookPlayViewState,
  onDismiss: () -> Unit,
) {
  var dimmed by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) {
    delay(15.seconds)
    dimmed = true
  }
  val dim by animateFloatAsState(if (dimmed) DIM_ALPHA else 0F, tween(3000), label = "ambientDim")

  // moves the text a little now and then, so OLED screens don't burn it in
  var shiftX by remember { mutableFloatStateOf(0F) }
  var shiftY by remember { mutableFloatStateOf(0F) }
  LaunchedEffect(Unit) {
    while (true) {
      delay(1.minutes)
      shiftX = Random.nextInt(-MAX_SHIFT_DP, MAX_SHIFT_DP + 1).toFloat()
      shiftY = Random.nextInt(-MAX_SHIFT_DP, MAX_SHIFT_DP + 1).toFloat()
    }
  }
  val density = LocalDensity.current

  val clock by rememberWaveClock(slow = dimmed)
  val sparkleAlpha by animateFloatAsState(if (dimmed) 0F else 1F, tween(3000), label = "sparkles")

  AmbientCoverTheme(cover = viewState.cover) {
    val colors = MaterialTheme.colorScheme
    Box(
      modifier = Modifier.fillMaxSize().background(colors.surface).dismissOnTap(onDismiss),
    ) {
      AuroraBackground(clock = { clock }, showStars = false, modifier = Modifier.fillMaxSize())
      Column(Modifier.fillMaxSize()) {
        AsyncImage(
          model = rememberFullSizeCoverRequest(viewState.cover),
          contentDescription = null,
          contentScale = ContentScale.Crop,
          error = painterResource(UiR.drawable.album_art),
          modifier = Modifier.fillMaxWidth().aspectRatio(1F).waveEdge { clock },
        )
        Column(
          Modifier.weight(1F)
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
            .padding(start = 30.dp, end = 30.dp, top = 24.dp, bottom = 48.dp)
            .graphicsLayer {
              translationX = with(density) { shiftX.dp.toPx() }
              translationY = with(density) { shiftY.dp.toPx() }
            },
        ) {
          AmbientTitle(viewState)
          Spacer(Modifier.weight(1F).heightIn(min = 16.dp))
          AmbientProgress(viewState, accent = colors.primary)
        }
      }
      AmbientWaves(
        clock = { clock },
        crest = colors.primary,
        waveColors =
          listOf(
            colors.primary.copy(alpha = 0.16F),
            colors.secondary.copy(alpha = 0.2F),
            colors.tertiary.copy(alpha = 0.12F),
          ),
        sparkleAlpha = { sparkleAlpha },
        modifier = Modifier.fillMaxSize(),
      )
      ChapterLine(
        progress = chapterProgress(viewState),
        accent = colors.primary,
        modifier = Modifier.align(Alignment.BottomStart),
      )
      Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim)))
    }
  }
}

@Composable
private fun AmbientTitle(
  viewState: BookPlayViewState,
  modifier: Modifier = Modifier,
) {
  Column(modifier) {
    viewState.author?.let { author ->
      Text(
        text = author.uppercase(),
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85F),
        style =
          TextStyle(
            fontSize = 11.sp,
            letterSpacing = 0.32.em,
            fontWeight = FontWeight.Medium,
          ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(Modifier.height(14.dp))
    }
    val titleSize = if (viewState.title.length > 28) 40.sp else 56.sp
    Text(
      text = viewState.title,
      color = MaterialTheme.colorScheme.onSurface,
      style =
        TextStyle(
          fontFamily = FontFamily.Serif,
          fontStyle = FontStyle.Italic,
          fontWeight = FontWeight.Light,
          fontSize = titleSize,
          lineHeight = titleSize * 1.02F,
        ),
      maxLines = 3,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun AmbientProgress(
  viewState: BookPlayViewState,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  val listened =
    if (viewState.bookDuration > Duration.ZERO) {
      (viewState.bookPlayedTime / viewState.bookDuration).coerceIn(0.0, 1.0)
    } else {
      0.0
    }
  val percent = listenedPercent(listened, viewState.bookProgressDecimals)
  val firstDigit = percent.indexOfFirst { it.isDigit() }.coerceAtLeast(0)
  val wholeEnd = firstDigit + percent.drop(firstDigit).takeWhile { it.isDigit() }.length
  val small = TextStyle(fontSize = 12.sp, letterSpacing = 0.08.em)
  Column(modifier.fillMaxWidth()) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      if (viewState.chapterCount > 1) {
        val chapter = stringResource(R.string.playback_chapter_unnamed, viewState.chapterNumber)
        Text(
          text = listOfNotNull(chapter, viewState.chapterName).joinToString(" · "),
          color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85F),
          style = small,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1F, fill = false),
        )
        Spacer(Modifier.width(12.dp))
      }
      Text(
        text =
          formatTime(
            viewState.playedTime.inWholeMilliseconds,
            viewState.duration.inWholeMilliseconds,
          ) + " / " + formatTime(viewState.duration.inWholeMilliseconds),
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65F),
        style = small.copy(fontFeatureSettings = "tnum"),
        maxLines = 1,
      )
    }
    Spacer(Modifier.height(6.dp))
    Text(
      text =
        buildAnnotatedString {
          append(percent.take(wholeEnd))
          withStyle(SpanStyle(fontSize = 40.sp, color = accent)) {
            append(percent.drop(wholeEnd))
          }
        },
      color = MaterialTheme.colorScheme.onSurface,
      style =
        TextStyle(
          fontFamily = FontFamily.Serif,
          fontWeight = FontWeight.Light,
          fontSize = 96.sp,
          lineHeight = 96.sp,
        ),
      maxLines = 1,
    )
    Text(
      text = stringResource(R.string.playback_ambient_book_progress).uppercase(),
      color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65F),
      style = TextStyle(fontSize = 11.sp, letterSpacing = 0.2.em),
    )
  }
}

@Composable
private fun ChapterLine(
  progress: Float,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier
      .fillMaxWidth()
      .height(4.dp)
      .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18F)),
  ) {
    Box(Modifier.fillMaxWidth(progress).height(4.dp).background(accent))
  }
}

private fun chapterProgress(viewState: BookPlayViewState): Float =
  (viewState.playedTime / viewState.duration).toFloat().coerceIn(0F, 1F)

/** Any tap, also the end of a swipe, calls [onDismiss]; nothing below gets the touches. */
internal fun Modifier.dismissOnTap(onDismiss: () -> Unit): Modifier =
  pointerInput(onDismiss) {
    awaitEachGesture {
      awaitFirstDown().consume()
      do {
        val event = awaitPointerEvent()
        event.changes.forEach { it.consume() }
      } while (event.changes.any { it.pressed })
      onDismiss()
    }
  }

@Composable
private fun KeepScreenOnImmersive() {
  val view = LocalView.current
  val window = LocalActivity.current?.window
  DisposableEffect(view, window) {
    view.keepScreenOn = true
    val controller = window?.let { WindowCompat.getInsetsController(it, view) }
    controller?.systemBarsBehavior =
      WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    controller?.hide(WindowInsetsCompat.Type.systemBars())
    onDispose {
      view.keepScreenOn = false
      controller?.show(WindowInsetsCompat.Type.systemBars())
    }
  }
}
