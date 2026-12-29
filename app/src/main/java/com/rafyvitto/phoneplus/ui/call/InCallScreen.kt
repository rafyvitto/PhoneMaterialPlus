package com.rafyvitto.phoneplus.ui.call

import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.unit.Dp

import android.content.Intent
import android.telecom.CallAudioState
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CallMerge
import androidx.compose.material.icons.automirrored.outlined.CallSplit
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.outlined.AddIcCall
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.Headset
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PhoneInTalk
import androidx.compose.material.icons.outlined.SwapCalls
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rafyvitto.phoneplus.MainActivity
import com.rafyvitto.phoneplus.telecom.AudioInfo
import com.rafyvitto.phoneplus.telecom.CallInfo
import com.rafyvitto.phoneplus.telecom.CallManager
import com.rafyvitto.phoneplus.telecom.CallState
import com.rafyvitto.phoneplus.telecom.CoverScreenMath
import com.rafyvitto.phoneplus.telecom.RttManager
import com.rafyvitto.phoneplus.telecom.RttTranscript
import com.rafyvitto.phoneplus.ui.components.ContactAvatar
import com.rafyvitto.phoneplus.ui.components.Dialpad
import com.rafyvitto.phoneplus.ui.components.formatTimer
import com.rafyvitto.phoneplus.ui.theme.CallColors
import com.rafyvitto.phoneplus.ui.theme.ExpressiveSegmentedColumn
import com.rafyvitto.phoneplus.ui.theme.ExpressiveSegmentedRow
import com.rafyvitto.phoneplus.ui.theme.HueBlurBackground
import com.rafyvitto.phoneplus.ui.theme.LocalGlass
import com.rafyvitto.phoneplus.ui.theme.M3ExpressiveMotion
import com.rafyvitto.phoneplus.ui.theme.glassEdge
import com.rafyvitto.phoneplus.ui.theme.glassSurface
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay

/** In-call layout measurements taken from the mockup (right screen). */
private object InCallSpec {
    val ButtonSize = 72.dp
    val ColumnWidth = 88.dp
    /** Inset of a button inside its column, so the avatar lines up with the left button column. */
    val ColumnInset = (ColumnWidth - ButtonSize) / 2
    val SidePadding = 28.dp
    val RowGap = 24.dp
    val AvatarRing = 72.dp
}

/**
 * Animated "hue blur" call backdrop: near-black base with slow drifting blobs of the theme's
 * accent colours. Shared by the in-call, incoming (no photo) and call-ended screens.
 */
@Composable
fun CallHueBackdrop(modifier: Modifier = Modifier, intensity: Float = 0.22f) {
    val cs = MaterialTheme.colorScheme
    HueBlurBackground(
        base = CallColors.CallBackground,
        colors = listOf(cs.primary, cs.tertiary, cs.secondary),
        intensity = intensity,
        modifier = modifier,
    )
}

