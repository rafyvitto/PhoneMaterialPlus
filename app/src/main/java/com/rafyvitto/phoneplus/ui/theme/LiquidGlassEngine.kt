package com.rafyvitto.phoneplus.ui.theme

import android.content.Context
import android.graphics.RuntimeShader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import android.view.Surface
import android.view.WindowManager
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.hypot
import kotlin.math.min

/**
 * 2D normalized light direction vector driving Liquid Glass specular rim lobes.
 * Defaults to (0.866, 0.5) — the 30° / 210° dual bright corner angle from iOS 26 / QWEA0 Liquid Glass.
 */
@Immutable
data class LiquidLightVector(
    val x: Float = DEFAULT_X,
    val y: Float = DEFAULT_Y,
) {
    companion object {
        const val DEFAULT_X = 0.866f
        const val DEFAULT_Y = 0.5f
        val Default = LiquidLightVector(DEFAULT_X, DEFAULT_Y)
    }
}

/**
 * Holds a live [State] of the active light vector so Liquid Glass modifiers can read it purely in
 * the GPU draw phase (`drawWithContent`) with 60 fps updates and zero Compose recomposition.
 */
val LocalLiquidLightState = compositionLocalOf<State<LiquidLightVector>> {
    mutableStateOf(LiquidLightVector.Default)
}

/**
 * Pure math helpers ported from QWEA0/Liquid-Glass-Android's `LightSourceController` &
 * `GlassLensRenderer` so sensor remapping, smoothing, and parameter clamping are deterministic
 * and directly unit-testable on the JVM.
 */
object LiquidLightMath {
    const val DEAD_ZONE = 0.08f
    const val LOW_PASS_ALPHA = 0.48f
    const val ACTIVE_EMIT_INTERVAL_MS = 16L
    const val IDLE_CHECK_INTERVAL_MS = 200L
    const val STILL_RAW_DELTA_THRESHOLD = 0.14f
    const val WAKE_RAW_DELTA_THRESHOLD = 0.24f
    const val EMIT_DELTA_THRESHOLD = 0.014f
    const val STILL_TIMEOUT_MS = 1_200L

    /**
     * Maps raw Android gravity/accelerometer X/Y values (sensor coordinates) into screen-space
     * normalized light direction according to display rotation.
     *
     * Amplifies lateral & pitch tilt around a natural handheld viewing angle so gentle 10°–25°
     * wrist tilts visibly sweep specular highlights & chromatic fringes all around glass rims.
     */
    fun remapToScreenLight(
        rawX: Float,
        rawY: Float,
        rotation: Int,
    ): Pair<Float, Float> {
        val sx: Float
        val sy: Float
        when (rotation) {
            Surface.ROTATION_90 -> {
                sx = -rawY
                sy = rawX
            }
            Surface.ROTATION_180 -> {
                sx = -rawX
                sy = -rawY
            }
            Surface.ROTATION_270 -> {
                sx = rawY
                sy = -rawX
            }
            else -> {
                sx = rawX
                sy = rawY
            }
        }
        val rawMag = hypot(sx, sy)
        if (rawMag < DEAD_ZONE * SensorManager.GRAVITY_EARTH) {
            return LiquidLightVector.DEFAULT_X to LiquidLightVector.DEFAULT_Y
        }

        // Center pitch around ~45° handheld posture (~5.2 m/s² on Y) and amplify X/Y sensitivity
        // so normal wrist tilts smoothly orbit the specular rim lobes 360° around every surface.
        val boostedX = -sx * 2.4f
        val boostedY = (sy - 4.4f) * 1.9f
        val boostedMag = hypot(boostedX, boostedY)
        return if (boostedMag > 0.35f) {
            (boostedX / boostedMag) to (boostedY / boostedMag)
        } else {
            (-sx / rawMag) to (sy / rawMag)
        }
    }

    /** Exponential low-pass filter with renormalization onto the unit circle. */
    fun smoothAndNormalize(
        currentX: Float,
        currentY: Float,
        targetX: Float,
        targetY: Float,
        alpha: Float = LOW_PASS_ALPHA,
    ): LiquidLightVector {
        val nx = currentX + alpha * (targetX - currentX)
        val ny = currentY + alpha * (targetY - currentY)
        val len = hypot(nx, ny)
        return if (len > 0.001f) {
            LiquidLightVector(nx / len, ny / len)
        } else {
            LiquidLightVector.Default
        }
    }

