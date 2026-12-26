package com.rafyvitto.phoneplus.recording;

/**
 * Call-audio capture service. It runs inside Shizuku's privileged process (shell, uid 2000, when
 * Shizuku was started over ADB / wireless debugging), whose permissions include
 * CAPTURE_AUDIO_OUTPUT, which normal apps can't get. See CallRecorderUserService.
 */
interface ICallRecorderService {
    /** Shizuku's reserved transaction for tearing the service process down. */
    void destroy() = 16777114;

    /**
     * Starts capturing call audio as 16-bit little-endian mono PCM at [sampleRate] Hz, written to
     * [pcmOut] until stop() is called (then [pcmOut] is closed). Returns the capture mode used
     * (see CallRecorderUserService.MODE_*), or a negative error code.
     */
    int start(in ParcelFileDescriptor pcmOut, int sampleRate) = 1;

    /** Stops capturing and closes the stream given to start(). Safe to call when idle. */
    void stop() = 2;

    /** Uid the service runs as (2000 = shell, 0 = root), for the status screen. */
    int uid() = 3;
}
