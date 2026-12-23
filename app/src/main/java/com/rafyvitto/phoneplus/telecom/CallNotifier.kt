package com.rafyvitto.phoneplus.telecom

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import com.rafyvitto.phoneplus.R
import com.rafyvitto.phoneplus.ui.call.InCallActivity

/** Incoming (full-screen CallStyle) and ongoing call notifications. */
object CallNotifier {

    private const val CHANNEL_INCOMING = "incoming_calls"
    private const val CHANNEL_ONGOING = "ongoing_calls"
    /** Same incoming notification without the heads-up pop-up, used while the full-screen UI is up. */
    private const val CHANNEL_INCOMING_QUIET = "incoming_calls_quiet"
    private const val ID_INCOMING = 1001
    private const val ID_ONGOING = 1002

    private var lastIncomingKey: String? = null
    private var lastOngoingKey: String? = null

    /**
     * True while the full-screen incoming call UI is on screen. The incoming notification then moves
     * to a quiet channel so no heads-up pop-up covers the full-screen UI.
     */
    @Volatile
    var incomingFullScreen: Boolean = false
        private set

    /** Switches between full-screen and heads-up presentation and re-posts the notification. */
    fun setIncomingFullScreen(context: Context, fullScreen: Boolean) {
        if (incomingFullScreen == fullScreen) return
        incomingFullScreen = fullScreen
        // Cancel first so the switch is a fresh post: going quiet removes any pop-up, and going back
        // to heads-up actually pops up (an update with onlyAlertOnce wouldn't).
        if (lastIncomingKey != null) {
            lastIncomingKey = null
            NotificationManagerCompat.from(context).cancel(ID_INCOMING)
        }
        update(context.applicationContext, CallManager.calls.value)
    }

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_INCOMING, "Incoming calls", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Full-screen alerts for incoming calls"
                // Telecom plays the ringtone itself; keep the channel silent to avoid double audio.
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ONGOING, "Ongoing calls", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Shows the call in progress"
                setSound(null, null)
                enableVibration(false)
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_INCOMING_QUIET, "Incoming calls (full screen)", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Keeps answer / decline in the shade while the full-screen call screen is showing"
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            },
        )
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission") // guarded by canNotify()
    fun update(context: Context, calls: List<CallInfo>) {
        val nm = NotificationManagerCompat.from(context)
        val topLevel = calls.filter { it.parentId == null }
        val ringing = topLevel.firstOrNull { it.state == CallState.RINGING }
        val ongoing = topLevel.firstOrNull {
            it.state != CallState.RINGING && it.state != CallState.DISCONNECTED && it.state != CallState.DISCONNECTING
        }

        if (ringing != null && canNotify(context)) {
            val key = "${ringing.id}|${ringing.title}|${ringing.numberLabel}|${ringing.screeningWarning}|$incomingFullScreen"
            if (key != lastIncomingKey) {
                lastIncomingKey = key
                runCatching { nm.notify(ID_INCOMING, buildIncoming(context, ringing)) }
            }
        } else if (lastIncomingKey != null) {
            lastIncomingKey = null
            nm.cancel(ID_INCOMING)
        }

        if (ongoing != null && canNotify(context)) {
            val key = "${ongoing.id}|${ongoing.state}|${ongoing.title}|${ongoing.connectTimeMillis}"
            if (key != lastOngoingKey) {
                lastOngoingKey = key
                runCatching { nm.notify(ID_ONGOING, buildOngoing(context, ongoing)) }
            }
        } else if (lastOngoingKey != null) {
            lastOngoingKey = null
            nm.cancel(ID_ONGOING)
        }
    }

    private fun person(call: CallInfo): Person =
        Person.Builder().setName(call.title).setImportant(true).build()

    private fun buildIncoming(context: Context, call: CallInfo): android.app.Notification {
        val fullScreen = PendingIntent.getActivity(
            context,
            10,
            InCallActivity.intent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        // Answer goes straight to the activity (no notification trampoline).
        val answer = PendingIntent.getActivity(
            context,
            11,
            InCallActivity.intent(context, answerCallId = call.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val decline = CallActionReceiver.pendingIntent(context, CallActionReceiver.ACTION_DECLINE, call.id, 12)
        val subtitle = listOfNotNull(call.numberLabel, call.formattedNumber.takeIf { call.name != null })
            .joinToString(" ")
            .ifBlank { call.location ?: "Incoming call" }
            .let { base -> call.screeningWarning?.let { "$it · $base" } ?: base }
        val quiet = incomingFullScreen
        return NotificationCompat.Builder(context, if (quiet) CHANNEL_INCOMING_QUIET else CHANNEL_INCOMING)
            .setSmallIcon(R.drawable.ic_stat_call)
            .setContentTitle(call.title)
            .setContentText(subtitle)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(fullScreen)
            .apply { if (!quiet) setFullScreenIntent(fullScreen, true) }
            .setStyle(NotificationCompat.CallStyle.forIncomingCall(person(call), decline, answer))
            .build()
    }

    private fun buildOngoing(context: Context, call: CallInfo): android.app.Notification {
        val open = PendingIntent.getActivity(
            context,
            20,
            InCallActivity.intent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val hangup = CallActionReceiver.pendingIntent(context, CallActionReceiver.ACTION_HANGUP, call.id, 21)
        val speaker = CallActionReceiver.pendingIntent(context, CallActionReceiver.ACTION_SPEAKER, call.id, 22)
        val mute = CallActionReceiver.pendingIntent(context, CallActionReceiver.ACTION_MUTE, call.id, 23)
        val status = when (call.state) {
            CallState.DIALING, CallState.CONNECTING, CallState.NEW -> "Calling…"
            CallState.HOLDING -> "On hold"
            CallState.SELECT_ACCOUNT -> "Choose SIM"
            else -> "Ongoing call"
        }
        return NotificationCompat.Builder(context, CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.ic_stat_call)
            .setContentTitle(call.title)
            .setContentText(status)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .setUsesChronometer(call.state == CallState.ACTIVE && call.connectTimeMillis > 0)
            .setWhen(if (call.connectTimeMillis > 0) call.connectTimeMillis else System.currentTimeMillis())
            .setShowWhen(call.state == CallState.ACTIVE)
            .addAction(R.drawable.ic_stat_mute, "Mute", mute)
            .addAction(R.drawable.ic_stat_speaker, "Speaker", speaker)
            .addAction(R.drawable.ic_stat_call_end, "Hang up", hangup)
            .build()
    }

    fun cancelAll(context: Context) {
        lastIncomingKey = null
        lastOngoingKey = null
        NotificationManagerCompat.from(context).cancel(ID_INCOMING)
        NotificationManagerCompat.from(context).cancel(ID_ONGOING)
    }
}
