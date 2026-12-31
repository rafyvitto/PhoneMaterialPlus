package com.rafyvitto.phoneplus.ui.theme

import android.graphics.ComposeShader
import android.graphics.PorterDuff
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import kotlin.math.min

/**
 * App-wide look, mirroring MotoFoldCher's launcher Design Systems.
 *
 * - [AURORA]: Signature Aurora Expressive: velvet plum surfaces, scalloped M3E medallions, and
 *   luminous orchid-to-cyan gradient rims derived from the app icon.
 * - [EXPRESSIVE]: solid Material 3 Expressive tonal surfaces.
 * - [FROSTED]: Material 3 Frosted: milky, heavily blurred acrylic with a lit bevel and fine grain.
 * - [LIQUID]: Liquid Glass: clear refractive glass with tilt-reactive specular rims.
 */
enum class DesignSystem(val key: String, val label: String, val description: String) {
    RED_CRIMSON("red_crimson", "Red Crimson", "Obsidian OLED surfaces & electric crimson telemetry"),
    AURORA("aurora", "Aurora Expressive", "Velvet plum surfaces, scalloped badges & orchid-cyan rims"),
    EXPRESSIVE("expressive", "Material 3 Expressive", "Solid tonal surfaces"),
    FROSTED("frosted", "Material 3 Frosted", "Milky frosted acrylic over a soft colour backdrop"),
    LIQUID("liquid", "Liquid Glass", "Clear refractive glass with highlights that follow the tilt of your phone"),
    ;

    val isGlass: Boolean get() = this == FROSTED || this == LIQUID
    val isAurora: Boolean get() = this == AURORA
    val isRedCrimson: Boolean get() = this == RED_CRIMSON
    /** Whether floating pill nav bar & custom dialpad FAB chrome should be used on Home. */
    val usesFloatingChrome: Boolean get() = isGlass || isAurora || isRedCrimson

    companion object {
        fun fromKey(key: String?): DesignSystem = entries.firstOrNull { it.key == key } ?: EXPRESSIVE
    }
}

/**
 * Glass state for the current subtree.
 *
 * [opaqueScheme] is the solid colour scheme, for popups (menus, dialogs, sheets) that float in their
 * own window, where there's no backdrop to blur and see-through surfaces would be unreadable.
 * [hazeState] is the Haze backdrop that floating chrome (search bar, dialpad, call buttons) blurs.
 */
@Immutable
data class GlassSpec(
    val mode: DesignSystem = DesignSystem.EXPRESSIVE,
    val dark: Boolean = false,
    val opaqueScheme: ColorScheme? = null,
    val hazeState: HazeState? = null,
    val auroraRimGlow: Float = AuroraMath.DEFAULT_RIM_GLOW,
    val scallopedBadges: Boolean = true,
    val crimsonAccent: RedCrimsonAccentPreset = RedCrimsonAccentPreset.CRIMSON,
    val crimsonSurfaceMode: RedCrimsonSurfaceMode = RedCrimsonSurfaceMode.OBSIDIAN,
    val crimsonPulseGlow: Float = RedCrimsonMath.DEFAULT_PULSE_GLOW,
) {
    val active: Boolean get() = mode.isGlass
    val isAurora: Boolean get() = mode.isAurora
    val isRedCrimson: Boolean get() = mode.isRedCrimson
    val usesFloatingChrome: Boolean get() = mode.usesFloatingChrome

    /**
     * On glass design systems, turns a solid accent container (primary, secondaryContainer,
     * errorContainer...) into tinted glass that is still clearly coloured. Already see-through
     * colours (the glass surface tokens) are returned unchanged. [strong] keeps more opacity for
     * filled primary actions, so their text stays readable.
     */
    fun tint(color: Color, strong: Boolean = false): Color =
        if (!active || color.alpha < 1f) color else color.copy(alpha = GlassMath.accentAlpha(mode, strong))
}

val LocalGlass = compositionLocalOf { GlassSpec() }

/** Pure glass math (from MotoFoldCher's `SettingsGlassMath`), JVM unit-testable. */
object GlassMath {
    /** How far secondary text moves toward the main text colour on glass (0 = unchanged). */
    const val SECONDARY_TEXT_BOOST = 0.45f

