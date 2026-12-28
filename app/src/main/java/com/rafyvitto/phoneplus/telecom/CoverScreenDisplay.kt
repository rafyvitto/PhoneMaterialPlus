package com.rafyvitto.phoneplus.telecom

import android.app.Activity
import android.app.ActivityOptions
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.telecom.CallAudioState
import android.view.Display

/** Lightweight description of a logical [Display] so cover-screen selection can be unit-tested. */
data class DisplaySnapshot(
    val id: Int,
    val isDefault: Boolean,
    val isPresentation: Boolean,
    val isPrivate: Boolean,
    val isAwakeOrDoze: Boolean,
    val widthDp: Float,
    val heightDp: Float,
)

/**
 * Pure sizing and routing rules for clamshell flip-phone cover screens (e.g. Samsung Galaxy Z Flip
 * 5/6/7 Flex Window at ~360x374dp, Motorola Razr cover displays at ~360x364dp).
 *
 * Intentionally excludes tall narrow cover screens on book-style foldables like Galaxy Z Fold
 * (~360x880dp), which have a normal phone aspect ratio and a usable outer earpiece.
 */
object CoverScreenMath {
    private const val MIN_COVER_SIDE_DP = 200f
    private const val MAX_COVER_SIDE_DP = 500f

    /** True when the window/display has compact square-ish dimensions typical of a flip cover screen. */
    fun isSmallCoverWindow(widthDp: Float, heightDp: Float): Boolean {
        if (widthDp <= 0f || heightDp <= 0f) return false
        val shortest = minOf(widthDp, heightDp)
        val longest = maxOf(widthDp, heightDp)
        return shortest >= MIN_COVER_SIDE_DP && longest <= MAX_COVER_SIDE_DP
    }

    /**
     * Picks the secondary cover display ID when a clamshell device is folded closed: the main
     * default display is off, and a non-private, non-presentation secondary display with compact
     * flip-cover dimensions is awake (or in AOD/doze).
     */
    fun selectCoverDisplayId(displays: List<DisplaySnapshot>): Int? {
        val defaultDisplay = displays.firstOrNull { it.isDefault }
        if (defaultDisplay != null && defaultDisplay.isAwakeOrDoze) return null
        return displays.firstOrNull { d ->
            !d.isDefault &&
                !d.isPrivate &&
                !d.isPresentation &&
                d.isAwakeOrDoze &&
                isSmallCoverWindow(d.widthDp, d.heightDp)
        }?.id
    }

    /**
     * When answering on a closed clamshell cover screen, the earpiece is folded shut inside, so
     * route audio to speakerphone unless Bluetooth or a wired headset is already active.
     */
    fun shouldAutoSpeaker(onCoverScreen: Boolean, audio: AudioInfo): Boolean {
        if (!onCoverScreen) return false
        if (audio.speakerOn) return false
        if (audio.route == CallAudioState.ROUTE_BLUETOOTH || audio.route == CallAudioState.ROUTE_WIRED_HEADSET) {
            return false
        }
        return (audio.supportedRoutes and CallAudioState.ROUTE_SPEAKER) != 0
    }
}

/** Resolves the active clamshell cover display and builds display-targeted [ActivityOptions]. */
object CoverScreenDisplay {

    fun activeCoverDisplay(context: Context): Display? {
        val dm = context.getSystemService(DisplayManager::class.java) ?: return null
        val displays = dm.displays.orEmpty()
        if (displays.size <= 1) return null
        val snapshots = displays.map { it.toSnapshot(context) }
        val targetId = CoverScreenMath.selectCoverDisplayId(snapshots) ?: return null
        return displays.firstOrNull { it.displayId == targetId }
    }

    fun activeCoverDisplayId(context: Context): Int? = activeCoverDisplay(context)?.displayId

    fun isCoverScreenActive(context: Context): Boolean = activeCoverDisplayId(context) != null

    /** Active cover display when folded closed, otherwise the default display. */
    fun activeDisplay(context: Context): Display? {
        activeCoverDisplay(context)?.let { return it }
        return context.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)
    }

    /** ActivityOptions targeting [displayId] (null when targeting the default display). */
    fun launchOptionsBundle(displayId: Int?): Bundle? {
        if (displayId == null || displayId == Display.DEFAULT_DISPLAY) return null
        return runCatching {
            ActivityOptions.makeBasic().apply {
                launchDisplayId = displayId
            }.toBundle()
        }.getOrNull()
    }

    fun launchOptionsBundle(context: Context): Bundle? =
        launchOptionsBundle(activeCoverDisplayId(context))

    /** True when [activity] is currently rendered on a secondary display or small cover window. */
    fun isActivityOnCoverScreen(activity: Activity): Boolean {
        val currentDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            activity.display
        } else {
            @Suppress("DEPRECATION")
            activity.windowManager.defaultDisplay
        }
        if (currentDisplay != null && currentDisplay.displayId != Display.DEFAULT_DISPLAY) {
            return true
        }
        val config = activity.resources.configuration
        return CoverScreenMath.isSmallCoverWindow(
            config.screenWidthDp.toFloat(),
            config.screenHeightDp.toFloat(),
        )
    }

    private fun Display.toSnapshot(context: Context): DisplaySnapshot {
        val metrics = runCatching { context.createDisplayContext(this).resources.displayMetrics }
            .getOrElse { context.resources.displayMetrics }
        val density = metrics.density.takeIf { it > 0f } ?: 1f
        val flags = this.flags
        val state = this.state
        val awakeOrDoze = state == Display.STATE_ON ||
            state == Display.STATE_DOZE ||
            state == Display.STATE_DOZE_SUSPEND ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && state == Display.STATE_ON_SUSPEND)
        return DisplaySnapshot(
            id = displayId,
            isDefault = displayId == Display.DEFAULT_DISPLAY,
            isPresentation = (flags and Display.FLAG_PRESENTATION) != 0,
            isPrivate = (flags and Display.FLAG_PRIVATE) != 0,
            isAwakeOrDoze = awakeOrDoze,
            widthDp = metrics.widthPixels / density,
            heightDp = metrics.heightPixels / density,
        )
    }
}
