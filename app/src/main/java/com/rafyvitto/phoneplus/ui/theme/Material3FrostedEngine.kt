package com.rafyvitto.phoneplus.ui.theme

import android.graphics.Paint
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.glass.GlassOptics
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.OpticalSizeValue
import dev.chrisbanes.haze.glass.SurfaceProfile
import dev.chrisbanes.haze.glass.hazeGlass
import kotlin.math.min

/*
 * Material 3 Frosted engine, ported from MotoFoldCher's `Material3FrostedEngine.kt`.
 *
 * Kept: the Haze 2 frosted blur and refractive glass backdrops, and the AGSL frosted-acrylic bevel
 * (with its Canvas fallback for Android 8-12). Left out: the launcher-only wallpaper sampling,
 * window blur-behind and drawer plumbing, since PhoneMaterial+ blurs its own content and hue backdrop.
 */

/** Pure calculations for the Frosted / Liquid Glass blur radii (from MotoFoldCher). */
object FrostedGlassMath {
    const val MIN_HAZE_BLUR_DP = 14f
    const val MAX_HAZE_BLUR_DP = 44f

    /** Maps a normalized blur strength (0..1) onto a creamy Haze blur radius in dp. */
    fun computeBlurRadiusDp(blurStrength: Float): Float {
        val clamped = blurStrength.coerceIn(0f, 1f)
        return MIN_HAZE_BLUR_DP + clamped * (MAX_HAZE_BLUR_DP - MIN_HAZE_BLUR_DP)
    }

    /** Liquid Glass uses a lighter blur so shapes stay recognisable through the glass. */
    fun computeLiquidBlurDp(blurStrength: Float): Float =
        (computeBlurRadiusDp(blurStrength) * 0.65f).coerceIn(8f, 24f)

    /** How far Liquid Glass pulls in content at its curved edge, in dp. */
    fun computeLiquidDisplacementDp(refractionStrength: Float): Float =
        8f + refractionStrength.coerceIn(0f, 1f) * 12f

    /** Chromatic aberration is capped at 0.22 (material-3-frosted guidance). */
    fun computeChromaticAberration(refractionStrength: Float): Float =
        (refractionStrength.coerceIn(0f, 1f) * 0.22f).coerceIn(0f, 0.22f)
}

/**
 * API 33+ AGSL Frosted Acrylic SDF Shader:
 * Recreates the studio frosted-glass look with:
 * 1. Airy luminous top-to-bottom milky frost scatter,
 * 2. Velvety ~9.5dp inner frosted bevel glow strongest along the top edge & curved top corners,
 * 3. Crisp ~1.4dp translucent ice-white outer hairline rim softly tapering down the sides,
 * 4. Subtle bead-blasted frosted micro-grain.
 */
private const val FROSTED_ACRYLIC_AGSL = """
uniform float2 uResolution;
uniform float4 uCornerRadii;
uniform float uSheenStrength;
uniform float uIsDark;
uniform float uDensity;

float sdRoundedBox4(float2 p, float2 b, float4 r) {
    float rad = (p.x > 0.0)
        ? ((p.y > 0.0) ? r.z : r.y)
        : ((p.y > 0.0) ? r.w : r.x);
    float2 q = abs(p) - b + rad;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - rad;
}

float hash21(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

half4 main(float2 fragCoord) {
    float2 size = max(uResolution, float2(2.0, 2.0));
    float2 halfSize = size * 0.5;
    float2 p = fragCoord - halfSize;
    float maxR = min(halfSize.x, halfSize.y);
    float4 r = clamp(uCornerRadii, float4(0.0), float4(maxR));

    float dist = sdRoundedBox4(p, halfSize, r);
    if (dist > 0.5) {
        return half4(0.0);
    }

    float depth = max(-dist, 0.0);
    float2 uv = clamp(fragCoord / size, float2(0.0), float2(1.0));
    float s = clamp(uSheenStrength, 0.0, 1.5);
    float dp = max(uDensity, 1.0);

    // 1. Airy top-to-bottom milky frost scatter
    float topGrad = pow(1.0 - uv.y, 1.45);
    float veilAlpha = mix(0.0, 0.08, topGrad) * mix(1.0, 0.68, uIsDark) * (0.45 + 0.55 * s);

    // 2. Signature thick velvety inner frost light-trap bevel (~9.5dp inward, brightest on top & corners)
    float bevelWidth = min(9.5 * dp, maxR * 0.22);
    float innerBevel = exp(-depth / max(bevelWidth, 1.0));
    float topLight = mix(0.24, 1.0, pow(1.0 - uv.y, 1.25));
    float edgeX = abs(uv.x * 2.0 - 1.0);
    float cornerBoost = 1.0 + 0.28 * pow(edgeX, 2.4) * pow(1.0 - uv.y, 0.8);
    float bevelAlpha = innerBevel * topLight * cornerBoost * mix(0.44, 0.34, uIsDark) * (0.55 + 0.45 * s);

    // 3. Crisp translucent ice-white outer hairline rim (~1.4dp)
    float rimWidth = 1.45 * dp;
    float outerRim = smoothstep(rimWidth, 0.0, depth);
    float rimLight = mix(0.28, 1.0, pow(1.0 - uv.y, 0.85));
    float rimAlpha = outerRim * rimLight * mix(0.86, 0.70, uIsDark) * (0.60 + 0.40 * s);

    // 4. Delicate bead-blasted frosted micro-grain
    float grain = (hash21(fragCoord) - 0.5) * mix(0.034, 0.026, uIsDark);

    float3 frostColor = mix(
        float3(0.95, 0.97, 1.0),
        float3(1.0, 1.0, 1.0),
        clamp(outerRim + innerBevel * 0.65, 0.0, 1.0)
    );
    float totalAlpha = clamp(veilAlpha + bevelAlpha + rimAlpha + grain, 0.0, 0.92);

    return half4(half3(frostColor * totalAlpha), half(totalAlpha));
}
"""