    /**
     * Returns true when raw gravity/accelerometer tilt changed enough to represent intentional
     * device movement rather than resting sensor noise or micro-tremor.
     */
    fun hasSignificantRawMotion(
        prevRawX: Float,
        prevRawY: Float,
        rawX: Float,
        rawY: Float,
        isIdle: Boolean,
    ): Boolean {
        if (prevRawX.isNaN() || prevRawY.isNaN()) return true
        val delta = kotlin.math.abs(rawX - prevRawX) + kotlin.math.abs(rawY - prevRawY)
        val threshold = if (isIdle) WAKE_RAW_DELTA_THRESHOLD else STILL_RAW_DELTA_THRESHOLD
        return delta >= threshold
    }

    /**
     * Returns true when the smoothed light direction moved enough to justify invalidating the
     * GPU draw layer (prevents sub-pixel sensor jitter from forcing constant 60 fps redraws).
     */
    fun shouldEmitVectorUpdate(
        current: LiquidLightVector,
        next: LiquidLightVector,
    ): Boolean = kotlin.math.abs(next.x - current.x) > EMIT_DELTA_THRESHOLD ||
        kotlin.math.abs(next.y - current.y) > EMIT_DELTA_THRESHOLD

    /**
     * Returns true once the device has been still for [STILL_TIMEOUT_MS] and the smoothed vector
     * has converged near the target, allowing the sensor to drop to low-power idle cadence and
     * letting LTPO displays step down to 1–10 Hz.
     */
    fun shouldEnterIdle(
        nowMs: Long,
        lastMotionMs: Long,
        current: LiquidLightVector,
        targetX: Float,
        targetY: Float,
    ): Boolean {
        if (nowMs - lastMotionMs < STILL_TIMEOUT_MS) return false
        val converged = kotlin.math.abs(targetX - current.x) <= EMIT_DELTA_THRESHOLD * 1.5f &&
            kotlin.math.abs(targetY - current.y) <= EMIT_DELTA_THRESHOLD * 1.5f
        return converged
    }

    /** Clamps the user-configurable refraction/dispersion intensity cleanly to [0, 1]. */
    fun clampRefractionStrength(value: Float): Float = value.coerceIn(0f, 1f)
}

/**
 * Lifecycle-aware gravity/accelerometer light source controller ported from
 * QWEA0/Liquid-Glass-Android (`LightSourceController.kt`), optimized for low battery usage:
 *
 * - Only registers the hardware sensor while [enabled] is true AND the host lifecycle is RESUMED.
 * - Uses [SensorManager.SENSOR_DELAY_UI] (~30 Hz active updates) instead of `SENSOR_DELAY_GAME`.
 * - Automatically transitions into a low-power still/idle state ([SensorManager.SENSOR_DELAY_NORMAL]
 *   with hardware FIFO batching and zero GPU draw invalidations) after 1.2s of stillness so LTPO
 *   displays can drop to 1–10 Hz on the Home screen, waking immediately when tilted again.
 */
