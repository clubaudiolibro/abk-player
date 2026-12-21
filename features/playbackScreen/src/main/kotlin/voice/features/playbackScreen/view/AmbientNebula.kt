package voice.features.playbackScreen.view

import android.text.format.DateFormat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import voice.core.strings.R
import voice.core.ui.LocalAmbientCoverSeedColors
import voice.core.ui.LocalCoverSeedColors
import voice.core.ui.R as UiR
import voice.core.ui.VoiceBlue
import voice.core.ui.coverColorScheme
import voice.core.ui.formatTime
import voice.core.ui.rememberCoverSeedColor
import voice.core.ui.rememberFullSizeCoverRequest
import voice.features.playbackScreen.BookPlayViewState

// one turn of the cover a minute
private const val DEGREES_PER_SECOND = 6F

// with more chapters the stars would melt into a line
private const val MAX_CHAPTER_STARS = 120
private const val STAR_COUNT = 110

/**
 * The "Nebula" ambient screen: the cover turns slowly as a disc in a nebula of its colors. Around
 * it each chapter is a star, lit once listened, and the current chapter is a glowing trail. The
 * thin outer ring is the whole book.
 */
@Composable
internal fun NebulaAmbient(
  viewState: BookPlayViewState,
  onDismiss: () -> Unit,
) {
  var dimmed by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) {
    delay(15.seconds)
    dimmed = true
  }
  val dim by animateFloatAsState(if (dimmed) DIM_ALPHA else 0F, tween(3000), label = "nebulaDim")
  val clock by rememberNebulaClock()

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
  CompositionLocalProvider(LocalCoverSeedColors provides LocalAmbientCoverSeedColors.current) {
    val seed = rememberCoverSeedColor(viewState.cover)
    val scheme = remember(seed) { coverColorScheme(seed ?: VoiceBlue, dark = true) }
    NebulaContent(
      viewState = viewState,
      onDismiss = onDismiss,
      clock = { clock },
      dim = { dim },
      shift = { Offset(shiftX, shiftY) },
      accent = scheme.primary,
      glow = listOf(scheme.primaryContainer, scheme.tertiary),
    )
  }
}

@Composable
private fun NebulaContent(
  viewState: BookPlayViewState,
  onDismiss: () -> Unit,
  clock: () -> Float,
  dim: () -> Float,
  shift: () -> Offset,
  accent: Color,
  glow: List<Color>,
) {
  val density = LocalDensity.current
  val shifted = Modifier.graphicsLayer {
    translationX = with(density) { shift().x.dp.toPx() }
    translationY = with(density) { shift().y.dp.toPx() }
  }
  Box(Modifier.fillMaxSize().background(Color.Black).dismissOnTap(onDismiss)) {
    Stars(clock = clock, modifier = Modifier.fillMaxSize())
    Column(
      Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Spacer(Modifier.height(24.dp))
      NebulaClockText(shifted)
      Orbit(
        viewState = viewState,
        clock = clock,
        accent = accent,
        glow = glow,
        modifier = Modifier.weight(1F).fillMaxWidth(),
      )
      NebulaText(
        viewState = viewState,
        accent = accent,
        modifier = Modifier.padding(start = 32.dp, end = 32.dp, bottom = 40.dp).then(shifted),
      )
    }
    Box(Modifier.fillMaxSize().drawBehind { drawRect(Color.Black.copy(alpha = dim())) })
  }
}

/** Seconds since the screen opened. */
@Composable
private fun rememberNebulaClock(): State<Float> {
  val time = remember { mutableFloatStateOf(0F) }
  LaunchedEffect(time) {
    var last = withFrameNanos { it }
    while (true) {
      val frame = withFrameNanos { it }
      time.floatValue += (frame - last) / 1_000_000_000F
      last = frame
    }
  }
  return time
}

