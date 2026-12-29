package com.rafyvitto.phoneplus.ui.call

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.telecom.CallAudioState
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import android.content.res.Configuration
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafyvitto.phoneplus.appContainer
import com.rafyvitto.phoneplus.data.AppSettings
import com.rafyvitto.phoneplus.telecom.CallManager
import com.rafyvitto.phoneplus.telecom.CallNotifier
import com.rafyvitto.phoneplus.telecom.CallState
import com.rafyvitto.phoneplus.telecom.CoverScreenDisplay
import com.rafyvitto.phoneplus.ui.holdFirstFrameUntil
import com.rafyvitto.phoneplus.ui.theme.PhonePlusTheme
import kotlinx.coroutines.delay

/**
 * Full-screen call UI shown over the lock screen. Hosts the incoming-call screen while a call is
 * ringing and the in-call screen otherwise. Finishes shortly after the last call ends.
 */
class InCallActivity : ComponentActivity() {

    private var proximityLock: PowerManager.WakeLock? = null
    private var onCoverScreen by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        onCoverScreen = CoverScreenDisplay.isActivityOnCoverScreen(this)
        showOverLockScreen()
        handleIntent(intent)
        val initialDialpad = intent.getBooleanExtra(EXTRA_SHOW_DIALPAD, false)

