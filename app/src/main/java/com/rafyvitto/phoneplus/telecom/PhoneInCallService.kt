package com.rafyvitto.phoneplus.telecom

import android.content.Intent
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import android.view.Display
import com.rafyvitto.phoneplus.data.ScreenAction
import com.rafyvitto.phoneplus.data.ScreeningVerdicts
import com.rafyvitto.phoneplus.telecom.CallManager.stateCompat
import com.rafyvitto.phoneplus.ui.call.CoverCallOverlay
import com.rafyvitto.phoneplus.ui.call.GlassCallPopup
import com.rafyvitto.phoneplus.ui.call.InCallActivity

/**
 * Telecom binds this service while PhoneMaterial+ holds the default dialer role. It forwards call
 * lifecycle events to [CallManager] and decides how to surface the call UI:
 * - Ringing calls open [InCallActivity] full screen on the home screen, when locked or with the
 *   screen off ([IncomingCallPolicy]); inside other apps they show as a compact pop-up: the
 *   [GlassCallPopup] on the glass designs (with overlay permission), else a CallStyle heads-up.
 * - On clamshell foldables folded closed (e.g. Galaxy Z Flip Flex Window), [CoverCallOverlay]
 *   renders directly on the cover display (`displayId = 1`, bypassing Samsung's lock-screen
 *   third-party Activity block when overlay permission is granted), with a cover-targeted
 *   [InCallActivity] + high-priority CallStyle notification fallback. Unfolding hands off to
 *   [InCallActivity] on the inner display.
 * - Outgoing / active calls launch [InCallActivity] directly.
 */
class PhoneInCallService : InCallService() {

