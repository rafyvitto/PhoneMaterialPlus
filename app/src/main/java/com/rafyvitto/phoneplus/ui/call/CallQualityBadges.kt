package com.rafyvitto.phoneplus.ui.call

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rafyvitto.phoneplus.telecom.CallInfo
import com.rafyvitto.phoneplus.ui.theme.CallColors
import com.rafyvitto.phoneplus.ui.theme.glassSurface

/**
 * Small pills next to the call status: "Wi-Fi" when Wi-Fi calling carries the call and "HD" when
 * HD Voice (wideband audio) is on. They come from the carrier connection and can appear or go away
 * mid-call, e.g. when the call hands over between Wi-Fi and LTE, so they fade in and out.
 */
@Composable
fun CallQualityBadges(call: CallInfo, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        AnimatedVisibility(call.isWifi, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
            QualityPill(description = "Wi-Fi call") {
                Icon(Icons.Filled.Wifi, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                Spacer(Modifier.size(4.dp))
                PillText("Wi-Fi")
            }
        }
        AnimatedVisibility(call.isHdAudio, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
            QualityPill(description = "HD Voice") { PillText("HD") }
        }
    }
}

@Composable
private fun QualityPill(description: String, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .glassSurface(shape, CallColors.CallButton, tintAlpha = 0.35f)
            .border(1.dp, Color.White.copy(alpha = 0.45f), shape)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .padding(horizontal = 7.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

@Composable
private fun PillText(text: String) {
    Text(
        text,
        color = Color.White,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        letterSpacing = 0.4.sp,
        style = MaterialTheme.typography.labelSmall,
    )
}
