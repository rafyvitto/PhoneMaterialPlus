package com.rafyvitto.phoneplus.data

/** Which calls start recording on their own when they connect. */
enum class AutoRecord(val key: String, val label: String) {
    OFF("off", "Off"),
    ALL("all", "All calls"),
    UNKNOWN("unknown", "Not in contacts");

    /** Whether a call that just connected should start recording automatically. */
    fun applies(inContacts: Boolean): Boolean = when (this) {
        OFF -> false
        ALL -> true
        UNKNOWN -> !inContacts
    }

    companion object {
        fun fromKey(key: String?): AutoRecord = entries.firstOrNull { it.key == key } ?: OFF
    }
}