    private val mainHandler = Handler(Looper.getMainLooper())

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = onPostureOrDisplayChanged()
        override fun onDisplayRemoved(displayId: Int) = onPostureOrDisplayChanged()
        override fun onDisplayChanged(displayId: Int) = onPostureOrDisplayChanged()
    }

    private val hingeListener: (Boolean) -> Unit = {
        mainHandler.post { onPostureOrDisplayChanged() }
    }

    override fun onCreate() {
        super.onCreate()
        CallManager.attach(this)
        CoverScreenDisplay.startHingeTracking(this)
        CoverScreenDisplay.addHingeStateListener(hingeListener)
        getSystemService(DisplayManager::class.java)
            ?.registerDisplayListener(displayListener, mainHandler)
    }

    override fun onDestroy() {
        CoverScreenDisplay.removeHingeStateListener(hingeListener)
        getSystemService(DisplayManager::class.java)?.unregisterDisplayListener(displayListener)
        CoverCallOverlay.dismiss()
        CallManager.detach(this)
        super.onDestroy()
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        val topLevel = call.parent == null
        val ringing = topLevel && call.stateCompat() == CallState.RINGING
        val coverDisplay = CoverScreenDisplay.activeCoverDisplay(this, logDiagnostics = true)
        val coverActive = coverDisplay != null
        // Decide before CallManager publishes, so the notification is posted in the right mode
        // (no heads-up flash under the full-screen UI).
        // Silenced by spam screening: no full screen and no pop-up, just the quiet notification.
        val silenced = ringing &&
            ScreeningVerdicts.get(call.details?.handle?.schemeSpecificPart)?.action == ScreenAction.SILENCE
        val fullScreen = ringing && !silenced && (
            InCallActivity.visible || // call waiting: it rings inside the call screen already
                coverActive ||
                IncomingCallPolicy.shouldShowFullScreen(this) ||
                !CallNotifier.canNotify(this)
            )
        // Inside other apps on the glass designs, our own glass pop-up replaces Android's heads-up
        // (which apps can't theme); the notification then stays quiet in the shade.
        val glassPopup = ringing && !fullScreen && !silenced && GlassCallPopup.isAvailable(this)

        if (ringing) {
            CallNotifier.setIncomingFullScreen(
                this,
                if (coverActive) silenced else (fullScreen || glassPopup || silenced),
            )
        }

        CallManager.onCallAdded(call)
        @Suppress("DEPRECATION")
        CallManager.onAudioStateChanged(callAudioState)

        if (coverDisplay != null && topLevel) {
            if (!silenced) {
                CoverScreenDisplay.wakeCoverScreen(this)
                val shownOverlay = CoverCallOverlay.show(this, coverDisplay)
                if (shownOverlay) {
                    CallNotifier.setIncomingFullScreen(this, true)
                } else {
                    // Overlay permission not granted (or OEM disallowed it): still try launching
                    // InCallActivity onto the cover display (works natively on Razr), while keeping
                    // the high-priority CallStyle notification visible on Samsung Flex Window.
                    launchUi(showDialpad = false, targetDisplayId = coverDisplay.displayId)
                }
            }
            return
        }

        if (glassPopup && !GlassCallPopup.showIfRinging(this)) {
            CallNotifier.setIncomingFullScreen(this, false) // couldn't show it: use the heads-up
        }
        if (!topLevel) return
        // Outgoing / active calls always open the call screen. Ringing calls open it full screen on
        // the home screen, when locked or with the screen off; inside other apps the CallStyle
        // heads-up pop-up (posted by CallNotifier via CallManager.publish) is shown instead.
        if (!ringing || fullScreen) launchUi(showDialpad = false)
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        CallManager.onCallRemoved(call)
    }

    @Deprecated("Deprecated in Java")
    override fun onCallAudioStateChanged(audioState: CallAudioState?) {
        @Suppress("DEPRECATION")
        super.onCallAudioStateChanged(audioState)
        CallManager.onAudioStateChanged(audioState)
    }

    override fun onBringToForeground(showDialpad: Boolean) {
        super.onBringToForeground(showDialpad)
        bringToFrontForCall(showDialpad)
    }

    fun bringToFrontForCall(showDialpad: Boolean = false) {
        val coverDisplay = CoverScreenDisplay.activeCoverDisplay(this)
        if (coverDisplay != null) {
            CoverScreenDisplay.wakeCoverScreen(this)
            if (CoverCallOverlay.show(this, coverDisplay)) return
            launchUi(showDialpad = showDialpad, targetDisplayId = coverDisplay.displayId)
        } else {
            CoverCallOverlay.dismiss()
            launchUi(showDialpad = showDialpad, targetDisplayId = Display.DEFAULT_DISPLAY)
        }
    }

    private fun onPostureOrDisplayChanged() {
        val calls = CallManager.calls.value
        val liveTopLevel = calls.filter { it.parentId == null && it.state != CallState.DISCONNECTED }
        if (liveTopLevel.isEmpty()) {
            CoverCallOverlay.dismiss()
            return
        }
        val coverDisplay = CoverScreenDisplay.activeCoverDisplay(this)
        if (coverDisplay != null) {
            val allSilencedRinging = liveTopLevel.all { it.state == CallState.RINGING && it.silenced }
            if (!allSilencedRinging && !CoverCallOverlay.isShowing && !InCallActivity.visibleOnCover) {
                CoverScreenDisplay.wakeCoverScreen(this)
                if (!CoverCallOverlay.show(this, coverDisplay)) {
                    launchUi(showDialpad = false, targetDisplayId = coverDisplay.displayId)
                }
            }
        } else if (CoverCallOverlay.isShowing) {
            // User unfolded the phone mid-call: dismiss the cover overlay and hand off to the
            // full inner-screen InCallActivity.
            CoverCallOverlay.dismiss()
            launchUi(showDialpad = false, targetDisplayId = Display.DEFAULT_DISPLAY)
        }
        CallNotifier.update(this, calls)
    }

    private fun launchUi(showDialpad: Boolean, targetDisplayId: Int? = null) {
        runCatching {
            val intent = InCallActivity.intent(this, showDialpad = showDialpad)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val resolvedId = targetDisplayId ?: CoverScreenDisplay.activeCoverDisplayId(this)
            val options = CoverScreenDisplay.launchOptionsBundle(resolvedId)
            if (options != null) {
                startActivity(intent, options)
            } else {
                startActivity(intent)
            }
        }
    }
}
