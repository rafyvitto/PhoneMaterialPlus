package com.rafyvitto.phoneplus.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafyvitto.phoneplus.data.CoverAnswerStyle
import com.rafyvitto.phoneplus.ui.DialerViewModel
import com.rafyvitto.phoneplus.ui.call.GlassCallPopup
import com.rafyvitto.phoneplus.ui.components.PageScaffold
import com.rafyvitto.phoneplus.ui.components.SectionHeader
import com.rafyvitto.phoneplus.ui.theme.CallColors
import com.rafyvitto.phoneplus.ui.theme.ExpressiveHeroBadge
import com.rafyvitto.phoneplus.ui.theme.ExpressiveSegmentedColumn
import com.rafyvitto.phoneplus.ui.theme.ExpressiveSegmentedRow
import com.rafyvitto.phoneplus.ui.theme.M3ExpressivePolygons

/**
 * Foldable-only settings sub-menu for clamshell cover screens (e.g. Galaxy Z Flip 5/6/7, Motorola
 * Razr). Lets users choose between Tap or Slide to answer/decline on the outer display and check
 * the "Display over other apps" permission.
 */
@Composable
fun CoverScreenSettingsScreen(vm: DialerViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    var overlayAllowed by remember { mutableStateOf(GlassCallPopup.canDrawOverlays(context)) }

    LifecycleResumeEffect(Unit) {
        overlayAllowed = GlassCallPopup.canDrawOverlays(context)
        onPauseOrDispose { }
    }

    PageScaffold(title = "Cover screen", onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
        ) {
            Spacer(Modifier.height(4.dp))
            ExpressiveSegmentedColumn {
                ExpressiveSegmentedRow(index = 0, count = 1) {
                    ExpressiveHeroBadge(
                        icon = Icons.Filled.PhoneAndroid,
                        shape = M3ExpressivePolygons.Cookie9Sided,
                        size = 48.dp,
                        iconSize = 24.dp,
                    )
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        Text(
                            text = "Outer cover screen calls",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Answer, reply, mute, or dial DTMF tones directly from your folded cover display. Answering while folded routes audio to speakerphone automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            SectionHeader("Answer & decline gesture")
            ExpressiveSegmentedColumn {
                CoverAnswerStyle.entries.forEachIndexed { idx, style ->
                    val selected = settings.coverAnswerStyle == style
                    ExpressiveSegmentedRow(
                        index = idx,
                        count = CoverAnswerStyle.entries.size,
                        selected = selected,
                        onClick = { vm.setCoverAnswerStyle(style) },
                    ) {
                        Icon(
                            imageVector = if (style == CoverAnswerStyle.TAP) Icons.Filled.TouchApp else Icons.Filled.Swipe,
                            contentDescription = null,
                            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                            Text(
                                text = style.label,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            )
                            Text(
                                text = style.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (selected) {
                            Icon(
                                Icons.Filled.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            CoverAnswerStylePreviewCard(settings.coverAnswerStyle)

            SectionHeader("Permission")
            ExpressiveSegmentedColumn {
                ExpressiveSegmentedRow(
                    index = 0,
                    count = 1,
                    onClick = if (overlayAllowed) null else {
                        {
                            runCatching { context.startActivity(GlassCallPopup.overlaySettingsIntent(context)) }
                                .recoverCatching { context.startActivity(GlassCallPopup.overlaySettingsFallbackIntent()) }
                        }
                    },
                ) {
                    Icon(
                        imageVector = if (overlayAllowed) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                        contentDescription = null,
                        tint = if (overlayAllowed) CallColors.Answer else CallColors.Warning,
                    )
                    Column(Modifier.weight(1f).padding(start = 16.dp)) {
                        Text(
                            text = if (overlayAllowed) "Display over other apps allowed" else "Allow \"Display over other apps\"",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = if (overlayAllowed) {
                                "Incoming and active calls can appear directly over your locked cover screen"
                            } else {
                                "Required on Galaxy Z Flip devices so incoming calls appear on the outer screen without unfolding"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/** Compact visual preview of the selected cover-screen incoming call gesture. */
@Composable
private fun CoverAnswerStylePreviewCard(style: CoverAnswerStyle) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = CallColors.CallBackground,
        contentColor = Color.White,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Preview · ${style.label}",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.72f),
            )
            if (style == CoverAnswerStyle.TAP) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    MiniCoverCircle(Icons.Filled.Call, "Answer", CallColors.Answer, 48.dp)
                    MiniCoverCircle(Icons.Outlined.ChatBubbleOutline, "Reply", CallColors.Message, 38.dp)
                    MiniCoverCircle(Icons.Filled.CallEnd, "Decline", CallColors.HangUp, 46.dp)
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .padding(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(CallColors.Answer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    Text(
                        text = "›  Slide  ‹",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.align(Alignment.Center),
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(CallColors.HangUp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.CallEnd, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniCoverCircle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    color: Color,
    size: androidx.compose.ui.unit.Dp,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(color),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.45f))
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White)
    }
}
