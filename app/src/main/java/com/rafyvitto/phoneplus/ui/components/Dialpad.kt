package com.rafyvitto.phoneplus.ui.components

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.drawBehind
import com.rafyvitto.phoneplus.ui.theme.LocalGlass
import com.rafyvitto.phoneplus.ui.theme.glassBorder
import com.rafyvitto.phoneplus.ui.theme.glassSheen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Voicemail
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rafyvitto.phoneplus.ui.theme.M3ExpressiveMotion

private val KEYS = listOf(
    listOf('1' to "", '2' to "ABC", '3' to "DEF"),
    listOf('4' to "GHI", '5' to "JKL", '6' to "MNO"),
    listOf('7' to "PQRS", '8' to "TUV", '9' to "WXYZ"),
    listOf('*' to "", '0' to "+", '#' to ""),
)

/**
 * 4x3 M3 Expressive dialpad. Keys are full pills at rest and morph into rounded squares while
 * pressed (fastSpatial), with color landing on fastEffects. [onKeyDown] fires on touch-down
 * (like the stock dialer) and [onKeyUp] on release so DTMF tones can be held.
 *
 * Animation: when [animateIn] is true the keys cascade in diagonally from the top-left (springing
 * up, scaling and fading in), and every press sends a soft ripple ring out from the key centre.
 * On glass design systems the keys get the Frosted / Liquid Glass rim.
 */
