package com.rafyvitto.phoneplus.ui.call

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.rafyvitto.phoneplus.telecom.CallInfo
import com.rafyvitto.phoneplus.telecom.CallManager
import com.rafyvitto.phoneplus.telecom.RttManager
import com.rafyvitto.phoneplus.telecom.RttTranscript
import com.rafyvitto.phoneplus.ui.theme.CallColors
import com.rafyvitto.phoneplus.ui.theme.glassSurface

/**
 * Real-time text conversation, shown in place of the call controls while RTT is on. Both sides
 * appear as they're typed: the other person's in-progress line has a blinking cursor, and every
 * character you type is sent immediately.
 */
@Composable
fun RttPanel(call: CallInfo, transcript: RttTranscript, onHide: () -> Unit, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    val itemCount = transcript.lines.size + if (transcript.remoteDraft.isNotEmpty()) 1 else 0
    LaunchedEffect(itemCount, transcript.remoteDraft.length) {
        if (itemCount > 0) listState.animateScrollToItem(itemCount - 1)
    }

    Column(modifier.fillMaxSize().padding(top = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Real-time text", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = Color.White)
                Text(
                    if (call.rttActive) "Text is sent as you type" else "RTT is off",
                    style = MaterialTheme.typography.bodySmall,
                    color = CallColors.CallSecondaryText,
                )
            }
            TextButton(onClick = onHide) { Text("Hide", color = Color.White) }
            if (call.rttActive) {
                TextButton(onClick = { CallManager.stopRtt(call.id) }) { Text("Turn off", color = Color.White) }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .semantics { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (transcript.lines.isEmpty() && transcript.remoteDraft.isEmpty()) {
                item(key = "empty") {
                    Text(
                        "Start typing. ${call.name ?: "The other person"} sees each character as you type it.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CallColors.CallSecondaryText,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                }
            }
            itemsIndexed(transcript.lines, key = { i, _ -> "line-$i" }) { _, line ->
                Bubble(text = line.text, fromMe = line.fromMe, typing = false)
            }
            if (transcript.remoteDraft.isNotEmpty()) {
                item(key = "remote-draft") { Bubble(text = transcript.remoteDraft, fromMe = false, typing = true) }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .glassSurface(RoundedCornerShape(28.dp), CallColors.CallButton, tintAlpha = 0.30f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Outlined.Keyboard,
                contentDescription = null,
                tint = CallColors.CallSecondaryText,
                modifier = Modifier.padding(start = 16.dp).size(20.dp),
            )
            TextField(
                value = transcript.localDraft,
                onValueChange = { RttManager.updateDraft(call.id, it) },
                enabled = call.rttActive,
                placeholder = { Text("Type a message", color = CallColors.CallSecondaryText) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { RttManager.commitDraft(call.id) }),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    cursorColor = Color.White,
                ),
                maxLines = 3,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = { RttManager.commitDraft(call.id) },
                enabled = call.rttActive && transcript.localDraft.isNotBlank(),
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send line", tint = Color.White)
            }
        }
    }
}

@Composable
private fun Bubble(text: String, fromMe: Boolean, typing: Boolean) {
    val cursor by rememberInfiniteTransition(label = "cursor").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(500, easing = LinearEasing), RepeatMode.Reverse),
        label = "blink",
    )
    val shape = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomStart = if (fromMe) 20.dp else 6.dp,
        bottomEnd = if (fromMe) 6.dp else 20.dp,
    )
    Box(Modifier.fillMaxWidth(), contentAlignment = if (fromMe) Alignment.CenterEnd else Alignment.CenterStart) {
        Box(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .then(
                    if (fromMe) {
                        Modifier.clip(shape).background(MaterialTheme.colorScheme.primary)
                    } else {
                        Modifier.glassSurface(shape, CallColors.CallButton, tintAlpha = 0.34f)
                    },
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(
                text = if (typing) text + if (cursor > 0.5f) "▍" else " " else text,
                style = MaterialTheme.typography.bodyLarge,
                color = if (fromMe) MaterialTheme.colorScheme.onPrimary else Color.White,
            )
        }
    }
}

/** Small pill under the contact row: "Switch to RTT" when available, "Show RTT" when hidden. */
@Composable
fun RttChip(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .glassSurface(CircleShape, CallColors.CallButton, tintAlpha = 0.30f)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Keyboard, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(8.dp))
        Text(label, color = Color.White, style = MaterialTheme.typography.labelLarge)
    }
}
