package voice.features.playbackScreen.view

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import coil3.imageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import voice.core.strings.R
import voice.core.ui.R as UiR
import voice.core.ui.coverColorScheme
import voice.core.ui.formatTime
import voice.core.ui.rememberCoverSeedColor
import voice.core.ui.rememberFullSizeCoverRequest
import voice.features.playbackScreen.BookPlayViewState

private val Scrim = Color(0xFF060514)
private const val DIM_ALPHA = 0.35F
private const val MAX_SHIFT_DP = 6
private const val BRIGHTNESS_SAMPLE_PX = 48
private const val LIGHT_COVER_LUMINANCE = 0.45F
private val Ink = Color(0xFF14131A)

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

  BoxWithConstraints(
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
    val brightness = rememberCoverBrightness(viewState.cover, visibleWidth = maxWidth / maxHeight)
    val seed = rememberCoverSeedColor(viewState.cover)
    val topInk = ambientInk(brightness?.top, seed)
    val bottomInk = ambientInk(brightness?.bottom, seed)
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
            0F to topInk.scrim,
            0.36F to Color.Transparent,
            0.6F to Color.Transparent,
            1F to bottomInk.scrim,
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
      AmbientTitle(viewState, topInk, Modifier.align(Alignment.TopStart))
      AmbientProgress(viewState, bottomInk, Modifier.align(Alignment.BottomStart))
    }
    ChapterLine(
      progress = chapterProgress(viewState),
      ink = bottomInk,
      modifier = Modifier.align(Alignment.BottomStart),
    )
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim)))
  }
}

/** The colors for text over one part of the cover: dark text on light covers, white on dark. */
@Immutable
private data class AmbientInk(
  val text: Color,
  val accent: Color,
  val scrim: Color,
  val shadow: Shadow,
)

@Composable
private fun ambientInk(
  coverLuminance: Float?,
  seed: Color?,
): AmbientInk {
  val light = coverLuminance != null && coverLuminance > LIGHT_COVER_LUMINANCE
  return remember(light, seed) {
    val text = if (light) Ink else Color.White
    val glow = if (light) Color.White else Color.Black
    AmbientInk(
      text = text,
      // the tone of a dark scheme's primary is light, and the other way round
      accent = seed?.let { coverColorScheme(it, dark = !light).primary } ?: text,
      scrim = if (light) Color.White.copy(alpha = 0.7F) else Scrim.copy(alpha = 0.8F),
      shadow = Shadow(color = glow.copy(alpha = 0.55F), blurRadius = 18F),
    )
  }
}

private class CoverBrightness(
  val top: Float,
  val bottom: Float,
)

@Composable
private fun rememberCoverBrightness(
  cover: String?,
  visibleWidth: Float,
): CoverBrightness? {
  val context = LocalContext.current
  val brightness by
    produceState<CoverBrightness?>(null, cover, visibleWidth) {
      if (cover == null) return@produceState
      val request =
        ImageRequest.Builder(context)
          .data(cover)
          .size(BRIGHTNESS_SAMPLE_PX)
          .allowHardware(false)
          .memoryCachePolicy(CachePolicy.DISABLED)
          .build()
      val result = context.imageLoader.execute(request) as? SuccessResult ?: return@produceState
      value =
        withContext(Dispatchers.Default) {
          val bitmap = result.image.toBitmap()
          val pixels = IntArray(bitmap.width * bitmap.height)
          bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
          coverBrightness(pixels, bitmap.width, bitmap.height, visibleWidth)
        }
    }
  return brightness
}

/**
 * The cover fills the screen cropped to its middle, so only the visible band of [visibleWidth]
 * (screen width / height) counts. The text sits in the top and bottom parts.
 */
private fun coverBrightness(
  pixels: IntArray,
  width: Int,
  height: Int,
  visibleWidth: Float,
): CoverBrightness {
  val bandWidth = (height * visibleWidth).toInt().coerceIn(1, width)
  val left = (width - bandWidth) / 2
  fun average(fromY: Int, toY: Int): Float {
    var sum = 0F
    var count = 0
    for (y in fromY until toY) {
      for (x in left until left + bandWidth) {
        sum += Color(pixels[y * width + x]).luminance()
        count++
      }
    }
    return if (count == 0) 0F else sum / count
  }
  return CoverBrightness(
    top = average(0, (height * 0.36F).toInt()),
    bottom = average((height * 0.6F).toInt(), height),
  )
}

@Composable
private fun AmbientTitle(
  viewState: BookPlayViewState,
  ink: AmbientInk,
  modifier: Modifier = Modifier,
) {
  Column(modifier) {
    viewState.author?.let { author ->
      Text(
        text = author.uppercase(),
        color = ink.text.copy(alpha = 0.85F),
        style =
          TextStyle(
            fontSize = 11.sp,
            letterSpacing = 0.32.em,
            fontWeight = FontWeight.Medium,
            shadow = ink.shadow,
          ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(Modifier.height(14.dp))
    }
    val titleSize = if (viewState.title.length > 28) 40.sp else 56.sp
    Text(
      text = viewState.title,
      color = ink.text,
      style =
        TextStyle(
          fontFamily = FontFamily.Serif,
          fontStyle = FontStyle.Italic,
          fontWeight = FontWeight.Light,
          fontSize = titleSize,
          lineHeight = titleSize * 1.02F,
          shadow = ink.shadow,
        ),
      maxLines = 4,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun AmbientProgress(
  viewState: BookPlayViewState,
  ink: AmbientInk,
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
  val small = TextStyle(fontSize = 12.sp, letterSpacing = 0.08.em, shadow = ink.shadow)
  Column(modifier.fillMaxWidth()) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      if (viewState.chapterCount > 1) {
        val chapter = stringResource(R.string.playback_chapter_unnamed, viewState.chapterNumber)
        Text(
          text = listOfNotNull(chapter, viewState.chapterName).joinToString(" · "),
          color = ink.text.copy(alpha = 0.85F),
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
        color = ink.text.copy(alpha = 0.65F),
        style = small.copy(fontFeatureSettings = "tnum"),
        maxLines = 1,
      )
    }
    Spacer(Modifier.height(6.dp))
    Text(
      text =
        buildAnnotatedString {
          append(percent.take(wholeEnd))
          withStyle(SpanStyle(fontSize = 40.sp, color = ink.accent)) {
            append(percent.drop(wholeEnd))
          }
        },
      color = ink.text,
      style =
        TextStyle(
          fontFamily = FontFamily.Serif,
          fontWeight = FontWeight.Light,
          fontSize = 96.sp,
          lineHeight = 96.sp,
          shadow = ink.shadow,
        ),
      maxLines = 1,
    )
    Text(
      text = stringResource(R.string.playback_ambient_book_progress).uppercase(),
      color = ink.text.copy(alpha = 0.65F),
      style = TextStyle(fontSize = 11.sp, letterSpacing = 0.2.em, shadow = ink.shadow),
    )
  }
}

@Composable
private fun ChapterLine(
  progress: Float,
  ink: AmbientInk,
  modifier: Modifier = Modifier,
) {
  Box(modifier.fillMaxWidth().height(4.dp).background(ink.text.copy(alpha = 0.18F))) {
    Box(Modifier.fillMaxWidth(progress).height(4.dp).background(ink.accent))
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