@Composable
private fun NebulaClockText(modifier: Modifier = Modifier) {
  val context = LocalContext.current
  val formatter =
    remember(context) {
      DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm")
    }
  val time by
    produceState(LocalTime.now().format(formatter), formatter) {
      while (true) {
        val now = LocalTime.now()
        value = now.format(formatter)
        delay((60 - now.second).seconds)
      }
    }
  Text(
    text = time,
    modifier = modifier,
    color = Color.White.copy(alpha = 0.6F),
    style =
      TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.Light,
        letterSpacing = 0.33.em,
        fontFeatureSettings = "tnum",
      ),
  )
}

private class Star(
  val x: Float,
  val y: Float,
  val radius: Float,
  val phase: Float,
  val speed: Float,
)

@Composable
private fun Stars(
  clock: () -> Float,
  modifier: Modifier = Modifier,
) {
  val stars = remember {
    val random = Random(7)
    List(STAR_COUNT) {
      Star(
        x = random.nextFloat(),
        y = random.nextFloat() * 0.66F,
        radius = random.nextFloat() * 0.9F + 0.2F,
        phase = random.nextFloat() * 2 * PI.toFloat(),
        speed = 0.5F + random.nextFloat(),
      )
    }
  }
  Canvas(modifier) {
    val t = clock()
    stars.forEach { star ->
      val twinkle = sin(t * star.speed + star.phase)
      drawCircle(
        color = Color.White,
        alpha = ((0.25F + 0.35F * twinkle * twinkle) * star.radius).coerceIn(0F, 1F),
        radius = star.radius.dp.toPx(),
        center = Offset(star.x * size.width, star.y * size.height),
      )
    }
  }
}

@Composable
private fun Orbit(
  viewState: BookPlayViewState,
  clock: () -> Float,
  accent: Color,
  glow: List<Color>,
  modifier: Modifier = Modifier,
) {
  val brushes = remember(accent, glow) { NebulaBrushes(accent, glow) }
  BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
    val ring = min(maxWidth.value, maxHeight.value) * 0.42F
    val disc = (ring * 0.76F * 2).dp
    Box(
      Modifier.fillMaxSize().drawBehind {
        val t = clock()
        val center = this.center
        val ringPx = ring.dp.toPx()
        drawNebula(t, center, ringPx, brushes)
        // the disc's shadow
        drawGlow(
          brush = brushes.discShadow,
          center = center + Offset(0F, 12.dp.toPx()),
          radius = ringPx * 0.76F + 30.dp.toPx(),
        )
        drawBookRing(viewState.bookProgress, center, ringPx * 1.14F)
        drawChapterRing(viewState, t, center, ringPx, accent, brushes.trailHead)
      },
    )
    AsyncImage(
      model = rememberFullSizeCoverRequest(viewState.cover),
      contentDescription = null,
      contentScale = ContentScale.Crop,
      error = painterResource(UiR.drawable.album_art),
      modifier =
        Modifier.size(disc).graphicsLayer {
          rotationZ = (clock() * DEGREES_PER_SECOND) % 360F
          shape = CircleShape
          clip = true
        },
    )
    Canvas(Modifier.size(disc)) { drawDiscSheen() }
  }
}

// built once and moved around per frame, as every new gradient allocates a shader
private class NebulaBrushes(
  accent: Color,
  glow: List<Color>,
) {
  val firstCloud = glowBrush(0F to glow[0].copy(alpha = 0.75F))
  val secondCloud = glowBrush(0F to glow[1].copy(alpha = 0.22F))
  val accentCloud = glowBrush(0F to accent.copy(alpha = 0.1F))
  val discShadow = glowBrush(0.7F to Color.Black.copy(alpha = 0.8F))
  val trailHead = glowBrush(0F to accent.copy(alpha = 0.55F))
}

private fun glowBrush(from: Pair<Float, Color>): Brush =
  Brush.radialGradient(from, 1F to Color.Transparent, center = Offset.Zero, radius = 1F)

private fun DrawScope.drawGlow(
  brush: Brush,
  center: Offset,
  radius: Float,
) {
  withTransform({
    translate(left = center.x, top = center.y)
    scale(scaleX = radius, scaleY = radius, pivot = Offset.Zero)
  }) {
    drawCircle(brush = brush, radius = 1F, center = Offset.Zero)
  }
}

