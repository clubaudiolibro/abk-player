package voice.features.playbackScreen.view

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.ui.graphics.Brush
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
import voice.core.ui.R as UiR
import voice.core.ui.formatTime
import voice.core.ui.rememberFullSizeCoverRequest
import voice.features.playbackScreen.BookPlayViewState

private val Scrim = Color(0xFF060514)
private const val DIM_ALPHA = 0.35F
private const val MAX_SHIFT_DP = 6

@Composable
internal fun AmbientScreen(
  viewState: BookPlayViewState,
  onDismiss: () -> Unit,
) {
  BackHandler(onBack = onDismiss)
  KeepScreenOnImmersive()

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

  Box(
    modifier =
      Modifier.fillMaxSize().background(Scrim).pointerInput(onDismiss) {
        awaitEachGesture {
          awaitFirstDown().consume()
          do {
            val event = awaitPointerEvent()
            event.changes.forEach { it.consume() }
          } while (event.changes.any { it.pressed })
          onDismiss()
        }
      },
  ) {
    AsyncImage(
      model = rememberFullSizeCoverRequest(viewState.cover),
      contentDescription = null,
      contentScale = ContentScale.Crop,
      error = painterResource(UiR.drawable.album_art),
      modifier = Modifier.fillMaxSize(),
    )
    Box(
      Modifier.fillMaxSize()
        .background(
          Brush.verticalGradient(
            0F to Scrim.copy(alpha = 0.75F),
            0.3F to Color.Transparent,
            0.62F to Color.Transparent,
            1F to Scrim.copy(alpha = 0.85F),
          ),
        ),
    )
    Box(
      Modifier.fillMaxSize()
        .windowInsetsPadding(WindowInsets.displayCutout)
        .padding(horizontal = 30.dp, vertical = 48.dp)
        .graphicsLayer {
          translationX = with(density) { shiftX.dp.toPx() }
          translationY = with(density) { shiftY.dp.toPx() }
        },
    ) {
      AmbientTitle(viewState, Modifier.align(Alignment.TopStart))
      AmbientProgress(viewState, Modifier.align(Alignment.BottomStart))
    }
    ChapterLine(
      progress = chapterProgress(viewState),
      modifier = Modifier.align(Alignment.BottomStart),
    )
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim)))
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
        color = Color.White.copy(alpha = 0.8F),
        style =
          TextStyle(fontSize = 11.sp, letterSpacing = 0.32.em, fontWeight = FontWeight.Medium),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(Modifier.height(14.dp))
    }
    val titleSize = if (viewState.title.length > 28) 40.sp else 56.sp
    Text(
      text = viewState.title,
      color = Color.White,
      style =
        TextStyle(
          fontFamily = FontFamily.Serif,
          fontStyle = FontStyle.Italic,
          fontWeight = FontWeight.Light,
          fontSize = titleSize,
          lineHeight = titleSize * 1.02F,
        ),
      maxLines = 4,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun AmbientProgress(
  viewState: BookPlayViewState,
  modifier: Modifier = Modifier,
) {
  val listened =
    if (viewState.bookDuration > Duration.ZERO) {
      (viewState.bookPlayedTime / viewState.bookDuration).coerceIn(0.0, 1.0)
    } else {
      0.0
    }
  val percent = listenedPercent(listened, viewState.bookProgressDecimals)
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.Bottom,
  ) {
    Column {
      Text(
        text =
          buildAnnotatedString {
            percent.forEach { char ->
              if (char.isDigit()) {
                append(char)
              } else {
                withStyle(SpanStyle(fontSize = 40.sp, color = Color.White.copy(alpha = 0.7F))) {
                  append(char)
                }
              }
            }
          },
        color = Color.White,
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
        color = Color.White.copy(alpha = 0.6F),
        style = TextStyle(fontSize = 11.sp, letterSpacing = 0.2.em),
      )
    }
    Spacer(Modifier.width(16.dp))
    Column(
      modifier = Modifier.weight(1F, fill = false),
      horizontalAlignment = Alignment.End,
    ) {
      val chapterStyle = TextStyle(fontSize = 13.sp, lineHeight = 20.sp)
      if (viewState.chapterCount > 1) {
        Text(
          text = stringResource(R.string.playback_chapter_unnamed, viewState.chapterNumber),
          color = Color.White.copy(alpha = 0.85F),
          style = chapterStyle,
        )
      }
      viewState.chapterName?.let { name ->
        Text(
          text = name,
          color = Color.White.copy(alpha = 0.6F),
          style = chapterStyle,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Text(
        text =
          formatTime(
            viewState.playedTime.inWholeMilliseconds,
            viewState.duration.inWholeMilliseconds,
          ) + " / " + formatTime(viewState.duration.inWholeMilliseconds),
        color = Color.White.copy(alpha = 0.6F),
        style = chapterStyle.copy(fontFeatureSettings = "tnum"),
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun ChapterLine(
  progress: Float,
  modifier: Modifier = Modifier,
) {
  Box(modifier.fillMaxWidth().height(4.dp).background(Color.White.copy(alpha = 0.18F))) {
    Box(Modifier.fillMaxWidth(progress).height(4.dp).background(Color.White))
  }
}

private fun chapterProgress(viewState: BookPlayViewState): Float =
  (viewState.playedTime / viewState.duration).toFloat().coerceIn(0F, 1F)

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
