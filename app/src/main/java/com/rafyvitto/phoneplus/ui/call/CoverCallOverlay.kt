package com.rafyvitto.phoneplus.ui.call

import android.content.Context
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.provider.Settings
import android.telecom.CallAudioState
import android.util.Log
import android.view.Display
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.ComponentDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Headset
import androidx.compose.material.icons.outlined.PhoneInTalk
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafyvitto.phoneplus.appContainer
import com.rafyvitto.phoneplus.data.AppSettings
import com.rafyvitto.phoneplus.telecom.AudioInfo
import com.rafyvitto.phoneplus.telecom.CallManager
import com.rafyvitto.phoneplus.telecom.CallState
import com.rafyvitto.phoneplus.telecom.RttManager
import com.rafyvitto.phoneplus.ui.theme.CallColors
import com.rafyvitto.phoneplus.ui.theme.LocalGlass
import com.rafyvitto.phoneplus.ui.theme.PhonePlusTheme
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds

/**
 * Full-screen call UI rendered directly on a clamshell cover display (e.g. Samsung Galaxy Z Flip
 * 5/6/7 Flex Window, `displayId = 1`) via a `TYPE_APPLICATION_OVERLAY` window.
 *
 * Samsung One UI blocks third-party `Activity` / `FullScreenIntent` launches onto the locked Flex
 * Window (even for the default dialer). Attaching a Compose overlay directly to the cover display's
 * `WindowContext` lets users see the caller, answer on speakerphone, decline, send a quick reply,
 * mute, open DTMF keypad, and hang up right from the outer screen—and hands off seamlessly to
 * [InCallActivity] if the user unfolds the phone mid-call.
 */
object CoverCallOverlay {

    private const val TAG = "CoverCallOverlay"
    private val scope = MainScope()
    private var dialog: ComponentDialog? = null
    private var watcher: Job? = null

    @Volatile
    var isShowing: Boolean = false
        private set

    @Volatile
    var showingDisplayId: Int? = null
        private set

    fun canShow(context: Context): Boolean = Settings.canDrawOverlays(context)

    /** Shows or keeps the cover call overlay attached to [coverDisplay]. Returns true if visible. */
    fun show(context: Context, coverDisplay: Display): Boolean {
        val app = context.applicationContext
        if (!canShow(app)) {
            Log.i(TAG, "Overlay permission not granted; cannot show cover call overlay")
            return false
        }
        if (dialog != null && showingDisplayId == coverDisplay.displayId) {
            return true
        }
        dismiss()
        val settings = settingsNow(app)
        return runCatching {
            val ctx = overlayContext(app, coverDisplay)
            val d = ComponentDialog(ctx, android.R.style.Theme_DeviceDefault_Dialog_NoActionBar)
            d.setCancelable(false)
            d.setCanceledOnTouchOutside(false)
            val window = requireNotNull(d.window)
            window.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
            window.setBackgroundDrawable(ColorDrawable(AndroidColor.BLACK))
            window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
            window.setGravity(Gravity.FILL)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    fitInsetsTypes = 0
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }

            val view = ComposeView(ctx).apply {
                setContent {
                    val loaded by app.appContainer.settings.current.collectAsStateWithLifecycle()
                    val activeSettings = loaded ?: settings
                    PhonePlusTheme(
                        options = activeSettings.theme,
                        forceDark = true,
                        translucentSurfaces = false,
                    ) {
                        CoverCallOverlayContent(
                            settings = activeSettings,
                            onDismiss = ::dismiss,
                        )
                    }
                }
            }
            d.setContentView(
                view,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
            d.show()
            window.setLayout(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            dialog = d
            isShowing = true
            showingDisplayId = coverDisplay.displayId
            Log.i(TAG, "CoverCallOverlay shown on displayId=${coverDisplay.displayId}")

            watcher = scope.launch {
                CallManager.calls.collect { list ->
                    val hasLive = list.any { it.parentId == null && it.state != CallState.DISCONNECTED }
                    if (!hasLive) {
                        delay(1500)
                        if (CallManager.calls.value.none { it.parentId == null && it.state != CallState.DISCONNECTED }) {
                            dismiss()
                        }
                    }
                }
            }
            true
        }.onFailure { err ->
            Log.w(TAG, "Failed to attach CoverCallOverlay on displayId=${coverDisplay.displayId}", err)
            dismiss()
        }.getOrDefault(false)
    }

    fun dismiss() {
        watcher?.cancel()
        watcher = null
        isShowing = false
        showingDisplayId = null
        val d = dialog ?: return
        dialog = null
        runCatching { d.dismiss() }
    }

    private fun overlayContext(app: Context, display: Display): Context {
        val displayCtx = app.createDisplayContext(display)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            displayCtx.createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
        } else {
            displayCtx
        }
    }

