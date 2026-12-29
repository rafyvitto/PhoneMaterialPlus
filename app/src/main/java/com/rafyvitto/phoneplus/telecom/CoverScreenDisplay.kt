package com.rafyvitto.phoneplus.telecom

import android.app.Activity
import android.app.ActivityOptions
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.telecom.CallAudioState
import android.util.Log
import android.view.Display

/** Lightweight description of a logical [Display] so cover-screen selection can be unit-tested. */
data class DisplaySnapshot(
    val id: Int,
    val isDefault: Boolean,
    val isBuiltIn: Boolean = false,
    val isPresentation: Boolean = false,
    val isPrivate: Boolean = false,
    val isAwakeOrDoze: Boolean = false,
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
    const val HINGE_CLOSED_MAX_DEGREES = 15f
    const val HINGE_OPEN_MIN_DEGREES = 25f

    /** True when the window/display has compact square-ish dimensions typical of a flip cover screen. */
    fun isSmallCoverWindow(widthDp: Float, heightDp: Float): Boolean {
        if (widthDp <= 0f || heightDp <= 0f) return false
        val shortest = minOf(widthDp, heightDp)
        val longest = maxOf(widthDp, heightDp)
        return shortest >= MIN_COVER_SIDE_DP && longest <= MAX_COVER_SIDE_DP
    }

    /** True when the device's hinge angle indicates a folded-closed clamshell posture. */
    fun isHingeClosed(angleDegrees: Float): Boolean = angleDegrees < HINGE_CLOSED_MAX_DEGREES

    /** True when the device's hinge angle indicates an unfolded/open posture. */
    fun isHingeOpen(angleDegrees: Float): Boolean = angleDegrees >= HINGE_OPEN_MIN_DEGREES

    /**
     * Picks the secondary cover display ID when a clamshell device is folded closed.
     *
     * Note that Samsung One UI often sets `FLAG_PRIVATE` or `FLAG_PRESENTATION` on the Flex Window
     * (`displayId = 1`), and when a call arrives while the phone is asleep both displays may start
     * in `STATE_OFF`. Using `isBuiltIn` plus [hingeClosed] (from `Sensor.TYPE_HINGE_ANGLE`) lets us
     * reliably identify the cover display even before it wakes up.
     */
    fun selectCoverDisplayId(
        displays: List<DisplaySnapshot>,
        hingeClosed: Boolean? = null,
    ): Int? {
        if (hingeClosed == false) return null
        val defaultDisplay = displays.firstOrNull { it.isDefault }
        if (hingeClosed == null && defaultDisplay != null && defaultDisplay.isAwakeOrDoze) return null

        val candidates = displays.filter { d ->
            !d.isDefault &&
                isSmallCoverWindow(d.widthDp, d.heightDp) &&
                (d.isBuiltIn || (!d.isPrivate && !d.isPresentation))
        }
        if (candidates.isEmpty()) return null

        // If we know the hinge is physically closed, return the cover display even if it hasn't
        // finished waking from STATE_OFF yet (prefer an already-awake one if multiple exist).
        if (hingeClosed == true) {
            return (candidates.firstOrNull { it.isAwakeOrDoze } ?: candidates.first()).id
        }

        // No hinge sensor reading available: require the default display to be off and the cover
        // display to be awake or in AOD/doze.
        return candidates.firstOrNull { it.isAwakeOrDoze }?.id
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

    /** True when a cover-screen slide gesture has crossed enough of its track (68%) to commit. */
    fun slideCommitted(dragPx: Float, maxTravelPx: Float): Boolean =
        maxTravelPx > 0f && kotlin.math.abs(dragPx) >= maxTravelPx * 0.68f
}

/**
 * Resolves the active clamshell cover display, tracks the hardware hinge angle (`TYPE_HINGE_ANGLE`,
 * zero-cost on-change sensor), wakes the cover screen for incoming calls, and builds display-targeted
 * [ActivityOptions].
 */
object CoverScreenDisplay {

    private const val TAG = "CoverScreenDisplay"
    private const val CATEGORY_BUILT_IN_DISPLAYS =
        "android.hardware.display.category.BUILT_IN_DISPLAYS"
    private const val CATEGORY_ALL_INCLUDING_DISABLED =
        "android.hardware.display.category.ALL_INCLUDING_DISABLED"

    @Volatile
    private var hingeTrackingStarted = false

    /** Latest hinge angle in degrees, or null if unavailable on this device. */
    @Volatile
    var lastHingeAngle: Float? = null
        private set

    /** True when folded closed (< 15°), false when opened (>= 25°), null when unknown. */
    @Volatile
    var hingeClosed: Boolean? = null
        private set

    private val hingeListeners = java.util.concurrent.CopyOnWriteArraySet<(Boolean) -> Unit>()

    fun addHingeStateListener(listener: (closed: Boolean) -> Unit) {
        hingeListeners.add(listener)
    }

    fun removeHingeStateListener(listener: (closed: Boolean) -> Unit) {
        hingeListeners.remove(listener)
    }

    /**
     * Registers a lightweight on-change listener for `Sensor.TYPE_HINGE_ANGLE` (API 30+).
     * Emits immediately on foldable devices (e.g. 0° when folded, 180° when unfolded) and only
     * wakes when the user physically folds or unfolds the device.
     */
    fun startHingeTracking(context: Context) {
        if (hingeTrackingStarted || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val sm = context.applicationContext.getSystemService(SensorManager::class.java) ?: return
        val sensor = sm.getDefaultSensor(Sensor.TYPE_HINGE_ANGLE) ?: return
        hingeTrackingStarted = true
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val angle = event.values.firstOrNull() ?: return
                lastHingeAngle = angle
                val prev = hingeClosed
                val next = when {
                    CoverScreenMath.isHingeClosed(angle) -> true
                    CoverScreenMath.isHingeOpen(angle) -> false
                    else -> prev
                }
                if (next != null && next != prev) {
                    hingeClosed = next
                    Log.i(TAG, "Hinge posture changed: angle=$angle closed=$next")
                    hingeListeners.forEach { cb -> runCatching { cb(next) } }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        runCatching { sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL) }
    }

    /** True when this device has a built-in small clamshell cover display (e.g. Z Flip / Razr). */
    fun hasCoverScreenHardware(context: Context): Boolean {
        val entries = enumerateDisplays(context)
        return entries.any { (display, isBuiltIn) ->
            val snap = display.toSnapshot(context, isBuiltIn)
            !snap.isDefault && snap.isBuiltIn && CoverScreenMath.isSmallCoverWindow(snap.widthDp, snap.heightDp)
        }
    }

    fun activeCoverDisplay(context: Context, logDiagnostics: Boolean = false): Display? {
        startHingeTracking(context)
        val entries = enumerateDisplays(context)
        if (entries.size <= 1) return null
        val snapshots = entries.map { (display, isBuiltIn) -> display.toSnapshot(context, isBuiltIn) }
        val targetId = CoverScreenMath.selectCoverDisplayId(snapshots, hingeClosed)
        if (logDiagnostics) {
            Log.i(
                TAG,
                "activeCoverDisplay -> targetId=$targetId hingeAngle=$lastHingeAngle hingeClosed=$hingeClosed displays=$snapshots",
            )
        }
        if (targetId == null) return null
        return entries.firstOrNull { it.first.displayId == targetId }?.first
    }

    fun activeCoverDisplayId(context: Context): Int? = activeCoverDisplay(context)?.displayId

    fun isCoverScreenActive(context: Context): Boolean = activeCoverDisplayId(context) != null

    /** Active cover display when folded closed, otherwise the default display. */
    fun activeDisplay(context: Context): Display? {
        activeCoverDisplay(context)?.let { return it }
        return context.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)
    }

    /** Briefly wakes the screen so a sleeping Flex Window / cover display illuminates on incoming call. */
    @Suppress("DEPRECATION")
    fun wakeCoverScreen(context: Context) {
        runCatching {
            val pm = context.getSystemService(PowerManager::class.java) ?: return
            val wl = pm.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "PhonePlus:coverWake",
            )
            wl.acquire(4_000L)
        }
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

    /**
     * Enumerates built-in and active displays, including Samsung Flex Window (`displayId = 1`)
     * even while it is in a disabled/sleeping state before an incoming call wakes it.
     */
    private fun enumerateDisplays(context: Context): List<Pair<Display, Boolean>> {
        val dm = context.getSystemService(DisplayManager::class.java) ?: return emptyList()
        val byId = LinkedHashMap<Int, Pair<Display, Boolean>>()

        runCatching { dm.getDisplays(CATEGORY_BUILT_IN_DISPLAYS) }
            .getOrNull()
            ?.forEach { d -> byId[d.displayId] = d to true }
        runCatching { dm.getDisplays(CATEGORY_ALL_INCLUDING_DISABLED) }
            .getOrNull()
            ?.forEach { d -> byId.putIfAbsent(d.displayId, d to (d.displayId == 0 || d.displayId == 1)) }

        dm.displays.orEmpty().forEach { d ->
            byId.putIfAbsent(d.displayId, d to (d.displayId == 0 || d.displayId == 1))
        }

        // Direct fallback for Display 1 (Samsung Z Flip Flex Window / Razr external display).
        if (!byId.containsKey(1)) {
            runCatching { dm.getDisplay(1) }.getOrNull()?.let { d ->
                byId[d.displayId] = d to true
            }
        }
        return byId.values.toList()
    }

    private fun Display.toSnapshot(context: Context, isBuiltIn: Boolean): DisplaySnapshot {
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
            isBuiltIn = isBuiltIn,
            isPresentation = (flags and Display.FLAG_PRESENTATION) != 0,
            isPrivate = (flags and Display.FLAG_PRIVATE) != 0,
            isAwakeOrDoze = awakeOrDoze,
            widthDp = metrics.widthPixels / density,
            heightDp = metrics.heightPixels / density,
        )
    }
}