private fun DrawScope.drawNebula(
  t: Float,
  center: Offset,
  ring: Float,
  brushes: NebulaBrushes,
) {
  val drift = ring * 0.25F
  drawGlow(
    brush = brushes.firstCloud,
    center = center + Offset(drift * cos(t * 0.21F), -drift * 0.7F + drift * 0.5F * sin(t * 0.17F)),
    radius = ring * 1.9F,
  )
  drawGlow(
    brush = brushes.secondCloud,
    center = center + Offset(-drift * 1.4F + drift * 0.8F * sin(t * 0.13F), drift * 2.2F),
    radius = ring * 1.4F,
  )
  drawGlow(brush = brushes.accentCloud, center = center, radius = ring * 1.25F)
}

private fun DrawScope.drawBookRing(
  progress: Float,
  center: Offset,
  radius: Float,
) {
  val stroke = Stroke(width = 1.dp.toPx())
  drawCircle(Color.White.copy(alpha = 0.09F), radius, center, style = stroke)
  arc(center, radius, -90F, progress * 360F, Color.White.copy(alpha = 0.7F), stroke)
  val end = angle(-90F + progress * 360F)
  drawCircle(Color.White, 2.2.dp.toPx(), center + Offset(cos(end), sin(end)) * radius)
}

private fun DrawScope.drawChapterRing(
  viewState: BookPlayViewState,
  t: Float,
  center: Offset,
  radius: Float,
  accent: Color,
  headGlow: Brush,
) {
  val count = viewState.chapterCount.coerceAtLeast(1)
  val current = (viewState.chapterNumber - 1).coerceIn(0, count - 1)
  val chapterProgress =
    if (viewState.duration > Duration.ZERO) {
      (viewState.playedTime / viewState.duration).toFloat().coerceIn(0F, 1F)
    } else {
      0F
    }
  val gap = 360F / count
  if (count in 2..MAX_CHAPTER_STARS) {
    for (i in 0 until count) {
      if (i == current) continue
      val a = angle(-90F + i * gap)
      val at = center + Offset(cos(a), sin(a)) * radius
      if (i < current) {
        drawCircle(accent.copy(alpha = 0.3F), 4.5.dp.toPx(), at)
        drawCircle(accent, 2.3.dp.toPx(), at)
      } else {
        drawCircle(Color.White.copy(alpha = 0.28F), 1.4.dp.toPx(), at)
      }
    }
  }
  val start = -90F + current * gap
  val sweep = gap * chapterProgress
  // what's left of the chapter, faintly
  arc(
    center,
    radius,
    start + sweep,
    gap - sweep,
    Color.White.copy(alpha = 0.18F),
    Stroke(width = 1.dp.toPx()),
  )
  // the trail, with a soft glow under it
  arc(
    center,
    radius,
    start,
    sweep,
    accent.copy(alpha = 0.22F),
    Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round),
  )
  arc(center, radius, start, sweep, accent, Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round))
  val head = angle(start + sweep)
  val at = center + Offset(cos(head), sin(head)) * radius
  val pulse = 0.5F + 0.5F * sin(t * 2.2F)
  drawGlow(brush = headGlow, center = at, radius = (14 + 8 * pulse).dp.toPx())
  drawCircle(Color.White, (3 + 0.8F * pulse).dp.toPx(), at)
}

private fun DrawScope.drawDiscSheen() {
  val radius = size.minDimension / 2
  drawCircle(
    brush =
      Brush.sweepGradient(
        0F to Color.Transparent,
        0.08F to Color.White.copy(alpha = 0.16F),
        0.18F to Color.Transparent,
        0.5F to Color.Transparent,
        0.58F to Color.White.copy(alpha = 0.12F),
        0.68F to Color.Transparent,
        1F to Color.Transparent,
      ),
    radius = radius,
  )
  drawCircle(
    brush =
      Brush.radialGradient(
        0.6F to Color.Transparent,
        1F to Color.Black.copy(alpha = 0.35F),
        radius = radius,
      ),
    radius = radius,
  )
  drawCircle(Color.White.copy(alpha = 0.18F), radius, style = Stroke(width = 0.8.dp.toPx()))
  drawCircle(Color.Black, 5.dp.toPx())
  drawCircle(Color.White.copy(alpha = 0.25F), 5.dp.toPx(), style = Stroke(width = 1.dp.toPx()))
}