    private fun settingsNow(context: Context): AppSettings = context.appContainer.settings.current.value ?: runBlocking {
        withTimeoutOrNull(300.milliseconds) { context.appContainer.settings.settings.first() }
    } ?: AppSettings()
}

@Composable
private fun CoverCallOverlayContent(
    settings: AppSettings,
    onDismiss: () -> Unit,
) {
    val calls by CallManager.calls.collectAsStateWithLifecycle()
    val audio by CallManager.audio.collectAsStateWithLifecycle()
    val lastEnded by CallManager.lastEnded.collectAsStateWithLifecycle()
    val transcripts by RttManager.transcripts.collectAsState()

    val topLevel = calls.filter { it.parentId == null && it.state != CallState.DISCONNECTED }
    val ringing = topLevel.firstOrNull { it.state == CallState.RINGING }
    val primary = topLevel.firstOrNull { it.state == CallState.ACTIVE }
        ?: topLevel.firstOrNull { it.state != CallState.HOLDING && it.state != CallState.RINGING }
        ?: topLevel.firstOrNull { it.state != CallState.RINGING }

    var showMessages by remember { mutableStateOf(false) }
    var showDialpad by remember { mutableStateOf(false) }
    var showRoutes by remember { mutableStateOf(false) }
    var showRtt by remember { mutableStateOf(true) }
    var dtmfDigits by remember { mutableStateOf("") }

    LaunchedEffect(ringing?.id) {
        if (ringing == null) showMessages = false
    }
    LaunchedEffect(primary?.id) {
        dtmfDigits = ""
        showDialpad = false
        showRoutes = false
    }

    val haze = rememberHazeState()
    val glass = LocalGlass.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CallColors.CallBackground),
    ) {
        when {
            ringing != null -> {
                val subtitle = remember(ringing) {
                    buildString {
                        if (ringing.name != null) {
                            ringing.numberLabel?.let { append(it).append(' ') }
                            append(ringing.formattedNumber)
                        } else {
                            append("Incoming call")
                        }
                    }
                }
                Box(Modifier.fillMaxSize().hazeSource(haze)) {
                    CallerBackdrop(call = ringing, grayscale = settings.grayscaleCallerPhoto, showAvatar = false)
                }
                CompositionLocalProvider(LocalGlass provides glass.copy(hazeState = haze)) {
                    if (showMessages) {
                        CoverQuickRepliesPanel(
                            responses = ringing.cannedResponses.ifEmpty { settings.quickResponses },
                            onSend = { msg ->
                                showMessages = false
                                CallManager.reject(ringing.id, msg)
                            },
                            onBack = { showMessages = false },
                        )
                    } else {
                        CoverIncomingCallLayout(
                            call = ringing,
                            subtitle = subtitle,
                            showLocation = settings.showCallerLocation,
                            otherCall = primary,
                            answerStyle = settings.coverAnswerStyle,
                            onAnswer = { CallManager.answer(ringing.id, autoSpeaker = true) },
                            onDecline = { CallManager.reject(ringing.id) },
                            onMessage = { showMessages = true },
                        )
                    }
                }
            }
            primary != null -> {
                val heldCall = calls.firstOrNull { it.parentId == null && it.id != primary.id && it.state == CallState.HOLDING }
                val transcript = transcripts[primary.id]
                val panelState = when {
                    primary.state == CallState.SELECT_ACCOUNT -> Panel.ACCOUNTS
                    showDialpad -> Panel.DIALPAD
                    showRtt && transcript != null && (primary.rttActive || transcript.lines.isNotEmpty()) -> Panel.RTT
                    else -> Panel.CONTROLS
                }
                CallHueBackdrop(Modifier.hazeSource(haze))
                CompositionLocalProvider(LocalGlass provides glass.copy(hazeState = haze)) {
                    if (showRoutes) {
                        CoverAudioRoutePanel(
                            audio = audio,
                            onSelect = { route ->
                                CallManager.setRoute(route)
                                showRoutes = false
                            },
                            onBack = { showRoutes = false },
                        )
                    } else {
                        CoverInCallLayout(
                            call = primary,
                            audio = audio,
                            heldCall = heldCall,
                            panelState = panelState,
                            dtmfDigits = dtmfDigits,
                            transcript = transcript,
                            onDtmfDigit = { digit ->
                                dtmfDigits += digit
                                CallManager.playDtmf(primary.id, digit)
                            },
                            onDtmfUp = { CallManager.stopDtmf(primary.id) },
                            onShowDialpad = { showDialpad = it },
                            onHideRtt = { showRtt = false },
                            onAudio = { if (audio.bluetoothAvailable) showRoutes = true else CallManager.toggleSpeaker() },
                            onHangUp = { CallManager.hangup(primary.id) },
                        )
                    }
                }
            }
            else -> {
                val ended = calls.firstOrNull { it.parentId == null && it.state == CallState.DISCONNECTED } ?: lastEnded
                CallEndedScreen(ended)
                LaunchedEffect(Unit) {
                    delay(1400)
                    if (CallManager.calls.value.none { it.parentId == null && it.state != CallState.DISCONNECTED }) {
                        onDismiss()
                    }
                }
            }
        }
    }
}

