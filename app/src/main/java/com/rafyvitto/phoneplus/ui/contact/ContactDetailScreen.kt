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
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafyvitto.phoneplus.data.PhoneNumbers
import com.rafyvitto.phoneplus.ui.DialerViewModel
import com.rafyvitto.phoneplus.ui.components.ContactAvatar
import com.rafyvitto.phoneplus.ui.components.EmptyState
import com.rafyvitto.phoneplus.ui.components.PageScaffold
import com.rafyvitto.phoneplus.ui.components.PhoneIntents
import com.rafyvitto.phoneplus.ui.components.SectionHeader
import com.rafyvitto.phoneplus.ui.components.formatShortTime
import com.rafyvitto.phoneplus.ui.components.icon
import com.rafyvitto.phoneplus.ui.components.label
import com.rafyvitto.phoneplus.ui.components.tint
import com.rafyvitto.phoneplus.ui.theme.ExpressiveButton
import com.rafyvitto.phoneplus.ui.theme.ExpressiveButtonSize
import com.rafyvitto.phoneplus.ui.theme.ExpressiveButtonVariant
import com.rafyvitto.phoneplus.ui.theme.ExpressiveSegmentedRow
import com.rafyvitto.phoneplus.ui.theme.M3ExpressivePolygons

@Composable
fun ContactDetailScreen(
    vm: DialerViewModel,
    contactId: Long,
    onBack: () -> Unit,
    onOpenHistory: (String) -> Unit,
) {
    val context = LocalContext.current
    val contacts by vm.contacts.collectAsStateWithLifecycle()
    val callLog by vm.callLog.collectAsStateWithLifecycle()
    val blockedList by vm.blocked.collectAsStateWithLifecycle()
    val isDefault by vm.isDefaultDialer.collectAsStateWithLifecycle()
    val contact = contacts.firstOrNull { it.id == contactId }
    var menu by remember { mutableStateOf(false) }

    PageScaffold(
        title = contact?.name ?: "Contact",
        onBack = onBack,
        actions = {
            if (contact != null) {
                IconButton(onClick = { vm.toggleStar(contact) }) {
                    Icon(
                        if (contact.starred) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        contentDescription = if (contact.starred) "Remove from favorites" else "Add to favorites",
                        tint = if (contact.starred) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { PhoneIntents.editContact(context, contact.id, contact.lookupKey) }) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit contact")
                }
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "More") }
                DropdownMenu(
                    expanded = menu,
                    onDismissRequest = { menu = false },
                    containerColor = com.rafyvitto.phoneplus.ui.theme.popupMenuColor(),
                ) {
                    DropdownMenuItem(
                        text = { Text("Share") },
                        leadingIcon = { Icon(Icons.Filled.Share, null) },
                        onClick = {
                            menu = false
                            PhoneIntents.shareContact(context, contact.lookupKey)
                        },
                    )
                    if (isDefault && vm.canBlock()) {
                        contact.numbers.forEach { n ->
                            val blocked = blockedList.any { PhoneNumbers.same(it.number, n.number) }
                            DropdownMenuItem(
                                text = { Text((if (blocked) "Unblock " else "Block ") + PhoneNumbers.format(context, n.number)) },
                                leadingIcon = { Icon(Icons.Filled.Block, null) },
                                onClick = {
                                    menu = false
                                    if (blocked) vm.unblock(n.number) else vm.block(n.number)
                                },
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        if (contact == null) {
            EmptyState(Icons.Outlined.PersonOff, "Contact not found", "This contact may have been deleted.", Modifier.padding(padding))
            return@PageScaffold
        }
        val primary = contact.primaryNumber
        val history = remember(callLog, contact) {
            callLog.filter { e -> contact.numbers.any { PhoneNumbers.same(it.number, e.number) } }.take(10)
        }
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
                    ContactAvatar(
                        name = contact.name,
                        photoUri = contact.photoUri ?: contact.thumbnailUri,
                        size = 156.dp,
                        shape = M3ExpressivePolygons.Cookie12Sided,
                    )
                    Spacer(Modifier.height(20.dp))
                    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                    // Narrow detail pane (unfolded foldable): icon above label so "Video" keeps its label.
                    val stacked = maxWidth < 340.dp
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(if (stacked) 8.dp else 10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        HeroAction(Icons.Filled.Call, "Call", ExpressiveButtonVariant.FILLED, enabled = primary != null, stacked = stacked, modifier = Modifier.weight(1f)) {
                            primary?.let { vm.call(it.number) }
                        }
                        HeroAction(Icons.AutoMirrored.Filled.Message, "Text", enabled = primary != null, stacked = stacked, modifier = Modifier.weight(1f)) {
                            primary?.let { PhoneIntents.sendSms(context, it.number) }
                        }
                        HeroAction(Icons.Filled.Videocam, "Video", enabled = primary != null, stacked = stacked, modifier = Modifier.weight(1f)) {
                            primary?.let { PhoneIntents.videoCall(context, it.number) }
                        }
                    }
                    }
                }
            }
            item(key = "numbers-h") { SectionHeader("Contact info") }
            if (contact.numbers.isEmpty()) {
                item(key = "no-numbers") {
                    Text(
                        "No phone numbers",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
            itemsIndexed(contact.numbers, key = { _, n -> "n-${n.normalized}-${n.number}" }) { i, n ->
                ExpressiveSegmentedRow(
                    index = i,
                    count = contact.numbers.size,
                    onClick = { vm.call(n.number) },
                    onLongClick = { PhoneIntents.copy(context, "Phone number", n.number) },
                    modifier = Modifier.padding(bottom = 2.dp),
                ) {
                    Icon(Icons.Filled.Call, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(start = 16.dp),
                    ) {
                        Text(PhoneNumbers.format(context, n.number), style = MaterialTheme.typography.titleMedium)
                        Text(
                            n.typeLabel + if (n.isPrimary) " · Default" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { PhoneIntents.sendSms(context, n.number) }) {
                        Icon(Icons.AutoMirrored.Filled.Message, contentDescription = "Message ${n.number}")
                    }
                }
            }
            if (history.isNotEmpty()) {
                item(key = "hist-h") { SectionHeader("Recent calls") }
                itemsIndexed(history, key = { _, e -> "h-${e.id}" }) { i, e ->
                    ExpressiveSegmentedRow(
                        index = i,
                        count = history.size,
                        onClick = { onOpenHistory(e.number) },
                        modifier = Modifier.padding(bottom = 2.dp),
                    ) {
                        Icon(e.type.icon(), contentDescription = null, tint = e.type.tint(), modifier = Modifier.size(20.dp))
                        Column(
                            Modifier
                                .weight(1f)
                                .padding(start = 16.dp),
                        ) {
                            Text(e.type.label(), style = MaterialTheme.typography.titleSmall)
                            Text(
                                formatShortTime(context, e.date),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    variant: ExpressiveButtonVariant = ExpressiveButtonVariant.TONAL,
    enabled: Boolean = true,
    stacked: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    // Three of these share one row, so keep the padding tight and the label on one line
    // (a long label like "Video" used to wrap into "Vide/o").
    if (stacked) {
        ExpressiveButton(
            onClick = onClick,
            variant = variant,
            size = ExpressiveButtonSize.L,
            enabled = enabled,
            horizontalPadding = 4.dp,
            modifier = modifier,
        ) {
            androidx.compose.foundation.layout.Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
                Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
            }
        }
        return
    }
    ExpressiveButton(
        onClick = onClick,
        variant = variant,
        size = ExpressiveButtonSize.L,
        enabled = enabled,
        horizontalPadding = 12.dp,
        modifier = modifier,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}
