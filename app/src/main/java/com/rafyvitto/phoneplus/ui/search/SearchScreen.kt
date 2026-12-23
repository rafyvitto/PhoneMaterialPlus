package com.rafyvitto.phoneplus.ui.search

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafyvitto.phoneplus.data.PhoneNumbers
import com.rafyvitto.phoneplus.ui.DialerViewModel
import com.rafyvitto.phoneplus.ui.components.ContactAvatar
import com.rafyvitto.phoneplus.ui.components.EmptyState
import com.rafyvitto.phoneplus.ui.components.PhoneIntents
import com.rafyvitto.phoneplus.ui.components.SectionHeader
import com.rafyvitto.phoneplus.ui.theme.ExpressiveSegmentedRow

@Composable
fun SearchScreen(vm: DialerViewModel, onBack: () -> Unit, onOpenContact: (Long) -> Unit) {
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    val contacts by vm.contacts.collectAsStateWithLifecycle()
    val results = remember(query, contacts) { vm.search(query) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val dialable = remember(query) {
        val phoneChars = query.isNotBlank() && query.all { it.isDigit() || it in "+*#()- ." }
        PhoneNumbers.digitsOnly(query).takeIf { phoneChars && it.count(Char::isDigit) >= 3 }
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding(),
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .height(56.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                TextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search contacts and numbers") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focus),
                )
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, contentDescription = "Clear search") }
                }
            }
        }

        if (query.isNotBlank() && results.isEmpty() && dialable == null) {
            EmptyState(icon = Icons.Outlined.SearchOff, title = "No results", message = "No contacts match \"$query\".")
            return@Column
        }

        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            if (dialable != null) {
                item(key = "dial") {
                    val actions = listOf(
                        Triple(Icons.Filled.Call, "Call ${PhoneNumbers.format(context, dialable)}") { vm.call(dialable) },
                        Triple(Icons.Filled.PersonAdd, "Create new contact") { PhoneIntents.createContact(context, dialable) },
                        Triple(Icons.AutoMirrored.Filled.Message, "Send a message") { PhoneIntents.sendSms(context, dialable) },
                    )
                    Column(Modifier.padding(top = 8.dp)) {
                        actions.forEachIndexed { i, (icon, label, action) ->
                            ExpressiveSegmentedRow(index = i, count = actions.size, onClick = action, modifier = Modifier.padding(bottom = 2.dp)) {
                                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 16.dp))
                            }
                        }
                    }
                }
            }
            if (results.isNotEmpty()) {
                item(key = "header") { SectionHeader("Contacts") }
            }
            itemsIndexed(results, key = { i, r -> "${r.contact?.id}-$i" }) { i, r ->
                val c = r.contact ?: return@itemsIndexed
                ExpressiveSegmentedRow(
                    index = i,
                    count = results.size,
                    onClick = { onOpenContact(c.id) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.padding(bottom = 2.dp),
                ) {
                    ContactAvatar(c.name, c.thumbnailUri, size = 44.dp)
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(start = 14.dp),
                    ) {
                        Text(c.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (r.number.isNotBlank()) {
                            Text(
                                listOfNotNull(r.label, PhoneNumbers.format(context, r.number)).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (r.number.isNotBlank()) {
                        IconButton(onClick = { vm.call(r.number) }) {
                            Icon(Icons.Filled.Call, contentDescription = "Call ${c.name}", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}
