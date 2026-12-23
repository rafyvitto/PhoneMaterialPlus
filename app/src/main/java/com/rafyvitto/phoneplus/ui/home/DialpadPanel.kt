package com.rafyvitto.phoneplus.ui.home

import android.content.ClipboardManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import com.rafyvitto.phoneplus.ui.theme.LocalGlass
import com.rafyvitto.phoneplus.ui.theme.glassSurface
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rafyvitto.phoneplus.data.PhoneNumbers
import com.rafyvitto.phoneplus.telecom.CallManager
import com.rafyvitto.phoneplus.ui.SearchResult
import com.rafyvitto.phoneplus.ui.components.ContactAvatar
import com.rafyvitto.phoneplus.ui.components.Dialpad
import com.rafyvitto.phoneplus.ui.components.PhoneIntents
import com.rafyvitto.phoneplus.ui.components.rememberDialTonePlayer
import com.rafyvitto.phoneplus.ui.theme.CallColors
import com.rafyvitto.phoneplus.ui.theme.ExpressiveSegmentedColumn
import com.rafyvitto.phoneplus.ui.theme.ExpressiveSegmentedRow
import com.rafyvitto.phoneplus.ui.theme.M3ExpressiveMotion

/**
 * Bottom dialpad panel: T9 suggestions, auto-sizing formatted number, M3 Expressive morphing keys
 * and a pill call button. Long-press 0 for '+', long-press 1 for voicemail, long-press backspace to clear.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DialpadPanel(
    number: String,
    onNumberChange: (String) -> Unit,
    suggestions: List<SearchResult>,
    lastDialed: String?,
    tones: Boolean,
    haptics: Boolean,
    onCall: (String) -> Unit,
    onHide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val tonePlayer = rememberDialTonePlayer()
    val haptic = LocalHapticFeedback.current
    val display = remember(number) {
        if (number.all { it.isDigit() || it == '+' } && number.length > 3) PhoneNumbers.format(context, number) else number
    }

    // Each typed digit makes the number "pop" (quick spring overshoot).
    val bump = remember { Animatable(1f) }
    var lastLength by remember { mutableIntStateOf(number.length) }
    LaunchedEffect(number.length) {
        val grew = number.length > lastLength
        lastLength = number.length
        if (grew) {
            bump.snapTo(1.08f)
            bump.animateTo(1f, M3ExpressiveMotion.fastSpatial())
        }
    }

    val glass = LocalGlass.current
    val panelShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    Surface(
        shape = panelShape,
        color = if (glass.active) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = if (glass.active) 0.dp else 2.dp,
        shadowElevation = if (glass.active) 0.dp else 12.dp,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (glass.active) {
                    Modifier.glassSurface(panelShape, MaterialTheme.colorScheme.surfaceContainerLow, blurStrength = 0.85f, tintAlpha = 0.32f)
                } else {
                    Modifier
                },
            ),
    ) {
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(top = 12.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Drag handle / hide affordance
            Box(
                Modifier
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outlineVariant)
                    .clickable(onClick = onHide),
            )

            AnimatedVisibility(visible = suggestions.isNotEmpty()) {
                ExpressiveSegmentedColumn(Modifier.padding(top = 12.dp)) {
                    val shown = suggestions.take(2)
                    shown.forEachIndexed { i, s ->
                        ExpressiveSegmentedRow(
                            index = i,
                            count = shown.size,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            onClick = { if (s.number.isNotBlank()) onCall(s.number) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            ContactAvatar(s.contact?.name, s.contact?.thumbnailUri, size = 36.dp)
                            Column(
                                Modifier
                                    .weight(1f)
                                    .padding(start = 12.dp),
                            ) {
                                Text(s.contact?.name ?: s.number, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    listOfNotNull(s.label, PhoneNumbers.format(context, s.number)).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                            Icon(Icons.Filled.Call, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            // Number display
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(76.dp),
            ) {
                IconButton(
                    onClick = { PhoneIntents.addToContacts(context, number) },
                    enabled = number.isNotBlank(),
                ) {
                    Icon(
                        Icons.Filled.PersonAdd,
                        contentDescription = "Add to contacts",
                        tint = if (number.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                    )
                }
                BasicText(
                    text = display.ifEmpty { " " },
                    style = TextStyle(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        letterSpacing = 0.5.sp,
                    ),
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = 38.sp),
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer {
                            scaleX = bump.value
                            scaleY = bump.value
                        }
                        .semantics { contentDescription = if (number.isEmpty()) "Enter a number" else number }
                        .combinedClickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                            onLongClick = {
                                val clip = context.getSystemService(ClipboardManager::class.java)?.primaryClip
                                val pasted = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
                                val digits = pasted?.let(PhoneNumbers::digitsOnly).orEmpty()
                                if (digits.isNotEmpty()) onNumberChange(number + digits)
                            },
                        ),
                )
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .combinedClickable(
                            enabled = number.isNotEmpty(),
                            onClick = { onNumberChange(number.dropLast(1)) },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onNumberChange("")
                            },
                        )
                        .semantics { contentDescription = "Backspace" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.Backspace,
                        contentDescription = null,
                        tint = if (number.isNotEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.surfaceContainerLow,
                    )
                }
            }

            Dialpad(
                onKeyDown = { digit ->
                    if (tones) tonePlayer.start(digit)
                    onNumberChange(number + digit)
                },
                onKeyUp = { tonePlayer.stop() },
                onLongPress = { digit ->
                    when (digit) {
                        '0' -> onNumberChange(number.removeSuffix("0") + "+")
                        '1' -> if (number == "1") {
                            onNumberChange("")
                            onCall(CallManager.VOICEMAIL)
                        }
                    }
                },
                keyHeight = 62.dp,
                haptics = haptics,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
            ) {
                Box(Modifier.width(48.dp))
                CallPillButton(
                    onClick = {
                        if (number.isBlank()) {
                            lastDialed?.let(onNumberChange)
                        } else {
                            onCall(number)
                        }
                    },
                )
                IconButton(onClick = onHide) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Hide dialpad")
                }
            }
        }
    }
}

/** Green call pill that squishes into a rounded square while pressed. */
@Composable
fun CallPillButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val corner by animateDpAsState(if (pressed) 18.dp else 32.dp, M3ExpressiveMotion.fastSpatial(), label = "callCorner")
    val width by animateDpAsState(if (pressed) 112.dp else 128.dp, M3ExpressiveMotion.fastSpatial(), label = "callWidth")
    Box(
        modifier = modifier
            .height(64.dp)
            .width(width)
            .clip(RoundedCornerShape(corner))
            .background(CallColors.Answer)
            .semantics { contentDescription = "Call" }
            .clickable(interactionSource = interaction, indication = null) {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Call, contentDescription = null, tint = CallColors.AnswerContainer, modifier = Modifier.size(28.dp))
    }
}
