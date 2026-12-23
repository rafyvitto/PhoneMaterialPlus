package com.rafyvitto.phoneplus.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rafyvitto.phoneplus.data.Contact
import com.rafyvitto.phoneplus.ui.components.ContactAvatar
import com.rafyvitto.phoneplus.ui.components.EmptyState
import com.rafyvitto.phoneplus.ui.components.PhoneIntents
import com.rafyvitto.phoneplus.ui.components.SectionHeader
import com.rafyvitto.phoneplus.ui.theme.ExpressiveHeroBadge
import com.rafyvitto.phoneplus.ui.theme.LocalGlass
import com.rafyvitto.phoneplus.ui.theme.ExpressiveSegmentedRow
import com.rafyvitto.phoneplus.ui.theme.M3ExpressivePolygons

@Composable
fun ContactsTab(
    contacts: List<Contact>,
    contentPadding: PaddingValues,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onOpenContact: (Long) -> Unit,
) {
    val context = LocalContext.current
    if (!hasPermission) {
        EmptyState(
            icon = Icons.Outlined.Contacts,
            title = "See your contacts",
            message = "Allow access to contacts to browse, search and call the people you know.",
            actionLabel = "Allow access",
            onAction = onRequestPermission,
            modifier = Modifier.padding(contentPadding),
        )
        return
    }
    val sections = remember(contacts) {
        contacts.groupBy { c -> c.sortKey.firstOrNull { it.isLetter() }?.uppercaseChar() ?: '#' }
            .toList()
            .sortedWith(compareBy({ it.first == '#' }, { it.first }))
    }
    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 96.dp,
        ),
    ) {
        item(key = "create") {
            ExpressiveSegmentedRow(
                index = 0,
                count = 1,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                onClick = { PhoneIntents.createContact(context) },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            ) {
                ExpressiveHeroBadge(
                    icon = Icons.Filled.PersonAdd,
                    shape = M3ExpressivePolygons.Clover4Leaf,
                    containerColor = LocalGlass.current.tint(MaterialTheme.colorScheme.primary, strong = true),
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                )
                Text(
                    "Create new contact",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(start = 14.dp),
                )
            }
        }
        if (contacts.isEmpty()) {
            item(key = "empty") {
                Text(
                    "No contacts yet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )
            }
        }
        sections.forEach { (letter, items) ->
            item(key = "h-$letter") { SectionHeader(letter.toString()) }
            itemsIndexed(items, key = { _, c -> c.id }) { i, contact ->
                ExpressiveSegmentedRow(
                    index = i,
                    count = items.size,
                    onClick = { onOpenContact(contact.id) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.padding(bottom = 2.dp),
                ) {
                    ContactAvatar(contact.name, contact.thumbnailUri, size = 44.dp)
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(start = 14.dp),
                    ) {
                        Text(contact.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val primary = contact.primaryNumber
                        if (primary != null) {
                            Text(
                                primary.typeLabel + if (contact.numbers.size > 1) " · ${contact.numbers.size} numbers" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (contact.starred) {
                        Icon(Icons.Filled.Star, contentDescription = "Favorite", tint = MaterialTheme.colorScheme.tertiary)
                    }
                }
            }
        }
    }
}
