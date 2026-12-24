package com.rafyvitto.phoneplus.data

import android.content.ContentValues
import android.content.Context
import android.provider.CallLog
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.content.ComponentName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class CallLogRepository(private val context: Context) {

    private val resolver = context.contentResolver
    private val accountLabels = HashMap<String, String?>()

    fun calls(limit: Int = 600): Flow<List<CallLogEntry>> =
        resolver.observeQuery(CallLog.Calls.CONTENT_URI, emptyList()) { query(limit) }

    private fun query(limit: Int): List<CallLogEntry> {
        val list = ArrayList<CallLogEntry>()
        val projection = arrayOf(
            CallLog.Calls._ID,
            CallLog.Calls.NUMBER,
            CallLog.Calls.CACHED_NAME,
            CallLog.Calls.CACHED_NUMBER_TYPE,
            CallLog.Calls.CACHED_NUMBER_LABEL,
            CallLog.Calls.CACHED_PHOTO_URI,
            CallLog.Calls.TYPE,
            CallLog.Calls.DATE,
            CallLog.Calls.DURATION,
            CallLog.Calls.GEOCODED_LOCATION,
            CallLog.Calls.FEATURES,
            CallLog.Calls.NEW,
            CallLog.Calls.PHONE_ACCOUNT_COMPONENT_NAME,
            CallLog.Calls.PHONE_ACCOUNT_ID,
        )
        val uri = CallLog.Calls.CONTENT_URI.buildUpon()
            .appendQueryParameter(CallLog.Calls.LIMIT_PARAM_KEY, limit.toString())
            .build()
        resolver.query(uri, projection, null, null, "${CallLog.Calls.DATE} DESC")?.use { c ->
            while (c.moveToNext()) {
                val numberType = c.getInt(3)
                val customLabel = c.getString(4)
                val label = if (c.getString(2).isNullOrBlank()) {
                    null
                } else {
                    android.provider.ContactsContract.CommonDataKinds.Phone
                        .getTypeLabel(context.resources, numberType, customLabel).toString()
                }
                list += CallLogEntry(
                    id = c.getLong(0),
                    number = c.getString(1) ?: "",
                    cachedName = c.getString(2)?.takeIf { it.isNotBlank() },
                    numberLabel = label,
                    photoUri = c.getString(5),
                    type = mapType(c.getInt(6)),
                    date = c.getLong(7),
                    durationSec = c.getLong(8),
                    geocodedLocation = c.getString(9)?.takeIf { it.isNotBlank() },
                    isVideo = (c.getInt(10) and CallLog.Calls.FEATURES_VIDEO) != 0,
                    isNew = c.getInt(11) != 0,
                    accountLabel = accountLabel(c.getString(12), c.getString(13)),
                )
            }
        }
        return list
    }

    private fun accountLabel(component: String?, id: String?): String? {
        if (component.isNullOrBlank() || id.isNullOrBlank()) return null
        val key = "$component/$id"
        return accountLabels.getOrPut(key) {
            runCatching {
                val telecom = context.getSystemService(TelecomManager::class.java)
                val handle = PhoneAccountHandle(ComponentName.unflattenFromString(component)!!, id)
                // Only label accounts when the device has more than one SIM.
                @Suppress("MissingPermission")
                if (telecom.callCapablePhoneAccounts.size > 1) telecom.getPhoneAccount(handle)?.label?.toString() else null
            }.getOrNull()
        }
    }

    private fun mapType(type: Int): CallType = when (type) {
        CallLog.Calls.INCOMING_TYPE, CallLog.Calls.ANSWERED_EXTERNALLY_TYPE -> CallType.INCOMING
        CallLog.Calls.OUTGOING_TYPE -> CallType.OUTGOING
        CallLog.Calls.MISSED_TYPE -> CallType.MISSED
        CallLog.Calls.REJECTED_TYPE -> CallType.REJECTED
        CallLog.Calls.BLOCKED_TYPE -> CallType.BLOCKED
        CallLog.Calls.VOICEMAIL_TYPE -> CallType.VOICEMAIL
        else -> CallType.UNKNOWN
    }

    suspend fun delete(ids: Collection<Long>) = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext
        runCatching {
            resolver.delete(
                CallLog.Calls.CONTENT_URI,
                "${CallLog.Calls._ID} IN (${ids.joinToString(",")})",
                null,
            )
        }
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        runCatching { resolver.delete(CallLog.Calls.CONTENT_URI, null, null) }
    }

    /** Marks missed calls as seen and dismisses the missed-call notification (ours and Telecom's). */
    suspend fun markMissedAsRead() = withContext(Dispatchers.IO) {
        com.rafyvitto.phoneplus.telecom.MissedCallNotifier.cancel(context)
        runCatching {
            val values = ContentValues().apply {
                put(CallLog.Calls.NEW, 0)
                put(CallLog.Calls.IS_READ, 1)
            }
            resolver.update(
                CallLog.Calls.CONTENT_URI,
                values,
                "${CallLog.Calls.TYPE} = ? AND ${CallLog.Calls.NEW} = 1",
                arrayOf(CallLog.Calls.MISSED_TYPE.toString()),
            )
        }
        runCatching {
            @Suppress("MissingPermission")
            context.getSystemService(TelecomManager::class.java)?.cancelMissedCallsNotification()
        }
    }
}
