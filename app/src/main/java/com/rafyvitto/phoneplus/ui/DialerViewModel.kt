package com.rafyvitto.phoneplus.ui

import android.app.Application
import android.app.role.RoleManager
import android.os.Build
import android.telecom.TelecomManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rafyvitto.phoneplus.appContainer
import com.rafyvitto.phoneplus.data.AppSettings
import com.rafyvitto.phoneplus.data.CallLogEntry
import com.rafyvitto.phoneplus.data.CallType
import com.rafyvitto.phoneplus.data.Contact
import com.rafyvitto.phoneplus.data.PhoneNumbers
import com.rafyvitto.phoneplus.data.RecentGroup
import com.rafyvitto.phoneplus.telecom.CallManager
import com.rafyvitto.phoneplus.ui.components.dateBucket
import com.rafyvitto.phoneplus.ui.theme.AccentColorOption
import com.rafyvitto.phoneplus.ui.theme.ColorStyleOption
import com.rafyvitto.phoneplus.ui.theme.DarkThemeOption
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

/** Destinations of the in-app back stack. */
sealed interface Route {
    data object Home : Route
    data object Search : Route
    data class ContactDetail(val contactId: Long) : Route
    data class CallHistory(val number: String) : Route
    data object Settings : Route
    data object BlockedNumbers : Route
    data object QuickResponses : Route
    data object SpamScreening : Route
    data object About : Route
    data object Credits : Route
    data object CallRecording : Route
    data object CoverScreen : Route
}

enum class HomeTab { FAVORITES, RECENTS, CONTACTS, VOICEMAIL }

enum class RecentsFilter { ALL, MISSED, CONTACTS }

data class SearchResult(val contact: Contact?, val number: String, val label: String?)

@OptIn(ExperimentalCoroutinesApi::class)
class DialerViewModel(app: Application) : AndroidViewModel(app) {

    private val container = app.appContainer
    private val refresh = MutableStateFlow(0)

    // ---- Navigation state (kept here so it survives configuration changes) ----------------------
    val backStack = mutableStateListOf<Route>(Route.Home)
    var tab by mutableStateOf(HomeTab.FAVORITES)
    var dialpadOpen by mutableStateOf(false)
    var dialNumber by mutableStateOf("")
    var recentsFilter by mutableStateOf(RecentsFilter.ALL)

    fun navigate(route: Route) {
        backStack.add(route)
    }

    /**
     * True on wide windows (unfolded foldables, tablets) where Home shows a list pane with a
     * detail pane beside it. Set by the UI from the current window size.
     */
    var twoPane by mutableStateOf(false)

    /**
     * Opens a contact or call history. In two-pane mode it replaces whatever is in the detail
     * pane (and closes the dialpad there); on phones it pushes a new screen as before.
     */
    fun openDetail(route: Route) {
        if (!twoPane) {
            navigate(route)
            return
        }
        dialpadOpen = false
        backStack.retainAll { it == Route.Home }
        if (backStack.isEmpty()) backStack.add(Route.Home)
        backStack.add(route)
    }

    /** Opens the dialpad; in two-pane mode this also clears the detail pane so the dialpad shows there. */
    fun showDialpad() {
        if (twoPane) openDialpad() else dialpadOpen = true
    }

    fun back(): Boolean {
        if (dialpadOpen && backStack.last() == Route.Home) {
            dialpadOpen = false
            return true
        }
        if (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
            return true
        }
        return false
    }

    /** Back to the home screen on the Voicemail tab (notification tap, Settings row). */
    fun openVoicemail() {
        backStack.retainAll { it == Route.Home }
        if (backStack.isEmpty()) backStack.add(Route.Home)
        dialpadOpen = false
        tab = HomeTab.VOICEMAIL
    }

    fun openDialpad(number: String = "") {
        backStack.retainAll { it == Route.Home }
        if (backStack.isEmpty()) backStack.add(Route.Home)
        if (number.isNotEmpty()) dialNumber = number
        dialpadOpen = true
    }

    // ---- Data ---------------------------------------------------------------------------------
    val settings: StateFlow<AppSettings> = container.settings.current.filterNotNull()
        .stateIn(viewModelScope, SharingStarted.Eagerly, container.settings.current.value ?: AppSettings())