    /**
     * Surface-token alphas: lowest, low (rows/cards), container, high (search), highest, surface.
     * Liquid Glass is clearer than Frosted; every value stays high enough for readable text.
     */
    fun surfaceAlphas(mode: DesignSystem, dark: Boolean): FloatArray = when (mode) {
        DesignSystem.FROSTED -> if (dark) {
            floatArrayOf(0.40f, 0.48f, 0.54f, 0.60f, 0.68f, 0.55f)
        } else {
            floatArrayOf(0.40f, 0.50f, 0.56f, 0.62f, 0.70f, 0.55f)
        }
        DesignSystem.LIQUID -> if (dark) {
            floatArrayOf(0.16f, 0.24f, 0.28f, 0.34f, 0.42f, 0.30f)
        } else {
            floatArrayOf(0.20f, 0.30f, 0.34f, 0.40f, 0.48f, 0.26f)
        }
        DesignSystem.EXPRESSIVE, DesignSystem.AURORA, DesignSystem.RED_CRIMSON -> floatArrayOf(1f, 1f, 1f, 1f, 1f, 1f)
    }

    /** Opacity of accent containers on glass ([GlassSpec.tint]). */
    fun accentAlpha(mode: DesignSystem, strong: Boolean): Float = when (mode) {
        DesignSystem.FROSTED -> if (strong) 0.88f else 0.62f
        DesignSystem.LIQUID -> if (strong) 0.80f else 0.46f
        DesignSystem.EXPRESSIVE, DesignSystem.AURORA, DesignSystem.RED_CRIMSON -> 1f
    }

    /**
     * Tint strength for buttons / accent rows drawn as real glass. Accent glass is tinted enough to
     * keep its colour and a readable label; neutral (elevated) glass gets a lighter wash.
     */
    fun buttonTintAlpha(neutral: Boolean): Float = if (neutral) 0.30f else 0.52f

    /** Fill alpha for floating chrome when there's no Haze backdrop to blur. */
    fun chromeFallbackAlpha(mode: DesignSystem, dark: Boolean): Float = when (mode) {
        DesignSystem.FROSTED -> if (dark) 0.72f else 0.78f
        DesignSystem.LIQUID -> if (dark) 0.42f else 0.50f
        DesignSystem.EXPRESSIVE, DesignSystem.AURORA, DesignSystem.RED_CRIMSON -> 1f
    }
}

/** Tint the translucent surfaces are made of. */
fun ColorScheme.glassBase(dark: Boolean): Color =
    if (dark) surfaceContainer else lerp(Color.White, surfaceContainerLowest, 0.35f)

/**
 * Same scheme with see-through surface tokens, so every existing card, row, search field and top
 * bar turns into glass over the hue backdrop with no per-screen changes. Accent colours (primary,
 * the containers used for selection, badges and switches) stay solid.
 */
fun ColorScheme.withGlass(mode: DesignSystem, dark: Boolean): ColorScheme {
    if (!mode.isGlass) return this
    val base = glassBase(dark)
    val a = GlassMath.surfaceAlphas(mode, dark)
    return copy(
        background = base.copy(alpha = a[0]),
        surface = base.copy(alpha = a[5]),
        surfaceContainerLowest = base.copy(alpha = a[0]),
        surfaceContainerLow = base.copy(alpha = a[1]),
        surfaceContainer = base.copy(alpha = a[2]),
        surfaceContainerHigh = base.copy(alpha = a[3]),
        surfaceContainerHighest = base.copy(alpha = a[4]),
        surfaceVariant = base.copy(alpha = a[3]),
        onSurfaceVariant = lerp(onSurfaceVariant, onSurface, GlassMath.SECONDARY_TEXT_BOOST),
    )
}

/**
 * Cheap edge for rows and cards (no blur):
 * - Aurora Expressive: luminous orchid-to-cyan gradient rim scaled by [GlassSpec.auroraRimGlow].
 * - Frosted: light hairline.
 * - Liquid Glass: bright top edge fading to a faint bottom edge.
 */
fun glassBorder(glass: GlassSpec, emphasized: Boolean = false): BorderStroke? = when (glass.mode) {
    DesignSystem.EXPRESSIVE -> null
    DesignSystem.RED_CRIMSON -> redCrimsonRimBorder(
        accent = glass.crimsonAccent.primaryColor,
        glow = glass.crimsonPulseGlow,
        dark = glass.dark,
        emphasized = emphasized,
    )
    DesignSystem.AURORA -> auroraRimBorder(glass.auroraRimGlow, glass.dark, emphasized = emphasized)
    DesignSystem.FROSTED -> BorderStroke(1.dp, Color.White.copy(alpha = if (glass.dark) 0.14f else 0.70f))
    DesignSystem.LIQUID -> BorderStroke(
        1.dp,
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (glass.dark) 0.42f else 0.75f),
                Color.White.copy(alpha = if (glass.dark) 0.06f else 0.16f),
            ),
        ),
    )
}

/**
 * Soft sheen behind a card: a crimson telemetry sheen for Red Crimson, an orchid-to-cyan velvet
 * glow for Aurora, a top sheen for Frosted, and a diagonal caustic gloss for Liquid Glass. Drawn
 * behind the fill so it never washes over text.
 */
