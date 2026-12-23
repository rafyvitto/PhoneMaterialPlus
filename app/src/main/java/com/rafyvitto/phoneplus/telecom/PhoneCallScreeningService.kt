package com.rafyvitto.phoneplus.telecom

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.CallLog
import android.telecom.Call
import android.telecom.CallScreeningService
import android.telecom.Connection
import android.telecom.TelecomManager
import android.telephony.PhoneNumberUtils
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.rafyvitto.phoneplus.appContainer
import com.rafyvitto.phoneplus.data.PhoneNumbers
import com.rafyvitto.phoneplus.data.ScreenAction
import com.rafyvitto.phoneplus.data.ScreenFacts
import com.rafyvitto.phoneplus.data.ScreenVerdict
import com.rafyvitto.phoneplus.data.ScreeningSettings
import com.rafyvitto.phoneplus.data.ScreeningVerdicts
import com.rafyvitto.phoneplus.data.SpamRules
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.seconds

/**
 * Spam filtering and unknown-caller screening. Telecom asks the default phone app's screening
 * service about every incoming call before it rings; we answer with ring / silence / decline
 * based on [SpamRules] and the user's [ScreeningSettings].
 *
 * Telecom gives us 5 seconds; if anything is slow or fails, the call simply rings.
 */
class PhoneCallScreeningService : CallScreeningService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onScreenCall(callDetails: Call.Details) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            callDetails.callDirection != Call.Details.DIRECTION_INCOMING
        ) {
            respond(callDetails, ScreenVerdict.RING)
            return
        }
        scope.launch {
            val verdict = withTimeoutOrNull(3.seconds) {
                withContext(Dispatchers.IO) { runCatching { evaluate(applicationContext, callDetails) }.getOrNull() }
            } ?: ScreenVerdict.RING
            ScreeningVerdicts.put(callDetails.handle?.schemeSpecificPart, verdict)
            respond(callDetails, verdict)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun respond(details: Call.Details, verdict: ScreenVerdict) {
        val builder = CallResponse.Builder()
        when (verdict.action) {
            ScreenAction.DECLINE -> builder
                .setDisallowCall(true)
                .setRejectCall(true)
                .setSkipCallLog(false) // keep it in Recents (shown as blocked) so it can be reviewed
                .setSkipNotification(true)
            ScreenAction.SILENCE -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) builder.setSilenceCall(true)
            ScreenAction.RING -> Unit
        }
        runCatching { respondToCall(details, builder.build()) }
    }

    private suspend fun evaluate(context: Context, details: Call.Details): ScreenVerdict {
        val settings = context.appContainer.settings.settings.first().screening
        val number = details.handle?.schemeSpecificPart.orEmpty()
        val isPrivate = number.isBlank() || details.handlePresentation != TelecomManager.PRESENTATION_ALLOWED
        val facts = ScreenFacts(
            isPrivate = isPrivate,
            isEmergency = !isPrivate && isEmergencyNumber(context, number),
            inContacts = if (isPrivate) null else inContacts(context, number),
            calledRecently = if (isPrivate || settings.unknown == ScreenAction.RING) null else calledRecently(context, number),
            verificationFailed = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                details.callerNumberVerificationStatus == Connection.VERIFICATION_STATUS_FAILED,
            matchedPrefix = if (isPrivate) {
                null
            } else {
                val e164 = PhoneNumbers.normalize(context, number)
                val digits = PhoneNumberUtils.normalizeNumber(number)
                settings.blockedPrefixes.firstOrNull { SpamRules.matchesPrefix(e164, digits, it) }
            },
        )
        return SpamRules.decide(facts, settings)
    }

    private fun granted(context: Context, permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private fun isEmergencyNumber(context: Context, number: String): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.getSystemService(TelephonyManager::class.java)?.isEmergencyNumber(number) == true
        } else {
            @Suppress("DEPRECATION")
            PhoneNumberUtils.isEmergencyNumber(number)
        }
    }.getOrDefault(false)

    private fun inContacts(context: Context, number: String): Boolean? {
        if (!granted(context, Manifest.permission.READ_CONTACTS)) return null
        return runCatching { context.appContainer.contacts.lookupBlocking(number) != null }.getOrNull()
    }

    /** True if you called this number in the last [ScreeningSettings.RECENT_DAYS] days. */
    private fun calledRecently(context: Context, number: String): Boolean? {
        if (!granted(context, Manifest.permission.READ_CALL_LOG)) return null
        val since = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(ScreeningSettings.RECENT_DAYS.toLong())
        return runCatching {
            context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(CallLog.Calls.NUMBER),
                "${CallLog.Calls.TYPE} = ? AND ${CallLog.Calls.DATE} > ?",
                arrayOf(CallLog.Calls.OUTGOING_TYPE.toString(), since.toString()),
                null,
            )?.use { c ->
                var found = false
                while (!found && c.moveToNext()) found = PhoneNumbers.same(c.getString(0), number)
                found
            }
        }.getOrNull()
    }
}
