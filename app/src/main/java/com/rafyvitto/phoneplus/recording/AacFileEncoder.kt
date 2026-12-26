package com.rafyvitto.phoneplus.recording

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.ParcelFileDescriptor
import android.util.Log
import java.io.File
import java.io.InputStream

/**
 * Reads 16-bit mono PCM from [input] (the pipe the Shizuku capture service writes to) until it's
 * closed, and encodes it to AAC in an .m4a file. Runs on its own thread; [onDone] gets the file,
 * or null if nothing usable was recorded (the file is then deleted).
 */
class AacFileEncoder(
    private val input: ParcelFileDescriptor,
    private val file: File,
    private val sampleRate: Int,
    private val onDone: (File?) -> Unit,
) : Thread("call-encoder") {

    override fun run() {
        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var samples = 0L
        try {
            val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, 1).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, BIT_RATE)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, CHUNK)
            }
            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
                configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                start()
            }
            muxer = MediaMuxer(file.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val stream = ParcelFileDescriptor.AutoCloseInputStream(input)
            val chunk = ByteArray(CHUNK)
            val info = MediaCodec.BufferInfo()
            var track = -1
            var inputDone = false
            var outputDone = false

            while (!outputDone) {
                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(TIMEOUT_US)
                    if (inIndex >= 0) {
                        val buffer = codec.getInputBuffer(inIndex)!!
                        buffer.clear()
                        val n = readEven(stream, chunk, minOf(chunk.size, buffer.remaining()))
                        val pts = samples * 1_000_000L / sampleRate
                        if (n < 0) {
                            codec.queueInputBuffer(inIndex, 0, 0, pts, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            buffer.put(chunk, 0, n)
                            codec.queueInputBuffer(inIndex, 0, n, pts, 0)
                            samples += n / 2
                        }
                    }
                }
                // Drain everything the encoder has ready.
                while (true) {
                    val outIndex = codec.dequeueOutputBuffer(info, if (inputDone) TIMEOUT_US else 0)
                    if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        track = muxer.addTrack(codec.outputFormat)
                        muxer.start()
                        muxerStarted = true
                    } else if (outIndex >= 0) {
                        val out = codec.getOutputBuffer(outIndex)!!
                        if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) info.size = 0
                        if (info.size > 0 && muxerStarted) {
                            out.position(info.offset)
                            out.limit(info.offset + info.size)
                            muxer.writeSampleData(track, out, info)
                        }
                        codec.releaseOutputBuffer(outIndex, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                            outputDone = true
                            break
                        }
                    } else {
                        break // INFO_TRY_AGAIN_LATER
                    }
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Encoding failed", t)
        } finally {
            runCatching { input.close() }
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            if (muxerStarted) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
        }
        val ok = muxerStarted && samples >= sampleRate // at least a second of audio
        if (!ok) file.delete()
        onDone(if (ok) file else null)
    }

    /** Reads up to [max] bytes, always an even count (whole 16-bit samples); -1 at end of stream. */
    private fun readEven(stream: InputStream, buffer: ByteArray, max: Int): Int {
        val limit = max - (max % 2)
        val n = stream.read(buffer, 0, limit)
        if (n <= 0 || n % 2 == 0) return n
        val extra = stream.read()
        if (extra < 0) return n - 1
        buffer[n] = extra.toByte()
        return n + 1
    }

    private companion object {
        const val TAG = "AacFileEncoder"
        const val BIT_RATE = 48_000
        const val CHUNK = 8_192
        const val TIMEOUT_US = 10_000L
    }
}
