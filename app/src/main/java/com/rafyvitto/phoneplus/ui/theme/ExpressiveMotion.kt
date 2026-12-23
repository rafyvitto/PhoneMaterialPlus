package com.rafyvitto.phoneplus.ui.theme

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath

/**
 * Canonical Material 3 Expressive 6-spring motion system (ported from MotoFoldCher).
 *
 * Spatial springs move, scale, or morph geometry with tactile overshoot.
 * Effects springs animate color, alpha, and scrims with critical damping roughly 3x faster.
 */
object M3ExpressiveMotion {
    const val DEFAULT_SPATIAL_DAMPING = 0.8f
    const val DEFAULT_SPATIAL_STIFFNESS = 380f
    const val FAST_SPATIAL_DAMPING = 0.6f
    const val FAST_SPATIAL_STIFFNESS = 800f
    const val SLOW_SPATIAL_DAMPING = 0.8f
    const val SLOW_SPATIAL_STIFFNESS = 200f

    const val DEFAULT_EFFECTS_DAMPING = 1.0f
    const val DEFAULT_EFFECTS_STIFFNESS = 1600f
    const val FAST_EFFECTS_DAMPING = 1.0f
    const val FAST_EFFECTS_STIFFNESS = 3800f
    const val SLOW_EFFECTS_DAMPING = 1.0f
    const val SLOW_EFFECTS_STIFFNESS = 800f

    fun <T> defaultSpatial(visibilityThreshold: T? = null): SpringSpec<T> =
        spring(DEFAULT_SPATIAL_DAMPING, DEFAULT_SPATIAL_STIFFNESS, visibilityThreshold)

    fun <T> fastSpatial(visibilityThreshold: T? = null): SpringSpec<T> =
        spring(FAST_SPATIAL_DAMPING, FAST_SPATIAL_STIFFNESS, visibilityThreshold)

    fun <T> slowSpatial(visibilityThreshold: T? = null): SpringSpec<T> =
        spring(SLOW_SPATIAL_DAMPING, SLOW_SPATIAL_STIFFNESS, visibilityThreshold)

    fun <T> defaultEffects(visibilityThreshold: T? = null): SpringSpec<T> =
        spring(DEFAULT_EFFECTS_DAMPING, DEFAULT_EFFECTS_STIFFNESS, visibilityThreshold)

    fun <T> fastEffects(visibilityThreshold: T? = null): SpringSpec<T> =
        spring(FAST_EFFECTS_DAMPING, FAST_EFFECTS_STIFFNESS, visibilityThreshold)

    fun <T> slowEffects(visibilityThreshold: T? = null): SpringSpec<T> =
        spring(SLOW_EFFECTS_DAMPING, SLOW_EFFECTS_STIFFNESS, visibilityThreshold)
}

/** Pure-Kotlin M3 Expressive shape arithmetic (ported from MotoFoldCher, JVM unit-testable). */
object ExpressiveShapeMath {
    const val SETTINGS_CARD_OUTER_DP = 24f
    const val SETTINGS_CARD_INNER_DP = 6f
    const val SETTINGS_CARD_GAP_DP = 2f

    const val CONNECTED_GROUP_GAP_DP = 2f
    const val CONNECTED_INNER_RESTING_DP = 8f
    const val CONNECTED_INNER_PRESSED_DP = 4f

    @Immutable
    data class VerticalCornersDp(val topDp: Float, val bottomDp: Float)

    @Immutable
    data class HorizontalCornersDp(val startDp: Float, val endDp: Float)

    fun verticalStackCorners(index: Int, count: Int, outerDp: Float, innerDp: Float): VerticalCornersDp {
        if (count <= 1) return VerticalCornersDp(outerDp, outerDp)
        return when (index) {
            0 -> VerticalCornersDp(outerDp, innerDp)
            count - 1 -> VerticalCornersDp(innerDp, outerDp)
            else -> VerticalCornersDp(innerDp, innerDp)
        }
    }

    /** Grouped settings/list row corners (`24dp` ends, `6dp` inner faces). */
    fun settingsRowCorners(index: Int, count: Int, isSelected: Boolean = false): VerticalCornersDp {
        if (isSelected) return VerticalCornersDp(SETTINGS_CARD_OUTER_DP, SETTINGS_CARD_OUTER_DP)
        return verticalStackCorners(index, count, SETTINGS_CARD_OUTER_DP, SETTINGS_CARD_INNER_DP)
    }

