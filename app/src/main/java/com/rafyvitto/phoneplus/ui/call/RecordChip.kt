package com.rafyvitto.phoneplus.ui.call

import android.widget.Toast
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.rafyvitto.phoneplus.appContainer
import com.rafyvitto.phoneplus.recording.CallRecorder
import com.rafyvitto.phoneplus.telecom.CallInfo
import com.rafyvitto.phoneplus.telecom.CallState
import com.rafyvitto.phoneplus.ui.components.formatTimer
import com.rafyvitto.phoneplus.ui.theme.CallColors
import com.rafyvitto.phoneplus.ui.theme.glassSurface
import kotlinx.coroutines.delay

/**
 * "Record" pill under the contact row (next to the RTT pill) when call recording is on in
 * Settings. While recording it turns red with a pulsing dot and the elapsed time; tap to stop.
 */
@Composable
fun RecordChip(call: CallInfo, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val settings by context.appContainer.settings.current.collectAsState()
    val active by CallRecorder.active.collectAsState()
    val notice by CallRecorder.notice.collectAsState()
    LaunchedEffect(notice) {
        notice?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            CallRecorder.notice.value = null
        }
    }
    val connected = call.state == CallState.ACTIVE || call.state == CallState.HOLDING
    if (settings?.callRecording != true || (!connected && active == null)) return

    val recording = active != null
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(recording) {
        while (recording) {
            now = System.currentTimeMillis()
            delay(500)
        }
    }
    val pulse by rememberInfiniteTransition(label = "rec").animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "recPulse",
    )
    val label = if (recording) formatTimer(now - active!!.startedAt) else "Record"
    Row(
        modifier = modifier
            .clip(CircleShape)
            .then(
                if (recording) Modifier.background(CallColors.HangUp)
                else Modifier.glassSurface(CircleShape, CallColors.CallButton, tintAlpha = 0.30f),
            )
            .clickable { CallRecorder.toggle(context, call) }
            .semantics { contentDescription = if (recording) "Stop recording, $label" else "Record call" }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Filled.FiberManualRecord,
            contentDescription = null,
            tint = if (recording) Color.White else Color(0xFFFF5449),
            modifier = Modifier
                .size(14.dp)
                .alpha(if (recording) pulse else 1f),
        )
        Spacer(Modifier.size(8.dp))
        Text(label, color = Color.White, style = MaterialTheme.typography.labelLarge)
        if (recording) {
            Spacer(Modifier.size(8.dp))
            Icon(Icons.Filled.Stop, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
    }
}
