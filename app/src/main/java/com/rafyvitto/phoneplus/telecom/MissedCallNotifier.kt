package com.rafyvitto.phoneplus.telecom

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CallLog
import android.telecom.TelecomManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.rafyvitto.phoneplus.MainActivity
import com.rafyvitto.phoneplus.R
import com.rafyvitto.phoneplus.appContainer
import com.rafyvitto.phoneplus.data.PhoneNumbers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Receives Telecom's "show missed calls" updates. Since Android 8, Telecom hands the missed-call
 * notification to the default phone app when it has this receiver. Without it, Telecom posts its
 * own notification, which opens the phone's stock dialer.
 *
 * Exported because the sender is the system (Telecom). The broadcast also requires the receiver to
 * hold READ_PHONE_STATE. A spoofed broadcast could only change what we show: the notification's
 * content comes from the call log and its actions are built here, never taken from the extras.
 */
class MissedCallNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelecomManager.ACTION_SHOW_MISSED_CALLS_NOTIFICATION) return
        val count = intent.getIntExtra(TelecomManager.EXTRA_NOTIFICATION_COUNT, 0)
        val number = intent.getStringExtra(TelecomManager.EXTRA_NOTIFICATION_PHONE_NUMBER)
        if (count <= 0) {
            MissedCallNotifier.cancel(context)
            return
        }
        val pending = goAsync()
        MissedCallNotifier.scope.launch {
            try {
                MissedCallNotifier.show(context.applicationContext, count, number)
            } finally {
                pending.finish()
            }
        }
    }
}

/** Swiping the missed-call notification away marks those calls as seen (not exported). */
class MissedCallDismissReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != MissedCallNotifier.ACTION_DISMISSED) return
        val pending = goAsync()
        MissedCallNotifier.scope.launch {
            try {
                context.appContainer.callLog.markMissedAsRead()
            } finally {
                pending.finish()
            }
        }
    }
}

/** The "missed call" notification: caller name or number, Call back and Message actions. */
object MissedCallNotifier {
    const val CHANNEL = "missed_calls"
    const val ACTION_DISMISSED = "com.rafyvitto.phoneplus.action.MISSED_CALLS_DISMISSED"
    private const val NOTIFICATION_ID = 4001
    private const val PREFS = "missed_calls"
    private const val KEY_LAST_COUNT = "last_count"
    private const val MAX_LINES = 5

    internal val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun createChannel(context: Context) {
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Missed calls", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Calls you didn't answer"
                setShowBadge(true)
            },
        )
    }

    private data class Missed(val number: String?, val name: String?)

    /** Newest unseen missed calls from the call log (empty without call log access). */
    private fun unseenMissed(context: Context): List<Missed> = runCatching {
        context.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.CACHED_NAME),
            "${CallLog.Calls.TYPE} = ? AND ${CallLog.Calls.NEW} = 1",
            arrayOf(CallLog.Calls.MISSED_TYPE.toString()),
            "${CallLog.Calls.DATE} DESC",
        )?.use { c ->
            buildList {
                while (c.moveToNext() && size < 20) add(Missed(c.getString(0), c.getString(1)))
            }
        }
    }.getOrNull().orEmpty()

    private fun displayName(context: Context, number: String?, cachedName: String?): String {
        if (number.isNullOrBlank()) return "Private number"
        cachedName?.takeIf { it.isNotBlank() }?.let { return it }
        context.appContainer.contacts.lookupBlocking(number)?.name?.takeIf { it.isNotBlank() }?.let { return it }
        return PhoneNumbers.format(context, number)
    }

    @SuppressLint("MissingPermission") // guarded by CallNotifier.canNotify()
    fun show(context: Context, count: Int, telecomNumber: String?) {
        if (!CallNotifier.canNotify(context)) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        // Telecom re-sends the same count after a reboot; only make a sound when the count grows.
        val alert = count > prefs.getInt(KEY_LAST_COUNT, 0)
        prefs.edit().putInt(KEY_LAST_COUNT, count).apply()

        val missed = unseenMissed(context)
        // Telecom only includes the number when there's exactly one missed call.
        val latestNumber = if (count == 1) telecomNumber ?: missed.firstOrNull()?.number else missed.firstOrNull()?.number
        val latestName = displayName(context, latestNumber, missed.firstOrNull()?.takeIf { it.number == latestNumber }?.name)
        val callable = !latestNumber.isNullOrBlank()

        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val openRecents = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            Intent(context, MainActivity::class.java)
                .setType(CallLog.Calls.CONTENT_TYPE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            flags,
        )
        val dismissed = PendingIntent.getBroadcast(
            context,
            NOTIFICATION_ID,
            Intent(context, MissedCallDismissReceiver::class.java).setAction(ACTION_DISMISSED),
            flags,
        )

        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_call_missed)
            .setCategory(NotificationCompat.CATEGORY_MISSED_CALL)
            .setContentIntent(openRecents)
            .setDeleteIntent(dismissed)
            .setAutoCancel(true)
            .setSilent(!alert)
            .setShowWhen(true)
            .setNumber(count)

        if (count == 1) {
            builder.setContentTitle("Missed call").setContentText(latestName)
        } else {
            val names = missed.take(MAX_LINES).map { displayName(context, it.number, it.name) }
            builder.setContentTitle("$count missed calls")
                .setContentText(if (names.isNotEmpty()) "Latest: ${names.first()}" else "Tap to see Recents")
            if (names.isNotEmpty()) {
                builder.setStyle(
                    NotificationCompat.InboxStyle().also { style ->
                        names.forEach(style::addLine)
                        if (count > names.size) style.setSummaryText("+${count - names.size} more")
                    },
                )
            }
        }

        if (callable) {
            builder.addAction(
                R.drawable.ic_stat_call,
                if (count == 1) "Call back" else "Call ${latestName.take(18)}",
                PendingIntent.getActivity(
                    context,
                    NOTIFICATION_ID + 1,
                    Intent(Intent.ACTION_CALL, Uri.fromParts("tel", latestNumber, null)),
                    flags,
                ),
            )
            builder.addAction(
                R.drawable.ic_stat_call,
                "Message",
                PendingIntent.getActivity(
                    context,
                    NOTIFICATION_ID + 2,
                    Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", latestNumber, null))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    flags,
                ),
            )
        }
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build()) }
    }

    fun cancel(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY_LAST_COUNT, 0).apply()
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }
}
