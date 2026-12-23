package com.rafyvitto.phoneplus.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** One drifting colour blob of the hue backdrop. */
private class HueBlob(
    val hsv: FloatArray,
    val phase: Float,
    val freqX: Float,
    val freqY: Float,
    val ampX: Float,
    val ampY: Float,
    val radius: Float,
    val hueSwing: Float,
)

/** Pure maths for the hue backdrop, JVM unit-testable. */
object HueBlurMath {
    /** Wraps a hue in degrees into 0..360. */
    fun wrapHue(hue: Float): Float = ((hue % 360f) + 360f) % 360f

    /** Blob centre as a fraction of the canvas (0..1) for loop progress [t] in 0..1. */
    fun blobCenter(t: Float, phase: Float, freqX: Float, freqY: Float, ampX: Float, ampY: Float): Pair<Float, Float> {
        val a = 2f * PI.toFloat() * (t + phase)
        return (0.5f + ampX * sin(a * freqX)) to (0.5f + ampY * cos(a * freqY))
    }
}

/**
 * Subtle animated "hue blur" backdrop: a few large, very soft colour blobs drift slowly over [base]
 * while their hues sway a little, like an out-of-focus light field. It's drawn with radial
 * gradients (already blurred-looking) instead of a real-time blur, so it stays cheap.
 *
 * Animation runs in the draw phase only (no recomposition per frame), and stops when the system
 * "Remove animations" setting is on.
 *
 * @param colors the blob colours (2-4 work best), usually accent colours of the theme.
 * @param intensity blob opacity at the centre.
 */
@Composable
fun HueBlurBackground(
    base: Color,
    colors: List<Color>,
    modifier: Modifier = Modifier,
    intensity: Float = 0.30f,
    animated: Boolean = true,
) {
    val context = LocalContext.current
    val motionAllowed = remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
    val blobs = remember(colors) {
        colors.mapIndexed { i, c ->
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV(c.toArgb(), hsv)
            HueBlob(
                hsv = hsv,
                phase = i * 0.29f,
                freqX = if (i % 2 == 0) 1f else 2f,
                freqY = if (i % 2 == 0) 2f else 1f,
                ampX = 0.30f + 0.06f * (i % 3),
                ampY = 0.26f + 0.05f * ((i + 1) % 3),
                radius = 0.62f - 0.06f * (i % 3),
                hueSwing = if (i % 2 == 0) 22f else -22f,
            )
        }
    }
    val runAnimation = animated && motionAllowed
    val t: State<Float>
    val sway: State<Float>
    if (runAnimation) {
        val transition = rememberInfiniteTransition(label = "hueBlur")
        t = transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(durationMillis = 36_000, easing = LinearEasing)),
            label = "hueDrift",
        )
        sway = transition.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(durationMillis = 11_000, easing = LinearEasing), RepeatMode.Reverse),
            label = "hueSway",
        )
    } else {
        t = remember { mutableFloatStateOf(0.12f) }
        sway = remember { mutableFloatStateOf(0f) }
    }
    val scratch = remember { FloatArray(3) }

    Spacer(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(base)
                val progress = t.value
                val s = sway.value
                val maxDim = max(size.width, size.height)
                blobs.forEach { blob ->
                    val (fx, fy) = HueBlurMath.blobCenter(progress, blob.phase, blob.freqX, blob.freqY, blob.ampX, blob.ampY)
                    scratch[0] = HueBlurMath.wrapHue(blob.hsv[0] + blob.hueSwing * s)
                    scratch[1] = blob.hsv[1]
                    scratch[2] = blob.hsv[2]
                    val color = Color(android.graphics.Color.HSVToColor(scratch))
                    val center = Offset(fx * size.width, fy * size.height)
                    val radius = maxDim * blob.radius
                    drawCircle(
                        brush = Brush.radialGradient(
                            0f to color.copy(alpha = intensity),
                            0.45f to color.copy(alpha = intensity * 0.45f),
                            1f to Color.Transparent,
                            center = center,
                            radius = radius,
                        ),
                        radius = radius,
                        center = center,
                    )
                }
            },
    )
}
