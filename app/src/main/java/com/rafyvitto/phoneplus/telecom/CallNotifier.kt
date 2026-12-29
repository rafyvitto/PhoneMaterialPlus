package com.rafyvitto.phoneplus.telecom

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import com.rafyvitto.phoneplus.R
import com.rafyvitto.phoneplus.ui.call.CoverCallOverlay
import com.rafyvitto.phoneplus.ui.call.InCallActivity

/** Incoming (full-screen CallStyle) and ongoing call notifications. */
object CallNotifier {

    private const val TAG = "CallNotifier"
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

        val activeIds by lazy { activeCallNotificationIds(context) }
        val coverDisplayId = CoverScreenDisplay.activeCoverDisplayId(context)
        val coverUiVisible = InCallActivity.visibleOnCover || CoverCallOverlay.isShowing
        val quietIncoming = incomingFullScreen && (coverDisplayId == null || coverUiVisible)

        if (ringing != null && canNotify(context)) {
            val key = "${ringing.id}|${ringing.title}|${ringing.numberLabel}|${ringing.screeningWarning}|$quietIncoming|$coverDisplayId"
            if (key != lastIncomingKey) {
                lastIncomingKey = key
                runCatching { nm.notify(ID_INCOMING, buildIncoming(context, ringing, quietIncoming, coverDisplayId)) }
                    .onFailure { Log.w(TAG, "Incoming call notification rejected", it) }
            }
        } else if (lastIncomingKey != null || ID_INCOMING in activeIds) {
            lastIncomingKey = null
            nm.cancel(ID_INCOMING)
        }

