package com.rafyvitto.phoneplus.recording

import android.annotation.SuppressLint
import android.content.AttributionSource
import android.content.Context
import android.content.ContextWrapper
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Binder
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.Process
import android.util.Log
import androidx.annotation.Keep
import androidx.annotation.RequiresApi
import java.io.IOException
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.system.exitProcess

/**
 * Shizuku "user service": Shizuku starts this class in its own privileged process, as shell
 * (uid 2000) when Shizuku runs over ADB / wireless debugging, or root. The shell package's
 * permissions include CAPTURE_AUDIO_OUTPUT, which is what lets it open the VOICE_CALL audio
 * sources that normal apps are blocked from since Android 9.
 *
 * Approach based on ShizuCallRecorder by kitsumed (GPL-3.0): https://github.com/kitsumed/ShizuCallRecorder
 *
 * This process isn't a normal app process: no receivers, no content resolver, and Android sees the
 * caller as `com.android.shell`, so AudioRecord gets a context that reports that identity.
 */
@Keep
class CallRecorderUserService : ICallRecorderService.Stub {

    private val baseContext: Context?

    /** Used by Shizuku servers older than v13. */
    @Keep
    constructor() : super() {
        baseContext = null
    }

    /** Used by Shizuku v13+ servers (including Shizuku-Next), which pass a context. */
    @Keep
    constructor(context: Context) : super() {
        baseContext = context
    }

    private val lock = Any()
    @Volatile private var running = false
    private var worker: Thread? = null
    private var output: OutputStream? = null

    override fun destroy() {
        stop()
        exitProcess(0)
    }

    override fun uid(): Int = Process.myUid()

    override fun start(pcmOut: ParcelFileDescriptor, sampleRate: Int): Int = clearIdentity {
        synchronized(lock) {
            if (running) {
                runCatching { pcmOut.close() }
                return@clearIdentity ERROR_BUSY
            }
            // Prefer the mixed VOICE_CALL source; fall back to separate uplink + downlink.
            var mode = MODE_VOICE_CALL
            var recorders = open(mode, sampleRate)
            if (recorders == null) {
                mode = MODE_UPLINK_DOWNLINK
                recorders = open(mode, sampleRate)
            }
            if (recorders == null) {
                runCatching { pcmOut.close() }
                return@clearIdentity ERROR_NO_SOURCE
            }
            val out = ParcelFileDescriptor.AutoCloseOutputStream(pcmOut)
            output = out
            running = true
            worker = Thread({ captureLoop(recorders, mode, sampleRate, out) }, "call-capture").apply { start() }
            mode
        }
    }

    override fun stop() {
        clearIdentity {
            val thread: Thread?
            synchronized(lock) {
                running = false
                thread = worker
                worker = null
            }
            thread?.join(1_500)
            synchronized(lock) {
                runCatching { output?.close() }
                output = null
            }
        }
    }

    private fun captureLoop(initial: List<AudioRecord>, initialMode: Int, rate: Int, out: OutputStream) {
        var recorders = initial
        var mode = initialMode
        val frame = rate / 50 // 20 ms blocks
        val a = ShortArray(frame)
        val b = ShortArray(frame)
        val bytes = ByteBuffer.allocate(frame * 2).order(ByteOrder.LITTLE_ENDIAN)
        var framesSoFar = 0L
        var heardSomething = false
        try {
            recorders.forEach { it.startRecording() }
            while (running) {
                val n = mix(recorders, a, b, frame)
                if (n <= 0) continue
                if (!heardSomething) {
                    for (i in 0 until n) if (a[i].toInt() != 0) { heardSomething = true; break }
                }
                bytes.clear()
                for (i in 0 until n) bytes.putShort(a[i])
                out.write(bytes.array(), 0, n * 2)
                framesSoFar += n

                // Some phones open VOICE_CALL but only deliver silence. If nothing at all came
                // through after a few seconds, switch to separate uplink + downlink.
                if (!heardSomething && mode == MODE_VOICE_CALL && framesSoFar > rate * SILENCE_FALLBACK_SECONDS) {
                    val alt = open(MODE_UPLINK_DOWNLINK, rate)
                    if (alt != null) {
                        recorders.forEach { runCatching { it.stop(); it.release() } }
                        recorders = alt
                        mode = MODE_UPLINK_DOWNLINK
                        recorders.forEach { it.startRecording() }
                        Log.i(TAG, "VOICE_CALL was silent, switched to uplink + downlink")
                    } else {
                        heardSomething = true // nothing better available: keep going
                    }
                }
            }
        } catch (e: IOException) {
            Log.i(TAG, "Reader closed the stream: ${e.message}")
        } catch (t: Throwable) {
            Log.e(TAG, "Capture failed", t)
        } finally {
            recorders.forEach { runCatching { it.stop(); it.release() } }
            running = false
            runCatching { out.close() }
        }
    }

