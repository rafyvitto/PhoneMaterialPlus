package com.rafyvitto.phoneplus.recording

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import androidx.compose.runtime.Immutable
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** One saved call recording. */
@Immutable
data class Recording(
    val file: File,
    /** Number as dialled / received; empty for private numbers. */
    val number: String,
    val timestamp: Long,
    val durationMs: Long,
    val sizeBytes: Long,
)

/**
 * Call recordings live in the app's private storage (`files/recordings`), named
 * `yyyyMMdd_HHmmss_<number>.m4a`, so the list needs no database. Shared through FileProvider.
 */
object Recordings {
    private const val DIR = "recordings"
    private const val PRIVATE = "private"

    private val _changes = MutableStateFlow(0)
    /** Bumped whenever a recording is added or deleted. */
    val changes: StateFlow<Int> = _changes.asStateFlow()

    fun dir(context: Context): File = File(context.filesDir, DIR).apply { mkdirs() }

    /** File name for a new recording. Pure, for unit tests. */
    fun fileName(number: String, timeMillis: Long): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(timeMillis))
        val cleaned = number.filter { it.isDigit() || it == '+' }.take(32).ifEmpty { PRIVATE }
        return "${stamp}_$cleaned.m4a"
    }

    /** Parses [fileName]'s output back into (number, timestamp); null for other files. */
    fun parse(name: String): Pair<String, Long>? {
        val match = Regex("""^(\d{8}_\d{6})_([+\d]+|$PRIVATE)\.m4a$""").matchEntire(name) ?: return null
        val time = runCatching { SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).parse(match.groupValues[1])?.time }
            .getOrNull() ?: return null
        val number = match.groupValues[2].takeUnless { it == PRIVATE }.orEmpty()
        return number to time
    }

    fun newFile(context: Context, number: String): File = File(dir(context), fileName(number, System.currentTimeMillis()))

    /** "850 KB" / "2.4 MB". Pure, for unit tests. */
    fun formatSize(bytes: Long): String =
        if (bytes >= 1_000_000) String.format(Locale.US, "%.1f MB", bytes / 1_000_000.0) else "${(bytes / 1000).coerceAtLeast(1)} KB"

    fun notifyChanged() {
        _changes.value++
    }

    suspend fun list(context: Context): List<Recording> = withContext(Dispatchers.IO) {
        dir(context).listFiles().orEmpty()
            .mapNotNull { file ->
                val (number, time) = parse(file.name) ?: return@mapNotNull null
                Recording(file, number, time, duration(file), file.length())
            }
            .sortedByDescending { it.timestamp }
    }

    fun delete(recording: Recording) {
        recording.file.delete()
        notifyChanged()
    }

    fun shareIntent(context: Context, recording: Recording): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", recording.file)
        return Intent.createChooser(
            Intent(Intent.ACTION_SEND)
                .setType("audio/mp4")
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
            "Share recording",
        )
    }

    private fun duration(file: File): Long {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(file.path)
            r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { r.release() }
        }
    }
}
