package com.rafyvitto.phoneplus.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.CarrierConfigManager
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.core.content.edit
import androidx.core.net.toUri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Voicemail waiting status for one calling account (SIM), as reported by Android's
 * SHOW_VOICEMAIL_NOTIFICATION broadcast to the default phone app.
 *
 * [count] > 0 is the number of new messages, [VoicemailMath.UNKNOWN_COUNT] means "messages waiting,
 * count unknown" (some carriers only send a waiting flag), and 0 means none.
 */
data class VoicemailStatus(
    val accountKey: String,
    val count: Int,
    val number: String?,
    val needsSetup: Boolean,
    val updatedAt: Long,
) {
    val waiting: Boolean get() = count != 0
}

data class VoicemailState(val accounts: List<VoicemailStatus> = emptyList()) {
    val waiting: Boolean get() = accounts.any { it.waiting }

    /** Sum of the known counts, or null when some account has messages but didn't say how many. */
    val total: Int? get() = if (accounts.any { it.count < 0 }) null else accounts.sumOf { it.count }

    /** First stored voicemail number, used when Android's own lookup returns nothing. */
    val number: String? get() = accounts.firstNotNullOfOrNull { it.number }
}

/** Pure helpers (unit tested). */
object VoicemailMath {
    const val UNKNOWN_COUNT = -1
    const val DEFAULT_ACCOUNT = "default"

    fun normalizeCount(raw: Int): Int = if (raw < 0) UNKNOWN_COUNT else raw

    fun title(count: Int): String = when {
        count == 0 -> "No new voicemail"
        count < 0 || count == 1 -> "New voicemail"
        else -> "$count new voicemails"
    }

    fun stateTitle(state: VoicemailState): String = when {
        !state.waiting -> "No new voicemail"
        else -> title(state.total ?: UNKNOWN_COUNT)
    }

    /** Stable key for a calling account: "<flattened component>|<id>". */
    fun accountKey(component: String?, id: String?): String =
        if (component.isNullOrBlank() || id == null) DEFAULT_ACCOUNT else "$component|$id"

    /** Inverse of [accountKey]; null for the default account or malformed keys. */
    fun parseAccountKey(key: String?): Pair<String, String>? {
        if (key == null || key == DEFAULT_ACCOUNT) return null
        val parts = key.split('|', limit = 2)
        return if (parts.size == 2 && parts[0].isNotBlank()) parts[0] to parts[1] else null
    }

    /** One line per account: key, count, needsSetup, updatedAt, number (tab separated). */
    fun encode(state: VoicemailState): String = state.accounts.joinToString("\n") { s ->
        listOf(s.accountKey, s.count, if (s.needsSetup) 1 else 0, s.updatedAt, s.number.orEmpty())
            .joinToString("\t") { it.toString().replace('\t', ' ').replace('\n', ' ') }
    }

    fun decode(raw: String?): VoicemailState {
        if (raw.isNullOrBlank()) return VoicemailState()
        val accounts = raw.lines().mapNotNull { line ->
            val p = line.split('\t')
            if (p.size < 5 || p[0].isBlank()) return@mapNotNull null
            VoicemailStatus(
                accountKey = p[0],
                count = normalizeCount(p[1].toIntOrNull() ?: return@mapNotNull null),
                number = p[4].ifBlank { null },
                needsSetup = p[2] == "1",
                updatedAt = p[3].toLongOrNull() ?: 0L,
            )
        }
        return VoicemailState(accounts.distinctBy { it.accountKey })
    }

    /** Replaces (or adds) one account's status, keeping the others. */
    fun merge(state: VoicemailState, status: VoicemailStatus): VoicemailState =
        VoicemailState(state.accounts.filter { it.accountKey != status.accountKey } + status)

    /** Whether a new report should alert (sound / heads-up) rather than update silently. */
    fun shouldAlert(previous: VoicemailStatus?, next: VoicemailStatus, isRefresh: Boolean): Boolean {
        if (isRefresh || !next.waiting) return false
        if (previous == null || !previous.waiting) return true
        // A higher count is a new message; an unknown count after a known one isn't necessarily.
        return next.count > 0 && previous.count >= 0 && next.count > previous.count
    }
}

/** Last reported voicemail status per account, kept in SharedPreferences so it survives restarts. */
object VoicemailStore {
    private const val PREFS = "voicemail"
    private const val KEY_STATE = "state"

    @Volatile
    private var flow: MutableStateFlow<VoicemailState>? = null

    private fun flow(context: Context): MutableStateFlow<VoicemailState> =
        flow ?: synchronized(this) {
            flow ?: MutableStateFlow(
                VoicemailMath.decode(prefs(context).getString(KEY_STATE, null)),
            ).also { flow = it }
        }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun state(context: Context): StateFlow<VoicemailState> = flow(context).asStateFlow()