@Composable
fun rememberLiquidLightDirection(enabled: Boolean): State<LiquidLightVector> {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val lightState = remember { mutableStateOf(LiquidLightVector.Default) }

    DisposableEffect(context, lifecycleOwner, enabled) {
        if (!enabled) {
            lightState.value = LiquidLightVector.Default
            return@DisposableEffect onDispose {}
        }

        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        if (sensorManager == null || sensor == null) {
            lightState.value = LiquidLightVector.Default
            return@DisposableEffect onDispose {}
        }

        val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        var registered = false
        var isIdleMode = false
        var lastEmitMs = 0L
        var lastMotionMs = System.currentTimeMillis()
        var lastRawX = Float.NaN
        var lastRawY = Float.NaN

        var listener: SensorEventListener? = null

        fun registerWithRate(idle: Boolean) {
            val activeListener = listener ?: return
            if (registered) {
                sensorManager.unregisterListener(activeListener)
                registered = false
            }
            registered = if (idle) {
                sensorManager.registerListener(
                    activeListener,
                    sensor,
                    SensorManager.SENSOR_DELAY_NORMAL,
                    250_000,
                )
            } else {
                sensorManager.registerListener(
                    activeListener,
                    sensor,
                    SensorManager.SENSOR_DELAY_UI,
                )
            }
        }

        listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val now = System.currentTimeMillis()
                val minInterval = if (isIdleMode) {
                    LiquidLightMath.IDLE_CHECK_INTERVAL_MS
                } else {
                    LiquidLightMath.ACTIVE_EMIT_INTERVAL_MS
                }
                if (now - lastEmitMs < minInterval) return
                lastEmitMs = now

                val rawX = event.values[0]
                val rawY = event.values[1]
                val moved = LiquidLightMath.hasSignificantRawMotion(
                    prevRawX = lastRawX,
                    prevRawY = lastRawY,
                    rawX = rawX,
                    rawY = rawY,
                    isIdle = isIdleMode,
                )

                if (isIdleMode) {
                    if (!moved) return
                    // Intentional tilt detected: wake back up to responsive UI rate
                    isIdleMode = false
                    lastMotionMs = now
                    lastRawX = rawX
                    lastRawY = rawY
                    registerWithRate(false)
                } else if (moved) {
                    lastMotionMs = now
                    lastRawX = rawX
                    lastRawY = rawY
                }

                val rotation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
                    val display = dm?.getDisplay(Display.DEFAULT_DISPLAY) ?: runCatching { context.display }.getOrNull()
                    display?.rotation ?: Surface.ROTATION_0
                } else {
                    @Suppress("DEPRECATION")
                    windowManager?.defaultDisplay?.rotation ?: Surface.ROTATION_0
                }

                val (tx, ty) = LiquidLightMath.remapToScreenLight(
                    rawX = rawX,
                    rawY = rawY,
                    rotation = rotation,
                )
                val cur = lightState.value
                val next = LiquidLightMath.smoothAndNormalize(cur.x, cur.y, tx, ty)
                if (LiquidLightMath.shouldEmitVectorUpdate(cur, next)) {
                    lightState.value = next
                } else if (LiquidLightMath.shouldEnterIdle(now, lastMotionMs, cur, tx, ty)) {
                    isIdleMode = true
                    lastRawX = rawX
                    lastRawY = rawY
                    registerWithRate(true)
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        fun startSensor() {
            if (!registered) {
                isIdleMode = false
                lastMotionMs = System.currentTimeMillis()
                lastEmitMs = 0L
                lastRawX = Float.NaN
                lastRawY = Float.NaN
                registerWithRate(false)
            }
        }

        fun stopSensor() {
            if (registered) {
                listener?.let { sensorManager.unregisterListener(it) }
                registered = false
                isIdleMode = false
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> startSensor()
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> stopSensor()
                else -> Unit
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            startSensor()
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            stopSensor()
        }
    }

    return lightState
}

/**
 * API 33+ AGSL RuntimeShader ported from QWEA0/Liquid-Glass-Android (`GlassLensRenderer.kt`):
 * - Density-scaled rounded-rectangle Signed Distance Field `sdRoundedBox4` with per-corner radii
 * - Screen-space numerical SDF gradient surface normal `n`
 * - Inverse-power gravitational-lens bevel thickness profile
 * - Two symmetric tilt-reactive specular lobes `dot(n, -lightDir)` + `dot(n, lightDir)` (incident & back-wall reflection)
 * - Sweeping internal liquid caustic gloss aligned with `lightDir`
 * - Prismatic RGB chromatic dispersion bezel fringe with true premultiplied RGBA output
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal object LiquidGlassAgsl {
    const val SPECULAR_LENS_RIM_AGSL = """
        uniform float2 size;
        uniform float4 radii;          // TL, TR, BR, BL in px
        uniform float2 lightDir;       // normalized 2D specular light direction
        uniform float  specStrength;   // 0..1.5 specular lobe strength
        uniform float  dispersion;     // 0..1 prismatic chromatic fringe intensity
        uniform float  bevelPx;        // physical glass bezel thickness in px
        uniform float  density;        // display density (px per dp)
        uniform float  darkMode;       // 1.0 dark surface, 0.0 light surface

        float sdRoundedBox4(float2 p, float2 b, float4 r) {
            float rx = (p.x > 0.0) ? ((p.y > 0.0) ? r.z : r.y) : ((p.y > 0.0) ? r.w : r.x);
            float2 q = abs(p) - b + rx;
            return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - rx;
        }

        float lensSdf(float2 coord) {
            float2 halfSize = size * 0.5;
            return sdRoundedBox4(coord - halfSize, halfSize, radii);
        }

        half4 main(float2 coord) {
            float d = lensSdf(coord);
            float aa = max(1.2, 0.55 * density);
            float cov = clamp(0.5 - d / aa, 0.0, 1.0);
            if (cov <= 0.004) {
                return half4(0.0);
            }

            // Screen-space outward normal via SDF numerical gradient
            float eps = max(1.0, 0.5 * density);
            float2 n = float2(
                lensSdf(coord + float2(eps, 0.0)) - lensSdf(coord - float2(eps, 0.0)),
                lensSdf(coord + float2(0.0, eps)) - lensSdf(coord - float2(0.0, eps))
            );
            float nLen = length(n);
            n = (nLen > 0.0001) ? (n / nLen) : float2(0.0, -1.0);

            // Bevel profile: t = 0 at rim edge, t = 1 flat interior; inverse-power falloff
            float t = clamp(-d / max(bevelPx, 4.0 * density), 0.0, 1.0);
            float gB = pow(5.0, -2.0);
            float slope = (pow(1.0 + 4.0 * t, -2.0) - gB) / (1.0 - gB);

            // Dual symmetric angle lobes: bright incident side + internal back-wall reflection
            float facing = dot(n, -lightDir);
            float lobeF = pow(max(facing, 0.0), 3.2);
            float lobeB = pow(max(-facing, 0.0), 3.6);

            // Density-scaled crisp specular rim (~1.8 dp) + silky inward bezel bloom (~11 dp)
            float hairCenter = 1.05 * density;
            float hairHalfW = 1.55 * density;
            float hair = clamp(1.0 - abs(d + hairCenter) / hairHalfW, 0.0, 1.0) * cov;

            float bandW = clamp(bevelPx * 0.55, 5.0 * density, 16.0 * density);
            float glowStart = 0.8 * density;
            float glowIn = clamp((-d - glowStart) / (1.8 * density), 0.0, 1.0);
            float glow = glowIn * pow(clamp(1.0 - (-d - 1.6 * density) / bandW, 0.0, 1.0), 1.45) * cov;

            // Subtle ambient rim so glass silhouette stays crisp around all sides
            float baseRim = clamp(1.0 - abs(d + 0.85 * density) / (1.15 * density), 0.0, 1.0)
                            * cov * mix(0.28, 0.20, darkMode);

            // Sweeping internal liquid caustic sheen gliding smoothly across the surface as phone tilts
            float2 normPos = (coord - size * 0.5) / max(size * 0.5, float2(1.0));
            float sweep = clamp(dot(normPos, -lightDir) * 0.5 + 0.5, 0.0, 1.0);
            float caustic = pow(sweep, 2.2) * (0.14 + 0.10 * (1.0 - t)) * cov;

            float specIntensity = (hair * (0.95 * lobeF + 0.72 * lobeB)
                                   + glow * (0.38 * lobeF + 0.16 * lobeB)
                                   + baseRim
                                   + caustic) * specStrength;

            // Prismatic RGB chromatic dispersion fringe along the lit refracting bezel
            float dispLobe = (0.25 + 0.75 * (lobeF + lobeB)) * dispersion * cov;
            float rShift = clamp(1.0 - abs(d + 3.0 * density) / (2.8 * density), 0.0, 1.0);
            float gShift = clamp(1.0 - abs(d + 1.9 * density) / (2.4 * density), 0.0, 1.0);
            float bShift = clamp(1.0 - abs(d + 0.9 * density) / (2.2 * density), 0.0, 1.0);
            float3 chromaColor = float3(rShift * 0.58, gShift * 0.24, bShift * 0.72) * dispLobe * slope * specStrength;

            float3 whiteSpec = float3(1.0, 0.99, 1.0) * specIntensity;
            float3 combined = clamp(whiteSpec + chromaColor, float3(0.0), float3(1.0));
            float outAlpha = clamp(max(combined.r, max(combined.g, combined.b)), 0.0, 0.96);
            if (outAlpha <= 0.002) {
                return half4(0.0);
            }
            // Normalized unpremultiplied tint -> exact premultiplied output for Skia/AGSL
            float3 normRgb = combined / outAlpha;
            return half4(half3(normRgb * outAlpha), half(outAlpha));
        }
    """

    @Volatile
    private var shaderUnavailable = false

    /** Compiles the rim AGSL once per process to learn whether the device supports it. */
    val rimShaderSupported: Boolean by lazy { createRimShader() != null }

    fun createRimShader(): RuntimeShader? {
        if (shaderUnavailable) return null
        return try {
            RuntimeShader(SPECULAR_LENS_RIM_AGSL)
        } catch (_: Throwable) {
            shaderUnavailable = true
            null
        }
    }
}