/**
 * In-call screen, laid out like the mockup: "Calling…" status, the number and the caller's
 * location at the top; a contact row (ringed photo, name, live timer) aligned with the left button
 * column; a 3x2 grid of round dark controls with labels; and a red hang-up circle.
 *
 * Controls morph from circles into rounded squares and turn white when switched on. The backdrop
 * is a slowly drifting hue blur; on Frosted / Liquid Glass the controls are glass over it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InCallScreen(
    call: CallInfo,
    allCalls: List<CallInfo>,
    audio: AudioInfo,
    showLocation: Boolean,
    initialDialpad: Boolean,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current as? InCallActivity
    var showDialpad by rememberSaveable { mutableStateOf(initialDialpad) }
    var dtmfDigits by rememberSaveable { mutableStateOf("") }
    var showRoutes by remember { mutableStateOf(false) }
    var showConference by remember { mutableStateOf(false) }
    var showRtt by rememberSaveable { mutableStateOf(true) }
    val transcripts by RttManager.transcripts.collectAsState()
    val transcript = transcripts[call.id]
    val rttNotice by RttManager.notice.collectAsState()
    LaunchedEffect(call.rttActive) { if (call.rttActive) showRtt = true }
    LaunchedEffect(rttNotice) {
        rttNotice?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            RttManager.notice.value = null
        }
    }

    val heldCall = allCalls.firstOrNull { it.parentId == null && it.id != call.id && it.state == CallState.HOLDING }
    val children = allCalls.filter { it.parentId == call.id }
    val callHaze = rememberHazeState()
    val glass = LocalGlass.current

    // Book-style foldable half-open on a table: caller on the upright half, controls on the flat half.
    val hinge = tabletopHinge()
    var fold by remember { mutableStateOf<FoldSplit?>(null) }
    val density = LocalDensity.current
    val panelState = when {
        call.state == CallState.SELECT_ACCOUNT -> Panel.ACCOUNTS
        showDialpad -> Panel.DIALPAD
        showRtt && transcript != null && (call.rttActive || transcript.lines.isNotEmpty()) -> Panel.RTT
        else -> Panel.CONTROLS
    }

    val header: @Composable () -> Unit = {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // Header: status (+ Wi-Fi / HD indicators) · number · location
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = statusText(call),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (call.state == CallState.HOLDING) MaterialTheme.colorScheme.tertiary else CallColors.CallSecondaryText,
                )
                CallQualityBadges(call, Modifier.padding(start = 10.dp))
            }
            Spacer(Modifier.height(8.dp))
            AnimatedContent(
                targetState = showDialpad && dtmfDigits.isNotEmpty(),
                label = "header",
            ) { typing ->
                Text(
                    text = if (typing) dtmfDigits else headerNumber(call),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Normal,
                    fontSize = 28.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.StartEllipsis,
                    textAlign = TextAlign.Center,
                )
            }
            val meta = listOfNotNull(call.location?.takeIf { showLocation }, call.accountLabel).joinToString(" · ")
            if (meta.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(meta, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.86f))
            }
        }
    }

    val rttChip: @Composable (Modifier) -> Unit = { modifier ->
        val rttChipLabel = when {
            call.rttActive || (transcript?.lines?.isNotEmpty() == true) -> "Show RTT"
            call.rttAvailable -> "Switch to RTT"
            else -> null
        }
        // RTT and Record pills share the row under the contact (each hides itself when unavailable).
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (rttChipLabel != null) {
                RttChip(
                    label = rttChipLabel,
                    onClick = { if (call.rttActive || transcript != null) showRtt = true else CallManager.requestRtt(call.id) },
                )
            }
            RecordChip(call)
        }
    }

    val conferenceButton: @Composable (Modifier) -> Unit = { modifier ->
        if (call.isConference && children.isNotEmpty()) {
            TextButton(onClick = { showConference = true }, modifier = modifier) {
                Icon(Icons.Filled.Groups, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Text("  Manage conference (${children.size})", color = Color.White)
            }
        }
    }

    val controlsGrid: @Composable () -> Unit = {
        ControlsGrid(
            call = call,
            audio = audio,
            hasHeldCall = heldCall != null,
            onKeypad = { showDialpad = true },
            onAudio = { if (audio.bluetoothAvailable) showRoutes = true else CallManager.toggleSpeaker() },
            onAddCall = {
                val launch = {
                    context.startActivity(
                        Intent(context, MainActivity::class.java)
                            .putExtra(MainActivity.EXTRA_ADD_CALL, true)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
                if (activity != null) activity.requestUnlock(launch) else launch()
            },
        )
    }

    // The switchable middle area (controls, keypad, RTT, SIM picker). In tabletop the contact row
    // moves to the upper half, so the controls panel there is just the grid.
    val panelContent: @Composable (Panel, Boolean) -> Unit = { panel, tabletop ->
        when (panel) {
            Panel.ACCOUNTS -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) { AccountPicker(call) }
            Panel.RTT -> RttPanel(call = call, transcript = transcript ?: RttTranscript(), onHide = { showRtt = false })
            Panel.DIALPAD -> Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = if (tabletop) Arrangement.Center else Arrangement.Bottom,
            ) {
                Box(Modifier.widthIn(max = 420.dp)) {
                    Dialpad(
                        onKeyDown = { digit ->
                            dtmfDigits += digit
                            CallManager.playDtmf(call.id, digit)
                        },
                        onKeyUp = { CallManager.stopDtmf(call.id) },
                        keyHeight = if (tabletop) 44.dp else 60.dp,
                        keyColor = CallColors.CallButton,
                        pressedKeyColor = Color.White.copy(alpha = 0.28f),
                        contentColor = Color.White,
                        secondaryContentColor = CallColors.CallSecondaryText,
                        showVoicemailHint = false,
                    )
                }
                TextButton(onClick = { showDialpad = false }, modifier = Modifier.padding(vertical = if (tabletop) 0.dp else 8.dp)) {
                    Text("Hide keypad", color = Color.White)
                }
            }
            Panel.CONTROLS -> if (tabletop) {
                Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(Modifier.widthIn(max = 380.dp)) { controlsGrid() }
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    Spacer(Modifier.weight(1f))
                    ContactRow(call)
                    rttChip(Modifier.padding(start = InCallSpec.ColumnInset, top = 14.dp))
                    if (call.isConference && children.isNotEmpty()) {
                        // TextButton has its own 12dp inner padding, so no extra start inset (a negative one crashes).
                        conferenceButton(Modifier.padding(top = 8.dp))
                        Spacer(Modifier.height(24.dp))
                    } else {
                        Spacer(Modifier.height(64.dp))
                    }
                    controlsGrid()
                    Spacer(Modifier.weight(0.55f))
                }
            }
        }
    }

    val panelArea: @Composable (Modifier, Boolean) -> Unit = { modifier, tabletop ->
        AnimatedContent(
            targetState = panelState,
            transitionSpec = {
                (fadeIn(M3ExpressiveMotion.defaultEffects()) + slideInVertically(M3ExpressiveMotion.defaultSpatial()) { it / 8 })
                    .togetherWith(fadeOut(M3ExpressiveMotion.fastEffects()) + slideOutVertically(M3ExpressiveMotion.fastSpatial()) { it / 8 })
            },
            modifier = modifier,
            label = "panel",
        ) { panel -> panelContent(panel, tabletop) }
    }

    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .trackFold(hinge) { fold = it },
    ) {
        val coverScreen = CoverScreenMath.isSmallCoverWindow(maxWidth.value, maxHeight.value)
        val wide = FoldMath.isWide(maxWidth.value, maxHeight.value)
        val screenHeightPx = constraints.maxHeight.toFloat()
        CallHueBackdrop(Modifier.hazeSource(callHaze))

        CompositionLocalProvider(LocalGlass provides glass.copy(hazeState = callHaze)) {
            // Clamshell cover screen (e.g. Z Flip Flex Window): single-row compact controls +
            // cutout-safe spacing so callers can manage or end calls without unfolding.
            val split = if (coverScreen) null else FoldMath.resolve(fold, wide, screenHeightPx)
            if (coverScreen) {
                CoverInCallLayout(
                    call = call,
                    audio = audio,
                    heldCall = heldCall,
                    panelState = panelState,
                    dtmfDigits = dtmfDigits,
                    transcript = transcript,
                    onDtmfDigit = { digit ->
                        dtmfDigits += digit
                        CallManager.playDtmf(call.id, digit)
                    },
                    onDtmfUp = { CallManager.stopDtmf(call.id) },
                    onShowDialpad = { showDialpad = it },
                    onHideRtt = { showRtt = false },
                    onAudio = { if (audio.bluetoothAvailable) showRoutes = true else CallManager.toggleSpeaker() },
                    onHangUp = { CallManager.hangup(call.id) },
                )
            } else if (split != null) {
                Column(Modifier.fillMaxSize()) {
                    // Upper (upright) half: who you're talking to.
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(with(density) { split.topPx.toDp() })
                            .statusBarsPadding()
                            .padding(horizontal = InCallSpec.SidePadding, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        if (heldCall != null) {
                            HeldCallBanner(heldCall) { CallManager.swap(call.id) }
                            Spacer(Modifier.height(12.dp))
                        }
                        header()
                        if (panelState == Panel.CONTROLS || panelState == Panel.DIALPAD) {
                            Spacer(Modifier.height(20.dp))
                            // Same left edge as the button grid below (mockup alignment).
                            Column(Modifier.widthIn(max = 380.dp)) {
                                ContactRow(call)
                                rttChip(Modifier.padding(start = InCallSpec.ColumnInset, top = 12.dp))
                                conferenceButton(Modifier.padding(top = 4.dp))
                            }
                        }
                    }
                    // Nothing goes in the crease.
                    Spacer(Modifier.height(with(density) { (split.bottomPx - split.topPx).toDp() }))
                    // Lower half: the controls, with hang-up centered below them when there's room
                    // (open flat) or beside them when the half is short (tabletop).
                    val lowerDp = with(density) { (screenHeightPx - split.bottomPx).toDp() }.value
                    val lowerModifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = InCallSpec.SidePadding, vertical = 12.dp)
                    if (FoldMath.hangUpBeside(lowerDp)) {
                        Row(
                            modifier = lowerModifier,
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            panelArea(Modifier.widthIn(max = 440.dp).weight(1f, fill = false).fillMaxHeight(), true)
                            Spacer(Modifier.width(40.dp))
                            HangUpButton(onClick = { CallManager.hangup(call.id) })
                        }
                    } else {
                        Column(modifier = lowerModifier, horizontalAlignment = Alignment.CenterHorizontally) {
                            panelArea(Modifier.widthIn(max = 440.dp).weight(1f), true)
                            Spacer(Modifier.height(16.dp))
                            HangUpButton(onClick = { CallManager.hangup(call.id) })
                            Spacer(Modifier.height(24.dp))
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .imePadding() // RTT keyboard
                        .padding(horizontal = InCallSpec.SidePadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (heldCall != null) {
                        HeldCallBanner(heldCall) { CallManager.swap(call.id) }
                    }
                    Spacer(Modifier.height(if (heldCall != null) 16.dp else 40.dp))
                    header()
                    panelArea(Modifier.weight(1f), false)
                    Spacer(Modifier.height(16.dp))
                    HangUpButton(onClick = { CallManager.hangup(call.id) })
                    Spacer(Modifier.height(40.dp))
                }
            }
        }
    }

    if (showRoutes) {
        ModalBottomSheet(onDismissRequest = { showRoutes = false }) {
            AudioRouteSheet(audio) { route ->
                CallManager.setRoute(route)
                showRoutes = false
            }
        }
    }
    if (showConference) {
        ModalBottomSheet(onDismissRequest = { showConference = false }) {
            ConferenceSheet(children)
        }
    }
    if (call.rttRequestId != null) {
        AlertDialog(
            containerColor = com.rafyvitto.phoneplus.ui.theme.popupDialogColor(),
            onDismissRequest = { CallManager.respondToRtt(call.id, accept = false) },
            icon = { Icon(Icons.Outlined.Keyboard, contentDescription = null) },
            title = { Text("Switch to real-time text?") },
            text = { Text("${call.name ?: "The other person"} wants to use RTT. Text appears as it's typed, and you can keep talking too.") },
            confirmButton = { TextButton(onClick = { CallManager.respondToRtt(call.id, accept = true) }) { Text("Use RTT") } },
            dismissButton = { TextButton(onClick = { CallManager.respondToRtt(call.id, accept = false) }) { Text("Not now") } },
        )
    }
}

internal enum class Panel { CONTROLS, DIALPAD, ACCOUNTS, RTT }

private fun statusText(call: CallInfo): String = when (call.state) {
    CallState.NEW, CallState.CONNECTING -> "Connecting…"
    CallState.DIALING -> "Calling…"
    CallState.SELECT_ACCOUNT -> "Choose SIM for this call"
    CallState.RINGING -> "Incoming call"
    CallState.ACTIVE -> if (call.isConference) "Conference call" else "Ongoing call"
    CallState.HOLDING -> "On hold"
    CallState.DISCONNECTING -> "Hanging up…"
    CallState.DISCONNECTED -> call.disconnectReason ?: "Call ended"
    CallState.UNKNOWN -> ""
}

private fun headerNumber(call: CallInfo): String = when {
    call.isConference -> "Conference"
    call.formattedNumber.isNotBlank() -> call.formattedNumber
    else -> call.title
}

/** Ringed round photo + name + live timer, left-aligned with the first button column. */
@Composable
private fun ContactRow(call: CallInfo) {
    val elapsed by produceState(0L, call.connectTimeMillis, call.state) {
        while (call.state == CallState.ACTIVE && call.connectTimeMillis > 0) {
            value = System.currentTimeMillis() - call.connectTimeMillis
            delay(500)
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = InCallSpec.ColumnInset),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Box(
            modifier = Modifier
                .size(InCallSpec.AvatarRing)
                .border(BorderStroke(1.5.dp, Color.White.copy(alpha = 0.9f)), CircleShape)
                .padding(4.dp),
        ) {
            ContactAvatar(name = call.name, photoUri = call.photoUri, size = InCallSpec.AvatarRing - 8.dp, shape = CircleShape)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = call.name ?: call.formattedNumber.ifBlank { "Unknown caller" },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Medium,
                fontSize = 22.sp,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = when (call.state) {
                    CallState.ACTIVE -> formatTimer(elapsed)
                    else -> call.numberLabel ?: statusText(call)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = CallColors.CallSecondaryText,
            )
        }
    }
}

