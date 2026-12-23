package com.rafyvitto.phoneplus.ui.contact

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafyvitto.phoneplus.data.PhoneNumbers
import com.rafyvitto.phoneplus.ui.DialerViewModel
import com.rafyvitto.phoneplus.ui.components.ContactAvatar
import com.rafyvitto.phoneplus.ui.components.EmptyState
import com.rafyvitto.phoneplus.ui.components.PageScaffold
import com.rafyvitto.phoneplus.ui.components.PhoneIntents
import com.rafyvitto.phoneplus.ui.components.SectionHeader
import com.rafyvitto.phoneplus.ui.components.formatDuration
import com.rafyvitto.phoneplus.ui.components.formatFullDateTime
import com.rafyvitto.phoneplus.ui.components.icon
import com.rafyvitto.phoneplus.ui.components.label
import com.rafyvitto.phoneplus.ui.components.tint
import com.rafyvitto.phoneplus.ui.theme.ExpressiveIconLabelButton
import com.rafyvitto.phoneplus.ui.theme.ExpressiveButtonVariant
import com.rafyvitto.phoneplus.ui.theme.ExpressiveSegmentedRow

/** Call details: every call exchanged with a number, with duration and SIM. */
@Composable
fun CallHistoryScreen(vm: DialerViewModel, number: String, onBack: () -> Unit, onOpenContact: (Long) -> Unit) {
    val context = LocalContext.current
    val log by vm.callLog.collectAsStateWithLifecycle()
    val contacts by vm.contacts.collectAsStateWithLifecycle()
    val entries = remember(log, number) { vm.callsForNumber(number) }
    val contact = remember(contacts, number) { vm.contactForNumber(number) }
    val title = contact?.name ?: entries.firstOrNull()?.cachedName ?: PhoneNumbers.format(context, number)

    PageScaffold(
        title = "Call details",
        onBack = onBack,
        actions = {
            if (entries.isNotEmpty()) {
                IconButton(onClick = {
                    vm.deleteCalls(entries.map { it.id })
                    onBack()
                }) { Icon(Icons.Filled.Delete, contentDescription = "Delete history") }
            }
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
        ) {
            item(key = "hero") {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    ContactAvatar(contact?.name, contact?.photoUri, size = 96.dp)
                    Spacer(Modifier.height(12.dp))
                    Text(title, style = MaterialTheme.typography.headlineSmall)
                    val sub = listOfNotNull(
                        PhoneNumbers.format(context, number).takeIf { contact != null },
                        entries.firstOrNull()?.geocodedLocation ?: PhoneNumbers.geocode(context, number),
                    ).joinToString(" · ")
                    if (sub.isNotBlank()) {
                        Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExpressiveIconLabelButton(Icons.Filled.Call, "Call", { vm.call(number) }, variant = ExpressiveButtonVariant.FILLED)
                        ExpressiveIconLabelButton(Icons.AutoMirrored.Filled.Message, "Text", { PhoneIntents.sendSms(context, number) })
                        if (contact != null) {
                            ExpressiveIconLabelButton(Icons.Filled.PersonAdd, "Contact", { onOpenContact(contact.id) })
                        } else {
                            ExpressiveIconLabelButton(Icons.Filled.PersonAdd, "Add", { PhoneIntents.addToContacts(context, number) })
                        }
                    }
                }
            }
            if (entries.isEmpty()) {
                item(key = "empty") { EmptyState(Icons.Outlined.History, "No calls", "There's no call history for this number.") }
            } else {
                item(key = "h") { SectionHeader("History") }
                itemsIndexed(entries, key = { _, e -> e.id }) { i, e ->
                    ExpressiveSegmentedRow(index = i, count = entries.size, modifier = Modifier.padding(bottom = 2.dp)) {
                        Icon(e.type.icon(), contentDescription = null, tint = e.type.tint(), modifier = Modifier.size(22.dp))
                        Column(
                            Modifier
                                .weight(1f)
                                .padding(start = 16.dp),
                        ) {
                            Text(e.type.label() + if (e.isVideo) " (video)" else "", style = MaterialTheme.typography.titleSmall)
                            Text(
                                formatFullDateTime(context, e.date),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            if (e.durationSec > 0) {
                                Text(formatDuration(e.durationSec), style = MaterialTheme.typography.labelMedium)
                            }
                            e.accountLabel?.let {
                                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