        setContent {
            val loaded by appContainer.settings.current.collectAsStateWithLifecycle()
            val settings = loaded ?: AppSettings()
            if (loaded != null) SideEffect { themeReady = true }
            val calls by CallManager.calls.collectAsStateWithLifecycle()
            val audio by CallManager.audio.collectAsStateWithLifecycle()
            val lastEnded by CallManager.lastEnded.collectAsStateWithLifecycle()

            val topLevel = calls.filter { it.parentId == null && it.state != CallState.DISCONNECTED }
            val ringing = topLevel.firstOrNull { it.state == CallState.RINGING }
            val primary = topLevel.firstOrNull { it.state == CallState.ACTIVE }
                ?: topLevel.firstOrNull { it.state != CallState.HOLDING && it.state != CallState.RINGING }
                ?: topLevel.firstOrNull { it.state != CallState.RINGING }

            LaunchedEffect(topLevel.isEmpty()) {
                if (topLevel.isEmpty()) {
                    CallNotifier.update(this@InCallActivity, CallManager.calls.value)
                    delay(1400)
                    if (CallManager.calls.value.none { it.state != CallState.DISCONNECTED }) {
                        CallNotifier.update(this@InCallActivity, CallManager.calls.value)
                        finishAndRemoveTask()
                    }
                }
            }
            val earpiece = audio.route == CallAudioState.ROUTE_EARPIECE || audio.route == CallAudioState.ROUTE_WIRED_HEADSET
            // No proximity screen-off during RTT or while on a folded cover screen (speakerphone
            // mode, where the sensor sits near the outer cameras or inside the hinge).
            LaunchedEffect(primary?.state, earpiece, ringing == null, primary?.rttActive, onCoverScreen) {
                setProximity(
                    !onCoverScreen && ringing == null && primary != null && earpiece &&
                        primary.state != CallState.SELECT_ACCOUNT && !primary.rttActive,
                )
            }

            // Solid surface tokens here: the call screens draw their own hue backdrop and apply
            // glass explicitly to the controls; sheets keep opaque backgrounds.
            PhonePlusTheme(options = settings.theme, forceDark = true, translucentSurfaces = false) {
                when {
                    ringing != null -> IncomingCallScreen(
                        call = ringing,
                        otherCall = primary,
                        quickResponses = ringing.cannedResponses.ifEmpty { settings.quickResponses },
                        grayscalePhoto = settings.grayscaleCallerPhoto,
                        showLocation = settings.showCallerLocation,
                        coverAnswerStyle = settings.coverAnswerStyle,
                    )
                    primary != null -> InCallScreen(
                        call = primary,
                        allCalls = calls,
                        audio = audio,
                        showLocation = settings.showCallerLocation,
                        initialDialpad = initialDialpad,
                    )
                    else -> CallEndedScreen(
                        calls.firstOrNull { it.parentId == null && it.state == CallState.DISCONNECTED } ?: lastEnded,
                    )
                }
            }
        }
        // Short hold: a ringing call must appear fast, so fall back to defaults after 400 ms.
        holdFirstFrameUntil(timeoutMs = 400) { themeReady }
    }

    /** Set once the call UI has been composed with the saved settings; read by the first-frame gate. */
    @Volatile
    private var themeReady = false

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val answerId = intent?.getStringExtra(EXTRA_ANSWER_CALL_ID) ?: return
        CallManager.answer(answerId, autoSpeaker = CoverScreenDisplay.isActivityOnCoverScreen(this))
        intent.removeExtra(EXTRA_ANSWER_CALL_ID)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        onCoverScreen = CoverScreenDisplay.isActivityOnCoverScreen(this)
        if (visible) {
            visibleOnCover = onCoverScreen
            CallNotifier.update(this, CallManager.calls.value)
        }
    }

    @Suppress("DEPRECATION")
    private fun showOverLockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    /** Opens the lock screen (e.g. before going to the dialer to add a call). */
    fun requestUnlock(then: () -> Unit) {
        val km = getSystemService(KeyguardManager::class.java)
        if (km?.isKeyguardLocked == true) {
            km.requestDismissKeyguard(
                this,
                object : KeyguardManager.KeyguardDismissCallback() {
                    override fun onDismissSucceeded() = then()
                },
            )
        } else {
            then()
        }
    }

    private fun setProximity(enabled: Boolean) {
        val pm = getSystemService(PowerManager::class.java) ?: return
        if (enabled) {
            if (proximityLock == null && pm.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) {
                proximityLock = pm.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "PhonePlus:proximity")
            }
            proximityLock?.takeIf { !it.isHeld }?.acquire(3 * 60 * 60 * 1000L)
        } else {
            proximityLock?.takeIf { it.isHeld }?.release(PowerManager.RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY)
        }
    }

    override fun onStart() {
        super.onStart()
        onCoverScreen = CoverScreenDisplay.isActivityOnCoverScreen(this)
        visible = true
        visibleOnCover = onCoverScreen
        // Full-screen UI is visible: no heads-up or glass pop-up on top of it (and dismiss any
        // cover overlay once we've handed off onto the inner screen).
        GlassCallPopup.dismiss()
        if (!onCoverScreen) CoverCallOverlay.dismiss()
        CallNotifier.setIncomingFullScreen(this, true)
        CallNotifier.update(this, CallManager.calls.value)
    }

    override fun onStop() {
        super.onStop()
        visible = false
        visibleOnCover = false
        // Left the call screen while it's still ringing (e.g. went into another app): fall back to
        // the compact pop-up (glass on the glass designs, else the heads-up). Not when the screen
        // just turned off or locked, so pressing power to silence the ringer doesn't wake it again.
        val interactive = getSystemService(PowerManager::class.java)?.isInteractive ?: false
        val locked = getSystemService(KeyguardManager::class.java)?.isKeyguardLocked ?: true
        // A call silenced by spam screening stays quiet in the shade.
        val silenced = CallManager.calls.value.any { it.parentId == null && it.state == CallState.RINGING && it.silenced }
        if (interactive && !locked && !isChangingConfigurations && !silenced && !GlassCallPopup.showIfRinging(this)) {
            CallNotifier.setIncomingFullScreen(this, false)
        }
    }

    override fun onDestroy() {
        setProximity(false)
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_SHOW_DIALPAD = "show_dialpad"
        private const val EXTRA_ANSWER_CALL_ID = "answer_call_id"

        /** True while the call screen is on screen (a waiting call then rings inside it). */
        @Volatile
        var visible: Boolean = false
            private set

        /** True while the call screen is visibly running on a clamshell cover display. */
        @Volatile
        var visibleOnCover: Boolean = false
            private set

        fun intent(context: Context, showDialpad: Boolean = false, answerCallId: String? = null): Intent =
            Intent(context, InCallActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(EXTRA_SHOW_DIALPAD, showDialpad)
                .apply { if (answerCallId != null) putExtra(EXTRA_ANSWER_CALL_ID, answerCallId) }
    }
}