@Composable
private fun ControlsGrid(
    call: CallInfo,
    audio: AudioInfo,
    hasHeldCall: Boolean,
    onKeypad: () -> Unit,
    onAudio: () -> Unit,
    onAddCall: () -> Unit,
) {
    val active = call.state == CallState.ACTIVE || call.state == CallState.HOLDING
    val audioIcon: ImageVector = when {
        audio.route == CallAudioState.ROUTE_BLUETOOTH -> Icons.Outlined.Bluetooth
        audio.route == CallAudioState.ROUTE_WIRED_HEADSET -> Icons.Outlined.Headset
        else -> Icons.AutoMirrored.Outlined.VolumeUp
    }
    val audioLabel = when {
        audio.bluetoothAvailable && audio.route == CallAudioState.ROUTE_BLUETOOTH -> audio.bluetoothName ?: "Bluetooth"
        audio.bluetoothAvailable -> "Audio"
        else -> "Speaker"
    }
    Column(verticalArrangement = Arrangement.spacedBy(InCallSpec.RowGap)) {
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            CallControlButton(Icons.Outlined.MicOff, "Mute", checked = audio.muted, toggle = true) { CallManager.setMuted(!audio.muted) }
            CallControlButton(Icons.Outlined.Dialpad, "Keypad", onClick = onKeypad)
            CallControlButton(
                audioIcon,
                audioLabel,
                checked = audio.speakerOn || audio.route == CallAudioState.ROUTE_BLUETOOTH,
                toggle = !audio.bluetoothAvailable,
                onClick = onAudio,
            )
        }
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            CallControlButton(Icons.Outlined.AddIcCall, "Add call", enabled = active, onClick = onAddCall)
            CallControlButton(
                Icons.Outlined.Pause,
                if (call.state == CallState.HOLDING) "Resume" else "Hold",
                checked = call.state == CallState.HOLDING,
                toggle = true,
                enabled = call.canHold && active,
            ) { CallManager.toggleHold(call.id) }
            when {
                hasHeldCall && call.canMerge -> CallControlButton(Icons.AutoMirrored.Outlined.CallMerge, "Merge") { CallManager.merge(call.id) }
                hasHeldCall || call.canSwap -> CallControlButton(Icons.Outlined.SwapCalls, "Swap") { CallManager.swap(call.id) }
                else -> CallControlButton(Icons.AutoMirrored.Outlined.CallMerge, "Merge", enabled = call.canMerge) { CallManager.merge(call.id) }
            }
        }
    }
}