fun Modifier.glassSheen(glass: GlassSpec): Modifier = when (glass.mode) {
    DesignSystem.EXPRESSIVE -> this
    DesignSystem.RED_CRIMSON -> drawBehind {
        val g = RedCrimsonMath.clampPulseGlow(glass.crimsonPulseGlow)
        if (g > 0.01f) {
            val accent = glass.crimsonAccent.primaryColor.copy(alpha = (if (glass.dark) 0.06f else 0.04f) * g)
            val hi = glass.crimsonAccent.highlightColor.copy(alpha = (if (glass.dark) 0.04f else 0.03f) * g)
            drawRect(
                Brush.linearGradient(
                    0f to accent,
                    0.48f to Color.Transparent,
                    1f to hi,
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                ),
            )
        }
    }
    DesignSystem.AURORA -> drawBehind {
        val g = AuroraMath.clampRimGlow(glass.auroraRimGlow)
        if (g > 0.01f) {
            val orchid = (if (glass.dark) AuroraColors.Orchid else AuroraColors.LightOrchid).copy(alpha = (if (glass.dark) 0.08f else 0.06f) * g)
            val cyan = (if (glass.dark) AuroraColors.Cyan else AuroraColors.LightCyan).copy(alpha = (if (glass.dark) 0.07f else 0.05f) * g)
            drawRect(
                Brush.linearGradient(
                    0f to orchid,
                    0.5f to Color.Transparent,
                    1f to cyan,
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                ),
            )
        }
    }
    DesignSystem.FROSTED -> drawBehind {
        drawRect(
            Brush.verticalGradient(
                0f to Color.White.copy(alpha = if (glass.dark) 0.07f else 0.32f),
                0.45f to Color.Transparent,
                endY = size.height,
            ),
        )
    }
    DesignSystem.LIQUID -> drawBehind {
        val gloss = if (glass.dark) 0.12f else 0.28f
        drawRect(
            Brush.linearGradient(
                0f to Color.White.copy(alpha = gloss),
                0.32f to Color.Transparent,
                0.70f to Color.Transparent,
                1f to Color.White.copy(alpha = gloss * 0.5f),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            ),
        )
    }
}

/** Corner rim and inner gloss shaders for Liquid Glass surfaces (from MotoFoldCher's `Specular`). */
object Specular {
    private fun white(alpha: Float): Int =
        android.graphics.Color.argb((alpha.coerceIn(0f, 1f) * 255f).toInt(), 255, 255, 255)

    fun cornerRim(w: Float, h: Float, strength: Float, rim: Float): Shader {
        val s = strength.coerceIn(0f, 1.5f)
        val reach = (min(w, h) * 0.55f).coerceAtLeast(1f)
        val topLeft = RadialGradient(
            0f, 0f, reach,
            intArrayOf(white(1f * s), white(0.5f * s), white(0.12f * s), white(rim)),
            floatArrayOf(0f, 0.25f, 0.6f, 1f),
            Shader.TileMode.CLAMP,
        )
        val bottomRight = RadialGradient(
            w, h, (reach * 0.8f).coerceAtLeast(1f),
            intArrayOf(white(0.6f * s), white(0.25f * s), white(0f)),
            floatArrayOf(0f, 0.3f, 1f),
            Shader.TileMode.CLAMP,
        )
        return ComposeShader(topLeft, bottomRight, PorterDuff.Mode.ADD)
    }

    fun innerGloss(w: Float, h: Float, strength: Float): Shader =
        RadialGradient(
            0f, 0f, (min(w, h) * 1.1f).coerceAtLeast(1f),
            intArrayOf(white(0.18f * strength), white(0.05f * strength), white(0f)),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP,
        )
}

/**
 * Liquid Glass specular rim and inner gloss drawn with Canvas shaders. Used directly on cheap
 * surfaces, and as the fallback for [liquidGlassLensRim] below Android 13.
 */
fun Modifier.glassEdge(
    shape: Shape,
    enabled: Boolean,
    strength: Float = 0.9f,
    rimAlpha: Float = 0.24f,
): Modifier {
    if (!enabled || strength <= 0.01f) return this
    return this.drawWithCache {
        val path = androidx.compose.ui.graphics.Path().apply {
            addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache))
        }.asAndroidPath()
        val stroke = 1.1.dp.toPx()
        val rimPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = stroke
            shader = Specular.cornerRim(size.width, size.height, strength, rim = rimAlpha)
        }
        val glossPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            shader = Specular.innerGloss(size.width, size.height, strength)
        }
        val k = 1f - stroke / size.width.coerceAtLeast(1f)
        val cx = size.width / 2f
        val cy = size.height / 2f
        onDrawWithContent {
            drawContent()
            drawIntoCanvas { canvas ->
                val nc = canvas.nativeCanvas
                nc.drawPath(path, glossPaint)
                nc.save()
                nc.scale(k, k, cx, cy)
                nc.drawPath(path, rimPaint)
                nc.restore()
            }
        }
    }
}

