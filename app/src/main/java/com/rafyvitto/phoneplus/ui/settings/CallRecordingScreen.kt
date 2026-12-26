package com.rafyvitto.phoneplus.ui.settings

import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.automirrored.outlined.PhoneCallback
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafyvitto.phoneplus.appContainer
import com.rafyvitto.phoneplus.data.AutoRecord
import com.rafyvitto.phoneplus.data.PhoneNumbers
import com.rafyvitto.phoneplus.recording.CallRecorder
import com.rafyvitto.phoneplus.recording.RecorderStatus
import com.rafyvitto.phoneplus.recording.Recording
import com.rafyvitto.phoneplus.recording.Recordings
import com.rafyvitto.phoneplus.ui.DialerViewModel
import com.rafyvitto.phoneplus.ui.components.PageScaffold
import com.rafyvitto.phoneplus.ui.components.SectionHeader
import com.rafyvitto.phoneplus.ui.components.formatFullDateTime
import com.rafyvitto.phoneplus.ui.components.formatTimer
import com.rafyvitto.phoneplus.ui.theme.ExpressiveButtonGroupItem
import com.rafyvitto.phoneplus.ui.theme.ExpressiveButtonVariant
import com.rafyvitto.phoneplus.ui.theme.ExpressiveConnectedButtonGroup
import com.rafyvitto.phoneplus.ui.theme.ExpressiveIconLabelButton
import com.rafyvitto.phoneplus.ui.theme.ExpressiveSegmentedColumn
import com.rafyvitto.phoneplus.ui.theme.ExpressiveSegmentedRow
import com.rafyvitto.phoneplus.ui.theme.ExpressiveSwitch
import com.rafyvitto.phoneplus.ui.theme.popupDialogColor

private const val SHIZUKU_NEXT_RELEASES = "https://github.com/rushiranpise/Shizuku-Next/releases"

