package com.rafyvitto.phoneplus.telecom

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Handles notification actions that don't need UI (decline, hang up, speaker, mute). */
class CallActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(EXTRA_CALL_ID) ?: return
        if (!CallManager.hasCall(id)) {
            // Stale notification action after a crash or ended call: clear the orphaned notification.
            CallNotifier.update(context, CallManager.calls.value)
            return
        }
        when (intent.action) {
            ACTION_ANSWER -> {
                val onCover = CoverScreenDisplay.isCoverScreenActive(context)
                CallManager.answer(id, autoSpeaker = onCover)
                // Also try surfacing the call UI (targeting the cover display when folded); if the
                // OEM blocks activity launches on the locked cover screen, the call is still answered.
                CallManager.service?.bringToFrontForCall()
            }
            ACTION_DECLINE -> CallManager.reject(id)
            ACTION_HANGUP -> CallManager.hangup(id)
            ACTION_SPEAKER -> CallManager.toggleSpeaker()
            ACTION_MUTE -> CallManager.setMuted(!CallManager.audio.value.muted)
        }
    }

    companion object {
        const val ACTION_ANSWER = "com.rafyvitto.phoneplus.action.ANSWER"
        const val ACTION_DECLINE = "com.rafyvitto.phoneplus.action.DECLINE"
        const val ACTION_HANGUP = "com.rafyvitto.phoneplus.action.HANGUP"
        const val ACTION_SPEAKER = "com.rafyvitto.phoneplus.action.SPEAKER"
        const val ACTION_MUTE = "com.rafyvitto.phoneplus.action.MUTE"
        const val EXTRA_CALL_ID = "call_id"

        fun pendingIntent(context: Context, action: String, callId: String, requestCode: Int): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                requestCode,
                Intent(context, CallActionReceiver::class.java).setAction(action).putExtra(EXTRA_CALL_ID, callId),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
    }
}
