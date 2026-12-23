package com.rafyvitto.phoneplus.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafyvitto.phoneplus.data.AppSettings
import com.rafyvitto.phoneplus.data.PhoneNumbers
import com.rafyvitto.phoneplus.ui.DialerViewModel
import com.rafyvitto.phoneplus.ui.components.ContactAvatar
import com.rafyvitto.phoneplus.ui.components.EmptyState
import com.rafyvitto.phoneplus.ui.components.PageScaffold
import com.rafyvitto.phoneplus.ui.theme.ExpressiveIconLabelButton
import com.rafyvitto.phoneplus.ui.theme.ExpressiveButtonVariant
import com.rafyvitto.phoneplus.ui.theme.ExpressiveSegmentedRow

@Composable
fun BlockedNumbersScreen(vm: DialerViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val blocked by vm.blocked.collectAsStateWithLifecycle()
    val isDefault by vm.isDefaultDialer.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }

    PageScaffold(title = "Blocked numbers", onBack = onBack) { padding ->
        if (!isDefault) {
            EmptyState(
                icon = Icons.Outlined.Block,
                title = "Default phone app required",
                message = "Android only lets the default phone app manage blocked numbers.",
                modifier = Modifier.padding(padding),
            )
            return@PageScaffold
        }
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
        ) {
            item(key = "info") {
                Column {
                    Text(
                        "You won't receive calls or texts from blocked numbers.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 12.dp, bottom = 12.dp),
                    )
                    ExpressiveIconLabelButton(
                        Icons.Filled.Add,
                        "Add a number",
                        onClick = { adding = true },
                        variant = ExpressiveButtonVariant.FILLED,
                    )
                    Spacer(Modifier.height(16.dp))
                }
            }
            if (blocked.isEmpty()) {
                item(key = "empty") { EmptyState(Icons.Filled.Block, "No blocked numbers", "Numbers you block will show up here.") }
            }
            itemsIndexed(blocked, key = { _, b -> b.id }) { i, b ->
                val contact = vm.contactForNumber(b.number)
                ExpressiveSegmentedRow(index = i, count = blocked.size, modifier = Modifier.padding(bottom = 2.dp)) {
                    ContactAvatar(contact?.name, contact?.thumbnailUri, size = 40.dp)
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(start = 14.dp),
                    ) {
                        Text(contact?.name ?: PhoneNumbers.format(context, b.number), style = MaterialTheme.typography.titleMedium)
                        if (contact != null) {
                            Text(PhoneNumbers.format(context, b.number), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    IconButton(onClick = { vm.unblock(b.number) }) {
                        Icon(Icons.Filled.Close, contentDescription = "Unblock ${b.number}")
                    }
                }
            }
        }
    }

    if (adding) {
        var number by remember { mutableStateOf("") }
        AlertDialog(
            containerColor = com.rafyvitto.phoneplus.ui.theme.popupDialogColor(),
            onDismissRequest = { adding = false },
            title = { Text("Block a number") },
            text = {
                OutlinedTextField(
                    value = number,
                    onValueChange = { number = it },
                    label = { Text("Phone number") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(16.dp),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = number.any { it.isDigit() },
                    onClick = {
                        vm.block(number.trim())
                        adding = false
                    },
                ) { Text("Block") }
            },
            dismissButton = { TextButton(onClick = { adding = false }) { Text("Cancel") } },
        )
    }
}

@Composable
fun QuickResponsesScreen(vm: DialerViewModel, onBack: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val responses = settings.quickResponses
    var editIndex by remember { mutableIntStateOf(-2) } // -2 = closed, -1 = new

    PageScaffold(
        title = "Quick responses",
        onBack = onBack,
        actions = {
            IconButton(onClick = { vm.setQuickResponses(AppSettings.DEFAULT_QUICK_RESPONSES) }) {
                Icon(Icons.Filled.RestartAlt, contentDescription = "Reset to defaults")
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
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item(key = "info") {
                Text(
                    "Send one of these instead of answering. Tap to edit.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp, bottom = 12.dp),
                )
            }
            itemsIndexed(responses, key = { i, r -> "$i-$r" }) { i, text ->
                ExpressiveSegmentedRow(index = i, count = responses.size, onClick = { editIndex = i }) {
                    Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    if (responses.size > 1) {
                        IconButton(onClick = { vm.setQuickResponses(responses.filterIndexed { j, _ -> j != i }) }) {
                            Icon(Icons.Filled.Close, contentDescription = "Remove")
                        }
                    }
                }
            }
            item(key = "add") {
                Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    ExpressiveIconLabelButton(Icons.Filled.Add, "Add response", onClick = { editIndex = -1 })
                }
            }
        }
    }

    if (editIndex != -2) {
        var text by remember(editIndex) { mutableStateOf(responses.getOrNull(editIndex) ?: "") }
        AlertDialog(
            containerColor = com.rafyvitto.phoneplus.ui.theme.popupDialogColor(),
            onDismissRequest = { editIndex = -2 },
            title = { Text(if (editIndex == -1) "New quick response" else "Edit quick response") },
            text = {
                OutlinedTextField(value = text, onValueChange = { text = it }, shape = RoundedCornerShape(16.dp))
            },
            confirmButton = {
                TextButton(
                    enabled = text.isNotBlank(),
                    onClick = {
                        val updated = responses.toMutableList()
                        if (editIndex == -1) updated += text.trim() else updated[editIndex] = text.trim()
                        vm.setQuickResponses(updated)
                        editIndex = -2
                    },
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editIndex = -2 }) { Text("Cancel") } },
        )
    }
}