    /** Reads one block from each recorder and sums them into [a]. Returns the sample count. */
    private fun mix(recorders: List<AudioRecord>, a: ShortArray, b: ShortArray, frame: Int): Int {
        val n = recorders[0].read(a, 0, frame)
        if (n <= 0 || recorders.size == 1) return n
        val m = recorders[1].read(b, 0, n)
        for (i in 0 until n) {
            val other = if (i < m) b[i].toInt() else 0
            a[i] = (a[i] + other).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return n
    }

    private fun open(mode: Int, rate: Int): List<AudioRecord>? {
        val sources = when (mode) {
            MODE_VOICE_CALL -> listOf(MediaRecorder.AudioSource.VOICE_CALL)
            else -> listOf(MediaRecorder.AudioSource.VOICE_UPLINK, MediaRecorder.AudioSource.VOICE_DOWNLINK)
        }
        val opened = mutableListOf<AudioRecord>()
        for (source in sources) {
            val record = create(source, rate)
            if (record == null) {
                opened.forEach { it.release() }
                return null
            }
            opened += record
        }
        return opened
    }

    @SuppressLint("MissingPermission") // granted to the shell process, not to this app
    private fun create(source: Int, rate: Int): AudioRecord? {
        val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (min <= 0) return null
        val format = AudioFormat.Builder()
            .setSampleRate(rate)
            .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .build()
        val record = runCatching {
            val builder = AudioRecord.Builder()
                .setAudioSource(source)
                .setAudioFormat(format)
                .setBufferSizeInBytes(min * 8)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) builder.setContext(ShellContext(baseContext))
            builder.build()
        }.onFailure { Log.w(TAG, "AudioRecord source $source failed: ${it.message}") }.getOrNull()
        if (record != null && record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            return null
        }
        return record
    }

    private inline fun <T> clearIdentity(block: () -> T): T {
        // Calls arrive over Binder from the app's uid; drop that so AudioFlinger sees shell.
        val token = Binder.clearCallingIdentity()
        try {
            return block()
        } finally {
            Binder.restoreCallingIdentity(token)
        }
    }

    /** Context that tells the audio framework it belongs to the shell package and uid. */
    @RequiresApi(Build.VERSION_CODES.S)
    private class ShellContext(base: Context?) : ContextWrapper(base) {
        override fun getOpPackageName(): String = SHELL_PACKAGE

        override fun getAttributionSource(): AttributionSource =
            AttributionSource.Builder(Process.myUid()).setPackageName(SHELL_PACKAGE).build()

        override fun getDeviceId(): Int =
            if (baseContext != null) super.getDeviceId() else 0 // Context.DEVICE_ID_DEFAULT
    }

    companion object {
        private const val TAG = "CallRecorderService"
        private const val SHELL_PACKAGE = "com.android.shell"
        private const val SILENCE_FALLBACK_SECONDS = 6

        const val MODE_VOICE_CALL = 1
        const val MODE_UPLINK_DOWNLINK = 2
        const val ERROR_NO_SOURCE = -1
        const val ERROR_BUSY = -2
    }
}