    val contacts: StateFlow<List<Contact>> =
        combine(refresh, settings.map { it.sortByLastName }.distinctUntilChanged()) { _, sort -> sort }
            .flatMapLatest { container.contacts.contacts(it) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val callLog: StateFlow<List<CallLogEntry>> = refresh
        .flatMapLatest { container.callLog.calls() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Voicemail waiting status reported by Android (see VoicemailNotificationReceiver). */
    val voicemail: StateFlow<com.rafyvitto.phoneplus.data.VoicemailState> =
        com.rafyvitto.phoneplus.data.VoicemailStore.state(app)

    /** Calls voicemail on the given SIM (account key from the voicemail status), or the default SIM. */
    fun callVoicemail(accountKey: String? = null) {
        CallManager.placeCall(
            getApplication(),
            CallManager.VOICEMAIL,
            com.rafyvitto.phoneplus.data.VoicemailAccounts.handle(accountKey),
        )
    }

    val blocked = refresh
        .flatMapLatest { container.blocked.blocked() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val numberIndex: StateFlow<Map<String, Contact>> = contacts
        .map { list ->
            buildMap {
                list.forEach { c -> c.numbers.forEach { n -> put(numberKey(n.number), c) } }
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val recents: StateFlow<List<RecentGroup>> = combine(callLog, numberIndex) { log, index -> group(log, index) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favorites: StateFlow<List<Contact>> = contacts
        .map { list -> list.filter { it.starred } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Most-called non-favorite contacts over the last 30 days ("Frequents"). */
    val frequents: StateFlow<List<Contact>> = combine(callLog, numberIndex) { log, index ->
        val since = System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000
        log.asSequence()
            .filter { it.date >= since && it.type != CallType.BLOCKED }
            .mapNotNull { index[numberKey(it.number)] }
            .filter { !it.starred }
            .groupingBy { it.id }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(8)
            .mapNotNull { e -> index.values.firstOrNull { it.id == e.key } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val unreadMissed: StateFlow<Int> = callLog
        .map { log -> log.count { it.type == CallType.MISSED && it.isNew } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val _isDefaultDialer = MutableStateFlow(checkDefaultDialer())
    val isDefaultDialer: StateFlow<Boolean> = _isDefaultDialer

    fun onPermissionsChanged() {
        refresh.value++
        _isDefaultDialer.value = checkDefaultDialer()
    }

    private fun checkDefaultDialer(): Boolean {
        val ctx = getApplication<Application>()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ctx.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_DIALER) == true
        } else {
            ctx.getSystemService(TelecomManager::class.java)?.defaultDialerPackage == ctx.packageName
        }
    }

    private fun numberKey(number: String): String {
        val digits = number.filter { it.isDigit() }
        return if (digits.length > 9) digits.takeLast(9) else digits
    }

    fun contactForNumber(number: String): Contact? = numberIndex.value[numberKey(number)]

    private fun group(log: List<CallLogEntry>, index: Map<String, Contact>): List<RecentGroup> {
        val ctx = getApplication<Application>()
        val groups = ArrayList<RecentGroup>()
        var current = ArrayList<CallLogEntry>()
        fun flush() {
            if (current.isEmpty()) return
            val first = current.first()
            val contact = index[numberKey(first.number)]
            groups += RecentGroup(
                key = "${first.id}",
                number = first.number,
                displayName = contact?.name ?: first.cachedName ?: PhoneNumbers.format(ctx, first.number).ifBlank { "Private number" },
                isContact = contact != null || first.cachedName != null,
                contactId = contact?.id,
                photoUri = contact?.thumbnailUri ?: first.photoUri,
                label = contact?.numbers?.firstOrNull { numberKey(it.number) == numberKey(first.number) }?.typeLabel
                    ?: first.numberLabel
                    ?: first.geocodedLocation,
                calls = current,
            )
            current = ArrayList()
        }
        for (entry in log) {
            val prev = current.lastOrNull()
            val sameGroup = prev != null &&
                numberKey(prev.number) == numberKey(entry.number) &&
                dateBucket(prev.date) == dateBucket(entry.date) &&
                (prev.type == CallType.MISSED) == (entry.type == CallType.MISSED)
            if (!sameGroup) flush()
            current += entry
        }
        flush()
        return groups
    }

    fun callsForNumber(number: String): List<CallLogEntry> =
        callLog.value.filter { numberKey(it.number) == numberKey(number) }

    // ---- Search (name, number and T9) -----------------------------------------------------------
    fun search(query: String, t9: Boolean = false): List<SearchResult> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        val digits = q.filter { it.isDigit() }
        val lower = q.lowercase(Locale.getDefault())
        val results = ArrayList<Pair<Int, SearchResult>>()
        for (c in contacts.value) {
            val name = c.name.lowercase(Locale.getDefault())
            var score = when {
                !t9 && name.startsWith(lower) -> 0
                !t9 && name.split(' ').any { it.startsWith(lower) } -> 1
                !t9 && name.contains(lower) -> 3
                t9 && digits.isNotEmpty() && PhoneNumbers.toT9(name).split(' ').any { it.startsWith(digits) } -> 1
                t9 && digits.length >= 2 && PhoneNumbers.toT9(name).replace(" ", "").startsWith(digits) -> 2
                else -> -1
            }
            val matchedNumber = if (digits.length >= 2) c.numbers.firstOrNull { it.number.filter(Char::isDigit).contains(digits) } else null
            if (score < 0 && matchedNumber != null) score = 4
            if (score >= 0) {
                val n = matchedNumber ?: c.primaryNumber
                results += score to SearchResult(c, n?.number ?: "", n?.typeLabel)
            }
        }
        return results.sortedWith(compareBy({ it.first }, { it.second.contact?.name })).map { it.second }.take(50)
    }

    // ---- Actions ------------------------------------------------------------------------------
    fun call(number: String) {
        if (number.isBlank()) return
        CallManager.placeCall(getApplication(), number)
        dialpadOpen = false
        dialNumber = ""
    }

    fun toggleStar(contact: Contact) = viewModelScope.launch {
        container.contacts.setStarred(contact.id, !contact.starred)
    }

    fun deleteCalls(ids: Collection<Long>) = viewModelScope.launch { container.callLog.delete(ids) }

    fun clearCallLog() = viewModelScope.launch { container.callLog.clearAll() }

    fun markMissedRead() = viewModelScope.launch { container.callLog.markMissedAsRead() }

    fun canBlock(): Boolean = container.blocked.canBlock()

    fun block(number: String) = viewModelScope.launch { container.blocked.block(number) }

    fun unblock(number: String) = viewModelScope.launch { container.blocked.unblock(number) }

    fun isBlocked(number: String): Boolean = blocked.value.any { PhoneNumbers.same(it.number, number) }

    fun setDarkTheme(o: DarkThemeOption) = viewModelScope.launch { container.settings.setDarkTheme(o) }
    fun setAccent(o: AccentColorOption) = viewModelScope.launch { container.settings.setAccent(o) }
    fun setColorStyle(o: ColorStyleOption) = viewModelScope.launch { container.settings.setColorStyle(o) }
    fun setSquareBars(v: Boolean) = viewModelScope.launch { container.settings.setSquareBars(v) }
    fun setOneUiNavBar(v: Boolean) = viewModelScope.launch { container.settings.setOneUiNavBar(v) }
    fun setCoverAnswerStyle(style: com.rafyvitto.phoneplus.data.CoverAnswerStyle) =
        viewModelScope.launch { container.settings.setCoverAnswerStyle(style) }
    fun setDesignSystem(o: com.rafyvitto.phoneplus.ui.theme.DesignSystem) = viewModelScope.launch { container.settings.setDesignSystem(o) }
    fun setHueBackground(v: Boolean) = viewModelScope.launch { container.settings.setHueBackground(v) }
    fun setAuroraRimGlow(v: Float) = viewModelScope.launch { container.settings.setAuroraRimGlow(v) }
    fun setScallopedBadges(v: Boolean) = viewModelScope.launch { container.settings.setScallopedBadges(v) }
    fun setCrimsonAccent(p: com.rafyvitto.phoneplus.ui.theme.RedCrimsonAccentPreset) =
        viewModelScope.launch { container.settings.setCrimsonAccent(p) }
    fun setCrimsonSurfaceMode(m: com.rafyvitto.phoneplus.ui.theme.RedCrimsonSurfaceMode) =
        viewModelScope.launch { container.settings.setCrimsonSurfaceMode(m) }
    fun setCrimsonPulseGlow(v: Float) = viewModelScope.launch { container.settings.setCrimsonPulseGlow(v) }
    fun setCallRecording(v: Boolean) = viewModelScope.launch { container.settings.setCallRecording(v) }
    fun setAutoRecord(v: com.rafyvitto.phoneplus.data.AutoRecord) = viewModelScope.launch { container.settings.setAutoRecord(v) }
    fun setSortByLastName(v: Boolean) = viewModelScope.launch { container.settings.setSortByLastName(v) }
    fun setDialpadTones(v: Boolean) = viewModelScope.launch { container.settings.setDialpadTones(v) }
    fun setDialpadHaptics(v: Boolean) = viewModelScope.launch { container.settings.setDialpadHaptics(v) }
    fun setShowCallerLocation(v: Boolean) = viewModelScope.launch { container.settings.setShowCallerLocation(v) }
    fun setGrayscaleCallerPhoto(v: Boolean) = viewModelScope.launch { container.settings.setGrayscaleCallerPhoto(v) }
    fun setQuickResponses(v: List<String>) = viewModelScope.launch { container.settings.setQuickResponses(v) }
    fun setScreenUnknown(a: com.rafyvitto.phoneplus.data.ScreenAction) = viewModelScope.launch { container.settings.setScreenUnknown(a) }
    fun setScreenSpoofed(a: com.rafyvitto.phoneplus.data.ScreenAction) = viewModelScope.launch { container.settings.setScreenSpoofed(a) }
    fun setScreenPrivate(a: com.rafyvitto.phoneplus.data.ScreenAction) = viewModelScope.launch { container.settings.setScreenPrivate(a) }
    fun setBlockedPrefixes(v: List<String>) = viewModelScope.launch { container.settings.setBlockedPrefixes(v) }
    fun setNearbyPlaces(v: Boolean) = viewModelScope.launch { container.settings.setNearbyPlaces(v) }
    fun setOnboardingCompleted(v: Boolean) = viewModelScope.launch { container.settings.setOnboardingCompleted(v) }

    /** OpenStreetMap nearby-places search (opt-in; see [com.rafyvitto.phoneplus.data.NearbyPlacesRepository]). */
    suspend fun searchNearby(query: String) = container.places.search(query)
    fun hasLocationPermission(): Boolean = container.places.hasLocationPermission()
}