/**
 * One-stop surface for floating chrome (search bar, dialpad, FAB, call buttons, pills).
 *
 * - Expressive: clipped solid [color].
 * - Frosted: Haze frosted blur of [hazeState] tinted with [color], plus the AGSL acrylic bevel.
 * - Liquid Glass: Haze refractive glass of [hazeState] tinted with [color], plus the AGSL lens rim.
 *
 * Without a [hazeState] the glass modes fall back to a translucent [color] fill with the same rims.
 */
@Composable
fun Modifier.glassSurface(
    shape: Shape,
    color: Color,
    hazeState: HazeState? = LocalGlass.current.hazeState,
    tintAlpha: Float = 0.24f,
    blurStrength: Float = 0.7f,
    highlight: Float = 0.9f,
    /** Liquid Glass edge bend (0..1). Use less on small controls so the rim doesn't smear. */
    refraction: Float = 0.72f,
    /** Tint the glass with [color] itself (coloured glass) instead of a clear white wash. */
    accent: Boolean = false,
): Modifier {
    val glass = LocalGlass.current
    val clipped = this.clip(shape)
    return when (glass.mode) {
        DesignSystem.EXPRESSIVE -> clipped.background(color)
        DesignSystem.RED_CRIMSON -> {
            val rim = redCrimsonRimBorder(
                accent = glass.crimsonAccent.primaryColor,
                glow = glass.crimsonPulseGlow,
                dark = glass.dark,
                emphasized = accent,
            )
            clipped
                .background(color)
                .glassSheen(glass)
                .border(rim, shape)
        }
        DesignSystem.AURORA -> {
            val rim = auroraRimBorder(glass.auroraRimGlow, glass.dark, emphasized = accent)
            clipped
                .background(color)
                .glassSheen(glass)
                .then(if (rim != null) Modifier.border(rim, shape) else Modifier)
        }
        DesignSystem.FROSTED -> {
            val solid = color.copy(alpha = 1f)
            val fill = if (hazeState == null) {
                clipped.background(solid.copy(alpha = GlassMath.chromeFallbackAlpha(glass.mode, glass.dark)))
            } else {
                clipped.material3FrostedBackdrop(
                    hazeState = hazeState,
                    enabled = true,
                    blurStrength = blurStrength,
                    tintColor = solid,
                    tintAlpha = tintAlpha,
                    noiseFactor = 0.05f,
                )
            }
            fill.frostedAcrylicBevel(shape = shape, enabled = true, dark = glass.dark, sheenStrength = highlight)
        }
        DesignSystem.LIQUID -> {
            val solid = color.copy(alpha = 1f)
            val fill = if (hazeState == null) {
                clipped.background(solid.copy(alpha = GlassMath.chromeFallbackAlpha(glass.mode, glass.dark)))
            } else {
                clipped.liquidGlassHazeBackdrop(
                    hazeState = hazeState,
                    shape = shape,
                    enabled = true,
                    blurStrength = blurStrength,
                    specularStrength = highlight,
                    refractionStrength = refraction,
                    containerColor = solid,
                    tintAlpha = if (accent) tintAlpha else (tintAlpha * 0.65f).coerceAtLeast(0.12f),
                    tintColor = if (accent) solid else Color.White,
                    edgeSoftness = if (refraction < 0.5f) 6.dp else 10.dp,
                )
            }
            fill.liquidGlassLensRim(shape = shape, enabled = true, dark = glass.dark, specStrength = highlight)
        }
    }
}

/** Solid container colour for a popup menu, even on glass design systems. */
@Composable
fun popupMenuColor(): Color = (LocalGlass.current.opaqueScheme ?: MaterialTheme.colorScheme).surfaceContainer

/** Solid container colour for a dialog, even on glass design systems. */
@Composable
fun popupDialogColor(): Color = (LocalGlass.current.opaqueScheme ?: MaterialTheme.colorScheme).surfaceContainerHigh

/**
 * Restores solid surfaces for popups (menus, dialogs, bottom sheets). They float in their own
 * window above the content, so there's no backdrop for see-through glass to sit on.
 */
@Composable
fun OpaqueSurfaces(content: @Composable () -> Unit) {
    val opaque = LocalGlass.current.opaqueScheme
    if (opaque == null) {
        content()
    } else {
        MaterialTheme(
            colorScheme = opaque,
            shapes = MaterialTheme.shapes,
            typography = MaterialTheme.typography,
            content = content,
        )
    }
}
