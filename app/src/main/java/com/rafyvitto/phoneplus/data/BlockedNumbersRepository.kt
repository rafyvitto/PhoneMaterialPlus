package com.rafyvitto.phoneplus.data

import android.content.ContentValues
import android.content.Context
import android.provider.BlockedNumberContract
import android.provider.BlockedNumberContract.BlockedNumbers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/** System blocked-numbers list; only readable/writable while PhoneMaterial+ is the default dialer. */
class BlockedNumbersRepository(private val context: Context) {

    private val resolver = context.contentResolver

    fun canBlock(): Boolean = runCatching { BlockedNumberContract.canCurrentUserBlockNumbers(context) }.getOrDefault(false)

    fun blocked(): Flow<List<BlockedNumber>> =
        resolver.observeQuery(BlockedNumbers.CONTENT_URI, emptyList()) {
            val list = ArrayList<BlockedNumber>()
            resolver.query(
                BlockedNumbers.CONTENT_URI,
                arrayOf(BlockedNumbers.COLUMN_ID, BlockedNumbers.COLUMN_ORIGINAL_NUMBER),
                null,
                null,
                null,
            )?.use { c ->
                while (c.moveToNext()) list += BlockedNumber(c.getLong(0), c.getString(1) ?: "")
            }
            list
        }

    suspend fun isBlocked(number: String): Boolean = withContext(Dispatchers.IO) {
        runCatching { BlockedNumberContract.isBlocked(context, number) }.getOrDefault(false)
    }

    suspend fun block(number: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val values = ContentValues().apply { put(BlockedNumbers.COLUMN_ORIGINAL_NUMBER, number) }
            resolver.insert(BlockedNumbers.CONTENT_URI, values) != null
        }.getOrDefault(false)
    }

    suspend fun unblock(number: String): Boolean = withContext(Dispatchers.IO) {
        runCatching { BlockedNumberContract.unblock(context, number) > 0 }.getOrDefault(false)
    }
}