/** Inline quick-reply picker inside the cover overlay (avoids nested dialog windows on Display 1). */
@Composable
private fun CoverQuickRepliesPanel(
    responses: List<String>,
    onSend: (String) -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .displayCutoutPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Decline with message",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Filled.Close, contentDescription = "Back", tint = Color.White)
            }
        }
        Spacer(Modifier.height(6.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            responses.forEach { reply ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White.copy(alpha = 0.14f),
                    contentColor = Color.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSend(reply) },
                ) {
                    Text(
                        text = reply,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Inline audio-route picker inside the cover overlay (avoids nested bottom sheets on Display 1). */
@Composable
private fun CoverAudioRoutePanel(
    audio: AudioInfo,
    onSelect: (Int) -> Unit,
    onBack: () -> Unit,
) {
    data class RouteItem(val route: Int, val label: String, val icon: ImageVector)
    val routes = buildList {
        if (audio.supportedRoutes and CallAudioState.ROUTE_SPEAKER != 0) {
            add(RouteItem(CallAudioState.ROUTE_SPEAKER, "Speaker", Icons.AutoMirrored.Outlined.VolumeUp))
        }
        if (audio.supportedRoutes and CallAudioState.ROUTE_BLUETOOTH != 0) {
            add(RouteItem(CallAudioState.ROUTE_BLUETOOTH, audio.bluetoothName ?: "Bluetooth", Icons.Outlined.Bluetooth))
        }
        if (audio.supportedRoutes and CallAudioState.ROUTE_WIRED_HEADSET != 0) {
            add(RouteItem(CallAudioState.ROUTE_WIRED_HEADSET, "Wired headset", Icons.Outlined.Headset))
        }
        if (audio.supportedRoutes and CallAudioState.ROUTE_EARPIECE != 0) {
            add(RouteItem(CallAudioState.ROUTE_EARPIECE, "Phone", Icons.Outlined.PhoneInTalk))
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.80f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .displayCutoutPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Audio output",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Filled.Close, contentDescription = "Back", tint = Color.White)
            }
        }
        Spacer(Modifier.height(6.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            routes.forEach { item ->
                val selected = audio.route == item.route
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.12f),
                    contentColor = Color.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelect(item.route) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(item.icon, contentDescription = null, tint = if (selected) MaterialTheme.colorScheme.primary else Color.White)
                        Text(item.label, style = MaterialTheme.typography.bodyMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