/**
 * Applies the frosted acrylic luminous bevel, crisp top-lit hairline rim, and micro-grain overlay.
 * Uses GPU AGSL [RuntimeShader] on Android 13+ (API 33+) and a crisp multi-layer native Canvas
 * bevel fallback on Android 10–12.
 */
fun Modifier.frostedAcrylicBevel(
    shape: Shape,
    enabled: Boolean,
    dark: Boolean = false,
    sheenStrength: Float = 0.85f,
): Modifier {
    if (!enabled) return this
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && frostedAcrylicShaderSupported) {
        this then FrostedAcrylicBevelElement(
            shape = shape,
            dark = dark,
            sheenStrength = sheenStrength,
        )
    } else {
        this.frostedAcrylicBevelFallback(
            shape = shape,
            dark = dark,
            sheenStrength = sheenStrength,
        )
    }
}

/** Compiles the AGSL once per process to learn whether the device supports it. */
private val frostedAcrylicShaderSupported: Boolean by lazy {
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && compileFrostedAcrylicShader() != null
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun compileFrostedAcrylicShader(): RuntimeShader? =
    runCatching { RuntimeShader(FROSTED_ACRYLIC_AGSL) }.getOrNull()

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private data class FrostedAcrylicBevelElement(
    val shape: Shape,
    val dark: Boolean,
    val sheenStrength: Float,
) : ModifierNodeElement<FrostedAcrylicBevelNode>() {
    override fun create() = FrostedAcrylicBevelNode(shape, dark, sheenStrength)

    override fun update(node: FrostedAcrylicBevelNode) {
        node.update(shape, dark, sheenStrength)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "frostedAcrylicBevel"
    }
}

/**
 * Modifier.Node AGSL bevel. Each node owns its own [RuntimeShader] (uniforms are per surface) and
 * caches the corner radii per size / shape, so steady-state frames allocate nothing.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class FrostedAcrylicBevelNode(
    private var shape: Shape,
    private var dark: Boolean,
    private var sheenStrength: Float,
) : Modifier.Node(), DrawModifierNode {
    private val shader: RuntimeShader? = compileFrostedAcrylicShader()
    private val brush: ShaderBrush? = shader?.let { ShaderBrush(it) }

    private var radiiValid = false
    private var radiiSize = Size.Unspecified
    private var radiiDirection: LayoutDirection? = null
    private var radiiDensity = 0f
    private var rTL = 0f
    private var rTR = 0f
    private var rBR = 0f
    private var rBL = 0f

    fun update(shape: Shape, dark: Boolean, sheenStrength: Float) {
        if (shape != this.shape) radiiValid = false
        this.shape = shape
        this.dark = dark
        this.sheenStrength = sheenStrength
        invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val s = shader ?: return
        val b = brush ?: return
        val w = size.width
        val h = size.height
        if (w <= 2f || h <= 2f) return

        if (!radiiValid || radiiSize != size || radiiDirection != layoutDirection || radiiDensity != density) {
            when (val outline = shape.createOutline(size, layoutDirection, this)) {
                is Outline.Rounded -> {
                    val rr: RoundRect = outline.roundRect
                    rTL = rr.topLeftCornerRadius.x
                    rTR = rr.topRightCornerRadius.x
                    rBR = rr.bottomRightCornerRadius.x
                    rBL = rr.bottomLeftCornerRadius.x
                }
                is Outline.Rectangle -> {
                    rTL = 0f; rTR = 0f; rBR = 0f; rBL = 0f
                }
                is Outline.Generic -> {
                    val r = min(w, h) * 0.30f
                    rTL = r; rTR = r; rBR = r; rBL = r
                }
            }
            radiiSize = size
            radiiDirection = layoutDirection
            radiiDensity = density
            radiiValid = true
        }
        s.setFloatUniform("uResolution", w, h)
        s.setFloatUniform("uCornerRadii", rTL, rTR, rBR, rBL)
        s.setFloatUniform("uSheenStrength", sheenStrength.coerceIn(0f, 1.5f))
        s.setFloatUniform("uIsDark", if (dark) 1f else 0f)
        s.setFloatUniform("uDensity", density)
        drawRect(brush = b)
    }
}

private fun Modifier.frostedAcrylicBevelFallback(
    shape: Shape,
    dark: Boolean,
    sheenStrength: Float,
): Modifier = this.drawWithCache {
    val path = Path().apply {
        addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache))
    }.asAndroidPath()
    val s = sheenStrength.coerceIn(0f, 1.4f)
    val h = size.height.coerceAtLeast(1f)

    // 1. Luminous top-to-bottom milky veil
    val topAlpha = ((if (dark) 0.06f else 0.10f) * s).coerceIn(0f, 0.16f)
    val midAlpha = ((if (dark) 0.02f else 0.04f) * s).coerceIn(0f, 0.08f)
    val botAlpha = 0f
    val frostPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = android.graphics.LinearGradient(
            0f, 0f, 0f, h,
            intArrayOf(
                android.graphics.Color.argb((topAlpha * 255f).toInt(), 255, 255, 255),
                android.graphics.Color.argb((midAlpha * 255f).toInt(), 245, 248, 255),
                android.graphics.Color.argb((botAlpha * 255f).toInt(), 234, 240, 252),
            ),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP,
        )
    }

    // 2. Soft inner frost bevel glow (~6dp stroke clipped inside the rounded perimeter)
    val innerGlowWidth = 7.dp.toPx()
    val innerGlowTop = ((if (dark) 0.24f else 0.36f) * (0.55f + 0.45f * s)).coerceIn(0.08f, 0.50f)
    val innerGlowBot = innerGlowTop * 0.22f
    val innerGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = innerGlowWidth
        shader = android.graphics.LinearGradient(
            0f, 0f, 0f, h,
            intArrayOf(
                android.graphics.Color.argb((innerGlowTop * 255f).toInt(), 255, 255, 255),
                android.graphics.Color.argb((innerGlowBot * 255f).toInt(), 255, 255, 255),
            ),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
        )
    }

    // 3. Crisp top-lit white outer hairline border
    val stroke = 1.25.dp.toPx()
    val borderTop = ((if (dark) 0.64f else 0.82f) * (0.60f + 0.40f * s)).coerceIn(0.18f, 0.90f)
    val borderBot = borderTop * 0.30f
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = stroke
        shader = android.graphics.LinearGradient(
            0f, 0f, 0f, h,
            intArrayOf(
                android.graphics.Color.argb((borderTop * 255f).toInt(), 255, 255, 255),
                android.graphics.Color.argb((borderTop * 0.58f * 255f).toInt(), 255, 255, 255),
                android.graphics.Color.argb((borderBot * 255f).toInt(), 255, 255, 255),
            ),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    val k = 1f - stroke / size.width.coerceAtLeast(1f)
    val cx = size.width / 2f
    val cy = size.height / 2f
    onDrawWithContent {
        drawContent()
        drawIntoCanvas { canvas ->
            val nc = canvas.nativeCanvas
            val saveCount = nc.save()
            nc.clipPath(path)
            nc.drawPath(path, frostPaint)
            nc.drawPath(path, innerGlowPaint)
            nc.restoreToCount(saveCount)

            nc.save()
            nc.scale(k, k, cx, cy)
            nc.drawPath(path, borderPaint)
            nc.restore()
        }
    }
}

/**
 * Real-time Haze 2 frosted blur over [hazeState] (from `marodriguezd/material-3-frosted` via
 * MotoFoldCher): creamy wide-radius Gaussian blur, a luminous milky tint, fine acrylic grain, and an
 * opaque tint fallback on devices where Haze can't blur.
 *
 * Does nothing unless the Frosted or Liquid Glass design system is active.
 */
@Composable
fun Modifier.material3FrostedBackdrop(
    hazeState: HazeState?,
    enabled: Boolean,
    blurStrength: Float = 0.75f,
    tintColor: Color? = null,
    tintAlpha: Float = 0.24f,
    noiseFactor: Float = 0.06f,
): Modifier {
    if (!enabled || hazeState == null || !LocalGlass.current.active) return this
    val cs = MaterialTheme.colorScheme
    val isDark = (LocalGlass.current.opaqueScheme ?: cs).surface.luminance() < 0.5f
    val baseTint = tintColor ?: if (isDark) {
        lerp(cs.surfaceContainerHigh.copy(alpha = 1f), Color(0xFFDDE6FF), 0.28f)
    } else {
        lerp(Color.White, cs.surfaceContainerLowest.copy(alpha = 1f), 0.25f)
    }
    val blurDp: Dp = FrostedGlassMath.computeBlurRadiusDp(blurStrength).dp
    val style = remember(baseTint, blurDp, noiseFactor, tintAlpha, isDark) {
        HazeBlurStyle {
            blurEnabled(true)
            blurRadius(blurDp)
            noiseFactor(noiseFactor.coerceIn(0f, 0.16f))
            backgroundColor(baseTint.copy(alpha = (tintAlpha * 0.42f).coerceIn(0.06f, 0.26f)))
            colorEffects(
                listOf(HazeColorEffect.tint(baseTint.copy(alpha = tintAlpha.coerceIn(0.08f, 0.46f)))),
            )
            fallbackColorEffect(HazeColorEffect.tint(baseTint.copy(alpha = if (isDark) 0.84f else 0.90f)))
        }
    }
    return this.hazeBlur(
        input = HazeInput.Backdrop(hazeState),
        style = style,
        performanceMode = HazePerformanceMode.Default,
    )
}

/**
 * Real-time Haze 2 refractive glass over [hazeState] (Liquid Glass, from MotoFoldCher): Material
 * surface tint, physical edge refraction and modest RGB chromatic aberration.
 *
 * Does nothing unless the Frosted or Liquid Glass design system is active.
 */
@OptIn(ExperimentalHazeApi::class)
@Composable
fun Modifier.liquidGlassHazeBackdrop(
    hazeState: HazeState?,
    shape: Shape,
    enabled: Boolean,
    blurStrength: Float = 0.75f,
    refractionStrength: Float = 0.72f,
    specularStrength: Float = 0.9f,
    containerColor: Color? = null,
    tintAlpha: Float = 0.14f,
    /** Colour washed over the glass. White reads as clear glass; an accent gives coloured glass. */
    tintColor: Color = Color.White,
    /** Width of the soft refracting rim. Keep it small on small controls or the edge smears. */
    edgeSoftness: Dp = 10.dp,
): Modifier {
    if (!enabled || hazeState == null || !LocalGlass.current.active) return this
    val cs = MaterialTheme.colorScheme
    val baseContainer = (containerColor ?: cs.surfaceContainerLow).copy(alpha = 1f)
    val blurDp: Dp = FrostedGlassMath.computeLiquidBlurDp(blurStrength).dp
    val clampedRefract = LiquidLightMath.clampRefractionStrength(refractionStrength)
    val displacementDp = FrostedGlassMath.computeLiquidDisplacementDp(clampedRefract)
    val clampedChroma = FrostedGlassMath.computeChromaticAberration(clampedRefract)
    val roundedShape = (shape as? RoundedCornerShape) ?: RoundedCornerShape(24.dp)
    val style = remember(baseContainer, tintAlpha, tintColor, edgeSoftness, roundedShape, specularStrength, clampedChroma, clampedRefract, blurDp, displacementDp) {
        GlassStyle.regular.then {
            backgroundColor(baseContainer.copy(alpha = (tintAlpha * 1.15f).coerceIn(0.14f, 0.36f)))
            tint(tintColor.copy(alpha = tintAlpha.coerceIn(0.08f, if (tintColor == Color.White) 0.26f else 0.55f)))
            shape(roundedShape)
            specularIntensity((specularStrength * 0.68f).coerceIn(0.15f, 1f))
            ambientResponse(0.45f)
            edgeSoftness(edgeSoftness)
            surfaceProfile(SurfaceProfile.Squircle)
            chromaticAberrationStrength(clampedChroma)
            optics(
                GlassOptics(
                    refractionStrength = clampedRefract,
                    refractionDisplacement = displacementDp.dp,
                    blurRadius = OpticalSizeValue.Fixed(blurDp),
                    refractionDetailIntensity = 0f,
                ),
            )
        }
    }
    return this.hazeGlass(
        input = HazeInput.Backdrop(hazeState),
        style = style,
        performanceMode = HazePerformanceMode.Default,
    )
}
