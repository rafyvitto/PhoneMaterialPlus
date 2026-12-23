package com.rafyvitto.phoneplus.telecom

import android.content.Intent
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import com.rafyvitto.phoneplus.telecom.CallManager.stateCompat
import com.rafyvitto.phoneplus.ui.call.InCallActivity

/**
 * Telecom binds this service while PhoneMaterial+ holds the default dialer role. It forwards call
 * lifecycle events to [CallManager] and decides how to surface the call UI:
 * - Ringing calls open [InCallActivity] full screen on the home screen, when locked or with the
 *   screen off ([IncomingCallPolicy]); inside other apps they show as a CallStyle heads-up pop-up.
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
        val fullScreen = ringing && (
            InCallActivity.visible || // call waiting: it rings inside the call screen already
                IncomingCallPolicy.shouldShowFullScreen(this) ||
                !CallNotifier.canNotify(this)
            )
        if (ringing) CallNotifier.setIncomingFullScreen(this, fullScreen)

        CallManager.onCallAdded(call)
        @Suppress("DEPRECATION")
        CallManager.onAudioStateChanged(callAudioState)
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
