package com.rafyvitto.phoneplus.ui.call

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Precision
import coil3.size.Size
import com.rafyvitto.phoneplus.data.CallerPhotoLoader
import com.rafyvitto.phoneplus.data.CoverAnswerStyle
import com.rafyvitto.phoneplus.telecom.CallInfo
import com.rafyvitto.phoneplus.telecom.CallManager
import com.rafyvitto.phoneplus.telecom.CoverScreenMath
import com.rafyvitto.phoneplus.ui.components.ContactAvatar
import com.rafyvitto.phoneplus.ui.components.GrayscaleFilter
import com.rafyvitto.phoneplus.ui.theme.CallColors
import com.rafyvitto.phoneplus.ui.theme.ExpressiveSegmentedColumn
import com.rafyvitto.phoneplus.ui.theme.ExpressiveSegmentedRow
import com.rafyvitto.phoneplus.ui.theme.M3ExpressiveMotion
import com.rafyvitto.phoneplus.ui.theme.M3ExpressivePolygons
import com.rafyvitto.phoneplus.ui.theme.LocalGlass
import com.rafyvitto.phoneplus.ui.theme.glassSurface
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Incoming call screen (left mockup): full-bleed caller photo, name + number on top, a pulsing
 * answer orb (swipe up to answer, down to decline) and red Decline / blue Message pills at the bottom.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IncomingCallScreen(
    call: CallInfo,
    otherCall: CallInfo?,
    quickResponses: List<String>,
    grayscalePhoto: Boolean,
    showLocation: Boolean,
    coverAnswerStyle: CoverAnswerStyle = CoverAnswerStyle.TAP,
) {
    var showMessages by remember { mutableStateOf(false) }
    val subtitle = remember(call) {
        buildString {
            if (call.name != null) {
                call.numberLabel?.let { append(it).append(' ') }
                append(call.formattedNumber)
            } else {
                append("Incoming call")
            }
        }
    }

    val backdropHaze = rememberHazeState()
    val glass = LocalGlass.current
    // Book-style foldable half-open on a table: caller on the upright half, answer controls on the flat half.
    val hinge = tabletopHinge()
    var fold by remember { mutableStateOf<FoldSplit?>(null) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(CallColors.CallBackground)
            .trackFold(hinge) { fold = it },
    ) {
        val coverScreen = CoverScreenMath.isSmallCoverWindow(maxWidth.value, maxHeight.value)
        val wide = FoldMath.isWide(maxWidth.value, maxHeight.value)
        val screenHeightPx = constraints.maxHeight.toFloat()
        // Split & cover layouts draw their own compact avatar so it never sits on a fold or crowds controls.
        val split = if (coverScreen) null else FoldMath.resolve(fold, wide, screenHeightPx)
        val splitLayout = split != null
        Box(Modifier.fillMaxSize().hazeSource(backdropHaze)) {
            CallerBackdrop(call = call, grayscale = grayscalePhoto, showAvatar = !splitLayout && !coverScreen)
        }

        CompositionLocalProvider(LocalGlass provides glass.copy(hazeState = backdropHaze)) {
        // Clamshell cover screen (e.g. Z Flip Flex Window): compact cutout-safe layout with
        // configurable Tap or Slide Answer (left, routes to speakerphone) and Decline (right).
        if (coverScreen) {
            CoverIncomingCallLayout(
                call = call,
                subtitle = subtitle,
                showLocation = showLocation,
                otherCall = otherCall,
                answerStyle = coverAnswerStyle,
                onAnswer = { CallManager.answer(call.id, autoSpeaker = true) },
                onDecline = { CallManager.reject(call.id) },
                onMessage = { showMessages = true },
            )
        } else if (split != null) {
            Column(Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(with(density) { split.topPx.toDp() })
                        .statusBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    if (call.photoUri == null) {
                        ContactAvatar(
                            name = call.name,
                            photoUri = null,
                            size = 104.dp,
                            shape = M3ExpressivePolygons.Cookie12Sided,
                        )
                        Spacer(Modifier.height(16.dp))
                    }
                    CallerInfo(call, subtitle, showLocation, otherCall)
                }
                Spacer(Modifier.height(with(density) { (split.bottomPx - split.topPx).toDp() }))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ActionPill(icon = Icons.Filled.CallEnd, label = "Decline", color = CallColors.HangUp) { CallManager.reject(call.id) }
                    AnswerOrb(
                        onAnswer = { CallManager.answer(call.id) },
                        onDecline = { CallManager.reject(call.id) },
                    )
                    ActionPill(icon = Icons.Outlined.ChatBubbleOutline, label = "Message", color = CallColors.Message) { showMessages = true }
                }
            }
        } else
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(40.dp))
            CallerInfo(call, subtitle, showLocation, otherCall)

            Spacer(Modifier.weight(1f))
            AnswerOrb(
                onAnswer = { CallManager.answer(call.id) },
                onDecline = { CallManager.reject(call.id) },
            )
            Spacer(Modifier.height(36.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ActionPill(icon = Icons.Filled.CallEnd, label = "Decline", color = CallColors.HangUp) { CallManager.reject(call.id) }
                ActionPill(icon = Icons.Outlined.ChatBubbleOutline, label = "Message", color = CallColors.Message) { showMessages = true }
            }
            Spacer(Modifier.height(28.dp))
        }
        }
    }

    if (showMessages) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { showMessages = false }, sheetState = sheetState) {
            QuickResponseSheet(
                responses = quickResponses,
                onSend = { msg ->
                    showMessages = false
                    CallManager.reject(call.id, msg)
                },
            )
        }
    }
}

