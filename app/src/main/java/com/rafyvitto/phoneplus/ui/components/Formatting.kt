package com.rafyvitto.phoneplus.ui.components

import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Voicemail
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.rafyvitto.phoneplus.data.CallType
import java.util.Calendar
import java.util.Date
import java.util.Locale

fun CallType.icon(): ImageVector = when (this) {
    CallType.INCOMING -> Icons.AutoMirrored.Filled.CallReceived
    CallType.OUTGOING -> Icons.AutoMirrored.Filled.CallMade
    CallType.MISSED -> Icons.AutoMirrored.Filled.CallMissed
    CallType.REJECTED -> Icons.Filled.CallEnd
    CallType.BLOCKED -> Icons.Filled.Block
    CallType.VOICEMAIL -> Icons.Filled.Voicemail
    CallType.UNKNOWN -> Icons.AutoMirrored.Filled.CallReceived
}

fun CallType.label(): String = when (this) {
    CallType.INCOMING -> "Incoming call"
    CallType.OUTGOING -> "Outgoing call"
    CallType.MISSED -> "Missed call"
    CallType.REJECTED -> "Declined call"
    CallType.BLOCKED -> "Blocked call"
    CallType.VOICEMAIL -> "Voicemail"
    CallType.UNKNOWN -> "Call"
}

@Composable
fun CallType.tint(): Color = when (this) {
    CallType.MISSED, CallType.REJECTED, CallType.BLOCKED -> MaterialTheme.colorScheme.error
    CallType.OUTGOING -> MaterialTheme.colorScheme.primary
    else -> MaterialTheme.colorScheme.tertiary
}

fun formatDuration(seconds: Long): String {
    if (seconds <= 0) return "0 sec"
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return buildString {
        if (h > 0) append("$h hr ")
        if (m > 0) append("$m min ")
        if (h == 0L) append("$s sec")
    }.trim()
}

/** Call timer text such as 04:12 or 1:02:33. */
fun formatTimer(elapsedMs: Long): String {
    val total = (elapsedMs / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s) else String.format(Locale.ROOT, "%02d:%02d", m, s)
}

fun formatShortTime(context: android.content.Context, date: Long): String {
    val now = System.currentTimeMillis()
    return when {
        now - date < DateUtils.MINUTE_IN_MILLIS -> "Just now"
        now - date < DateUtils.HOUR_IN_MILLIS -> "${(now - date) / DateUtils.MINUTE_IN_MILLIS} min ago"
        DateUtils.isToday(date) -> DateFormat.getTimeFormat(context).format(Date(date))
        isYesterday(date) -> "Yesterday"
        now - date < 6 * DateUtils.DAY_IN_MILLIS ->
            DateUtils.formatDateTime(context, date, DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_ABBREV_WEEKDAY)
        else -> DateUtils.formatDateTime(context, date, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH)
    }
}

fun formatFullDateTime(context: android.content.Context, date: Long): String =
    DateUtils.formatDateTime(
        context,
        date,
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_ABBREV_ALL,
    )

fun isYesterday(date: Long): Boolean = DateUtils.isToday(date + DateUtils.DAY_IN_MILLIS)

enum class DateBucket(val label: String) { TODAY("Today"), YESTERDAY("Yesterday"), WEEK("This week"), OLDER("Older") }

fun dateBucket(date: Long): DateBucket {
    if (DateUtils.isToday(date)) return DateBucket.TODAY
    if (isYesterday(date)) return DateBucket.YESTERDAY
    val weekAgo = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, -7)
    }.timeInMillis
    return if (date >= weekAgo) DateBucket.WEEK else DateBucket.OLDER
}