@Composable
fun CallRecordingScreen(vm: DialerViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val status by CallRecorder.status.collectAsStateWithLifecycle()
    val changes by Recordings.changes.collectAsStateWithLifecycle()
    var askConsent by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Recording?>(null) }

    LifecycleResumeEffect(Unit) {
        CallRecorder.refresh()
        onPauseOrDispose { }
    }
    val recordings by produceState(emptyList<Recording>(), changes) { value = Recordings.list(context) }

    // One shared player for the list.
    val player = remember { Player() }
    DisposableEffect(Unit) { onDispose { player.release() } }

    PageScaffold(title = "Call recording", onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
        ) {
            Text(
                "Android doesn't let apps record calls. PhoneMaterial+ uses Shizuku (or Shizuku-Next) " +
                    "to capture call audio with the same access as a computer connected over ADB.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
            )

            SectionHeader("Shizuku")
            ExpressiveSegmentedColumn {
                ExpressiveSegmentedRow(index = 0, count = 1) {
                    val ready = status == RecorderStatus.READY
                    Icon(
                        if (ready) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                        contentDescription = null,
                        tint = if (ready) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(horizontal = 14.dp),
                    ) {
                        Text(status.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(status.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            val action: Pair<String, () -> Unit>? = when (status) {
                RecorderStatus.NOT_INSTALLED -> "Get Shizuku-Next" to {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SHIZUKU_NEXT_RELEASES)))
                }
                RecorderStatus.NOT_RUNNING, RecorderStatus.OUTDATED -> "Open Shizuku" to {
                    context.packageManager.getLaunchIntentForPackage(CallRecorder.SHIZUKU_PACKAGE)?.let(context::startActivity)
                }
                RecorderStatus.NEEDS_PERMISSION -> "Grant access" to { CallRecorder.requestPermission() }
                else -> null
            }
            if (action != null) {
                Spacer(Modifier.height(12.dp))
                ExpressiveIconLabelButton(Icons.Outlined.Mic, action.first, onClick = action.second, variant = ExpressiveButtonVariant.FILLED)
            }

            SectionHeader("Recording")
            ExpressiveSegmentedColumn {
                ExpressiveSegmentedRow(
                    index = 0,
                    count = 1,
                    onClick = { if (settings.callRecording) vm.setCallRecording(false) else askConsent = true },
                    contentPadding = PaddingValues(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                ) {
                    Icon(Icons.Filled.FiberManualRecord, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(horizontal = 14.dp),
                    ) {
                        Text("Call recording", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Shows a Record button during calls",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    ExpressiveSwitch(
                        checked = settings.callRecording,
                        onCheckedChange = { on -> if (on) askConsent = true else vm.setCallRecording(false) },
                    )
                }
            }
            if (settings.callRecording) {
                Spacer(Modifier.height(12.dp))
                Text(
                    "Record automatically",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp, bottom = 8.dp),
                )
                ExpressiveConnectedButtonGroup(
                    items = listOf(
                        ExpressiveButtonGroupItem(AutoRecord.OFF, AutoRecord.OFF.label, Icons.Outlined.DoNotDisturbOn),
                        ExpressiveButtonGroupItem(AutoRecord.ALL, AutoRecord.ALL.label, Icons.AutoMirrored.Outlined.PhoneCallback),
                        ExpressiveButtonGroupItem(AutoRecord.UNKNOWN, AutoRecord.UNKNOWN.label, Icons.Outlined.PersonOff),
                    ),
                    selectedValue = settings.autoRecord,
                    onSelect = vm::setAutoRecord,
                    height = 48.dp,
                )
                Text(
                    "Starts when a call connects. You can still stop it from the call screen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp, top = 4.dp),
                )
            }

            SectionHeader("Recordings")
            if (recordings.isEmpty()) {
                Text(
                    "No recordings yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp),
                )
            } else {
                ExpressiveSegmentedColumn {
                    recordings.forEachIndexed { i, rec ->
                        RecordingRow(
                            index = i,
                            count = recordings.size,
                            recording = rec,
                            playing = player.playingPath == rec.file.path,
                            onPlay = { player.toggle(rec) },
                            onShare = { context.startActivity(Recordings.shareIntent(context, rec)) },
                            onDelete = { deleting = rec },
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Text(
                "Recordings stay on this phone, in PhoneMaterial+'s private storage, until you share or delete " +
                    "them. While recording, Android shows the microphone indicator for Shell. Some phones only " +
                    "capture your side or the other side. Call capture approach based on ShizuCallRecorder by kitsumed.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
    }

    if (askConsent) {
        AlertDialog(
            containerColor = popupDialogColor(),
            onDismissRequest = { askConsent = false },
            icon = { Icon(Icons.Filled.FiberManualRecord, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Before you record calls") },
            text = {
                Text(
                    "Call recording laws differ by place. In some US states and many countries, everyone on " +
                        "the call has to agree to be recorded. PhoneMaterial+ doesn't announce recordings, so " +
                        "it's up to you to tell the other person and follow the law where you and they are.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.setCallRecording(true)
                    askConsent = false
                    if (status == RecorderStatus.NEEDS_PERMISSION) CallRecorder.requestPermission()
                }) { Text("I understand, turn on") }
            },
            dismissButton = { TextButton(onClick = { askConsent = false }) { Text("Cancel") } },
        )
    }

    deleting?.let { rec ->
        AlertDialog(
            containerColor = popupDialogColor(),
            onDismissRequest = { deleting = null },
            title = { Text("Delete recording?") },
            text = { Text("It will be removed from this phone.") },
            confirmButton = {
                TextButton(onClick = {
                    if (player.playingPath == rec.file.path) player.stop()
                    Recordings.delete(rec)
                    deleting = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun RecordingRow(
    index: Int,
    count: Int,
    recording: Recording,
    playing: Boolean,
    onPlay: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val name by produceState<String?>(null, recording.number) {
        value = if (recording.number.isBlank()) null else context.appContainer.contacts.lookup(recording.number)?.name
    }
    val title = name ?: recording.number.takeIf { it.isNotBlank() }?.let { PhoneNumbers.format(context, it) } ?: "Private number"
    ExpressiveSegmentedRow(
        index = index,
        count = count,
        onClick = onPlay,
        contentPadding = PaddingValues(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
    ) {
        FilledTonalIconButton(onClick = onPlay) {
            Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = if (playing) "Pause" else "Play")
        }
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOf(
                    formatFullDateTime(context, recording.timestamp),
                    formatTimer(recording.durationMs),
                    Recordings.formatSize(recording.sizeBytes),
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onShare) { Icon(Icons.Filled.Share, contentDescription = "Share recording") }
        IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = "Delete recording") }
    }
}

/** Minimal MediaPlayer wrapper: one recording plays at a time. */
private class Player {
    private var media: MediaPlayer? = null
    var playingPath by mutableStateOf<String?>(null)
        private set

    fun toggle(recording: Recording) {
        val path = recording.file.path
        if (playingPath == path) {
            stop()
            return
        }
        stop()
        media = runCatching {
            MediaPlayer().apply {
                setDataSource(path)
                setOnCompletionListener { this@Player.stop() }
                prepare()
                start()
            }
        }.getOrNull()
        playingPath = if (media != null) path else null
    }

    fun stop() {
        runCatching { media?.stop() }
        media?.release()
        media = null
        playingPath = null
    }

    fun release() = stop()
}