    fun get(context: Context, accountKey: String): VoicemailStatus? =
        flow(context).value.accounts.firstOrNull { it.accountKey == accountKey }

    fun update(context: Context, status: VoicemailStatus) {
        val f = flow(context)
        synchronized(this) {
            val next = VoicemailMath.merge(f.value, status)
            prefs(context).edit { putString(KEY_STATE, VoicemailMath.encode(next)) }
            f.value = next
        }
    }
}

/** Calling-account helpers for voicemail. */
object VoicemailAccounts {

    fun key(handle: PhoneAccountHandle?): String =
        VoicemailMath.accountKey(handle?.componentName?.flattenToString(), handle?.id)

    fun handle(key: String?): PhoneAccountHandle? {
        val parsed = VoicemailMath.parseAccountKey(key) ?: return null
        val cn = ComponentName.unflattenFromString(parsed.first) ?: return null
        return PhoneAccountHandle(cn, parsed.second)
    }

    /** SIM label ("SIM 1", carrier name), only when more than one calling account exists. */
    @Suppress("MissingPermission")
    fun label(context: Context, key: String?): String? = runCatching {
        val telecom = context.getSystemService(TelecomManager::class.java)
        if ((telecom.callCapablePhoneAccounts?.size ?: 0) < 2) return null
        handle(key)?.let { telecom.getPhoneAccount(it)?.label?.toString() }
    }.getOrNull()

    /** Android's voicemail number for the default voice SIM. */
    @Suppress("MissingPermission", "DEPRECATION")
    fun number(context: Context): String? = runCatching {
        context.getSystemService(TelephonyManager::class.java)?.voiceMailNumber?.takeIf { it.isNotBlank() }
    }.getOrNull()

    /** System voicemail settings (number, notifications) for the given account. */
    fun settingsIntent(handle: PhoneAccountHandle?): Intent =
        Intent(TelephonyManager.ACTION_CONFIGURE_VOICEMAIL).apply {
            if (handle != null) putExtra(TelephonyManager.EXTRA_PHONE_ACCOUNT_HANDLE, handle)
        }
}

/** A carrier visual voicemail app (message list and playback live there). */
data class VisualVoicemailApp(val packageName: String, val label: String, val installed: Boolean)

object VisualVoicemailApps {

    /** Carrier apps we know by name. Also listed in the manifest's <queries> so we can see them. */
    val KNOWN = mapOf("com.tmobile.vvm.application" to "T-Mobile Visual Voicemail")

    private const val FALLBACK_LABEL = "your carrier's visual voicemail app"

    /**
     * The installed carrier visual voicemail app, if any; otherwise the one the SIM's carrier config
     * names (so we can offer it on Google Play); otherwise null.
     */
    fun find(context: Context): VisualVoicemailApp? {
        val fromCarrier = carrierPackages(context)
        val pm = context.packageManager
        (fromCarrier + KNOWN.keys).distinct().forEach { pkg ->
            if (pm.getLaunchIntentForPackage(pkg) != null) {
                val label = runCatching {
                    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                }.getOrNull() ?: KNOWN[pkg] ?: FALLBACK_LABEL
                return VisualVoicemailApp(pkg, label, installed = true)
            }
        }
        return fromCarrier.firstOrNull()?.let { VisualVoicemailApp(it, KNOWN[it] ?: FALLBACK_LABEL, installed = false) }
    }

    fun launchIntent(context: Context, app: VisualVoicemailApp): Intent? =
        context.packageManager.getLaunchIntentForPackage(app.packageName)

    fun storeIntent(app: VisualVoicemailApp): Intent =
        Intent(Intent.ACTION_VIEW, "market://details?id=${app.packageName}".toUri())

    fun storeWebIntent(app: VisualVoicemailApp): Intent =
        Intent(Intent.ACTION_VIEW, "https://play.google.com/store/apps/details?id=${app.packageName}".toUri())

    /**
     * Package names of the carrier's visual voicemail app from the default voice SIM's carrier config.
     * Needs READ_PHONE_STATE; a SecurityException just means "none known".
     */
    @Suppress("MissingPermission", "DEPRECATION")
    private fun carrierPackages(context: Context): List<String> = runCatching {
        val ccm = context.getSystemService(CarrierConfigManager::class.java) ?: return emptyList()
        val subId = SubscriptionManager.getDefaultVoiceSubscriptionId()
        val config = (if (subId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) ccm.getConfigForSubId(subId) else null)
            ?: ccm.config ?: return emptyList()
        buildList {
            config.getString(CarrierConfigManager.KEY_CARRIER_VVM_PACKAGE_NAME_STRING)?.let(::add)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                config.getStringArray(CarrierConfigManager.KEY_CARRIER_VVM_PACKAGE_NAME_STRING_ARRAY)?.let { addAll(it) }
            }
        }.filter { it.isNotBlank() }.distinct()
    }.getOrDefault(emptyList())
}