/**
 * Compact incoming-call layout for flip-phone cover screens (e.g. Galaxy Z Flip 5/6/7 Flex Window,
 * Motorola Razr). Respects display cutouts (camera folder notch) and uses large one-tap Answer /
 * Decline controls with auto-speakerphone instead of a tall vertical swipe track.
 */
@Composable
internal fun CoverIncomingCallLayout(
    call: CallInfo,
    subtitle: String,
    showLocation: Boolean,
    otherCall: CallInfo?,
    answerStyle: CoverAnswerStyle = CoverAnswerStyle.TAP,
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
    onMessage: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val pulse = rememberInfiniteTransition(label = "coverPulse")
    val answerScale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "coverAnswerScale",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .displayCutoutPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = call.title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.86f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        val meta = listOfNotNull(call.location?.takeIf { showLocation }, call.accountLabel).joinToString(" · ")
        if (meta.isNotBlank()) {
            Text(
                text = meta,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.70f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }

        call.screeningWarning?.let { warning ->
            Spacer(Modifier.height(6.dp))
            Surface(shape = CircleShape, color = CallColors.Warning.copy(alpha = 0.92f), contentColor = Color(0xFF231A00)) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Filled.Warning, contentDescription = null, modifier = Modifier.size(14.dp))
                    Text(warning, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        if (otherCall != null) {
            Spacer(Modifier.height(6.dp))
            Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.16f), contentColor = Color.White) {
                Text(
                    text = "Holds ${otherCall.title}",
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }

        Spacer(Modifier.weight(1f))

        if (call.photoUri == null) {
            ContactAvatar(
                name = call.name,
                photoUri = null,
                size = if (answerStyle == CoverAnswerStyle.SLIDE) 72.dp else 88.dp,
                shape = M3ExpressivePolygons.Cookie12Sided,
            )
            Spacer(Modifier.weight(1f))
        }

        if (answerStyle == CoverAnswerStyle.SLIDE) {
            CoverSlideAnswerBar(
                onAnswer = onAnswer,
                onDecline = onDecline,
                onMessage = onMessage,
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom,
            ) {
                CoverIncomingButton(
                    icon = Icons.Filled.Call,
                    label = "Answer",
                    color = CallColors.Answer,
                    size = 64.dp,
                    iconSize = 28.dp,
                    pulseScale = answerScale,
                ) {
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    onAnswer()
                }
                CoverIncomingButton(
                    icon = Icons.Outlined.ChatBubbleOutline,
                    label = "Reply",
                    color = CallColors.Message,
                    size = 50.dp,
                    iconSize = 21.dp,
                ) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onMessage()
                }
                CoverIncomingButton(
                    icon = Icons.Filled.CallEnd,
                    label = "Decline",
                    color = CallColors.HangUp,
                    size = 62.dp,
                    iconSize = 26.dp,
                ) {
                    haptics.performHapticFeedback(HapticFeedbackType.Reject)
                    onDecline()
                }
            }
        }
    }
}

/**
 * Dual-handle slide bar for flip cover screens: slide the green Answer handle on the left toward
 * the right to answer, or slide the red Decline handle on the right toward the left to decline.
 * Prevents accidental pocket answers while keeping quick-reply one tap away above the track.
 */
