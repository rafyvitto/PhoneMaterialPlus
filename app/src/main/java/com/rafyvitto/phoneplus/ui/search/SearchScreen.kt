package com.rafyvitto.phoneplus.ui.search

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import kotlin.time.Duration.Companion.milliseconds
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.runtime.produceState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import com.rafyvitto.phoneplus.data.NearbyPlace
import com.rafyvitto.phoneplus.data.NearbyPlacesMath
import com.rafyvitto.phoneplus.data.NearbyResult
import kotlinx.coroutines.delay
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

    // ---- Nearby places (opt-in, OpenStreetMap) ----
    val settings by vm.settings.collectAsStateWithLifecycle()
    var locationGranted by remember { mutableStateOf(vm.hasLocationPermission()) }
    val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { locationGranted = it }
    var askConsent by remember { mutableStateOf(false) }
    // Words only (a dialled number isn't a place search).
    val placesQuery = remember(query) { NearbyPlacesMath.cleanQuery(query)?.takeIf { q -> q.any { it.isLetter() } } }
    val nearby by produceState<NearbyUi>(NearbyUi.Idle, placesQuery, settings.nearbyPlaces, locationGranted) {
        if (!settings.nearbyPlaces || placesQuery == null) {
            value = NearbyUi.Idle
            return@produceState
        }
        value = NearbyUi.Loading
        delay(700.milliseconds) // wait until typing pauses; keeps OpenStreetMap requests polite
        value = NearbyUi.Done(vm.searchNearby(placesQuery))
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

        if (query.isNotBlank() && results.isEmpty() && dialable == null && placesQuery == null) {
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
            if (placesQuery != null) {
                item(key = "places-header") { SectionHeader("Nearby places") }
                nearbySection(
                    query = placesQuery,
                    enabled = settings.nearbyPlaces,
                    state = nearby,
                    onOffer = { askConsent = true },
                    onAllowLocation = { locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) },
                    onCall = { vm.call(it.phone) },
                    onOpenMap = { place ->
                        val label = Uri.encode(place.name)
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, "geo:${place.lat},${place.lon}?q=${place.lat},${place.lon}($label)".toUri()))
                        }
                    },
                    onAttribution = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, NearbyPlacesMath.ATTRIBUTION_URL.toUri())) }
                    },
                )
            }
        }
    }

    if (askConsent) {
        AlertDialog(
            containerColor = com.rafyvitto.phoneplus.ui.theme.popupDialogColor(),
            onDismissRequest = { askConsent = false },
            icon = { Icon(Icons.Outlined.Place, contentDescription = null) },
            title = { Text("Search nearby places?") },
            text = {
                Text(
                    "To find nearby businesses with a phone number, what you type and your approximate " +
                        "location (rounded to about 1 km) are sent to public OpenStreetMap (Overpass) servers. " +
                        "Nothing is sent until you turn this on, and you can turn it off in Settings.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    askConsent = false
                    vm.setNearbyPlaces(true)
                    if (!locationGranted) locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                }) { Text("Turn on") }
            },
            dismissButton = { TextButton(onClick = { askConsent = false }) { Text("Not now") } },
        )
    }
}

@Composable
private fun Note(text: String, actionIcon: ImageVector? = null, onClick: (() -> Unit)? = null, loading: Boolean = false) {
    ExpressiveSegmentedRow(index = 0, count = 1, onClick = onClick) {
        when {
            loading -> CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
            actionIcon != null -> Icon(actionIcon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 16.dp))
    }
}

private sealed interface NearbyUi {
    data object Idle : NearbyUi
    data object Loading : NearbyUi
    data class Done(val result: NearbyResult) : NearbyUi
}

private fun LazyListScope.nearbySection(
    query: String,
    enabled: Boolean,
    state: NearbyUi,
    onOffer: () -> Unit,
    onAllowLocation: () -> Unit,
    onCall: (NearbyPlace) -> Unit,
    onOpenMap: (NearbyPlace) -> Unit,
    onAttribution: () -> Unit,
) {
    if (!enabled) {
        item(key = "places-offer") {
            Note("Search nearby places for \"$query\" (OpenStreetMap)", Icons.Outlined.TravelExplore, onOffer)
        }
        return
    }
    when (state) {
        NearbyUi.Idle -> Unit
        NearbyUi.Loading -> item(key = "places-loading") { Note("Searching nearby places…", loading = true) }
        is NearbyUi.Done -> when (val r = state.result) {
            NearbyResult.NoPermission -> item(key = "places-perm") {
                Note("Allow location access to search nearby places", Icons.Outlined.MyLocation, onAllowLocation)
            }
            NearbyResult.NoLocation -> item(key = "places-noloc") {
                Note("Couldn't get your location. Turn on location and try again.", Icons.Outlined.LocationOff)
            }
            is NearbyResult.Error -> item(key = "places-error") { Note(r.message, Icons.Outlined.CloudOff) }
            is NearbyResult.Places -> if (r.places.isEmpty()) {
                item(key = "places-empty") { Note("No nearby places with a phone number match \"$query\"", Icons.Outlined.SearchOff) }
            } else {
                itemsIndexed(r.places, key = { _, p -> "place-${p.id}" }) { i, place ->
                    ExpressiveSegmentedRow(
                        index = i,
                        count = r.places.size,
                        onClick = { onOpenMap(place) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.padding(bottom = 2.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Outlined.Place, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                        }
                        Column(
                            Modifier
                                .weight(1f)
                                .padding(start = 14.dp),
                        ) {
                            Text(place.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                listOfNotNull(place.category, place.address, NearbyPlacesMath.formatDistance(place.distanceMeters)).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = { onCall(place) }) {
                            Icon(Icons.Filled.Call, contentDescription = "Call ${place.name}", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                item(key = "places-attribution") {
                    Text(
                        "Places © OpenStreetMap contributors",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clickable(onClick = onAttribution)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}
