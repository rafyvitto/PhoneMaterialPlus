package com.rafyvitto.phoneplus.ui.call

import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned

/**
 * Where the fold crosses a call screen while a book-style foldable is half-open on a table
 * ("tabletop"): [topPx] is where the upper half ends and [bottomPx] where the lower half starts,
 * both in the screen's own coordinates.
 */
data class FoldSplit(val topPx: Float, val bottomPx: Float)

/** The horizontal hinge's window bounds while the device is in tabletop posture, else null. */
@Composable
fun tabletopHinge(): Rect? {
    val posture = currentWindowAdaptiveInfoV2().windowPosture
    if (!posture.isTabletop) return null
    return posture.hingeList.firstOrNull { !it.isVertical }?.bounds
}

/**
 * Reports the [FoldSplit] for this layout (or null when not half-open). The hinge comes in window
 * coordinates, so it is mapped into local ones; the split is never assumed to be 50/50.
 */
fun Modifier.trackFold(hinge: Rect?, onSplit: (FoldSplit?) -> Unit): Modifier = onGloballyPositioned { c ->
    if (hinge == null) {
        onSplit(null)
    } else {
        val top = c.windowToLocal(Offset(0f, hinge.top)).y
        val bottom = c.windowToLocal(Offset(0f, hinge.bottom)).y
        onSplit(FoldMath.split(top, bottom, c.size.height.toFloat()))
    }
}

internal object FoldMath {
    /** Upper part's share of the height when a wide screen is flat (no hinge to follow). */
    const val FLAT_TOP_FRACTION = 0.44f

    /**
     * True for a wide, tall screen (the open inner screen of a book-style foldable, or a tablet).
     * The call screens then use the upper/lower split instead of stretching the phone layout.
     */
    fun isWide(widthDp: Float, heightDp: Float): Boolean = widthDp >= 600f && heightDp >= 480f

    /**
     * Whether the hang-up button goes beside the controls (short lower half, e.g. tabletop) rather
     * than centered below them. The grid plus a hang-up row needs roughly 400dp.
     */
    fun hangUpBeside(lowerHalfDp: Float): Boolean = lowerHalfDp < 400f

    /** The split to use: the real fold when half-open, else a fixed split on wide screens, else none. */
    fun resolve(fold: FoldSplit?, wide: Boolean, heightPx: Float): FoldSplit? = when {
        fold != null -> fold
        wide && heightPx > 0f -> FoldSplit(heightPx * FLAT_TOP_FRACTION, heightPx * FLAT_TOP_FRACTION)
        else -> null
    }

    /**
     * A usable split, or null if the hinge doesn't cross the layout with room on both sides
     * (each half needs at least a fifth of the height to be worth splitting).
     */
    fun split(topPx: Float, bottomPx: Float, heightPx: Float): FoldSplit? {
        if (heightPx <= 0f || bottomPx < topPx) return null
        val minHalf = heightPx / 5f
        if (topPx < minHalf || heightPx - bottomPx < minHalf) return null
        return FoldSplit(topPx, bottomPx)
    }
}
