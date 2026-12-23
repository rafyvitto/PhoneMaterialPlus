package com.rafyvitto.phoneplus.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.automirrored.outlined.CallMissed
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rafyvitto.phoneplus.data.CallType
import com.rafyvitto.phoneplus.data.RecentGroup
import com.rafyvitto.phoneplus.data.VoicemailMath
import com.rafyvitto.phoneplus.data.VoicemailState
import androidx.compose.material.icons.filled.Voicemail
import com.rafyvitto.phoneplus.ui.theme.ExpressiveHeroBadge
import com.rafyvitto.phoneplus.ui.RecentsFilter
import com.rafyvitto.phoneplus.ui.components.ContactAvatar
import com.rafyvitto.phoneplus.ui.components.EmptyState
import com.rafyvitto.phoneplus.ui.components.PhoneIntents
import com.rafyvitto.phoneplus.ui.components.SectionHeader
import com.rafyvitto.phoneplus.ui.components.dateBucket
import com.rafyvitto.phoneplus.ui.components.formatShortTime
import com.rafyvitto.phoneplus.ui.components.icon
import com.rafyvitto.phoneplus.ui.components.tint
import com.rafyvitto.phoneplus.ui.theme.ExpressiveButtonGroupItem
import com.rafyvitto.phoneplus.ui.theme.ExpressiveButtonSize
import com.rafyvitto.phoneplus.ui.theme.ExpressiveConnectedButtonGroup
import com.rafyvitto.phoneplus.ui.theme.ExpressiveIconLabelButton
import com.rafyvitto.phoneplus.ui.theme.ExpressiveSegmentedRow

