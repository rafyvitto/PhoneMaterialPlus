package com.rafyvitto.phoneplus.recording

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.util.Log
import com.rafyvitto.phoneplus.appContainer
import com.rafyvitto.phoneplus.telecom.CallInfo
import com.rafyvitto.phoneplus.telecom.CallState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import rikka.shizuku.Shizuku
import java.io.File
import java.util.concurrent.Executors

/** Whether call recording can run right now, and if not, what the user needs to do. */
enum class RecorderStatus(val title: String, val summary: String) {
    UNSUPPORTED("Needs Android 12 or newer", "Call recording through Shizuku works on Android 12 and later."),
    NOT_INSTALLED("Shizuku isn't installed", "Install Shizuku-Next (or Shizuku), then start it with wireless debugging."),
    NOT_RUNNING("Shizuku isn't running", "Open Shizuku and start it. After a reboot it has to be started again."),
    OUTDATED("Shizuku is too old", "Update Shizuku to version 11 or newer."),
    NEEDS_PERMISSION("Allow PhoneMaterial+ in Shizuku", "Tap to grant access. It's only used to capture call audio."),
    READY("Ready", "Shizuku is running and PhoneMaterial+ has access."),
}

/** A recording in progress. */
data class ActiveRecording(val callId: String, val startedAt: Long, val auto: Boolean)

/**
 * Call recording through Shizuku. Android blocks call audio for normal apps, so the capture runs in
 * [CallRecorderUserService], a small service Shizuku starts with shell privileges. It streams raw
 * PCM back over a pipe, and [AacFileEncoder] turns that into an .m4a in [Recordings].
 *
 * All public functions are called on the main thread.
 */
object CallRecorder {
    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    private const val TAG = "CallRecorder"
    private const val SAMPLE_RATE = 16_000
    private const val PERMISSION_REQUEST = 4127

    private val main = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private var appContext: Context? = null

    private val _status = MutableStateFlow(RecorderStatus.NOT_RUNNING)
    val status: StateFlow<RecorderStatus> = _status.asStateFlow()

    private val _active = MutableStateFlow<ActiveRecording?>(null)
    val active: StateFlow<ActiveRecording?> = _active.asStateFlow()

    /** One-off messages for the call screen ("Recording saved", errors). */
    val notice = MutableStateFlow<String?>(null)

