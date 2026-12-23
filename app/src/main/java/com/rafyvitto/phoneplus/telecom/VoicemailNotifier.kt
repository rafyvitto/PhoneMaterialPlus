package com.rafyvitto.phoneplus.telecom

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.TelephonyManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.IntentCompat
import com.rafyvitto.phoneplus.MainActivity
import com.rafyvitto.phoneplus.R
import com.rafyvitto.phoneplus.data.PhoneNumbers
import com.rafyvitto.phoneplus.data.VisualVoicemailApps
import com.rafyvitto.phoneplus.data.VoicemailAccounts
import com.rafyvitto.phoneplus.data.VoicemailMath
import com.rafyvitto.phoneplus.data.VoicemailStatus
import com.rafyvitto.phoneplus.data.VoicemailStore

/**
 * Receives Android's "voicemail waiting" updates. Since Android 8, telephony hands the voicemail
 * notification to the default phone app when it has this receiver (otherwise it posts its own).
 *
 * Exported because the sender is the phone process; the broadcast also requires the receiver to hold
 * READ_PHONE_STATE. A spoofed broadcast could only change the count we show: the notification's
 * actions are built here and never taken from the incoming extras.
 */
class VoicemailNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_SHOW_VOICEMAIL_NOTIFICATION) return
        val handle = IntentCompat.getParcelableExtra(
            intent,
            TelephonyManager.EXTRA_PHONE_ACCOUNT_HANDLE,
            PhoneAccountHandle::class.java,
        )
        val key = VoicemailAccounts.key(handle)
        val count = VoicemailMath.normalizeCount(
            intent.getIntExtra(TelephonyManager.EXTRA_NOTIFICATION_COUNT, VoicemailMath.UNKNOWN_COUNT),
        )
        val number = intent.getStringExtra(TelephonyManager.EXTRA_VOICEMAIL_NUMBER)?.takeIf { it.isNotBlank() }
        // Telephony attaches a settings intent instead of a call intent when no voicemail number is set.
        val needsSetup = number == null && intent.hasExtra(TelephonyManager.EXTRA_LAUNCH_VOICEMAIL_SETTINGS_INTENT)
        val isRefresh = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            intent.getBooleanExtra(TelephonyManager.EXTRA_IS_REFRESH, false)

        val previous = VoicemailStore.get(context, key)
        val status = VoicemailStatus(
            accountKey = key,
            count = count,
            number = number ?: previous?.number,
            needsSetup = needsSetup,
            updatedAt = System.currentTimeMillis(),
        )
        VoicemailStore.update(context, status)
        if (status.waiting) {
            VoicemailNotifier.show(context, status, handle, alert = VoicemailMath.shouldAlert(previous, status, isRefresh))
        } else {
            VoicemailNotifier.cancel(context, key)
        }
    }
}

/** The "new voicemail" notification (one per SIM). */
object VoicemailNotifier {
    const val CHANNEL = "voicemail"
    private const val NOTIFICATION_ID = 3001

    fun createChannel(context: Context) {
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Voicemail", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "New voicemail alerts from your carrier"
                setShowBadge(true)
            },
        )
    }

    /** Places a voicemail call through Telecom for the given SIM (default SIM when null). */
    fun callIntent(handle: PhoneAccountHandle?): Intent =
        Intent(Intent.ACTION_CALL, Uri.fromParts("voicemail", "", null)).apply {
            if (handle != null) putExtra(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, handle)
        }

    @SuppressLint("MissingPermission") // guarded by CallNotifier.canNotify()
    fun show(context: Context, status: VoicemailStatus, handle: PhoneAccountHandle?, alert: Boolean) {
        if (!CallNotifier.canNotify(context)) return
        val rc = status.accountKey.hashCode() and 0xffff
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(
            context,
            rc,
            Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_OPEN_VOICEMAIL, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            flags,
        )
        val sim = VoicemailAccounts.label(context, status.accountKey)
        val text = when {
            status.needsSetup -> "Set up your voicemail number to listen"
            status.number != null -> "Call ${PhoneNumbers.format(context, status.number)} to listen"
            else -> "Call voicemail to listen"
        }.let { base -> sim?.let { "$it · $base" } ?: base }

        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_voicemail)
            .setContentTitle(VoicemailMath.title(status.count))
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(false)
            .setOnlyAlertOnce(!alert)
            .setSilent(!alert)
            .setWhen(status.updatedAt)
            .setShowWhen(true)
            .apply { if (status.count > 0) setNumber(status.count) }

        if (status.needsSetup) {
            builder.addAction(
                R.drawable.ic_stat_voicemail,
                "Set up",
                PendingIntent.getActivity(context, rc + 1, VoicemailAccounts.settingsIntent(handle), flags),
            )
        } else {
            builder.addAction(
                R.drawable.ic_stat_call,
                "Call voicemail",
                PendingIntent.getActivity(context, rc + 2, callIntent(handle), flags),
            )
        }
        VisualVoicemailApps.find(context)?.takeIf { it.installed }?.let { app ->
            VisualVoicemailApps.launchIntent(context, app)?.let { launch ->
                builder.addAction(
                    R.drawable.ic_stat_voicemail,
                    "Open app",
                    PendingIntent.getActivity(context, rc + 3, launch, flags),
                )
            }
        }
        runCatching { NotificationManagerCompat.from(context).notify(status.accountKey, NOTIFICATION_ID, builder.build()) }
    }

    fun cancel(context: Context, accountKey: String) {
        NotificationManagerCompat.from(context).cancel(accountKey, NOTIFICATION_ID)
    }
}
