package com.rafyvitto.phoneplus.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.rounded.PhoneForwarded
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFloatingActionButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafyvitto.phoneplus.telecom.CallManager
import com.rafyvitto.phoneplus.telecom.CallState
import com.rafyvitto.phoneplus.ui.DialerViewModel
import com.rafyvitto.phoneplus.ui.HomeTab
import com.rafyvitto.phoneplus.ui.Route
import com.rafyvitto.phoneplus.ui.call.InCallActivity
import com.rafyvitto.phoneplus.ui.theme.ExpressiveButton
import com.rafyvitto.phoneplus.ui.theme.ExpressiveButtonSize
import com.rafyvitto.phoneplus.ui.theme.ExpressiveHeroBadge
import com.rafyvitto.phoneplus.ui.theme.M3ExpressiveMotion
import com.rafyvitto.phoneplus.ui.theme.M3ExpressivePolygons
import com.rafyvitto.phoneplus.ui.theme.LocalGlass
import com.rafyvitto.phoneplus.ui.theme.OpaqueSurfaces
import com.rafyvitto.phoneplus.ui.theme.glassSurface
import com.rafyvitto.phoneplus.ui.theme.glassBorder
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    vm: DialerViewModel,
    hasContactsPermission: Boolean,
    onRequestPermissions: () -> Unit,
    onRequestDefaultDialer: () -> Unit,
) {
    val context = LocalContext.current
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val frequents by vm.frequents.collectAsStateWithLifecycle()
    val recents by vm.recents.collectAsStateWithLifecycle()
    val contacts by vm.contacts.collectAsStateWithLifecycle()
    val unreadMissed by vm.unreadMissed.collectAsStateWithLifecycle()
    val isDefault by vm.isDefaultDialer.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val liveCalls by CallManager.calls.collectAsStateWithLifecycle()
    val voicemail by vm.voicemail.collectAsStateWithLifecycle()
    var confirmClear by remember { mutableStateOf(false) }

    val activeCall = liveCalls.firstOrNull { it.parentId == null && it.state != CallState.DISCONNECTED }
    val glass = LocalGlass.current
    val appHazeFallback = rememberHazeState()

    // Sections live in a pager so you can swipe between Favorites, Recents and Contacts.
    val pagerState = rememberPagerState(initialPage = tabIndex(vm.tab)) { TABS.size }
    val scope = rememberCoroutineScope()
    // While a tab tap is animating the pager, [pendingPage] holds the tapped page. It wins over
    // whatever the pager briefly reports mid-animation, so a quick second tap is never overridden
    // by a stale "settled" page from the cancelled first animation.
    var pendingPage by remember { mutableStateOf<Int?>(null) }
    var tapToken by remember { mutableIntStateOf(0) }
    var scrollJob by remember { mutableStateOf<Job?>(null) }

    val selectTab: (HomeTab) -> Unit = { tab ->
        val target = tabIndex(tab)
        vm.dialpadOpen = false
        vm.tab = tab
        pendingPage = target
        val token = ++tapToken
        scrollJob?.cancel()
        scrollJob = scope.launch {
            try {
                pagerState.animateScrollToPage(target, animationSpec = M3ExpressiveMotion.defaultSpatial<Float>())
            } finally {
                // Only the latest tap clears the lock (a cancelled older animation must not).
                if (token == tapToken) pendingPage = null
            }
        }
    }

    // External tab changes (e.g. the "show call log" intent) scroll the pager too.
    LaunchedEffect(vm.tab) {
        val target = tabIndex(vm.tab)
        if (pendingPage == null && !pagerState.isScrollInProgress && target != pagerState.currentPage) selectTab(vm.tab)
    }
    // Swipes update the selected tab once the page settles (ignored while a tap is animating).
    LaunchedEffect(pagerState) {
        snapshotFlow { pendingPage to pagerState.settledPage }
            .collect { state -> if (state.first == null) vm.tab = TABS[state.second].tab }
    }
    // Missed calls count as seen only once Recents is actually on screen (not while swiping past it).
    LaunchedEffect(pagerState.settledPage) {
        if (TABS[pagerState.settledPage].tab == HomeTab.RECENTS) vm.markMissedRead()
    }
    // The nav highlight follows the swipe as soon as the target page changes.
    val shownTab = TABS[pendingPage ?: pagerState.targetPage].tab
    val badges = TabBadges(
        unreadMissed = unreadMissed,
        voicemail = if (voicemail.waiting) voicemail.total ?: -1 else 0,
    )

    val floatingChrome = glass.usesFloatingChrome
    val oneUiNav = settings.oneUiNavBar
    val useFloatingBar = floatingChrome || oneUiNav
    val navHaze = if (glass.active) (glass.hazeState ?: appHazeFallback) else appHazeFallback
    val transparentBackdrop = glass.active || ((glass.isAurora || glass.isRedCrimson) && com.rafyvitto.phoneplus.ui.theme.LocalHueBackground.current)

    val density = LocalDensity.current
    var oneUiNavVisible by remember { mutableStateOf(true) }
    var oneUiScrollAccum by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(shownTab, oneUiNav, vm.dialpadOpen) {
        oneUiNavVisible = true
        oneUiScrollAccum = 0f
    }
    val oneUiNestedScroll = remember(oneUiNav, density) {
        val hidePx = with(density) { OneUiScrollFadeMath.HIDE_THRESHOLD_DP.dp.toPx() }
        val showPx = with(density) { OneUiScrollFadeMath.SHOW_THRESHOLD_DP.dp.toPx() }
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (oneUiNav && consumed.y != 0f) {
                    val (nextVisible, nextAccum) = OneUiScrollFadeMath.step(
                        visible = oneUiNavVisible,
                        accumPx = oneUiScrollAccum,
                        dyPx = consumed.y,
                        hideThresholdPx = hidePx,
                        showThresholdPx = showPx,
                    )
                    oneUiNavVisible = nextVisible
                    oneUiScrollAccum = nextAccum
                }
                return Offset.Zero
            }
        }
    }

    HomeNavigationFrame(glassActive = useFloatingBar, selected = shownTab, badges = badges, onSelect = selectTab) {
        Box(Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = if (transparentBackdrop) Color.Transparent else MaterialTheme.colorScheme.surface,
                // Glass, Aurora, or One UI designs: floating pill tab bar over the content.
                bottomBar = {
                    when {
                        oneUiNav -> OneUiNavBar(
                            selected = shownTab,
                            badges = badges,
                            onSelect = selectTab,
                            hazeState = navHaze,
                            visible = oneUiNavVisible && !vm.dialpadOpen,
                        )
                        floatingChrome -> GlassNavBar(
                            selected = shownTab,
                            badges = badges,
                            onSelect = selectTab,
                            squared = settings.squareBars,
                        )
                    }
                },
                topBar = {
                    Column(Modifier.statusBarsPadding()) {
                        SearchPill(
                            onSearch = { vm.navigate(Route.Search) },
                            onSettings = { vm.navigate(Route.Settings) },
                            onClearHistory = { confirmClear = true },
                            squared = settings.squareBars,
                        )
                        AnimatedVisibility(visible = activeCall != null) {
                            ReturnToCallBanner(
                                title = activeCall?.title ?: "",
                                onClick = { context.startActivity(InCallActivity.intent(context)) },
                            )
                        }
                        AnimatedVisibility(visible = !isDefault) {
                            DefaultDialerBanner(onRequestDefaultDialer)
                        }
                    }
                },
                floatingActionButton = {
                    AnimatedVisibility(
                        visible = !vm.dialpadOpen,
                        enter = scaleIn(M3ExpressiveMotion.fastSpatial()) + fadeIn(),
                        exit = scaleOut(M3ExpressiveMotion.fastSpatial()) + fadeOut(),
                    ) {
                        if (floatingChrome) {
                            GlassDialpadFab(onClick = { vm.showDialpad() })
                        } else {
                            MediumFloatingActionButton(
                                onClick = { vm.showDialpad() },
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ) {
                                Icon(Icons.Filled.Dialpad, contentDescription = "Open dialpad", modifier = Modifier.size(28.dp))
                            }
                        }
                    }
                },
            ) { padding ->
                Box(Modifier.fillMaxSize()) {
                HorizontalPager(
                    state = pagerState,
                    key = { TABS[it].tab },
                    // The lists are a Haze layer above the hue backdrop, so the search bar, FAB,
                    // nav bar, One UI bottom blur and dialpad blur whatever scrolls underneath them.
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (oneUiNav) Modifier.nestedScroll(oneUiNestedScroll) else Modifier)
                        .then(if (glass.active || oneUiNav) Modifier.hazeSource(navHaze, zIndex = 1f) else Modifier),
                ) { page ->
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                // Fade out (and settle back slightly) as a section slides away;
                                // the incoming section fades in.
                                val f = HomePagerMotion.distance(pagerState.currentPage, pagerState.currentPageOffsetFraction, page)
                                alpha = HomePagerMotion.alpha(f)
                                val s = HomePagerMotion.scale(f)
                                scaleX = s
                                scaleY = s
                            },
                    ) {
                    when (TABS[page].tab) {
                        HomeTab.FAVORITES -> FavoritesTab(
                            favorites = favorites,
                            frequents = frequents,
                            contentPadding = padding,
                            onCall = vm::call,
                            onOpenContact = { vm.openDetail(Route.ContactDetail(it)) },
                            onBrowseContacts = { selectTab(HomeTab.CONTACTS) },
                        )
                        HomeTab.RECENTS -> RecentsTab(
                            groups = recents,
                            filter = vm.recentsFilter,
                            onFilterChange = { vm.recentsFilter = it },
                            contentPadding = padding,
                            canBlock = isDefault && vm.canBlock(),
                            isBlocked = vm::isBlocked,
                            onCall = vm::call,
                            onOpenContact = { vm.openDetail(Route.ContactDetail(it)) },
                            onOpenHistory = { vm.openDetail(Route.CallHistory(it)) },
                            onEditBeforeCall = { vm.openDialpad(it) },
                            onBlock = { vm.block(it) },
                            onUnblock = { vm.unblock(it) },
                            onDelete = { vm.deleteCalls(it) },
                            onVisible = {},
                            voicemail = voicemail,
                            onOpenVoicemail = { selectTab(HomeTab.VOICEMAIL) },
                            onCallVoicemail = { vm.callVoicemail(null) },
                            twoPane = vm.twoPane,
                            isSelected = { g ->
                                when (val d = vm.backStack.lastOrNull()) {
                                    is Route.ContactDetail -> g.contactId == d.contactId
                                    is Route.CallHistory -> g.contactId == null && g.number == d.number
                                    else -> false
                                }
                            },
                            onOpenDetail = { g ->
                                val id = g.contactId
                                vm.openDetail(if (id != null) Route.ContactDetail(id) else Route.CallHistory(g.number))
                            },
                        )
                        HomeTab.VOICEMAIL -> com.rafyvitto.phoneplus.ui.voicemail.VoicemailTab(
                            vm = vm,
                            contentPadding = padding,
                        )
                        HomeTab.CONTACTS -> ContactsTab(
                            contacts = contacts,
                            contentPadding = padding,
                            hasPermission = hasContactsPermission,
                            onRequestPermission = onRequestPermissions,
                            onOpenContact = { vm.openDetail(Route.ContactDetail(it)) },
                        )
                    }
                    }
                }
                if (oneUiNav) {
                    OneUiBottomBlurBackdrop(
                        hazeState = navHaze,
                        visible = oneUiNavVisible && !vm.dialpadOpen,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
                }
            }

            // Scrim + dialpad panel (phones). In two-pane mode the dialpad lives in the detail pane.
            AnimatedVisibility(visible = vm.dialpadOpen && !vm.twoPane, enter = fadeIn(), exit = fadeOut()) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null,
                        ) { vm.dialpadOpen = false },
                )
            }
            AnimatedVisibility(
                visible = vm.dialpadOpen && !vm.twoPane,
                enter = slideInVertically(M3ExpressiveMotion.defaultSpatial()) { it },
                exit = slideOutVertically(M3ExpressiveMotion.fastSpatial()) { it },
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                HomeDialpad(vm)
            }
        }
    }

    if (confirmClear) OpaqueSurfaces {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear call history?") },
            text = { Text("This deletes all of your recent calls.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    vm.clearCallLog()
                }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
}

/**
 * The dialpad with T9 suggestions and redial. Phones show it as a bottom panel over Home; on
 * unfolded foldables and tablets it fills the detail pane next to the lists.
 */
@Composable
fun HomeDialpad(vm: DialerViewModel, modifier: Modifier = Modifier) {
    val contacts by vm.contacts.collectAsStateWithLifecycle()
    val recents by vm.recents.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val suggestions = remember(vm.dialNumber, contacts) {
        if (vm.dialNumber.length >= 2) vm.search(vm.dialNumber, t9 = true) else emptyList()
    }
    val lastDialed = remember(recents) {
        recents.firstOrNull { g -> g.latest.type == com.rafyvitto.phoneplus.data.CallType.OUTGOING }?.number
    }
    DialpadPanel(
        number = vm.dialNumber,
        onNumberChange = { vm.dialNumber = it },
        suggestions = suggestions,
        lastDialed = lastDialed,
        tones = settings.dialpadTones,
        haptics = settings.dialpadHaptics,
        onCall = vm::call,
        onHide = { vm.dialpadOpen = false },
        modifier = modifier,
    )
}

@Composable
private fun SearchPill(
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    onClearHistory: () -> Unit,
    squared: Boolean,
) {
    var menu by remember { mutableStateOf(false) }
    val corner by animateDpAsState(BarShapeMath.searchCornerDp(squared).dp, M3ExpressiveMotion.defaultSpatial(), label = "searchCorner")
    val shape = RoundedCornerShape(corner)
    Surface(
        shape = shape,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .height(56.dp)
            .glassSurface(shape, MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onSearch),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 20.dp, end = 4.dp)) {
            Icon(
                Icons.Filled.Search,
                contentDescription = null,
                tint = if (LocalGlass.current.isAurora || LocalGlass.current.isRedCrimson) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "Search contacts",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 14.dp),
            )
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "More options")
                }
                OpaqueSurfaces {
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = RoundedCornerShape(16.dp)) {
                        DropdownMenuItem(text = { Text("Clear call history") }, onClick = {
                            menu = false
                            onClearHistory()
                        })
                        DropdownMenuItem(text = { Text("Settings") }, onClick = {
                            menu = false
                            onSettings()
                        })
                    }
                }
            }
        }
    }
}

@Composable
private fun ReturnToCallBanner(title: String, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = com.rafyvitto.phoneplus.ui.theme.CallColors.Answer,
        contentColor = androidx.compose.ui.graphics.Color.White,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            Icon(Icons.Filled.PhoneInTalk, contentDescription = null)
            Text(
                "Return to call · $title",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DefaultDialerBanner(onSetDefault: () -> Unit) {
    val glass = LocalGlass.current
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = glass.tint(MaterialTheme.colorScheme.secondaryContainer),
        border = glassBorder(glass),
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
            ExpressiveHeroBadge(
                icon = Icons.AutoMirrored.Rounded.PhoneForwarded,
                shape = M3ExpressivePolygons.Cookie9Sided,
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
            )
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp),
            ) {
                Text("Make ${androidx.compose.ui.res.stringResource(com.rafyvitto.phoneplus.R.string.app_name)} your phone app", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Needed to handle calls, show caller info and block numbers.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            ExpressiveButton(onClick = onSetDefault, size = ExpressiveButtonSize.S) {
                Text("Set", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
        }
    }
}
