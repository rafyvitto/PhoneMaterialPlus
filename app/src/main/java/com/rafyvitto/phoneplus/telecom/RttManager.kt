package com.rafyvitto.phoneplus.telecom

import android.os.Build
import android.telecom.Call
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class RttLine(val fromMe: Boolean, val text: String)

/**
 * Live RTT conversation for one call. RTT is character-by-character: [remoteDraft] is what the other
 * person is typing right now, [localDraft] what you're typing (already sent as you type).
 */
@Immutable
data class RttTranscript(
    val lines: List<RttLine> = emptyList(),
    val remoteDraft: String = "",
    val localDraft: String = "",
)

/** Pure RTT text handling (T.140 style: U+0008 backspace, newline / U+2028 end a line). JVM unit-testable. */
object RttText {
    const val BACKSPACE = '\u0008'
    private const val LINE_SEPARATOR = ' '

    /** Applies a chunk received from the other person. */
    fun applyIncoming(t: RttTranscript, chunk: String): RttTranscript {
        var lines = t.lines
        val draft = StringBuilder(t.remoteDraft)
        for (ch in chunk) {
            when {
                ch == BACKSPACE -> if (draft.isNotEmpty()) draft.setLength(draft.length - 1)
                ch == '\n' || ch == LINE_SEPARATOR -> {
                    if (draft.isNotBlank()) lines = lines + RttLine(fromMe = false, text = draft.toString())
                    draft.setLength(0)
                }
                ch == '\r' || ch.isISOControl() -> Unit
                else -> draft.append(ch)
            }
        }
        return t.copy(lines = lines, remoteDraft = draft.toString())
    }

    /**
     * What to send when your draft changes from [old] to [new]: a backspace for every character
     * removed after the common prefix, then the new characters.
     */
    fun outgoingDelta(old: String, new: String): String {
        val common = old.commonPrefixWith(new).length
        return BACKSPACE.toString().repeat(old.length - common) + new.substring(common)
    }
}

/**
 * Holds RTT sessions for live calls: reads the other person's text off the RTT stream and writes
 * yours as you type. Requires Android 9 (the RTT APIs); fed by [CallManager].
 */
object RttManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val writer = Dispatchers.IO.limitedParallelism(1) // keeps keystrokes in order

    private val readers = HashMap<String, Job>()
    private val streams = HashMap<String, Call.RttCall>()

    private val _transcripts = MutableStateFlow<Map<String, RttTranscript>>(emptyMap())
    val transcripts: StateFlow<Map<String, RttTranscript>> = _transcripts.asStateFlow()

    /** One-off message for the call screen (e.g. "RTT couldn't start"); cleared by the UI. */
    val notice = MutableStateFlow<String?>(null)

    @RequiresApi(Build.VERSION_CODES.P)
    fun onRttActive(callId: String, rtt: Call.RttCall) {
        if (streams[callId] === rtt) return
        readers.remove(callId)?.cancel()
        streams[callId] = rtt
        _transcripts.update { if (callId in it) it else it + (callId to RttTranscript()) }
        readers[callId] = scope.launch {
            while (true) {
                // read() blocks until text arrives and returns null once the stream closes.
                val chunk = withContext(Dispatchers.IO) { runCatching { rtt.read() }.getOrNull() } ?: break
                edit(callId) { RttText.applyIncoming(it, chunk) }
            }
        }
    }

    /** RTT turned off: stop reading but keep the transcript visible until the call ends. */
    fun onRttInactive(callId: String) {
        readers.remove(callId)?.cancel()
        streams.remove(callId)
    }

    fun onCallRemoved(callId: String) {
        onRttInactive(callId)
        _transcripts.update { it - callId }
    }

    /** Your draft changed: send the difference immediately (that's what makes RTT real time). */
    fun updateDraft(callId: String, newDraft: String) {
        val old = _transcripts.value[callId]?.localDraft ?: return
        val delta = RttText.outgoingDelta(old, newDraft)
        edit(callId) { it.copy(localDraft = newDraft) }
        send(callId, delta)
    }

    /** Ends your current line. */
    fun commitDraft(callId: String) {
        val current = _transcripts.value[callId] ?: return
        if (current.localDraft.isBlank()) return
        edit(callId) { it.copy(lines = it.lines + RttLine(fromMe = true, text = it.localDraft), localDraft = "") }
        send(callId, "\n")
    }

    private fun send(callId: String, text: String) {
        if (text.isEmpty()) return
        val stream = streams[callId] ?: return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        scope.launch(writer) { runCatching { stream.write(text) } }
    }

    private fun edit(callId: String, block: (RttTranscript) -> RttTranscript) {
        _transcripts.update { map -> map[callId]?.let { map + (callId to block(it)) } ?: map }
    }
}