@Composable
internal fun CoverSlideAnswerBar(
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
    onMessage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val answerDrag = remember { Animatable(0f) }
    val declineDrag = remember { Animatable(0f) }
    var hint by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Compact quick-reply pill above the slide track
        Surface(
            shape = CircleShape,
            color = Color.Transparent,
            contentColor = Color.White,
            modifier = Modifier
                .glassSurface(CircleShape, CallColors.Message, tintAlpha = 0.65f, refraction = 0.35f, accent = true)
                .clickable {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onMessage()
                },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                Text("Reply", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            }
        }

        val handleSize = 58.dp
        val trackPad = 4.dp
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(handleSize + trackPad * 2)
                .glassSurface(CircleShape, Color.White.copy(alpha = 0.14f), tintAlpha = 0.22f, refraction = 0.30f)
                .padding(trackPad)
                .semantics {
                    customActions = listOf(
                        CustomAccessibilityAction("Answer") { onAnswer(); true },
                        CustomAccessibilityAction("Decline") { onDecline(); true },
                    )
                },
        ) {
            val maxTravelPx = with(density) { (maxWidth - handleSize).coerceAtLeast(1.dp).toPx() }
            val answerProgress = (answerDrag.value / maxTravelPx).coerceIn(0f, 1f)
            val declineProgress = (-declineDrag.value / maxTravelPx).coerceIn(0f, 1f)
            val answerCommitted = CoverScreenMath.slideCommitted(answerDrag.value, maxTravelPx)
            val declineCommitted = CoverScreenMath.slideCommitted(declineDrag.value, maxTravelPx)

            // Tinted track wash following whichever handle is being slid
            if (answerProgress > 0.02f || declineProgress > 0.02f) {
                val washColor = if (answerProgress >= declineProgress) {
                    CallColors.Answer.copy(alpha = 0.42f * answerProgress)
                } else {
                    CallColors.HangUp.copy(alpha = 0.42f * declineProgress)
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(washColor),
                )
            }

            // Center guidance label
            val centerText = when {
                answerCommitted -> "Release to answer"
                declineCommitted -> "Release to decline"
                answerProgress > 0.05f -> "Slide right ›"
                declineProgress > 0.05f -> "‹ Slide left"
                else -> hint ?: "Slide"
            }
            Text(
                text = centerText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 1,
                modifier = Modifier.align(Alignment.Center),
            )

            // Green Answer handle (left -> slide right)
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset { IntOffset(answerDrag.value.roundToInt(), 0) }
                    .size(handleSize)
                    .graphicsLayer { alpha = (1f - declineProgress * 1.4f).coerceIn(0f, 1f) }
                    .clip(CircleShape)
                    .background(CallColors.Answer)
                    .semantics { contentDescription = "Slide right to answer" }
                    .clickable {
                        hint = "Slide right to answer"
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    .pointerInput(maxTravelPx) {
                        detectHorizontalDragGestures(
                            onDragStart = { hint = null },
                            onHorizontalDrag = { change, dx ->
                                change.consume()
                                scope.launch {
                                    answerDrag.snapTo((answerDrag.value + dx).coerceIn(0f, maxTravelPx))
                                }
                            },
                            onDragEnd = {
                                if (CoverScreenMath.slideCommitted(answerDrag.value, maxTravelPx)) {
                                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                    onAnswer()
                                } else {
                                    scope.launch { answerDrag.animateTo(0f, M3ExpressiveMotion.fastSpatial()) }
                                }
                            },
                            onDragCancel = {
                                scope.launch { answerDrag.animateTo(0f, M3ExpressiveMotion.fastSpatial()) }
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Call, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
            }

            // Red Decline handle (right -> slide left)
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset { IntOffset(declineDrag.value.roundToInt(), 0) }
                    .size(handleSize)
                    .graphicsLayer { alpha = (1f - answerProgress * 1.4f).coerceIn(0f, 1f) }
                    .clip(CircleShape)
                    .background(CallColors.HangUp)
                    .semantics { contentDescription = "Slide left to decline" }
                    .clickable {
                        hint = "Slide left to decline"
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    .pointerInput(maxTravelPx) {
                        detectHorizontalDragGestures(
                            onDragStart = { hint = null },
                            onHorizontalDrag = { change, dx ->
                                change.consume()
                                scope.launch {
                                    declineDrag.snapTo((declineDrag.value + dx).coerceIn(-maxTravelPx, 0f))
                                }
                            },
                            onDragEnd = {
                                if (CoverScreenMath.slideCommitted(declineDrag.value, maxTravelPx)) {
                                    haptics.performHapticFeedback(HapticFeedbackType.Reject)
                                    onDecline()
                                } else {
                                    scope.launch { declineDrag.animateTo(0f, M3ExpressiveMotion.fastSpatial()) }
                                }
                            },
                            onDragCancel = {
                                scope.launch { declineDrag.animateTo(0f, M3ExpressiveMotion.fastSpatial()) }
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.CallEnd, contentDescription = null, tint = Color.White, modifier = Modifier.size(25.dp))
            }
        }
    }
}

@Composable
private fun CoverIncomingButton(
    icon: ImageVector,
    label: String,
    color: Color,
    size: androidx.compose.ui.unit.Dp,
    iconSize: androidx.compose.ui.unit.Dp,
    pulseScale: Float = 1f,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(76.dp),
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = pulseScale
                    scaleY = pulseScale
                }
                .glassSurface(CircleShape, color, tintAlpha = 0.85f, refraction = 0.35f, accent = true)
                .semantics { contentDescription = label }
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(iconSize))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = Color.White,
            maxLines = 1,
        )
    }
}