private fun DrawScope.arc(
  center: Offset,
  radius: Float,
  startDegrees: Float,
  sweepDegrees: Float,
  color: Color,
  stroke: Stroke,
) {
  if (sweepDegrees <= 0F) return
  drawArc(
    color = color,
    startAngle = startDegrees,
    sweepAngle = sweepDegrees,
    useCenter = false,
    topLeft = center - Offset(radius, radius),
    size = Size(radius * 2, radius * 2),
    style = stroke,
  )
}

private fun angle(degrees: Float): Float = degrees / 180F * PI.toFloat()

@Composable
private fun NebulaText(
  viewState: BookPlayViewState,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
    viewState.author?.let { author ->
      Text(
        text = author.uppercase(),
        color = Color.White.copy(alpha = 0.5F),
        style = TextStyle(fontSize = 10.sp, letterSpacing = 0.4.em, fontWeight = FontWeight.Medium),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(Modifier.height(10.dp))
    }
    val titleSize = if (viewState.title.length > 28) 28.sp else 36.sp
    Text(
      text = viewState.title,
      color = Color.White,
      textAlign = TextAlign.Center,
      style =
        TextStyle(
          fontFamily = FontFamily.Serif,
          fontStyle = FontStyle.Italic,
          fontWeight = FontWeight.Light,
          fontSize = titleSize,
          lineHeight = titleSize * 1.05F,
        ),
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
    Spacer(Modifier.height(12.dp))
    val time =
      formatTime(viewState.playedTime.inWholeMilliseconds, viewState.duration.inWholeMilliseconds) +
        " / " +
        formatTime(viewState.duration.inWholeMilliseconds)
    val chapter =
      if (viewState.chapterCount > 1) {
        stringResource(R.string.playback_chapter_unnamed, viewState.chapterNumber)
      } else {
        null
      }
    Text(
      text =
        buildAnnotatedString {
          if (chapter != null) {
            withStyle(SpanStyle(color = accent, fontWeight = FontWeight.SemiBold)) {
              append(chapter)
            }
            viewState.chapterName?.let { append(" · $it") }
            append("   ")
          }
          withStyle(SpanStyle(color = Color.White.copy(alpha = 0.45F))) { append(time) }
        },
      color = Color.White.copy(alpha = 0.65F),
      style = TextStyle(fontSize = 12.sp, fontFeatureSettings = "tnum"),
      textAlign = TextAlign.Center,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Spacer(Modifier.height(22.dp))
    val percent = listenedPercent(viewState.bookProgress.toDouble(), viewState.bookProgressDecimals)
    val firstDigit = percent.indexOfFirst { it.isDigit() }.coerceAtLeast(0)
    val wholeEnd = firstDigit + percent.drop(firstDigit).takeWhile { it.isDigit() }.length
    Text(
      text =
        buildAnnotatedString {
          append(percent.take(wholeEnd))
          withStyle(SpanStyle(fontSize = 26.sp, color = Color.White.copy(alpha = 0.55F))) {
            append(percent.drop(wholeEnd))
          }
        },
      color = Color.White,
      style =
        TextStyle(
          fontFamily = FontFamily.Serif,
          fontWeight = FontWeight.Light,
          fontSize = 58.sp,
          lineHeight = 58.sp,
        ),
      maxLines = 1,
    )
    Spacer(Modifier.height(6.dp))
    Text(
      text = stringResource(R.string.playback_ambient_book_progress).uppercase(),
      color = Color.White.copy(alpha = 0.4F),
      style = TextStyle(fontSize = 9.sp, letterSpacing = 0.35.em),
    )
  }
}
