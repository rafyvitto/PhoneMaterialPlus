package com.rafyvitto.phoneplus.telecom

import android.content.Intent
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
 * - Outgoing / active calls launch [InCallActivity] directly.
 */
class PhoneInCallService : InCallService() {

    override fun onCreate() {
        super.onCreate()
        CallManager.attach(this)
    }

    override fun onDestroy() {
        CallManager.detach(this)
        super.onDestroy()
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        val topLevel = call.parent == null
        val ringing = topLevel && call.stateCompat() == CallState.RINGING
        // Decide before CallManager publishes, so the notification is posted in the right mode
        // (no heads-up flash under the full-screen UI).
        // Silenced by spam screening: no full screen and no pop-up, just the quiet notification.
        val silenced = ringing &&
            ScreeningVerdicts.get(call.details?.handle?.schemeSpecificPart)?.action == ScreenAction.SILENCE
        val fullScreen = ringing && !silenced && (
            InCallActivity.visible || // call waiting: it rings inside the call screen already
                IncomingCallPolicy.shouldShowFullScreen(this) ||
                !CallNotifier.canNotify(this)
            )
        // Inside other apps on the glass designs, our own glass pop-up replaces Android's heads-up
        // (which apps can't theme); the notification then stays quiet in the shade.
        val glassPopup = ringing && !fullScreen && !silenced && GlassCallPopup.isAvailable(this)
        if (ringing) CallNotifier.setIncomingFullScreen(this, fullScreen || glassPopup || silenced)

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

    private fun launchUi(showDialpad: Boolean) {
        runCatching {
            startActivity(
                InCallActivity.intent(this, showDialpad = showDialpad)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}
