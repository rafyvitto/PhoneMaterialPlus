package com.rafyvitto.phoneplus.telecom

import android.content.Intent
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import com.rafyvitto.phoneplus.data.ScreenAction
import com.rafyvitto.phoneplus.data.ScreeningVerdicts
import com.rafyvitto.phoneplus.telecom.CallManager.stateCompat
import com.rafyvitto.phoneplus.ui.call.GlassCallPopup
import com.rafyvitto.phoneplus.ui.call.InCallActivity

/**
 * Telecom binds this service while PhoneMaterial+ holds the default dialer role. It forwards call
 * lifecycle events to [CallManager] and decides how to surface the call UI:
 * - Ringing calls open [InCallActivity] full screen on the home screen, when locked or with the
 *   screen off ([IncomingCallPolicy]); inside other apps they show as a compact pop-up: the
 *   [GlassCallPopup] on the glass designs (with overlay permission), else a CallStyle heads-up.
 * - On clamshell foldables folded closed (e.g. Galaxy Z Flip Flex Window), [InCallActivity] is
 *   launched onto the active cover display while keeping the CallStyle notification prominent
 *   until the cover UI is confirmed visible.
 * - Outgoing / active calls launch [InCallActivity] directly.
 */
class PhoneInCallService : InCallService() {

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = onDisplaysChanged()
        override fun onDisplayRemoved(displayId: Int) = onDisplaysChanged()
        override fun onDisplayChanged(displayId: Int) = onDisplaysChanged()
    }

    override fun onCreate() {
        super.onCreate()
        CallManager.attach(this)
        getSystemService(DisplayManager::class.java)
            ?.registerDisplayListener(displayListener, Handler(Looper.getMainLooper()))
    }

    override fun onDestroy() {
        getSystemService(DisplayManager::class.java)?.unregisterDisplayListener(displayListener)
        CallManager.detach(this)
        super.onDestroy()
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        val topLevel = call.parent == null
        val ringing = topLevel && call.stateCompat() == CallState.RINGING
        val coverActive = CoverScreenDisplay.isCoverScreenActive(this)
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
        // On a flip cover screen, don't pre-quiet the CallStyle notification before InCallActivity
        // actually appears on the cover display (if One UI blocks third-party full-screen UI on
        // the locked cover screen, the CallStyle notification still lets the user answer).
        if (ringing) {
            CallNotifier.setIncomingFullScreen(
                this,
                if (coverActive) silenced else (fullScreen || glassPopup || silenced),
            )
        }

        CallManager.onCallAdded(call)
        @Suppress("DEPRECATION")
        CallManager.onAudioStateChanged(callAudioState)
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
        launchUi(showDialpad)
    }

    fun bringToFrontForCall() {
        launchUi(showDialpad = false)
    }

    private fun onDisplaysChanged() {
        val calls = CallManager.calls.value
        if (calls.isEmpty()) return
        CallNotifier.update(this, calls)
        val hasRinging = calls.any { it.parentId == null && it.state == CallState.RINGING && !it.silenced }
        if (hasRinging && CoverScreenDisplay.isCoverScreenActive(this) && !InCallActivity.visibleOnCover) {
            launchUi(showDialpad = false)
        }
    }

    private fun launchUi(showDialpad: Boolean) {
        runCatching {
            val intent = InCallActivity.intent(this, showDialpad = showDialpad)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val options = CoverScreenDisplay.launchOptionsBundle(this)
            if (options != null) {
                startActivity(intent, options)
            } else {
                startActivity(intent)
            }
        }
    }
}
