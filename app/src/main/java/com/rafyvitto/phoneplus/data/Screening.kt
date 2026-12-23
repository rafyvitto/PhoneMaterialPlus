package com.rafyvitto.phoneplus.data

import java.util.concurrent.ConcurrentHashMap

/** What to do with an incoming call that matches a screening rule. Ordered weakest to strongest. */
enum class ScreenAction(val key: String, val label: String) {
    RING("ring", "Ring"),
    SILENCE("silence", "Silence"),
    DECLINE("decline", "Decline"),
    ;

    companion object {
        fun fromKey(key: String?): ScreenAction = entries.firstOrNull { it.key == key } ?: RING
    }
}

/** User choices for spam filtering and unknown-caller screening. Everything rings by default. */
data class ScreeningSettings(
    /** Not in contacts and not called in the last [RECENT_DAYS] days. */
    val unknown: ScreenAction = ScreenAction.RING,
    /** Failed the carrier's caller-ID verification (STIR/SHAKEN, Android 11+). */
    val spoofed: ScreenAction = ScreenAction.RING,
    /** Private, hidden or unavailable caller ID. */
    val privateNumbers: ScreenAction = ScreenAction.RING,
    /** Calls whose number starts with one of these are declined. */
    val blockedPrefixes: List<String> = emptyList(),
) {
    val active: Boolean
        get() = unknown != ScreenAction.RING || spoofed != ScreenAction.RING ||
            privateNumbers != ScreenAction.RING || blockedPrefixes.isNotEmpty()

    companion object {
        const val RECENT_DAYS = 30
    }
}

enum class ScreenReason(val label: String) {
    BLOCKED_PREFIX("Blocked prefix"),
    PRIVATE("Private number"),
    SPOOFED("Possible spoofed number"),
    UNKNOWN("Unknown caller"),
}

/** What the screening service found out about a call. Null = couldn't check (missing permission). */
data class ScreenFacts(
    val isPrivate: Boolean = false,
    val inContacts: Boolean? = null,
    val calledRecently: Boolean? = null,
    val verificationFailed: Boolean = false,
    val matchedPrefix: String? = null,
    val isEmergency: Boolean = false,
)

data class ScreenVerdict(val action: ScreenAction, val reasons: List<ScreenReason>) {
    /**
     * Warning shown on the incoming call UI and notification: always for a likely spoofed number,
     * and for silenced calls so it's clear why the phone didn't ring.
     */
    val warning: String?
        get() = when {
            ScreenReason.SPOOFED in reasons -> ScreenReason.SPOOFED.label
            action == ScreenAction.SILENCE && reasons.isNotEmpty() -> "Silenced · ${reasons.first().label}"
            else -> null
        }

    companion object {
        val RING = ScreenVerdict(ScreenAction.RING, emptyList())
    }
}

/** Pure screening decisions, JVM unit-testable. */
object SpamRules {

    fun decide(facts: ScreenFacts, settings: ScreeningSettings): ScreenVerdict {
        // Never get in the way of emergency services calling back.
        if (facts.isEmergency) return ScreenVerdict.RING
        // Contacts always ring; a failed verification is still flagged so a faked contact number shows a warning.
        if (facts.inContacts == true) {
            return ScreenVerdict(ScreenAction.RING, if (facts.verificationFailed) listOf(ScreenReason.SPOOFED) else emptyList())
        }
        val hits = buildList {
            if (facts.matchedPrefix != null) add(ScreenReason.BLOCKED_PREFIX to ScreenAction.DECLINE)
            if (facts.isPrivate) add(ScreenReason.PRIVATE to settings.privateNumbers)
            if (facts.verificationFailed) add(ScreenReason.SPOOFED to settings.spoofed)
            // Only when both lookups worked: without contacts access everyone would look unknown.
            if (!facts.isPrivate && facts.inContacts == false && facts.calledRecently == false) {
                add(ScreenReason.UNKNOWN to settings.unknown)
            }
        }
        val action = hits.maxOfOrNull { it.second } ?: ScreenAction.RING
        // Strongest rule first, so the label explains the action that was taken.
        val reasons = hits.sortedByDescending { it.second }.map { it.first }
        return ScreenVerdict(action, reasons)
    }

    /** Cleans a typed prefix to "+digits" or "digits"; null if it has fewer than 2 digits. */
    fun normalizePrefix(input: String): String? {
        val trimmed = input.trim()
        val digits = trimmed.filter { it.isDigit() }
        if (digits.length < 2) return null
        return if (trimmed.startsWith("+")) "+$digits" else digits
    }

    /**
     * True if the caller matches [prefix]. A "+" prefix is compared with the international (E.164)
     * form, anything else with the number as dialled/received (digits only).
     */
    fun matchesPrefix(e164: String, digits: String, prefix: String): Boolean {
        val p = normalizePrefix(prefix) ?: return false
        return if (p.startsWith("+")) e164.startsWith(p) else digits.trimStart('+').startsWith(p)
    }
}

/**
 * Hand-off from the screening service to the call UI (same process): what was decided for a number
 * in the last minute, so a silenced call isn't shown full screen and warnings reach the UI.
 */
object ScreeningVerdicts {
    private const val TTL_MS = 60_000L
    private val verdicts = ConcurrentHashMap<String, Pair<ScreenVerdict, Long>>()

    private fun key(number: String?): String = number.orEmpty().filter { it.isDigit() || it == '+' }

    fun put(number: String?, verdict: ScreenVerdict, now: Long = System.currentTimeMillis()) {
        verdicts.entries.removeIf { now - it.value.second > TTL_MS }
        verdicts[key(number)] = verdict to now
    }

    fun get(number: String?, now: Long = System.currentTimeMillis()): ScreenVerdict? {
        val entry = verdicts[key(number)] ?: return null
        return entry.first.takeIf { now - entry.second <= TTL_MS }
    }
}
