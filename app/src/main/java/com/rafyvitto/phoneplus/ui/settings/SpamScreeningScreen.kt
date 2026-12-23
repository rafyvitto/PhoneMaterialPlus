package com.rafyvitto.phoneplus.ui.settings

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafyvitto.phoneplus.data.ScreenAction
import com.rafyvitto.phoneplus.data.ScreeningSettings
import com.rafyvitto.phoneplus.data.SpamRules
import com.rafyvitto.phoneplus.ui.DialerViewModel
import com.rafyvitto.phoneplus.ui.components.EmptyState
import com.rafyvitto.phoneplus.ui.components.PageScaffold
import com.rafyvitto.phoneplus.ui.components.SectionHeader
import com.rafyvitto.phoneplus.ui.theme.ExpressiveButtonGroupItem
import com.rafyvitto.phoneplus.ui.theme.ExpressiveButtonVariant
import com.rafyvitto.phoneplus.ui.theme.ExpressiveConnectedButtonGroup
import com.rafyvitto.phoneplus.ui.theme.ExpressiveIconLabelButton
import com.rafyvitto.phoneplus.ui.theme.ExpressiveSegmentedColumn
import com.rafyvitto.phoneplus.ui.theme.ExpressiveSegmentedRow
import com.rafyvitto.phoneplus.ui.theme.popupDialogColor

/** One-line summary for the Settings row. */
fun screeningSummary(s: ScreeningSettings): String {
    if (!s.active) return "Off · every call rings"
    return buildList {
        if (s.unknown != ScreenAction.RING) add("Unknown: ${s.unknown.label}")
        if (s.spoofed != ScreenAction.RING) add("Spoofed: ${s.spoofed.label}")
        if (s.privateNumbers != ScreenAction.RING) add("Private: ${s.privateNumbers.label}")
        if (s.blockedPrefixes.isNotEmpty()) add("${s.blockedPrefixes.size} prefix${if (s.blockedPrefixes.size == 1) "" else "es"}")
    }.joinToString(" · ")
}

@Composable
fun SpamScreeningScreen(vm: DialerViewModel, onBack: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val isDefault by vm.isDefaultDialer.collectAsStateWithLifecycle()
    val screening = settings.screening
    var addingPrefix by remember { mutableStateOf(false) }

    PageScaffold(title = "Spam & call screening", onBack = onBack) { padding ->
        if (!isDefault) {
            EmptyState(
                icon = Icons.Outlined.Shield,
                title = "Default phone app required",
                message = "Android only lets the default phone app screen incoming calls.",
                modifier = Modifier.padding(padding),
            )
            return@PageScaffold
        }
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
        ) {
            Text(
                "Choose what happens before these calls ring. Silenced calls still show in the " +
                    "notification shade and as missed calls; declined calls show in Recents as blocked.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
            )

            SectionHeader("Rules")
            ExpressiveSegmentedColumn {
                RuleRow(
                    index = 0,
                    title = "Unknown callers",
                    summary = "Not in your contacts and not called by you in the last ${ScreeningSettings.RECENT_DAYS} days",
                    action = screening.unknown,
                    onChange = vm::setScreenUnknown,
                )
                RuleRow(
                    index = 1,
                    title = "Possible spoofed numbers",
                    summary = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        "Calls your carrier's caller ID check flags as faked. Needs carrier support. These always show a warning"
                    } else {
                        "Needs Android 11 or newer and carrier support"
                    },
                    action = screening.spoofed,
                    onChange = vm::setScreenSpoofed,
                )
                RuleRow(
                    index = 2,
                    title = "Private & hidden numbers",
                    summary = "Callers who hide or don't send their number",
                    action = screening.privateNumbers,
                    onChange = vm::setScreenPrivate,
                )
            }

            SectionHeader("Blocked prefixes")
            Text(
                "Calls from numbers starting with these are declined. Start with + to match the " +
                    "international format, for example +1900.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
            )
            if (screening.blockedPrefixes.isNotEmpty()) {
                ExpressiveSegmentedColumn {
                    screening.blockedPrefixes.forEachIndexed { i, prefix ->
                        ExpressiveSegmentedRow(index = i, count = screening.blockedPrefixes.size) {
                            Icon(Icons.Filled.Block, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                "$prefix…",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 14.dp),
                            )
                            IconButton(onClick = { vm.setBlockedPrefixes(screening.blockedPrefixes - prefix) }) {
                                Icon(Icons.Filled.Close, contentDescription = "Remove prefix $prefix")
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            ExpressiveIconLabelButton(
                Icons.Filled.Add,
                "Add a prefix",
                onClick = { addingPrefix = true },
                variant = ExpressiveButtonVariant.TONAL,
            )

            Spacer(Modifier.height(20.dp))
            Text(
                "Your contacts always ring, and calls from emergency numbers are never screened. " +
                    "Screening runs on your phone: no numbers are sent anywhere.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
    }

    if (addingPrefix) {
        var text by remember { mutableStateOf("") }
        val cleaned = SpamRules.normalizePrefix(text)
        AlertDialog(
            containerColor = popupDialogColor(),
            onDismissRequest = { addingPrefix = false },
            title = { Text("Block a prefix") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Number prefix") },
                    placeholder = { Text("+1900") },
                    supportingText = { Text("At least 2 digits") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(16.dp),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = cleaned != null,
                    onClick = {
                        cleaned?.let { vm.setBlockedPrefixes(screening.blockedPrefixes + it) }
                        addingPrefix = false
                    },
                ) { Text("Block") }
            },
            dismissButton = { TextButton(onClick = { addingPrefix = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun RuleRow(index: Int, title: String, summary: String, action: ScreenAction, onChange: (ScreenAction) -> Unit) {
    ExpressiveSegmentedRow(index = index, count = 3) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ExpressiveConnectedButtonGroup(
                items = listOf(
                    ExpressiveButtonGroupItem(ScreenAction.RING, ScreenAction.RING.label, Icons.Filled.NotificationsActive),
                    ExpressiveButtonGroupItem(ScreenAction.SILENCE, ScreenAction.SILENCE.label, Icons.Filled.NotificationsOff),
                    ExpressiveButtonGroupItem(ScreenAction.DECLINE, ScreenAction.DECLINE.label, Icons.Filled.Block),
                ),
                selectedValue = action,
                onSelect = onChange,
            )
        }
    }
}