/**
 * Extracts per-corner pixel radii (TL, TR, BR, BL) from any Compose [Shape] outline for the
 * QWEA0 SDF AGSL lens shader.
 */
private fun extractCornerRadiiPx(
    outline: Outline,
    width: Float,
    height: Float,
): FloatArray {
    val maxR = (min(width, height) * 0.5f).coerceAtLeast(1f)
    return when (outline) {
        is Outline.Rounded -> {
            val rr: RoundRect = outline.roundRect
            floatArrayOf(
                rr.topLeftCornerRadius.x.coerceIn(0f, maxR),
                rr.topRightCornerRadius.x.coerceIn(0f, maxR),
                rr.bottomRightCornerRadius.x.coerceIn(0f, maxR),
                rr.bottomLeftCornerRadius.x.coerceIn(0f, maxR),
            )
        }
        is Outline.Rectangle -> floatArrayOf(0f, 0f, 0f, 0f)
        is Outline.Generic -> {
            val r = (min(width, height) * 0.34f).coerceIn(0f, maxR)
            floatArrayOf(r, r, r, r)
        }
    }
}

/**
 * Applies the QWEA0/Liquid-Glass-Android API 33+ AGSL SDF specular rim, dual-lobe tilt-reactive
 * lighting, sweeping liquid caustic gloss, and prismatic RGB chromatic dispersion bezel to any
 * Compose surface.
 *
 * Reads [LocalLiquidLightState] directly inside `drawWithContent` so tilt updates animate smoothly
 * at 60 fps in the GPU draw phase without recomposing the UI tree.
 */
