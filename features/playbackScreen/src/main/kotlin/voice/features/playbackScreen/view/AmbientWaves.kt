package voice.features.playbackScreen.view

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay

private const val WAVE_SPEED = 1.4F
private const val SLOW_SPEED = 0.15F
private val WaveStep = 4.dp
private val EdgeInset = 24.dp

/** Seconds of wave motion. When [slow], it runs at a fraction of the speed and fewer frames. */
@Composable
internal fun rememberWaveClock(slow: Boolean): State<Float> {
  val time = remember { mutableFloatStateOf(0F) }
  val speed by animateFloatAsState(if (slow) SLOW_SPEED else 1F, tween(3000), label = "waveSpeed")
  val currentSlow by rememberUpdatedState(slow)
  LaunchedEffect(time) {
    var last = withFrameNanos { it }
    while (true) {
      if (currentSlow) delay(100)
      val frame = withFrameNanos { it }
      time.floatValue += (frame - last) / 1_000_000_000F * speed
      last = frame
    }
  }
  return time
}

private class Wave(
  val amplitude: Dp,
  val length: Dp,
  val offset: Dp,
  val phaseSpeed: Float,
  val phaseShift: Float,
  val breathes: Boolean,
)

private val EdgeWave =
  Wave(
    amplitude = 9.dp,
    length = 330.dp,
    offset = 0.dp,
    phaseSpeed = 1F,
    phaseShift = 0F,
    breathes = true,
  )

private val LayerWaves =
  listOf(
    Wave(12.dp, 280.dp, (-6).dp, -1F, 1F, breathes = true),
    Wave(7.dp, 210.dp, 10.dp, 2F, 2F, breathes = false),
    Wave(6.dp, 170.dp, 22.dp, -2F, 0.5F, breathes = false),
  )

private fun DrawScope.waveY(
  wave: Wave,
  x: Float,
  time: Float,
  base: Float,
): Float {
  val phase = time * WAVE_SPEED * wave.phaseSpeed + wave.phaseShift
  val breathe = if (wave.breathes) 1F + 0.25F * sin(time * WAVE_SPEED) else 1F
  val amplitude = wave.amplitude.toPx() * breathe
  val angle = 2 * PI.toFloat() * x / wave.length.toPx()
  return base +
    wave.offset.toPx() +
    amplitude *
      (sin(angle + phase) +
        0.5F * sin(angle / 0.47F - 2 * phase) +
        0.25F * sin(angle / 0.23F + 3 * phase))
}

private fun DrawScope.wavePath(
  path: Path,
  wave: Wave,
  time: Float,
  base: Float,
  toY: Float,
) {
  path.rewind()
  path.moveTo(0F, toY)
  var x = 0F
  val step = WaveStep.toPx()
  while (x < size.width + step) {
    path.lineTo(x, waveY(wave, x, time, base))
    x += step
  }
  path.lineTo(size.width + step, toY)
  path.close()
}

/** Cuts the bottom of the cover along the moving edge wave. */
internal fun Modifier.waveEdge(clock: () -> Float): Modifier = drawWithCache {
  val path = Path()
  onDrawWithContent {
    wavePath(path, EdgeWave, clock(), base = size.height - EdgeInset.toPx(), toY = 0F)
    clipPath(path) { this@onDrawWithContent.drawContent() }
  }
}

private class Sparkle(
  val x: Float,
  val phase: Float,
  val size: Float,
  val drift: Float,
  val speed: Int,
)

/**
 * Translucent waves, a glowing crest and rising sparkles over the bottom edge of a square cover as
 * wide as the screen.
 */
@Composable
internal fun AmbientWaves(
  clock: () -> Float,
  crest: Color,
  waveColors: List<Color>,
  sparkleAlpha: () -> Float,
  modifier: Modifier = Modifier,
) {
  val sparkles = remember {
    val random = Random(seed = 7)
    List(26) {
      Sparkle(
        x = random.nextFloat(),
        phase = random.nextFloat(),
        size = 1F + random.nextFloat() * 2.4F,
        drift = random.nextFloat() - 0.5F,
        speed = 1 + random.nextInt(2),
      )
    }
  }
  val path = remember { Path() }
  Canvas(modifier) {
    val time = clock()
    val base = size.width - EdgeInset.toPx()
    LayerWaves.forEachIndexed { index, wave ->
      wavePath(path, wave, time, base, toY = size.height)
      drawPath(path, waveColors[index % waveColors.size])
    }
    path.rewind()
    var x = 0F
    val step = WaveStep.toPx()
    while (x < size.width + step) {
      val y = waveY(EdgeWave, x, time, base)
      if (x == 0F) path.moveTo(x, y) else path.lineTo(x, y)
      x += step
    }
    drawPath(
      path,
      crest.copy(alpha = 0.25F),
      style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round),
    )
    drawPath(path, crest.copy(alpha = 0.95F), style = Stroke(width = 1.4.dp.toPx()))

    val alpha = sparkleAlpha()
    if (alpha > 0F) {
      val wavePhase = time * WAVE_SPEED
      sparkles.forEachIndexed { index, sparkle ->
        val progress = (sparkle.phase + time * sparkle.speed * 0.22F) % 1F
        val startX = sparkle.x * size.width
        val center =
          Offset(
            x =
              startX +
                sparkle.drift * 30.dp.toPx() * progress +
                4.dp.toPx() * sin(2 * wavePhase + index),
            y = waveY(EdgeWave, startX, time, base) - 6.dp.toPx() - progress * 150.dp.toPx(),
          )
        val twinkle = 0.6F + 0.4F * sin(4 * wavePhase + index)
        drawCircle(
          color = crest,
          radius = sparkle.size.dp.toPx() * (1F - progress / 2),
          center = center,
          alpha = (sin(PI.toFloat() * progress) * 0.9F * twinkle * alpha).coerceIn(0F, 1F),
        )
      }
    }
  }
}
