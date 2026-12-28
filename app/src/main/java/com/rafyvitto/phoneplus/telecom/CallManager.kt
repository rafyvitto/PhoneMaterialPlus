package com.rafyvitto.phoneplus.telecom

import android.content.Context
import android.net.Uri
import android.os.Build
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.Connection
import android.telecom.PhoneAccount
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telecom.VideoProfile
import androidx.compose.runtime.Immutable
import com.rafyvitto.phoneplus.appContainer
import com.rafyvitto.phoneplus.data.ContactMatch
import com.rafyvitto.phoneplus.data.PhoneNumbers
import com.rafyvitto.phoneplus.data.ScreenAction
import com.rafyvitto.phoneplus.data.ScreenReason
import com.rafyvitto.phoneplus.data.ScreeningVerdicts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

enum class CallState { NEW, SELECT_ACCOUNT, DIALING, CONNECTING, RINGING, ACTIVE, HOLDING, DISCONNECTING, DISCONNECTED, UNKNOWN }

@Immutable
data class AccountOption(val handle: PhoneAccountHandle, val label: String, val description: String?)

/** Immutable UI snapshot of a [Call]. */
@Immutable
data class CallInfo(
    val id: String,
    val state: CallState,
    val number: String,
    val formattedNumber: String,
    val name: String?,
    val photoUri: String?,
    val numberLabel: String?,
    val location: String?,
    val contactId: Long?,
    val lookupKey: String? = null,
    val isConference: Boolean,
    val childIds: List<String>,
    val parentId: String?,
    val connectTimeMillis: Long,
    val canHold: Boolean,
    val canMerge: Boolean,
    val canSwap: Boolean,
    val canSeparate: Boolean,
    val canDisconnectChild: Boolean,
    val isIncoming: Boolean,
    val disconnectReason: String?,
    val accountOptions: List<AccountOption>,
    val accountLabel: String?,
    val cannedResponses: List<String>,
    /** Spam / screening warning for incoming calls ("Possible spoofed number", "Silenced · Unknown caller"). */
    val screeningWarning: String? = null,
    /** Screening silenced this call: it shows quietly in the shade instead of popping up. */
    val silenced: Boolean = false,
    /** Real-time text is on for this call (Android 9+). */
    val rttActive: Boolean = false,
    /** RTT can be requested: the SIM / carrier account supports it and the call is connected. */
    val rttAvailable: Boolean = false,
    /** The other person asked to switch to RTT; answer with [CallManager.respondToRtt]. */
    val rttRequestId: Int? = null,
    /** Wi-Fi calling (carrier VoWiFi) is carrying this call. */
    val isWifi: Boolean = false,
    /** HD Voice (wideband audio, usually VoLTE / VoWiFi) is active. */
    val isHdAudio: Boolean = false,
) {
    val title: String get() = name ?: formattedNumber.ifBlank { "Unknown" }
}

@Immutable
data class AudioInfo(
    val muted: Boolean = false,
    val route: Int = CallAudioState.ROUTE_EARPIECE,
    val supportedRoutes: Int = CallAudioState.ROUTE_EARPIECE or CallAudioState.ROUTE_SPEAKER,
    val bluetoothName: String? = null,
) {
    val speakerOn: Boolean get() = route == CallAudioState.ROUTE_SPEAKER
    val bluetoothAvailable: Boolean get() = supportedRoutes and CallAudioState.ROUTE_BLUETOOTH != 0
}

/**
 * Single source of truth for live telephony calls. Fed by [PhoneInCallService], observed by the
 * call UI, notifications and the dialer (for "return to call" banners).
 */
object CallManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val rawCalls = mutableListOf<Call>()
    private val callIds = ConcurrentHashMap<Call, String>()
    // Accessed on the main thread only (Call callbacks and [scope] both run there).
    private val matches = HashMap<String, ContactMatch?>()
    private val locations = HashMap<String, String?>()
    private var nextId = 0
    private var appContext: Context? = null

    var service: PhoneInCallService? = null
        private set

    private val _calls = MutableStateFlow<List<CallInfo>>(emptyList())
    val calls: StateFlow<List<CallInfo>> = _calls.asStateFlow()

    private val _audio = MutableStateFlow(AudioInfo())
    val audio: StateFlow<AudioInfo> = _audio.asStateFlow()

    /** Calls that ended recently, kept briefly so the UI can show "Call ended". */
    private val _lastEnded = MutableStateFlow<CallInfo?>(null)
    val lastEnded: StateFlow<CallInfo?> = _lastEnded.asStateFlow()

    private val callback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            if (state == Call.STATE_ACTIVE) maybeApplyPendingAutoSpeaker(callIds[call])
            publish()
        }
        override fun onDetailsChanged(call: Call, details: Call.Details) {
            syncRtt(call)
            publish()
        }
        override fun onChildrenChanged(call: Call, children: MutableList<Call>) = publish()
        override fun onParentChanged(call: Call, parent: Call?) = publish()
        override fun onConferenceableCallsChanged(call: Call, conferenceableCalls: MutableList<Call>) = publish()
        override fun onCannedTextResponsesLoaded(call: Call, cannedTextResponses: MutableList<String>) = publish()
        override fun onCallDestroyed(call: Call) = publish()

        // RTT (Android 9+; never called on older versions).
        override fun onRttStatusChanged(call: Call, enabled: Boolean, rttCall: Call.RttCall?) {
            if (enabled) rttRequests.remove(call)
            syncRtt(call)
            publish()
        }
        override fun onRttRequest(call: Call, id: Int) {
            rttRequests[call] = id
            publish()
        }
        override fun onRttInitiationFailure(call: Call, reason: Int) {
            RttManager.notice.value = "RTT couldn't start. The other phone or network may not support it."
            publish()
        }
    }

    private val rttRequests = HashMap<Call, Int>()
    private val rttCapableAccounts = HashMap<PhoneAccountHandle, Boolean>()

    private fun syncRtt(call: Call) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val id = callIds[call] ?: return
        val rtt = if (call.isRttActive) call.rttCall else null
        if (rtt != null) RttManager.onRttActive(id, rtt) else RttManager.onRttInactive(id)
    }

    private var staleNotificationCheckJob: Job? = null
    /** Call answered from a closed flip cover screen; switch to speaker once it becomes ACTIVE. */
    private var pendingAutoSpeakerCallId: String? = null

    fun attach(service: PhoneInCallService) {
        this.service = service
        val ctx = service.applicationContext
        appContext = ctx
        // After a crash/restart, Telecom rebinds quickly and re-delivers any still-live calls via
        // onCallAdded. Wait briefly, then reconcile notifications so an ended call can't stay stuck.
        staleNotificationCheckJob?.cancel()
        staleNotificationCheckJob = scope.launch {
            delay(1500)
            if (rawCalls.isEmpty()) CallNotifier.update(ctx, _calls.value)
        }
    }

    fun detach(service: PhoneInCallService) {
        if (this.service === service) {
            this.service = null
            staleNotificationCheckJob?.cancel()
            staleNotificationCheckJob = null
            if (rawCalls.isEmpty()) {
                CallNotifier.update(service.applicationContext, _calls.value)
            }
        }
    }

    fun onCallAdded(call: Call) {
        if (rawCalls.contains(call)) return
        staleNotificationCheckJob?.cancel()
        staleNotificationCheckJob = null
        rawCalls += call
        callIds[call] = "call-${nextId++}"
        call.registerCallback(callback)
        resolveContact(call)
        syncRtt(call) // e.g. an incoming call that's RTT from the start
        publish()
    }

    fun onCallRemoved(call: Call) {
        call.unregisterCallback(callback)
        val info = _calls.value.firstOrNull { it.id == callIds[call] }
        rawCalls -= call
        val removedId = callIds.remove(call)
        removedId?.let { RttManager.onCallRemoved(it) }
        if (removedId != null && removedId == pendingAutoSpeakerCallId) {
            pendingAutoSpeakerCallId = null
        }
        rttRequests.remove(call)
        if (info != null && info.parentId == null) {
            _lastEnded.value = info.copy(state = CallState.DISCONNECTED)
        }
        publish()
    }

    @Suppress("DEPRECATION")
    fun onAudioStateChanged(state: CallAudioState?) {
        state ?: return
        val btName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { state.activeBluetoothDevice?.name }.getOrNull()
        } else {
            null
        }
        _audio.value = AudioInfo(state.isMuted, state.route, state.supportedRouteMask, btName)
        maybeApplyPendingAutoSpeaker()
        // Refresh the ongoing-call notification so its Mute / Speaker buttons show the new state.
        appContext?.let { CallNotifier.update(it, _calls.value) }
    }

    private fun maybeApplyPendingAutoSpeaker(activeId: String? = null) {
        val pendingId = pendingAutoSpeakerCallId ?: return
        if (activeId != null && activeId != pendingId) return
        val call = find(pendingId) ?: run {
            pendingAutoSpeakerCallId = null
            return
        }
        if (call.stateCompat() != CallState.ACTIVE) return
        pendingAutoSpeakerCallId = null
        if (CoverScreenMath.shouldAutoSpeaker(onCoverScreen = true, audio = _audio.value)) {
            setRoute(CallAudioState.ROUTE_SPEAKER)
        }
    }

    private fun resolveContact(call: Call) {
        val ctx = appContext ?: return
        val number = call.number()
        if (number.isBlank()) return
        // Refresh on every new call so recently synced high-res caller photos are picked up
        // (existing cached match stays visible immediately until the fresh lookup completes).
        ctx.appContainer.contacts.invalidateLookup(number)
        scope.launch {
            val match = ctx.appContainer.contacts.lookup(number)
            matches[number] = match
            if (!locations.containsKey(number)) {
                locations[number] = PhoneNumbers.geocode(ctx, number)
            }
            publish()
        }
    }

    fun publish() {
        val ctx = appContext
        val snapshot = rawCalls.map { it.toInfo(ctx) }
        _calls.value = snapshot
        CallNotifier.update(ctx ?: return, snapshot)
        com.rafyvitto.phoneplus.recording.CallRecorder.onCallsChanged(ctx, snapshot)
    }

    private fun Call.number(): String =
        details?.handle?.schemeSpecificPart ?: details?.gatewayInfo?.originalAddress?.schemeSpecificPart ?: ""

    private fun Call.toInfo(ctx: Context?): CallInfo {
        val d = details
        val number = number()
        val match = matches[number]
        val caps = d.callCapabilities
        val conferenceable = conferenceableCalls.isNotEmpty()
        val telecom = ctx?.getSystemService(TelecomManager::class.java)
        val accountOptions = if (stateCompat() == CallState.SELECT_ACCOUNT) accountOptions(ctx, telecom) else emptyList()
        val accountLabel = runCatching {
            @Suppress("MissingPermission")
            if ((telecom?.callCapablePhoneAccounts?.size ?: 0) > 1) {
                d.accountHandle?.let { telecom?.getPhoneAccount(it)?.label?.toString() }
            } else {
                null
            }
        }.getOrNull()
        val isIncoming = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            d.callDirection == Call.Details.DIRECTION_INCOMING
        } else {
            stateCompat() == CallState.RINGING
        }
        val name = match?.name ?: d.callerDisplayName?.takeIf { it.isNotBlank() } ?: d.contactDisplayNameCompat()
        val verdict = if (isIncoming) ScreeningVerdicts.get(number) else null
        val rttActive = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && isRttActive
        val spoofed = isIncoming && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            d.callerNumberVerificationStatus == Connection.VERIFICATION_STATUS_FAILED
        return CallInfo(
            id = callIds[this] ?: "",
            state = stateCompat(),
            number = number,
            formattedNumber = ctx?.let { PhoneNumbers.format(it, number) } ?: number,
            name = if (d.hasProperty(Call.Details.PROPERTY_CONFERENCE)) "Conference call" else name,
            photoUri = match?.photoUri,
            numberLabel = match?.label,
            location = locations[number],
            contactId = match?.contactId,
            lookupKey = match?.lookupKey,
            isConference = d.hasProperty(Call.Details.PROPERTY_CONFERENCE),
            childIds = children.mapNotNull { callIds[it] },
            parentId = parent?.let { callIds[it] },
            connectTimeMillis = d.connectTimeMillis,
            canHold = caps and Call.Details.CAPABILITY_HOLD != 0 || caps and Call.Details.CAPABILITY_SUPPORT_HOLD != 0,
            canMerge = caps and Call.Details.CAPABILITY_MERGE_CONFERENCE != 0 || conferenceable,
            canSwap = caps and Call.Details.CAPABILITY_SWAP_CONFERENCE != 0,
            canSeparate = caps and Call.Details.CAPABILITY_SEPARATE_FROM_CONFERENCE != 0,
            canDisconnectChild = caps and Call.Details.CAPABILITY_DISCONNECT_FROM_CONFERENCE != 0,
            isIncoming = isIncoming,
            disconnectReason = d.disconnectCause?.label?.toString()?.takeIf { it.isNotBlank() },
            accountOptions = accountOptions,
            accountLabel = accountLabel,
            cannedResponses = cannedTextResponses.orEmpty(),
            screeningWarning = verdict?.warning ?: if (spoofed) ScreenReason.SPOOFED.label else null,
            silenced = verdict?.action == ScreenAction.SILENCE,
            rttActive = rttActive,
            rttAvailable = !rttActive && stateCompat() == CallState.ACTIVE && rttSupported(telecom, d.accountHandle),
            rttRequestId = rttRequests[this],
            // Reported by the carrier's connection; both can change mid-call (e.g. Wi-Fi to LTE handover).
            isWifi = d.hasProperty(Call.Details.PROPERTY_WIFI),
            isHdAudio = d.hasProperty(Call.Details.PROPERTY_HIGH_DEF_AUDIO),
        )
    }

    /** Whether the call's SIM / account supports RTT (cached; Android 9+). */
    private fun rttSupported(telecom: TelecomManager?, handle: PhoneAccountHandle?): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || telecom == null || handle == null) return false
        return rttCapableAccounts.getOrPut(handle) {
            runCatching { telecom.getPhoneAccount(handle)?.hasCapabilities(PhoneAccount.CAPABILITY_RTT) == true }
                .getOrDefault(false)
        }
    }

    private fun Call.Details.contactDisplayNameCompat(): String? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) contactDisplayName?.takeIf { it.isNotBlank() } else null

    @Suppress("DEPRECATION")
    fun Call.stateCompat(): CallState {
        val s = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) details.state else state
        return when (s) {
            Call.STATE_NEW -> CallState.NEW
            Call.STATE_SELECT_PHONE_ACCOUNT -> CallState.SELECT_ACCOUNT
            Call.STATE_DIALING, Call.STATE_PULLING_CALL -> CallState.DIALING
            Call.STATE_CONNECTING -> CallState.CONNECTING
            Call.STATE_RINGING -> CallState.RINGING
            Call.STATE_ACTIVE -> CallState.ACTIVE
            Call.STATE_HOLDING -> CallState.HOLDING
            Call.STATE_DISCONNECTING -> CallState.DISCONNECTING
            Call.STATE_DISCONNECTED -> CallState.DISCONNECTED
            else -> CallState.UNKNOWN
        }
    }

    private fun Call.accountOptions(ctx: Context?, telecom: TelecomManager?): List<AccountOption> {
        val fromExtras = runCatching {
            @Suppress("DEPRECATION")
            details.intentExtras?.getParcelableArrayList<PhoneAccountHandle>(Call.AVAILABLE_PHONE_ACCOUNTS)
                ?: details.extras?.getParcelableArrayList<PhoneAccountHandle>(Call.AVAILABLE_PHONE_ACCOUNTS)
        }.getOrNull()
        val handles = fromExtras ?: runCatching {
            @Suppress("MissingPermission")
            telecom?.callCapablePhoneAccounts
        }.getOrNull().orEmpty()
        return handles.mapIndexed { i, h ->
            val account = runCatching { telecom?.getPhoneAccount(h) }.getOrNull()
            AccountOption(
                handle = h,
                label = account?.label?.toString() ?: "SIM ${i + 1}",
                description = account?.address?.schemeSpecificPart?.let { n -> ctx?.let { PhoneNumbers.format(it, n) } ?: n },
            )
        }
    }

    private fun find(id: String): Call? = rawCalls.firstOrNull { callIds[it] == id }
        ?: rawCalls.flatMap { it.children }.firstOrNull { callIds[it] == id }

    fun hasCall(id: String): Boolean = find(id) != null

    // ---- Actions -------------------------------------------------------------------------------

    fun answer(id: String, autoSpeaker: Boolean = false) {
        val call = find(id) ?: return
        if (autoSpeaker) pendingAutoSpeakerCallId = id
        call.answer(VideoProfile.STATE_AUDIO_ONLY)
        if (autoSpeaker && call.stateCompat() == CallState.ACTIVE) {
            maybeApplyPendingAutoSpeaker(id)
        }
    }

    fun reject(id: String, message: String? = null) {
        val call = find(id) ?: return
        if (message != null) call.reject(true, message) else call.reject(false, null)
    }

    fun hangup(id: String) {
        val call = find(id) ?: return
        if (call.stateCompat() == CallState.RINGING) call.reject(false, null) else call.disconnect()
    }

    fun toggleHold(id: String) {
        val call = find(id) ?: return
        if (call.stateCompat() == CallState.HOLDING) call.unhold() else call.hold()
    }

    fun merge(id: String) {
        val call = find(id) ?: return
        val conferenceable = call.conferenceableCalls.firstOrNull()
        if (conferenceable != null) call.conference(conferenceable) else call.mergeConference()
    }

    fun swap(id: String) {
        val call = find(id) ?: return
        if (call.details.can(Call.Details.CAPABILITY_SWAP_CONFERENCE)) {
            call.swapConference()
        } else {
            // Swap between an active and a held call: hold the active one, resume the other.
            val held = rawCalls.firstOrNull { it != call && it.stateCompat() == CallState.HOLDING }
            if (call.stateCompat() == CallState.ACTIVE && held != null) held.unhold() else call.unhold()
        }
    }

    /** Asks the other person to switch this call to RTT. */
    fun requestRtt(id: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) find(id)?.sendRttRequest()
    }

    fun respondToRtt(id: String, accept: Boolean) {
        val call = find(id) ?: return
        val requestId = rttRequests.remove(call) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) call.respondToRttRequest(requestId, accept)
        publish()
    }

    fun stopRtt(id: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) find(id)?.stopRtt()
    }

    fun separate(id: String) {
        find(id)?.splitFromConference()
    }

    fun selectAccount(id: String, handle: PhoneAccountHandle, setDefault: Boolean) {
        find(id)?.phoneAccountSelected(handle, setDefault)
    }

    fun playDtmf(id: String, digit: Char) {
        find(id)?.playDtmfTone(digit)
    }

    fun stopDtmf(id: String) {
        find(id)?.stopDtmfTone()
    }

    fun setMuted(muted: Boolean) {
        service?.setMuted(muted)
    }

    fun setRoute(route: Int) {
        service?.setAudioRoute(route)
    }

    fun toggleSpeaker() {
        val a = _audio.value
        setRoute(if (a.speakerOn) CallAudioState.ROUTE_WIRED_OR_EARPIECE else CallAudioState.ROUTE_SPEAKER)
    }

    /** Places a call through Telecom; falls back to ACTION_CALL intent. */
    fun placeCall(context: Context, number: String, account: PhoneAccountHandle? = null) {
        val uri = if (number == VOICEMAIL) Uri.fromParts("voicemail", "", null) else Uri.fromParts("tel", number, null)
        val telecom = context.getSystemService(TelecomManager::class.java)
        val extras = android.os.Bundle().apply {
            if (account != null) putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, account)
        }
        val placed = runCatching {
            @Suppress("MissingPermission")
            telecom.placeCall(uri, extras)
        }.isSuccess
        if (!placed) {
            runCatching {
                context.startActivity(
                    android.content.Intent(android.content.Intent.ACTION_CALL, uri)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }

    const val VOICEMAIL = "voicemail"
}