    private var service: ICallRecorderService? = null
    private var serviceArgs: Shizuku.UserServiceArgs? = null
    private var pending: (() -> Unit)? = null
    private var file: File? = null
    /** Calls auto-record already considered, so stopping by hand isn't undone a second later. */
    private val autoHandled = mutableSetOf<String>()

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            if (binder == null || !binder.pingBinder()) return
            service = ICallRecorderService.Stub.asInterface(binder)
            pending?.invoke()
            pending = null
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
            if (_active.value != null) {
                _active.value = null
                notice.value = "Recording stopped: Shizuku disconnected"
            }
        }
    }

    fun init(context: Context) {
        appContext = context.applicationContext
        Shizuku.addBinderReceivedListenerSticky({ refresh() }, main)
        Shizuku.addBinderDeadListener({ refresh() }, main)
        Shizuku.addRequestPermissionResultListener({ _, _ -> refresh() }, main)
        refresh()
    }

    fun refresh() {
        _status.value = computeStatus()
    }

    private fun computeStatus(): RecorderStatus {
        val ctx = appContext ?: return RecorderStatus.NOT_RUNNING
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return RecorderStatus.UNSUPPORTED
        if (!Shizuku.pingBinder()) {
            val installed = runCatching { ctx.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0) }.isSuccess
            return if (installed) RecorderStatus.NOT_RUNNING else RecorderStatus.NOT_INSTALLED
        }
        return runCatching {
            when {
                Shizuku.isPreV11() || Shizuku.getVersion() < 11 -> RecorderStatus.OUTDATED
                Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED -> RecorderStatus.NEEDS_PERMISSION
                else -> RecorderStatus.READY
            }
        }.getOrDefault(RecorderStatus.NOT_RUNNING)
    }

    /** Shows Shizuku's "allow PhoneMaterial+?" prompt. */
    fun requestPermission() {
        runCatching { if (Shizuku.pingBinder()) Shizuku.requestPermission(PERMISSION_REQUEST) }
    }

    /** Record button on the call screen. */
    fun toggle(context: Context, call: CallInfo) {
        if (_active.value != null) stop() else start(context, call, auto = false)
    }

    private fun start(context: Context, call: CallInfo, auto: Boolean) {
        if (_active.value != null) return
        refresh()
        val status = _status.value
        if (status != RecorderStatus.READY) {
            if (!auto) {
                notice.value = status.title
                if (status == RecorderStatus.NEEDS_PERMISSION) requestPermission()
            }
            return
        }
        val target = Recordings.newFile(context, call.number)
        _active.value = ActiveRecording(call.id, System.currentTimeMillis(), auto)
        file = target
        val begin = { beginCapture(target) }
        if (service != null) begin() else bind(context, begin)
    }

    private fun bind(context: Context, onReady: () -> Unit) {
        pending = onReady
        val args = serviceArgs ?: Shizuku.UserServiceArgs(
            ComponentName(context.packageName, CallRecorderUserService::class.java.name),
        )
            .daemon(false)
            .processNameSuffix("recorder")
            .version(versionCode(context))
            .also { serviceArgs = it }
        runCatching { Shizuku.bindUserService(args, connection) }.onFailure {
            Log.e(TAG, "bindUserService failed", it)
            pending = null
            fail("Couldn't start the recorder in Shizuku")
        }
    }

    private fun beginCapture(target: File) {
        val svc = service ?: return fail("Recorder isn't connected")
        io.execute {
            val result = runCatching {
                val pipe = ParcelFileDescriptor.createPipe()
                val mode = try {
                    svc.start(pipe[1], SAMPLE_RATE)
                } finally {
                    pipe[1].close() // the service holds its own copy now
                }
                if (mode < 0) {
                    pipe[0].close()
                    error(if (mode == CallRecorderUserService.ERROR_BUSY) "Already recording" else "This phone didn't allow call audio capture")
                }
                AacFileEncoder(pipe[0], target, SAMPLE_RATE) { saved -> main.post { onEncoderDone(saved) } }.start()
            }
            result.onFailure { e -> main.post { fail(e.message ?: "Recording failed") } }
        }
    }

    /** Stops the current recording; the file is finished once the encoder drains the pipe. */
    fun stop() {
        if (_active.value == null) return
        _active.value = null
        val svc = service
        io.execute { runCatching { svc?.stop() } }
    }

    private fun onEncoderDone(saved: File?) {
        _active.value = null
        file = null
        if (saved != null) {
            notice.value = "Call recording saved"
            Recordings.notifyChanged()
        } else {
            notice.value = "Recording was empty and wasn't saved"
        }
        // Tear the privileged process down between calls; it's restarted on the next recording.
        serviceArgs?.let { args -> runCatching { Shizuku.unbindUserService(args, connection, true) } }
        service = null
    }

    private fun fail(message: String) {
        _active.value = null
        file?.delete()
        file = null
        notice.value = message
    }

    /** Called by CallManager on every call change: auto-record, and stop when calls end. */
    fun onCallsChanged(context: Context, calls: List<CallInfo>) {
        val live = calls.filter { it.parentId == null && (it.state == CallState.ACTIVE || it.state == CallState.HOLDING) }
        if (_active.value != null && live.isEmpty()) stop()
        if (calls.isEmpty()) autoHandled.clear()

        val settings = context.appContainer.settings.current.value ?: return
        if (!settings.callRecording || _active.value != null) return
        val connected = live.firstOrNull { it.state == CallState.ACTIVE && it.id !in autoHandled } ?: return
        autoHandled += connected.id
        if (settings.autoRecord.applies(inContacts = connected.contactId != null)) start(context, connected, auto = true)
    }

    private fun versionCode(context: Context): Int = runCatching {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode.toInt() else @Suppress("DEPRECATION") info.versionCode
    }.getOrDefault(1)
}