@Composable
fun Dialpad(
    onKeyDown: (Char) -> Unit,
    modifier: Modifier = Modifier,
    onKeyUp: (Char) -> Unit = {},
    onLongPress: (Char) -> Unit = {},
    keyHeight: Dp = 64.dp,
    keyColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    pressedKeyColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    secondaryContentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    showVoicemailHint: Boolean = true,
    haptics: Boolean = true,
    animateIn: Boolean = true,
) {
    val compact = keyHeight < 52.dp
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 10.dp),
    ) {
        KEYS.forEachIndexed { rowIndex, row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                row.forEachIndexed { colIndex, (digit, letters) ->
                    DialpadKey(
                        entranceDelayMs = if (animateIn) DialpadMotion.entranceDelayMs(rowIndex, colIndex) else -1L,
                        digit = digit,
                        letters = letters,
                        onKeyDown = onKeyDown,
                        onKeyUp = onKeyUp,
                        onLongPress = onLongPress,
                        height = keyHeight,
                        keyColor = keyColor,
                        pressedKeyColor = pressedKeyColor,
                        contentColor = contentColor,
                        secondaryContentColor = secondaryContentColor,
                        showVoicemail = showVoicemailHint && digit == '1',
                        haptics = haptics,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/** Timing for the dialpad cascade, JVM unit-testable. */
object DialpadMotion {
    const val ROW_STEP_MS = 38L
    const val COLUMN_STEP_MS = 22L
    const val RIPPLE_MS = 460

    /** Diagonal cascade: keys further down and to the right start a little later. */
    fun entranceDelayMs(row: Int, column: Int): Long = row * ROW_STEP_MS + column * COLUMN_STEP_MS
}

@Composable
private fun DialpadKey(
    entranceDelayMs: Long,
    digit: Char,
    letters: String,
    onKeyDown: (Char) -> Unit,
    onKeyUp: (Char) -> Unit,
    onLongPress: (Char) -> Unit,
    height: Dp,
    keyColor: Color,
    pressedKeyColor: Color,
    contentColor: Color,
    secondaryContentColor: Color,
    showVoicemail: Boolean,
    haptics: Boolean,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf(false) }
    val down by rememberUpdatedState(onKeyDown)
    val up by rememberUpdatedState(onKeyUp)
    val long by rememberUpdatedState(onLongPress)
    val corner by animateDpAsState(if (pressed) 18.dp else height / 2, M3ExpressiveMotion.fastSpatial(), label = "keyCorner")
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, M3ExpressiveMotion.fastSpatial(), label = "keyScale")
    val bg by animateColorAsState(if (pressed) pressedKeyColor else keyColor, M3ExpressiveMotion.fastEffects(), label = "keyBg")
    val glass = LocalGlass.current
    val keyShape = RoundedCornerShape(corner)

    // Cascade entrance (springs with a little overshoot) and press ripple ring.
    val appear = remember { Animatable(if (entranceDelayMs >= 0) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (entranceDelayMs >= 0) {
            delay(entranceDelayMs)
            appear.animateTo(1f, M3ExpressiveMotion.defaultSpatial())
        }
    }
    val ripple = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val rippleColor = contentColor

    Box(
        modifier = modifier
            .height(height)
            .graphicsLayer {
                val p = appear.value
                val entranceScale = 0.72f + 0.28f * p
                scaleX = scale * entranceScale
                scaleY = scale * entranceScale
                alpha = p.coerceIn(0f, 1f)
                translationY = (1f - p) * 26.dp.toPx()
            }
            .clip(keyShape)
            .background(bg)
            .then(
                if (glass.active || glass.isAurora || glass.isRedCrimson) {
                    val border = glassBorder(glass)
                    Modifier.glassSheen(glass).then(if (border != null) Modifier.border(border, keyShape) else Modifier)
                } else {
                    Modifier
                },
            )
            .drawBehind {
                val p = ripple.value
                if (p < 1f) {
                    drawCircle(
                        color = rippleColor.copy(alpha = 0.22f * (1f - p)),
                        radius = size.maxDimension * (0.18f + 0.62f * p),
                    )
                }
            }
            .semantics {
                contentDescription = if (letters.isNotEmpty() && digit != '0') "$digit $letters" else digit.toString()
                role = Role.Button
                onClick {
                    down(digit)
                    up(digit)
                    true
                }
            }
            .pointerInput(digit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        scope.launch {
                            ripple.snapTo(0f)
                            ripple.animateTo(1f, tween(DialpadMotion.RIPPLE_MS, easing = FastOutSlowInEasing))
                        }
                        if (haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        down(digit)
                        tryAwaitRelease()
                        pressed = false
                        up(digit)
                    },
                    onLongPress = {
                        if (haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        long(digit)
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        val compact = height < 52.dp
        val extraCompact = height < 40.dp
        val noFontPad = PlatformTextStyle(includeFontPadding = false)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = digit.toString(),
                color = contentColor,
                fontSize = when {
                    extraCompact -> 16.sp
                    compact -> 18.sp
                    else -> 28.sp
                },
                lineHeight = when {
                    extraCompact -> 17.sp
                    compact -> 19.sp
                    else -> 32.sp
                },
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.headlineMedium.copy(
                    platformStyle = if (compact) noFontPad else null,
                ),
            )
            when {
                showVoicemail -> Icon(
                    Icons.Filled.Voicemail,
                    contentDescription = null,
                    tint = secondaryContentColor,
                    modifier = Modifier.height(if (compact) 10.dp else 12.dp),
                )
                letters.isNotEmpty() -> Text(
                    text = letters,
                    color = secondaryContentColor,
                    style = MaterialTheme.typography.labelSmall.copy(
                        platformStyle = if (compact) noFontPad else null,
                    ),
                    fontSize = when {
                        extraCompact -> 8.5.sp
                        compact -> 9.sp
                        else -> 11.sp
                    },
                    lineHeight = when {
                        extraCompact -> 9.5.sp
                        compact -> 10.sp
                        else -> 14.sp
                    },
                    fontWeight = FontWeight.Bold,
                    letterSpacing = if (compact) 0.7.sp else 1.2.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Local DTMF feedback tones for the dialer (not sent over the network). */
class DialTonePlayer(private val audioManager: AudioManager?) {
    private val generator: ToneGenerator? = runCatching { ToneGenerator(AudioManager.STREAM_DTMF, 70) }.getOrNull()

    fun start(digit: Char) {
        if (audioManager?.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        val tone = when (digit) {
            in '0'..'9' -> ToneGenerator.TONE_DTMF_0 + (digit - '0')
            '*' -> ToneGenerator.TONE_DTMF_S
            '#' -> ToneGenerator.TONE_DTMF_P
            else -> return
        }
        generator?.startTone(tone, 150)
    }

    fun stop() {
        generator?.stopTone()
    }

    fun release() {
        generator?.release()
    }
}

@Composable
fun rememberDialTonePlayer(): DialTonePlayer {
    val context = LocalContext.current
    val player = remember { DialTonePlayer(context.getSystemService(AudioManager::class.java)) }
    DisposableEffect(player) { onDispose { player.release() } }
    return player
}