@Composable
fun RecentsTab(
    groups: List<RecentGroup>,
    filter: RecentsFilter,
    onFilterChange: (RecentsFilter) -> Unit,
    contentPadding: PaddingValues,
    canBlock: Boolean,
    isBlocked: (String) -> Boolean,
    onCall: (String) -> Unit,
    onOpenContact: (Long) -> Unit,
    onOpenHistory: (String) -> Unit,
    onEditBeforeCall: (String) -> Unit,
    onBlock: (String) -> Unit,
    onUnblock: (String) -> Unit,
    onDelete: (List<Long>) -> Unit,
    onVisible: () -> Unit,
    voicemail: VoicemailState = VoicemailState(),
    onOpenVoicemail: () -> Unit = {},
    onCallVoicemail: () -> Unit = {},
    /** Two-pane mode: tapping a row opens its details beside the list instead of expanding it. */
    twoPane: Boolean = false,
    isSelected: (RecentGroup) -> Boolean = { false },
    onOpenDetail: (RecentGroup) -> Unit = {},
) {
    LaunchedEffect(Unit) { onVisible() }
    val filtered = remember(groups, filter) {
        when (filter) {
            RecentsFilter.ALL -> groups
            RecentsFilter.MISSED -> groups.filter { it.latest.type == CallType.MISSED }
            RecentsFilter.CONTACTS -> groups.filter { it.isContact }
        }
    }
    val sections = remember(filtered) { filtered.groupBy { dateBucket(it.latest.date) }.toList() }
    var expandedKey by rememberSaveable { mutableStateOf<String?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 4.dp,
            bottom = contentPadding.calculateBottomPadding() + 96.dp,
        ),
    ) {
        item(key = "filters") {
            ExpressiveConnectedButtonGroup(
                items = listOf(
                    ExpressiveButtonGroupItem(RecentsFilter.ALL, "All", Icons.Outlined.History),
                    ExpressiveButtonGroupItem(RecentsFilter.MISSED, "Missed", Icons.AutoMirrored.Outlined.CallMissed),
                    ExpressiveButtonGroupItem(RecentsFilter.CONTACTS, "Contacts", Icons.Filled.Person),
                ),
                selectedValue = filter,
                onSelect = onFilterChange,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
        if (voicemail.waiting) {
            item(key = "voicemail") {
                VoicemailCard(voicemail, onOpenVoicemail, onCallVoicemail, Modifier.padding(bottom = 8.dp))
            }
        }
        if (filtered.isEmpty()) {
            item(key = "empty") {
                Box(Modifier.padding(top = 48.dp)) {
                    EmptyState(
                        icon = Icons.Filled.History,
                        title = if (filter == RecentsFilter.MISSED) "No missed calls" else "No recent calls",
                        message = "Calls you make and receive will show up here.",
                    )
                }
            }
        }
        sections.forEach { (bucket, items) ->
            item(key = "h-${bucket.name}") { SectionHeader(bucket.label) }
            itemsIndexed(items, key = { _, g -> g.key }) { i, group ->
                RecentRow(
                    group = group,
                    index = i,
                    count = items.size,
                    selected = if (twoPane) isSelected(group) else expandedKey == group.key,
                    expanded = !twoPane && expandedKey == group.key,
                    onToggle = {
                        if (twoPane) onOpenDetail(group)
                        else expandedKey = if (expandedKey == group.key) null else group.key
                    },
                    canBlock = canBlock,
                    blocked = isBlocked(group.number),
                    onCall = onCall,
                    onOpenContact = onOpenContact,
                    onOpenHistory = onOpenHistory,
                    onEditBeforeCall = onEditBeforeCall,
                    onBlock = onBlock,
                    onUnblock = onUnblock,
                    onDelete = onDelete,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
        }
    }
}

/** "New voicemail" card at the top of Recents while the carrier reports waiting messages. */
@Composable
private fun VoicemailCard(state: VoicemailState, onOpen: () -> Unit, onCall: () -> Unit, modifier: Modifier = Modifier) {
    ExpressiveSegmentedRow(
        index = 0,
        count = 1,
        onClick = onOpen,
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        modifier = modifier,
    ) {
        ExpressiveHeroBadge(
            icon = Icons.Filled.Voicemail,
            size = 44.dp,
            iconSize = 22.dp,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        )
        Column(
            Modifier
                .weight(1f)
                .padding(start = 14.dp),
        ) {
            Text(
                VoicemailMath.stateTitle(state),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                "Tap for voicemail options",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
            )
        }
        IconButton(onClick = onCall) {
            Icon(Icons.Filled.Call, contentDescription = "Call voicemail", tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

@Composable
private fun RecentRow(
    group: RecentGroup,
    index: Int,
    count: Int,
    selected: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    canBlock: Boolean,
    blocked: Boolean,
    onCall: (String) -> Unit,
    onOpenContact: (Long) -> Unit,
    onOpenHistory: (String) -> Unit,
    onEditBeforeCall: (String) -> Unit,
    onBlock: (String) -> Unit,
    onUnblock: (String) -> Unit,
    onDelete: (List<Long>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    val latest = group.latest
    val missed = latest.type == CallType.MISSED
    Box(modifier) {
        ExpressiveSegmentedRow(
            index = index,
            count = count,
            selected = selected,
            onClick = onToggle,
            onLongClick = { menu = true },
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ContactAvatar(group.displayName.takeIf { group.isContact }, group.photoUri, size = 44.dp)
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(start = 14.dp),
                    ) {
                        Text(
                            text = group.displayName + if (group.calls.size > 1) " (${group.calls.size})" else "",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (missed && latest.isNew) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (missed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                latest.type.icon(),
                                contentDescription = null,
                                tint = latest.type.tint(),
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = listOfNotNull(
                                    latest.accountLabel,
                                    group.label,
                                    formatShortTime(context, latest.date),
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (group.number.isNotBlank()) {
                        IconButton(onClick = { onCall(group.number) }) {
                            Icon(Icons.Filled.Call, contentDescription = "Call ${group.displayName}", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                AnimatedVisibility(
                    visible = expanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(top = 12.dp, bottom = 4.dp),
                    ) {
                        ExpressiveIconLabelButton(
                            Icons.AutoMirrored.Filled.Message,
                            "Message",
                            onClick = { PhoneIntents.sendSms(context, group.number) },
                            size = ExpressiveButtonSize.S,
                        )
                        ExpressiveIconLabelButton(
                            Icons.Filled.History,
                            "History",
                            onClick = { onOpenHistory(group.number) },
                            size = ExpressiveButtonSize.S,
                        )
                        if (group.contactId != null) {
                            ExpressiveIconLabelButton(
                                Icons.Filled.Person,
                                "Contact",
                                onClick = { onOpenContact(group.contactId) },
                                size = ExpressiveButtonSize.S,
                            )
                        } else if (group.number.isNotBlank()) {
                            ExpressiveIconLabelButton(
                                Icons.Filled.PersonAdd,
                                "Add contact",
                                onClick = { PhoneIntents.addToContacts(context, group.number) },
                                size = ExpressiveButtonSize.S,
                            )
                        }
                        if (canBlock && group.number.isNotBlank()) {
                            ExpressiveIconLabelButton(
                                Icons.Filled.Block,
                                if (blocked) "Unblock" else "Block",
                                onClick = { if (blocked) onUnblock(group.number) else onBlock(group.number) },
                                size = ExpressiveButtonSize.S,
                            )
                        }
                    }
                }
            }
        }
        DropdownMenu(
            expanded = menu,
            onDismissRequest = { menu = false },
            containerColor = com.rafyvitto.phoneplus.ui.theme.popupMenuColor(),
        ) {
            if (group.number.isNotBlank()) {
                DropdownMenuItem(text = { Text("Copy number") }, onClick = {
                    menu = false
                    PhoneIntents.copy(context, "Phone number", group.number)
                })
                DropdownMenuItem(text = { Text("Edit number before call") }, onClick = {
                    menu = false
                    onEditBeforeCall(group.number)
                })
                if (canBlock) {
                    DropdownMenuItem(text = { Text(if (blocked) "Unblock number" else "Block number") }, onClick = {
                        menu = false
                        if (blocked) onUnblock(group.number) else onBlock(group.number)
                    })
                }
            }
            DropdownMenuItem(text = { Text("Delete") }, onClick = {
                menu = false
                onDelete(group.ids)
            })
        }
    }
}