/** Caller name, number, location, screening warning and the "answering holds…" note. */
@Composable
private fun CallerInfo(call: CallInfo, subtitle: String, showLocation: Boolean, otherCall: CallInfo?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = call.title,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
            )
            val meta = listOfNotNull(call.location?.takeIf { showLocation }, call.accountLabel).joinToString(" · ")
            if (meta.isNotBlank()) {
                Text(meta, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.65f))
            }
            call.screeningWarning?.let { warning ->
                Spacer(Modifier.height(12.dp))
                Surface(shape = CircleShape, color = CallColors.Warning.copy(alpha = 0.92f), contentColor = Color(0xFF231A00)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(warning, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            if (otherCall != null) {
                Spacer(Modifier.height(12.dp))
                Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.14f), contentColor = Color.White) {
                    Text(
                        "Answering holds your call with ${otherCall.title}",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
    }
}

@Composable
internal fun CallerBackdrop(call: CallInfo, grayscale: Boolean, showAvatar: Boolean = true) {
    val context = LocalContext.current
    val highResBitmap by produceState<android.graphics.Bitmap?>(
        initialValue = null,
        key1 = call.contactId,
        key2 = call.lookupKey,
        key3 = call.photoUri,
    ) {
        if (call.contactId == null && call.photoUri.isNullOrBlank()) return@produceState
        CallerPhotoLoader.observeHighResPhoto(
            context = context,
            contactId = call.contactId,
            lookupKey = call.lookupKey,
            photoUri = call.photoUri,
        ).collect { bitmap ->
            if (bitmap != null) value = bitmap
        }
    }

    val bitmap = highResBitmap
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            colorFilter = if (grayscale) GrayscaleFilter else null,
            filterQuality = FilterQuality.High,
            modifier = Modifier.fillMaxSize(),
        )
    } else if (call.photoUri != null) {
        // Immediate fallback while high-res DisplayPhoto / server image loads: request ORIGINAL
        // resolution so Coil never serves a small cached contact-list thumbnail.
        val request = remember(context, call.photoUri) {
            ImageRequest.Builder(context)
                .data(call.photoUri)
                .size(Size.ORIGINAL)
                .precision(Precision.EXACT)
                .build()
        }
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            colorFilter = if (grayscale) GrayscaleFilter else null,
            filterQuality = FilterQuality.High,
            modifier = Modifier.fillMaxSize(),
        )
    } else {
        // No photo: drifting hue blur with a large M3 Expressive cookie avatar.
        CallHueBackdrop(intensity = 0.30f)
        if (showAvatar) Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            ContactAvatar(
                name = call.name,
                photoUri = null,
                size = 200.dp,
                shape = M3ExpressivePolygons.Cookie12Sided,
                modifier = Modifier.offset(y = (-60).dp),
            )
        }
    }
    // Legibility scrims (top for the name, bottom for the controls).
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.72f),
                    0.28f to Color.Transparent,
                    0.55f to Color.Transparent,
                    1f to Color.Black.copy(alpha = 0.85f),
                ),
            ),
    )
}

/**
 * Pulsing concentric rings around a white answer button. Dragging up morphs it green and answers
 * past the threshold; dragging down morphs it red and declines. Spring-returns otherwise.
 */