    fun connectedButtonCorners(
        index: Int,
        count: Int,
        heightDp: Float,
        checked: Boolean,
        pressed: Boolean,
    ): HorizontalCornersDp {
        val outer = (heightDp * 0.5f).coerceAtLeast(12f)
        val inner = if (pressed) CONNECTED_INNER_PRESSED_DP else CONNECTED_INNER_RESTING_DP
        val start = if (checked || index == 0) outer else inner
        val end = if (checked || index == count - 1) outer else inner
        return HorizontalCornersDp(start, end)
    }
}

/**
 * Wraps a [RoundedPolygon] centred on the origin with a circumscribed radius of 1 (the default for
 * `RoundedPolygon(...)` / `RoundedPolygon.star(...)`) into a Compose [Shape].
 *
 * The polygon's unit circle is mapped onto the layout bounds, so every silhouette shares the same
 * centre and outer radius. (`normalized()` instead fits each polygon's own bounding box, which
 * shifts and shrinks shapes whose bounds aren't square, e.g. hexagons or odd-pointed stars.)
 */
class RoundedPolygonShape(private val polygon: RoundedPolygon) : Shape {
    private val path = android.graphics.Path()
    private val matrix = android.graphics.Matrix()

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        path.reset()
        polygon.toPath(path)
        matrix.setScale(size.width / 2f, size.height / 2f)
        matrix.preTranslate(1f, 1f)
        path.transform(matrix)
        return Outline.Generic(android.graphics.Path(path).asComposePath())
    }
}

/** Curated M3 Expressive silhouettes used for avatars, hero badges and call buttons. */
object M3ExpressivePolygons {
    val Cookie9Sided: Shape by lazy {
        RoundedPolygonShape(RoundedPolygon.star(9, innerRadius = 0.84f, rounding = CornerRounding(radius = 0.28f)))
    }
    val Cookie12Sided: Shape by lazy {
        RoundedPolygonShape(RoundedPolygon.star(12, innerRadius = 0.86f, rounding = CornerRounding(radius = 0.24f)))
    }
    val Clover4Leaf: Shape by lazy {
        RoundedPolygonShape(
            RoundedPolygon.star(4, innerRadius = 0.54f, rounding = CornerRounding(radius = 0.36f, smoothing = 0.25f)),
        )
    }
    val SoftBurst: Shape by lazy {
        RoundedPolygonShape(
            RoundedPolygon.star(10, innerRadius = 0.72f, rounding = CornerRounding(radius = 0.20f, smoothing = 0.45f)),
        )
    }
    val Sunny: Shape by lazy {
        RoundedPolygonShape(RoundedPolygon.star(8, innerRadius = 0.84f, rounding = CornerRounding(radius = 0.18f)))
    }
    val Scallop16: Shape by lazy {
        RoundedPolygonShape(RoundedPolygon.star(16, innerRadius = 0.9f, rounding = CornerRounding(radius = 0.12f)))
    }
    val Cookie7Sided: Shape by lazy {
        RoundedPolygonShape(RoundedPolygon.star(7, innerRadius = 0.85f, rounding = CornerRounding(radius = 0.3f)))
    }

    /**
     * Avatar silhouettes. Only full, round-ish shapes with shallow valleys (inner radius 0.84 or
     * more), so every avatar fills about the same area. Deep shapes like the clover or the
     * hexagon made some avatars in a grid look smaller than their neighbours.
     */
    private val avatarShapes: List<Shape> by lazy { listOf(Cookie9Sided, Cookie12Sided, Sunny, Scallop16, Cookie7Sided) }

    /** Stable per-contact silhouette so a person always gets the same avatar shape. */
    fun forKey(key: String): Shape = avatarShapes[(key.hashCode() and 0x7fffffff) % avatarShapes.size]
}

val M3ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

fun ExpressiveShapeMath.VerticalCornersDp.toRoundedShape(): RoundedCornerShape =
    RoundedCornerShape(topStart = topDp.dp, topEnd = topDp.dp, bottomStart = bottomDp.dp, bottomEnd = bottomDp.dp)
