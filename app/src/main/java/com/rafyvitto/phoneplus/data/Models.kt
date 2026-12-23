package com.rafyvitto.phoneplus.data

import androidx.compose.runtime.Immutable

@Immutable
data class PhoneEntry(
    val number: String,
    val normalized: String,
    val typeLabel: String,
    val isPrimary: Boolean,
)

@Immutable
data class Contact(
    val id: Long,
    val lookupKey: String,
    val name: String,
    val photoUri: String?,
    val thumbnailUri: String?,
    val starred: Boolean,
    val numbers: List<PhoneEntry>,
    val sortKey: String,
) {
    val primaryNumber: PhoneEntry? get() = numbers.firstOrNull { it.isPrimary } ?: numbers.firstOrNull()
    val initial: Char get() = name.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar() ?: '#'
}

enum class CallType { INCOMING, OUTGOING, MISSED, REJECTED, BLOCKED, VOICEMAIL, UNKNOWN }

@Immutable
data class CallLogEntry(
    val id: Long,
    val number: String,
    val cachedName: String?,
    val numberLabel: String?,
    val photoUri: String?,
    val type: CallType,
    val date: Long,
    val durationSec: Long,
    val geocodedLocation: String?,
    val isVideo: Boolean,
    val isNew: Boolean,
    val accountLabel: String?,
)

/** Consecutive call log entries for the same number, displayed as one row with a count. */
@Immutable
data class RecentGroup(
    val key: String,
    val number: String,
    val displayName: String,
    val isContact: Boolean,
    val contactId: Long?,
    val photoUri: String?,
    val label: String?,
    val calls: List<CallLogEntry>,
) {
    val latest: CallLogEntry get() = calls.first()
    val ids: List<Long> get() = calls.map { it.id }
}

@Immutable
data class BlockedNumber(val id: Long, val number: String)

/** Result of a reverse lookup for an incoming / active call number. */
@Immutable
data class ContactMatch(
    val contactId: Long,
    val lookupKey: String?,
    val name: String,
    val photoUri: String?,
    val label: String?,
)