/**
 * Round 72dp dark call control with a grey label underneath (mockup). Switching it on morphs the
 * circle into a rounded square and "presses the glass in": the button sinks slightly, its inside
 * darkens with a soft inner shadow along the top and a light rim along the bottom (like a
 * debossed pane), and the icon turns the accent colour. On Frosted / Liquid Glass the button is
 * glass over the hue backdrop.
 */
@Composable
private fun CallControlButton(
    icon: ImageVector,
    label: String,
    checked: Boolean = false,
    toggle: Boolean = false,
    enabled: Boolean = true,
    buttonSize: Dp = InCallSpec.ButtonSize,
    columnWidth: Dp = InCallSpec.ColumnWidth,
    iconSize: Dp = 28.dp,
    onClick: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val compact = buttonSize < InCallSpec.ButtonSize
    val corner by animateDpAsState(
        targetValue = when {
            pressed -> if (compact) 14.dp else 18.dp
            checked -> if (compact) 18.dp else 24.dp
            else -> buttonSize / 2
        },
        animationSpec = M3ExpressiveMotion.fastSpatial(),
        label = "ctlCorner",
    )
    val scale by animateFloatAsState(
        when {
            pressed -> 0.92f
            checked -> 0.95f // sits a little lower than the raised buttons around it
            else -> 1f
        },
        M3ExpressiveMotion.fastSpatial(),
        label = "ctlScale",
    )
    val depth by animateFloatAsState(if (checked) 1f else 0f, M3ExpressiveMotion.fastEffects(), label = "ctlDepth")
    val fg by animateColorAsState(
        if (checked) MaterialTheme.colorScheme.primary else CallColors.OnCallButton,
        M3ExpressiveMotion.fastEffects(),
        label = "ctlFg",
    )
    val shape = RoundedCornerShape(corner)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(columnWidth)
            .graphicsLayer { alpha = if (enabled) 1f else 0.38f }
            .semantics(mergeDescendants = true) {
                contentDescription = label
                role = if (toggle) Role.Switch else Role.Button
                if (toggle) stateDescription = if (checked) "On" else "Off"
            },
    ) {
        Box(
            modifier = Modifier
                .size(buttonSize)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .glassSurface(shape, CallColors.CallButton, tintAlpha = 0.30f)
                .pressedInGlass(depth, corner)
                .clickable(interactionSource = interaction, indication = null, enabled = enabled) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(iconSize))
        }
        Spacer(Modifier.height(if (compact) 6.dp else 10.dp))
        Text(
            label,
            style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyMedium,
            color = CallColors.CallSecondaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Debossed-glass overlay for a switched-on control, scaled by [depth] (0 = flat, 1 = fully pressed
 * in): a darker interior, a soft inner shadow falling from the top edge, and a thin light rim on
 * the bottom edge where light catches the far wall of the dip.
 */
private fun Modifier.pressedInGlass(depth: Float, corner: Dp): Modifier = this.drawWithContent {
    val minDim = minOf(size.width, size.height)
    if (depth > 0.01f && minDim > 0f) {
        val radius = corner.toPx()
        // Darker inside: less light reaches a recessed pane.
        drawRoundRect(Color.Black.copy(alpha = 0.32f * depth), cornerRadius = CornerRadius(radius))
        // Inner shadow: stacked strokes fading inwards, strongest along the top.
        val steps = 7
        val step = 1.3.dp.toPx()
        for (i in 0 until steps) {
            val inset = i * step
            // Compose's inset() throws if the remaining width or height becomes negative
            // (e.g. when a button is momentarily squeezed to 0px during rotation).
            if (inset * 2f >= minDim) break
            val fade = (1f - i / steps.toFloat())
            val shadow = Brush.verticalGradient(
                0f to Color.Black.copy(alpha = 0.34f * fade * depth),
                0.55f to Color.Black.copy(alpha = 0.10f * fade * depth),
                1f to Color.Transparent,
            )
            inset(inset) {
                drawRoundRect(
                    brush = shadow,
                    cornerRadius = CornerRadius((radius - inset).coerceAtLeast(0f)),
                    style = Stroke(width = step * 1.6f),
                )
            }
        }
        // Light rim along the bottom inner edge.
        val rimInset = 1.dp.toPx()
        if (rimInset * 2f < minDim) {
            val rim = Brush.verticalGradient(
                0.55f to Color.Transparent,
                1f to Color.White.copy(alpha = 0.30f * depth),
            )
            inset(rimInset) {
                drawRoundRect(
                    brush = rim,
                    cornerRadius = CornerRadius((radius - rimInset).coerceAtLeast(0f)),
                    style = Stroke(width = 1.4.dp.toPx()),
                )
            }
        }
    }
    drawContent()
}

/** Red 72dp hang-up circle; widens into a pill while pressed. */
@Composable
private fun HangUpButton(onClick: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val width by animateDpAsState(if (pressed) 112.dp else InCallSpec.ButtonSize, M3ExpressiveMotion.fastSpatial(), label = "hangW")
    val glass = LocalGlass.current
    Box(
        modifier = Modifier
            .height(InCallSpec.ButtonSize)
            .width(width)
            .clip(CircleShape)
            .background(CallColors.HangUp)
            .glassEdge(CircleShape, enabled = glass.active, strength = 0.8f)
            .semantics { contentDescription = "End call" }
            .clickable(interactionSource = interaction, indication = null) {
                haptics.performHapticFeedback(HapticFeedbackType.Reject)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.CallEnd, contentDescription = null, tint = CallColors.OnHangUp, modifier = Modifier.size(32.dp))
    }
}

@Composable
private fun HeldCallBanner(held: CallInfo, onSwap: () -> Unit) {
    Row(
        modifier = Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .glassSurface(CircleShape, CallColors.CallButton)
            .clickable(onClick = onSwap)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Outlined.Pause, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
        Column(Modifier.weight(1f)) {
            Text(held.title, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("On hold", style = MaterialTheme.typography.bodySmall, color = CallColors.CallSecondaryText)
        }
        Text("Swap", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun AccountPicker(call: CallInfo) {
    var remember by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Call with", style = MaterialTheme.typography.titleLarge, color = Color.White)
        ExpressiveSegmentedColumn {
            call.accountOptions.forEachIndexed { i, option ->
                ExpressiveSegmentedRow(
                    index = i,
                    count = call.accountOptions.size,
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    onClick = { CallManager.selectAccount(call.id, option.handle, remember) },
                ) {
                    Icon(Icons.Filled.SimCard, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.padding(start = 16.dp)) {
                        Text(option.label, style = MaterialTheme.typography.titleMedium)
                        option.description?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(CircleShape)
                .clickable { remember = !remember }
                .padding(end = 12.dp),
        ) {
            Checkbox(checked = remember, onCheckedChange = { remember = it })
            Text("Remember this choice", style = MaterialTheme.typography.bodyMedium, color = Color.White)
        }
    }
}

@Composable
private fun AudioRouteSheet(audio: AudioInfo, onSelect: (Int) -> Unit) {
    data class Route(val route: Int, val label: String, val icon: ImageVector)
    val routes = buildList {
        if (audio.supportedRoutes and CallAudioState.ROUTE_EARPIECE != 0) add(Route(CallAudioState.ROUTE_EARPIECE, "Phone", Icons.Outlined.PhoneInTalk))
        if (audio.supportedRoutes and CallAudioState.ROUTE_WIRED_HEADSET != 0) add(Route(CallAudioState.ROUTE_WIRED_HEADSET, "Wired headset", Icons.Outlined.Headset))
        if (audio.supportedRoutes and CallAudioState.ROUTE_SPEAKER != 0) add(Route(CallAudioState.ROUTE_SPEAKER, "Speaker", Icons.AutoMirrored.Outlined.VolumeUp))
        if (audio.supportedRoutes and CallAudioState.ROUTE_BLUETOOTH != 0) add(Route(CallAudioState.ROUTE_BLUETOOTH, audio.bluetoothName ?: "Bluetooth", Icons.Outlined.Bluetooth))
    }
    Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Audio output", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 8.dp))
        ExpressiveSegmentedColumn {
            routes.forEachIndexed { i, r ->
                ExpressiveSegmentedRow(index = i, count = routes.size, selected = audio.route == r.route, onClick = { onSelect(r.route) }) {
                    Icon(r.icon, contentDescription = null)
                    Text(r.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 16.dp))
                }
            }
        }
    }
}

@Composable
private fun ConferenceSheet(children: List<CallInfo>) {
    Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Conference participants", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 8.dp))
        ExpressiveSegmentedColumn {
            children.forEachIndexed { i, child ->
                ExpressiveSegmentedRow(index = i, count = children.size) {
                    ContactAvatar(name = child.name, photoUri = child.photoUri, size = 40.dp)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(child.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        if (child.name != null) {
                            Text(child.formattedNumber, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (child.canSeparate) {
                        IconButton(onClick = { CallManager.separate(child.id) }) {
                            Icon(Icons.AutoMirrored.Outlined.CallSplit, contentDescription = "Separate ${child.title}")
                        }
                    }
                    if (child.canDisconnectChild) {
                        IconButton(onClick = { CallManager.hangup(child.id) }) {
                            Icon(Icons.Filled.CallEnd, contentDescription = "Remove ${child.title}", tint = CallColors.HangUp)
                        }
                    }
                }
            }
        }
    }
}

/** Compact in-call layout for flip-phone cover screens (e.g. Galaxy Z Flip Flex Window). */
@Composable
internal fun CoverInCallLayout(
    call: CallInfo,
    audio: AudioInfo,
    heldCall: CallInfo?,
    panelState: Panel,
    dtmfDigits: String,
    transcript: RttTranscript?,
    onDtmfDigit: (Char) -> Unit,
    onDtmfUp: () -> Unit,
    onShowDialpad: (Boolean) -> Unit,
    onHideRtt: () -> Unit,
    onAudio: () -> Unit,
    onHangUp: () -> Unit,
) {
    val elapsed by produceState(0L, call.connectTimeMillis, call.state) {
        while (call.state == CallState.ACTIVE && call.connectTimeMillis > 0) {
            value = System.currentTimeMillis() - call.connectTimeMillis
            delay(500)
        }
    }
    val active = call.state == CallState.ACTIVE || call.state == CallState.HOLDING
    val audioIcon: ImageVector = when {
        audio.route == CallAudioState.ROUTE_BLUETOOTH -> Icons.Outlined.Bluetooth
        audio.route == CallAudioState.ROUTE_WIRED_HEADSET -> Icons.Outlined.Headset
        else -> Icons.AutoMirrored.Outlined.VolumeUp
    }
    val audioLabel = when {
        audio.bluetoothAvailable && audio.route == CallAudioState.ROUTE_BLUETOOTH -> audio.bluetoothName ?: "BT"
        audio.bluetoothAvailable -> "Audio"
        else -> "Speaker"
    }
    val haptics = LocalHapticFeedback.current
    val glass = LocalGlass.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .displayCutoutPadding()
            .imePadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Compact caller header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .border(BorderStroke(1.2.dp, Color.White.copy(alpha = 0.85f)), CircleShape)
                    .padding(3.dp),
            ) {
                ContactAvatar(name = call.name, photoUri = call.photoUri, size = 38.dp, shape = CircleShape)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (panelState == Panel.DIALPAD && dtmfDigits.isNotEmpty()) dtmfDigits else call.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (call.state == CallState.ACTIVE) formatTimer(elapsed) else statusText(call),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (call.state == CallState.HOLDING) MaterialTheme.colorScheme.tertiary else CallColors.CallSecondaryText,
                        maxLines = 1,
                    )
                    CallQualityBadges(call, Modifier.padding(start = 6.dp))
                }
            }
            if (heldCall != null) {
                TextButton(onClick = { CallManager.swap(call.id) }) {
                    Text("Swap", color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        when (panelState) {
            Panel.ACCOUNTS -> Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center,
            ) {
                AccountPicker(call)
            }
            Panel.RTT -> Box(Modifier.weight(1f)) {
                RttPanel(call = call, transcript = transcript ?: RttTranscript(), onHide = onHideRtt)
            }
            Panel.DIALPAD -> Column(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Fit all 4 dialpad rows cleanly into whatever height remains above the camera cutout
                // and "Controls" button, so the bottom row (*, 0 +, #) never clips on Z Flip screens.
                androidx.compose.foundation.layout.BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val gap = 5.dp
                    val keyH = ((maxHeight - gap * 3) / 4f).coerceIn(32.dp, 46.dp)
                    Dialpad(
                        onKeyDown = onDtmfDigit,
                        onKeyUp = { onDtmfUp() },
                        keyHeight = keyH,
                        keyColor = CallColors.CallButton,
                        pressedKeyColor = Color.White.copy(alpha = 0.28f),
                        contentColor = Color.White,
                        secondaryContentColor = CallColors.CallSecondaryText,
                        showVoicemailHint = false,
                        animateIn = false,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable { onShowDialpad(false) }
                        .padding(horizontal = 18.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Controls",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                }
            }
            Panel.CONTROLS -> {
                Spacer(Modifier.weight(1f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    CallControlButton(
                        icon = Icons.Outlined.MicOff,
                        label = "Mute",
                        checked = audio.muted,
                        toggle = true,
                        buttonSize = 52.dp,
                        columnWidth = 68.dp,
                        iconSize = 22.dp,
                    ) { CallManager.setMuted(!audio.muted) }
                    CallControlButton(
                        icon = audioIcon,
                        label = audioLabel,
                        checked = audio.speakerOn || audio.route == CallAudioState.ROUTE_BLUETOOTH,
                        toggle = !audio.bluetoothAvailable,
                        buttonSize = 52.dp,
                        columnWidth = 68.dp,
                        iconSize = 22.dp,
                        onClick = onAudio,
                    )
                    CallControlButton(
                        icon = Icons.Outlined.Dialpad,
                        label = "Keypad",
                        buttonSize = 52.dp,
                        columnWidth = 68.dp,
                        iconSize = 22.dp,
                        onClick = { onShowDialpad(true) },
                    )
                    CallControlButton(
                        icon = Icons.Outlined.Pause,
                        label = if (call.state == CallState.HOLDING) "Resume" else "Hold",
                        checked = call.state == CallState.HOLDING,
                        toggle = true,
                        enabled = call.canHold && active,
                        buttonSize = 52.dp,
                        columnWidth = 68.dp,
                        iconSize = 22.dp,
                    ) { CallManager.toggleHold(call.id) }
                }
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .height(52.dp)
                        .width(148.dp)
                        .clip(CircleShape)
                        .background(CallColors.HangUp)
                        .glassEdge(CircleShape, enabled = glass.active, strength = 0.8f)
                        .semantics { contentDescription = "End call" }
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.Reject)
                            onHangUp()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.CallEnd, contentDescription = null, tint = CallColors.OnHangUp, modifier = Modifier.size(26.dp))
                }
            }
        }
    }
}

/** Shown briefly after the last call ends, before the activity finishes. */
@Composable
fun CallEndedScreen(last: CallInfo?) {
    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        val compact = CoverScreenMath.isSmallCoverWindow(maxWidth.value, maxHeight.value)
        CallHueBackdrop()
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .navigationBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val ringSize = if (compact) 72.dp else 104.dp
            val avatarSize = if (compact) 64.dp else 96.dp
            androidx.compose.animation.AnimatedVisibility(visible = true, enter = scaleIn(M3ExpressiveMotion.fastSpatial()) + fadeIn()) {
                Box(
                    modifier = Modifier
                        .size(ringSize)
                        .border(BorderStroke(1.5.dp, Color.White.copy(alpha = 0.9f)), CircleShape)
                        .padding(4.dp),
                ) {
                    ContactAvatar(name = last?.name, photoUri = last?.photoUri, size = avatarSize, shape = CircleShape)
                }
            }
            Spacer(Modifier.height(if (compact) 10.dp else 16.dp))
            Text(
                text = last?.title ?: "",
                style = if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                last?.disconnectReason?.takeIf { it.isNotBlank() } ?: "Call ended",
                style = MaterialTheme.typography.bodyMedium,
                color = CallColors.CallSecondaryText,
            )
            if (last != null && last.connectTimeMillis > 0) {
                Text(
                    formatTimer(System.currentTimeMillis() - last.connectTimeMillis),
                    style = MaterialTheme.typography.labelLarge,
                    color = CallColors.CallSecondaryText,
                )
            }
        }
    }
}
