package com.rafyvitto.phoneplus.ui.voicemail

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.GetApp
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Voicemail
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafyvitto.phoneplus.data.PhoneNumbers
import com.rafyvitto.phoneplus.data.VisualVoicemailApps
import com.rafyvitto.phoneplus.data.VoicemailAccounts
import com.rafyvitto.phoneplus.data.VoicemailMath
import com.rafyvitto.phoneplus.telecom.CallNotifier
import com.rafyvitto.phoneplus.telecom.VoicemailNotifier
import com.rafyvitto.phoneplus.ui.DialerViewModel
import com.rafyvitto.phoneplus.ui.components.SectionHeader
import com.rafyvitto.phoneplus.ui.theme.ExpressiveButtonSize
import com.rafyvitto.phoneplus.ui.theme.ExpressiveButtonVariant
import com.rafyvitto.phoneplus.ui.theme.ExpressiveHeroBadge
import com.rafyvitto.phoneplus.ui.theme.ExpressiveIconLabelButton
import com.rafyvitto.phoneplus.ui.theme.ExpressiveSegmentedColumn
import com.rafyvitto.phoneplus.ui.theme.ExpressiveSegmentedRow
import com.rafyvitto.phoneplus.ui.theme.M3ExpressivePolygons

/**
 * Voicemail tab: waiting status from Android, call voicemail, and a hand-off to the carrier's visual
 * voicemail app (PhoneMaterial+ can't download the message list itself on carriers like T-Mobile).
 */
@Composable
fun VoicemailTab(vm: DialerViewModel, contentPadding: PaddingValues) {
    val context = LocalContext.current
    val state by vm.voicemail.collectAsStateWithLifecycle()
    // Re-read the things that can change while we're away (app installed, number set, permission).
    var resumeTick by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        resumeTick++
        onPauseOrDispose { }
    }
    val vvmApp = remember(resumeTick) { VisualVoicemailApps.find(context) }
    val systemNumber = remember(resumeTick) { VoicemailAccounts.number(context) }
    val canNotify = remember(resumeTick) { CallNotifier.canNotify(context) }
    val number = systemNumber ?: state.number
    val needsSetup = number == null && state.accounts.any { it.needsSetup }
    val perSim = state.accounts
        .mapNotNull { s -> VoicemailAccounts.label(context, s.accountKey)?.let { it to s } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = contentPadding.calculateTopPadding() + 4.dp,
                // Room for the dialpad button and the floating glass nav bar.
                bottom = contentPadding.calculateBottomPadding() + 96.dp,
            ),
    ) {
        // ---- Status ----------------------------------------------------------------------
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 8.dp),
        ) {
            ExpressiveHeroBadge(
                icon = Icons.Filled.Voicemail,
                size = 104.dp,
                iconSize = 46.dp,
                shape = M3ExpressivePolygons.Cookie9Sided,
                containerColor = if (state.waiting) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = if (state.waiting) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                VoicemailMath.stateTitle(state),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                when {
                    needsSetup -> "Your voicemail number isn't set up yet."
                    state.waiting -> "Call voicemail to listen."
                    else -> "You'll get a notification when your carrier reports a new message."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            if (needsSetup) {
                ExpressiveIconLabelButton(
                    Icons.Filled.Settings,
                    "Set up voicemail",
                    onClick = { launch(context, VoicemailAccounts.settingsIntent(null)) },
                    variant = ExpressiveButtonVariant.FILLED,
                    size = ExpressiveButtonSize.L,
                )
            } else {
                ExpressiveIconLabelButton(
                    Icons.Filled.Call,
                    "Call voicemail",
                    onClick = { vm.callVoicemail(null) },
                    variant = ExpressiveButtonVariant.FILLED,
                    size = ExpressiveButtonSize.L,
                )
            }
        }

        // ---- Per SIM (dual-SIM phones only) ------------------------------------------------
        if (perSim.size > 1) {
            SectionHeader("By SIM")
            ExpressiveSegmentedColumn {
                perSim.forEachIndexed { i, entry ->
                    val label = entry.first
                    val status = entry.second
                    ExpressiveSegmentedRow(index = i, count = perSim.size) {
                        Column(Modifier.weight(1f)) {
                            Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                VoicemailMath.title(status.count),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { vm.callVoicemail(status.accountKey) }) {
                            Icon(Icons.Filled.Call, contentDescription = "Call voicemail on $label", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }

        // ---- Visual voicemail ------------------------------------------------------------
        SectionHeader("Visual voicemail")
        ExpressiveSegmentedColumn {
            when {
                vvmApp?.installed == true -> InfoRow(
                    0, 1,
                    Icons.AutoMirrored.Filled.OpenInNew,
                    "Open ${vvmApp.label}",
                    "See, play and manage your messages",
                ) {
                    VisualVoicemailApps.launchIntent(context, vvmApp)?.let { launch(context, it) }
                }
                vvmApp != null -> InfoRow(
                    0, 1,
                    Icons.Filled.GetApp,
                    "Get ${vvmApp.label}",
                    "Your carrier's app for seeing and playing messages, on Google Play",
                ) {
                    if (!launch(context, VisualVoicemailApps.storeIntent(vvmApp), toast = false)) {
                        launch(context, VisualVoicemailApps.storeWebIntent(vvmApp))
                    }
                }
                else -> InfoRow(
                    0, 1,
                    Icons.Filled.Voicemail,
                    "No visual voicemail app found",
                    "Your carrier may offer one on Google Play",
                    onClick = null,
                )
            }
        }
        Text(
            "PhoneMaterial+ can't list or play voicemails itself. Carriers like T-Mobile only allow " +
                "that in their own app or the phone app that came with your phone.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp),
        )

        // ---- Settings --------------------------------------------------------------------
        SectionHeader("Settings")
        val rows = if (canNotify) 3 else 4
        ExpressiveSegmentedColumn {
            InfoRow(
                0, rows,
                Icons.Filled.Settings,
                "Voicemail number",
                number?.let { PhoneNumbers.format(context, it) } ?: "Not set up",
            ) { launch(context, VoicemailAccounts.settingsIntent(null)) }
            InfoRow(
                1, rows,
                Icons.Filled.Dialpad,
                "Greeting & PIN",
                "Call voicemail and follow the prompts",
            ) { vm.callVoicemail(null) }
            InfoRow(
                2, rows,
                Icons.Filled.Notifications,
                "Voicemail notifications",
                if (canNotify) "Sound and pop-up for new voicemail" else "Notifications are off for PhoneMaterial+",
            ) {
                launch(
                    context,
                    Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        .putExtra(Settings.EXTRA_CHANNEL_ID, VoicemailNotifier.CHANNEL),
                )
            }
            if (!canNotify) {
                InfoRow(
                    3, rows,
                    Icons.Filled.Notifications,
                    "Turn on notifications",
                    "Needed for new-voicemail alerts",
                ) {
                    launch(
                        context,
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    summary: String,
    onClick: (() -> Unit)?,
) {
    ExpressiveSegmentedRow(index = index, count = count, onClick = onClick) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(
            Modifier
                .weight(1f)
                .padding(start = 16.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Starts an activity; returns false (and optionally toasts) when nothing can handle it. */
private fun launch(context: Context, intent: Intent, toast: Boolean = true): Boolean =
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { if (toast) Toast.makeText(context, "No app can handle this action", Toast.LENGTH_SHORT).show() }
        .isSuccess