@Composable
private fun AnswerOrb(onAnswer: () -> Unit, onDecline: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val thresholdPx = with(density) { 110.dp.toPx() }
    val offset = remember { Animatable(0f) }
    var showHint by remember { mutableStateOf(false) }
    var committed by remember { mutableStateOf(false) }

    val pulse = rememberInfiniteTransition(label = "pulse")
    val ring by pulse.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart),
        label = "ring",
    )
    val nudge by pulse.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "nudge",
    )

    val progress = (offset.value / thresholdPx).coerceIn(-1f, 1f)
    val answerColor = CallColors.Answer
    val declineColor = CallColors.HangUp
    val orbColor by animateColorAsState(
        when {
            progress < -0.15f -> lerp(Color.White, answerColor, (-progress).coerceIn(0f, 1f))
            progress > 0.15f -> lerp(Color.White, declineColor, progress.coerceIn(0f, 1f))
            else -> Color.White
        },
        M3ExpressiveMotion.fastEffects(),
        label = "orb",
    )
    val iconTint = if (abs(progress) > 0.5f) Color.White else if (progress > 0.15f) declineColor else answerColor
    val idleBob = if (offset.value == 0f && !committed) -nudge * with(density) { 8.dp.toPx() } else 0f

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedVisibility(visible = showHint, enter = fadeIn(), exit = fadeOut()) {
            Text(
                "Swipe up to answer · down to decline",
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(bottom = 12.dp),
            )
        }
        Box(
            modifier = Modifier
                .size(230.dp)
                .semantics {
                    contentDescription = "Incoming call. Swipe up to answer, down to decline."
                    customActions = listOf(
                        CustomAccessibilityAction("Answer") { onAnswer(); true },
                        CustomAccessibilityAction("Decline") { onDecline(); true },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            // Outer pulsing ring
            Box(
                Modifier
                    .size(230.dp)
                    .graphicsLayer {
                        val s = 0.75f + 0.25f * ring
                        scaleX = s
                        scaleY = s
                        alpha = (1f - ring) * 0.5f
                    }
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.18f)),
            )
            Box(
                Modifier
                    .size(170.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f)),
            )
            Box(
                Modifier
                    .size(124.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f)),
            )
            Box(
                modifier = Modifier
                    .offset { IntOffset(0, (offset.value + idleBob).roundToInt()) }
                    .size(76.dp)
                    .graphicsLayer {
                        val s = 1f + 0.12f * abs(progress)
                        scaleX = s
                        scaleY = s
                    }
                    .clip(CircleShape)
                    .background(orbColor)
                    .clickable {
                        showHint = true
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = { showHint = true },
                            onVerticalDrag = { change, dy ->
                                change.consume()
                                scope.launch {
                                    val next = (offset.value + dy).coerceIn(-thresholdPx * 1.4f, thresholdPx * 1.4f)
                                    offset.snapTo(next)
                                }
                            },
                            onDragEnd = {
                                val v = offset.value
                                when {
                                    v <= -thresholdPx -> {
                                        committed = true
                                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                        onAnswer()
                                    }
                                    v >= thresholdPx -> {
                                        committed = true
                                        haptics.performHapticFeedback(HapticFeedbackType.Reject)
                                        onDecline()
                                    }
                                    else -> scope.launch { offset.animateTo(0f, M3ExpressiveMotion.fastSpatial()) }
                                }
                            },
                            onDragCancel = { scope.launch { offset.animateTo(0f, M3ExpressiveMotion.fastSpatial()) } },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                val icon: ImageVector = if (progress > 0.15f) Icons.Filled.CallEnd else Icons.Filled.Call
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier
                        .size(34.dp)
                        .rotate(if (progress > 0.15f) 0f else -12f * nudge),
                )
            }
        }
    }
}

/**
 * Coloured action pill (red Decline, blue Message): solid on Material 3 Expressive, coloured
 * frosted / liquid glass over the caller photo on the glass designs. White label either way.
 */
@Composable
private fun ActionPill(icon: ImageVector, label: String, color: Color, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = Color.White,
        modifier = Modifier
            .glassSurface(CircleShape, color, tintAlpha = 0.62f, refraction = 0.45f, accent = true)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun QuickResponseSheet(responses: List<String>, onSend: (String) -> Unit) {
    var custom by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp)
            .imePadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Reply with a message", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 8.dp))
        ExpressiveSegmentedColumn {
            responses.forEachIndexed { i, text ->
                ExpressiveSegmentedRow(index = i, count = responses.size, onClick = { onSend(text) }) {
                    Text(text, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = custom,
                onValueChange = { custom = it },
                placeholder = { Text("Write your own…") },
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { if (custom.isNotBlank()) onSend(custom.trim()) }, enabled = custom.isNotBlank()) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
            }
        }
    }
}