        if (ongoing != null && canNotify(context)) {
            val audio = CallManager.audio.value
            val key = "${ongoing.id}|${ongoing.state}|${ongoing.title}|${ongoing.connectTimeMillis}|${audio.muted}|${audio.speakerOn}|$coverDisplayId"
            if (key != lastOngoingKey) {
                lastOngoingKey = key
                // Call-style first (coloured pill buttons); plain actions if the system refuses it.
                runCatching { nm.notify(ID_ONGOING, buildOngoing(context, ongoing, audio, callStyle = true, coverDisplayId = coverDisplayId)) }
                    .onFailure {
                        Log.w(TAG, "Call-style ongoing notification rejected, using plain actions", it)
                        runCatching { nm.notify(ID_ONGOING, buildOngoing(context, ongoing, audio, callStyle = false, coverDisplayId = coverDisplayId)) }
                    }
            }
        } else if (lastOngoingKey != null || ID_ONGOING in activeIds) {
            lastOngoingKey = null
            nm.cancel(ID_ONGOING)
        }
    }

    /**
     * Checks live notifications posted by this app so orphaned call notifications left behind after
     * a crash or process kill are cancelled even when [lastIncomingKey] / [lastOngoingKey] are null.
     */
    private fun activeCallNotificationIds(context: Context): Set<Int> = runCatching {
        val sysNm = context.getSystemService(NotificationManager::class.java) ?: return emptySet()
        sysNm.activeNotifications
            .asSequence()
            .map { it.id }
            .filter { it == ID_INCOMING || it == ID_ONGOING }
            .toSet()
    }.getOrDefault(emptySet())

    private fun person(call: CallInfo): Person =
        Person.Builder().setName(call.title).setImportant(true).build()

    private fun buildIncoming(
        context: Context,
        call: CallInfo,
        quiet: Boolean,
        coverDisplayId: Int?,
    ): android.app.Notification {
        val launchOptions = CoverScreenDisplay.launchOptionsBundle(coverDisplayId)
        val fullScreen = PendingIntent.getActivity(
            context,
            10,
            InCallActivity.intent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            launchOptions,
        )
        // On a closed clamshell cover screen (e.g. Z Flip Flex Window), answering via a direct
        // broadcast guarantees the call is answered even if the OEM intercepts activity launches
        // with "Open phone to continue". On normal displays, open InCallActivity directly.
        val answer = if (coverDisplayId != null) {
            CallActionReceiver.pendingIntent(context, CallActionReceiver.ACTION_ANSWER, call.id, 13)
        } else {
            PendingIntent.getActivity(
                context,
                11,
                InCallActivity.intent(context, answerCallId = call.id),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                launchOptions,
            )
        }
        val decline = CallActionReceiver.pendingIntent(context, CallActionReceiver.ACTION_DECLINE, call.id, 12)
        val subtitle = listOfNotNull(call.numberLabel, call.formattedNumber.takeIf { call.name != null })
            .joinToString(" ")
            .ifBlank { call.location ?: "Incoming call" }
            .let { base -> call.screeningWarning?.let { "$it · $base" } ?: base }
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
            // Android rejects CallStyle notifications that have neither a foreground service nor a
            // full-screen intent, so it's always set. On the quiet channel (default importance)
            // Android doesn't launch it, so the full-screen UI isn't re-opened.
            .setFullScreenIntent(fullScreen, true)
            .setStyle(NotificationCompat.CallStyle.forIncomingCall(person(call), decline, answer))
            .build()
    }

    /**
     * Ongoing call notification. With [callStyle], Android draws the actions as large pill buttons
     * with icons (M3 Expressive-style): a red Hang up, and Mute / Speaker that fill with their own
     * colour while on (amber muted, blue speaker) and stay tonal while off, so each is easy to tell
     * apart at a glance. The fill comes from a full-length colour span on the action title, which
     * call-style notifications use as the button colour.
     */
    private fun buildOngoing(
        context: Context,
        call: CallInfo,
        audio: AudioInfo,
        callStyle: Boolean,
        coverDisplayId: Int?,
    ): android.app.Notification {
        val open = PendingIntent.getActivity(
            context,
            20,
            InCallActivity.intent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            CoverScreenDisplay.launchOptionsBundle(coverDisplayId),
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
            .apply {
                val muteAction = NotificationCompat.Action.Builder(
                    if (audio.muted) R.drawable.ic_stat_mute else R.drawable.ic_stat_mic,
                    filled(if (audio.muted) "Unmute" else "Mute", MUTED_FILL.takeIf { audio.muted }),
                    mute,
                ).build()
                val speakerAction = NotificationCompat.Action.Builder(
                    R.drawable.ic_stat_speaker,
                    filled(if (audio.speakerOn) "Speaker on" else "Speaker", SPEAKER_FILL.takeIf { audio.speakerOn }),
                    speaker,
                ).build()
                if (callStyle) {
                    // Required for Android to accept a CallStyle notification (see buildIncoming).
                    // The ongoing channel is default importance, so this never launches by itself.
                    setFullScreenIntent(open, false)
                    // CallStyle puts Hang up first (red), then up to two custom actions.
                    setStyle(
                        NotificationCompat.CallStyle.forOngoingCall(person(call), hangup)
                            .setDeclineButtonColorHint(HANG_UP_FILL),
                    )
                    addAction(muteAction)
                    addAction(speakerAction)
                } else {
                    addAction(muteAction)
                    addAction(speakerAction)
                    addAction(R.drawable.ic_stat_call_end, "Hang up", hangup)
                }
            }
            .build()
    }

    /** [label] with a full-length colour span: call-style notifications use it as the button fill. */
    private fun filled(label: String, color: Int?): CharSequence =
        if (color == null) label else SpannableString(label).apply {
            setSpan(ForegroundColorSpan(color), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }

    private const val HANG_UP_FILL = 0xFFE0261B.toInt() // same red as the in-call hang-up button
    private const val MUTED_FILL = 0xFFF2A93B.toInt() // amber: "your mic is off"
    private const val SPEAKER_FILL = 0xFF3D7BF4.toInt() // blue: loudspeaker on

    fun cancelAll(context: Context) {
        lastIncomingKey = null
        lastOngoingKey = null
        NotificationManagerCompat.from(context).cancel(ID_INCOMING)
        NotificationManagerCompat.from(context).cancel(ID_ONGOING)
    }
}