fun Modifier.liquidGlassLensRim(
    shape: Shape,
    enabled: Boolean,
    dark: Boolean = true,
    specStrength: Float = 0.9f,
    dispersion: Float = 0.72f,
    rimAlpha: Float = 0.24f,
): Modifier {
    if (!enabled || specStrength <= 0.01f) return this
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return this.glassEdge(
            shape = shape,
            enabled = true,
            strength = specStrength,
            rimAlpha = rimAlpha,
        )
    }

    if (!LiquidGlassAgsl.rimShaderSupported) {
        return this.glassEdge(
            shape = shape,
            enabled = true,
            strength = specStrength,
            rimAlpha = rimAlpha,
        )
    }
    return this then LiquidGlassLensRimElement(
        shape = shape,
        dark = dark,
        specStrength = specStrength.coerceIn(0f, 1.5f),
        dispersion = LiquidLightMath.clampRefractionStrength(dispersion),
    )
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private data class LiquidGlassLensRimElement(
    val shape: Shape,
    val dark: Boolean,
    val specStrength: Float,
    val dispersion: Float,
) : ModifierNodeElement<LiquidGlassLensRimNode>() {
    override fun create() = LiquidGlassLensRimNode(shape, dark, specStrength, dispersion)

    override fun update(node: LiquidGlassLensRimNode) {
        node.update(shape, dark, specStrength, dispersion)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "liquidGlassLensRim"
    }
}

/**
 * Modifier.Node lens rim. Owns its [RuntimeShader] and [ShaderBrush] and caches the corner radii
 * per size / shape, so the 60 fps tilt-driven redraws allocate nothing. The light vector is read
 * from [LocalLiquidLightState] inside draw, so tilt changes only redraw (no recomposition).
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class LiquidGlassLensRimNode(
    private var shape: Shape,
    private var dark: Boolean,
    private var specStrength: Float,
    private var dispersion: Float,
) : Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {
    private val shader: RuntimeShader? = LiquidGlassAgsl.createRimShader()
    private val brush: ShaderBrush? = shader?.let { ShaderBrush(it) }

    private var radii: FloatArray? = null
    private var radiiSize = Size.Unspecified
    private var radiiDirection: LayoutDirection? = null
    private var radiiDensity = 0f

    fun update(shape: Shape, dark: Boolean, specStrength: Float, dispersion: Float) {
        if (shape != this.shape) radii = null
        this.shape = shape
        this.dark = dark
        this.specStrength = specStrength
        this.dispersion = dispersion
        invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val s = shader ?: return
        val b = brush ?: return
        if (size.width <= 1f || size.height <= 1f) return

        var r = radii
        if (r == null || radiiSize != size || radiiDirection != layoutDirection || radiiDensity != density) {
            r = extractCornerRadiiPx(shape.createOutline(size, layoutDirection, this), size.width, size.height)
            radii = r
            radiiSize = size
            radiiDirection = layoutDirection
            radiiDensity = density
        }
        val lightDir = currentValueOf(LocalLiquidLightState).value
        val bevelPx = (min(size.width, size.height) * 0.30f)
            .coerceIn(10f * density, 32f * density)
        s.setFloatUniform("size", size.width, size.height)
        s.setFloatUniform("radii", r[0], r[1], r[2], r[3])
        s.setFloatUniform("lightDir", lightDir.x, lightDir.y)
        s.setFloatUniform("specStrength", specStrength)
        s.setFloatUniform("dispersion", dispersion)
        s.setFloatUniform("bevelPx", bevelPx)
        s.setFloatUniform("density", density)
        s.setFloatUniform("darkMode", if (dark) 1f else 0f)
        drawRect(brush = b)
    }
}
