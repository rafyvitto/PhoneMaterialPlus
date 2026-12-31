package com.rafyvitto.phoneplus.ui

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.telecom.TelecomManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass
import com.rafyvitto.phoneplus.ui.components.EmptyState
import com.rafyvitto.phoneplus.ui.components.LocalHideBackArrow
import com.rafyvitto.phoneplus.ui.home.HomeDialpad
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafyvitto.phoneplus.ui.contact.CallHistoryScreen
import com.rafyvitto.phoneplus.ui.contact.ContactDetailScreen
import com.rafyvitto.phoneplus.ui.home.HomeScreen
import com.rafyvitto.phoneplus.ui.search.SearchScreen
import com.rafyvitto.phoneplus.ui.settings.AboutScreen
import com.rafyvitto.phoneplus.ui.settings.BlockedNumbersScreen
import com.rafyvitto.phoneplus.ui.settings.GitHubUpdateDialogHost
import com.rafyvitto.phoneplus.ui.settings.QuickResponsesScreen
import com.rafyvitto.phoneplus.ui.settings.SettingsScreen
import com.rafyvitto.phoneplus.ui.theme.AuroraColors
import com.rafyvitto.phoneplus.ui.theme.AuroraMath
import com.rafyvitto.phoneplus.ui.theme.HueBlurBackground
import com.rafyvitto.phoneplus.ui.theme.LocalGlass
import com.rafyvitto.phoneplus.ui.theme.LocalHueBackground
import com.rafyvitto.phoneplus.ui.theme.PlainDarkBackground
import com.rafyvitto.phoneplus.ui.theme.RedCrimsonColors
import com.rafyvitto.phoneplus.ui.theme.RedCrimsonMath
import com.rafyvitto.phoneplus.ui.theme.RedCrimsonSurfaceMode
import androidx.compose.foundation.background
import com.rafyvitto.phoneplus.ui.theme.M3ExpressiveMotion
import com.rafyvitto.phoneplus.ui.welcome.WelcomeOnboardingScreen
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

private val RUNTIME_PERMISSIONS = buildList {
    add(Manifest.permission.CALL_PHONE)
    add(Manifest.permission.READ_PHONE_STATE)
    add(Manifest.permission.READ_CALL_LOG)
    add(Manifest.permission.WRITE_CALL_LOG)
    add(Manifest.permission.READ_CONTACTS)
    add(Manifest.permission.WRITE_CONTACTS)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) add(Manifest.permission.READ_PHONE_NUMBERS)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(Manifest.permission.BLUETOOTH_CONNECT)
}.toTypedArray()

private fun Context.hasPermission(p: String) = ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED

fun defaultDialerRequestIntent(context: Context): Intent =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        context.getSystemService(RoleManager::class.java).createRequestRoleIntent(RoleManager.ROLE_DIALER)
    } else {
        Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER)
            .putExtra(TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME, context.packageName)
    }

/** App root: permissions + default-dialer role, and the animated in-app back stack. */
@Composable
fun PhonePlusApp(vm: DialerViewModel) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val isDefaultDialer by vm.isDefaultDialer.collectAsStateWithLifecycle()
    var contactsGranted by remember { mutableStateOf(context.hasPermission(Manifest.permission.READ_CONTACTS)) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        contactsGranted = context.hasPermission(Manifest.permission.READ_CONTACTS)
        vm.onPermissionsChanged()
    }
    val requestMissingPermissions = {
        val missing = RUNTIME_PERMISSIONS.filterNot { context.hasPermission(it) }
        if (missing.isNotEmpty()) permissionLauncher.launch(missing.toTypedArray())
    }
    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        vm.onPermissionsChanged()
        requestMissingPermissions()
    }
    val requestDefaultDialer = { roleLauncher.launch(defaultDialerRequestIntent(context)) }

    // Once onboarding is finished, ask for the dialer role (if still needed) and missing permissions.
    LaunchedEffect(settings.hasCompletedOnboarding) {
        if (!settings.hasCompletedOnboarding) return@LaunchedEffect
        if (!vm.isDefaultDialer.value) requestDefaultDialer() else requestMissingPermissions()
    }
    LifecycleResumeEffect(Unit) {
        contactsGranted = context.hasPermission(Manifest.permission.READ_CONTACTS)
        vm.onPermissionsChanged()
        onPauseOrDispose { }
    }

    BackHandler(enabled = settings.hasCompletedOnboarding && (vm.backStack.size > 1 || vm.dialpadOpen)) { vm.back() }

    val adaptive = currentWindowAdaptiveInfoV2()
    val isLargeScreen = adaptive.windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND) &&
        adaptive.windowSizeClass.isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND)

    val glass = LocalGlass.current
    val appHaze = rememberHazeState()
    val auroraBackdrop = glass.isAurora && LocalHueBackground.current
    val crimsonBackdrop = glass.isRedCrimson && LocalHueBackground.current
    val transparentRoot = glass.active || auroraBackdrop || crimsonBackdrop
    Box(Modifier.fillMaxSize()) {
        if (glass.active) {
            // Frosted / Liquid Glass: a soft hue field the see-through surfaces sit on. Static here
            // (the dialer stays open a long time); the in-call screen uses the animated version.
            val opaque = glass.opaqueScheme ?: MaterialTheme.colorScheme
            if (LocalHueBackground.current) {
                HueBlurBackground(
                    base = opaque.surface,
                    colors = listOf(opaque.primary, opaque.tertiary, opaque.secondary),
                    intensity = if (glass.dark) 0.34f else 0.30f,
                    animated = false,
                    modifier = Modifier.hazeSource(appHaze, zIndex = 0f),
                )
            } else {
                // Hue background off (Settings > Appearance): a plain backdrop for the glass to blur.
                // Dark grey rather than the surface colour, which is pure black on AMOLED.
                val plain = if (glass.dark) PlainDarkBackground else opaque.surface
                Box(
                    Modifier
                        .fillMaxSize()
                        .hazeSource(appHaze, zIndex = 0f)
                        .background(plain),
                )
            }
        } else if (crimsonBackdrop) {
            // Red Crimson: pitch obsidian / OLED canvas with restrained electric crimson telemetry glow.
            val baseBg = when {
                !glass.dark -> RedCrimsonColors.LightSurface
                glass.crimsonSurfaceMode == RedCrimsonSurfaceMode.OLED_BLACK -> Color.Black
                else -> RedCrimsonColors.ObsidianBg
            }
            HueBlurBackground(
                base = baseBg,
                colors = listOf(
                    glass.crimsonAccent.primaryColor,
                    glass.crimsonAccent.highlightColor,
                    glass.crimsonAccent.primaryColor,
                ),
                intensity = RedCrimsonMath.backdropGlowAlpha(glass.crimsonPulseGlow, glass.dark),
                animated = false,
            )
        } else if (auroraBackdrop) {
            // Aurora Expressive: deep velvet aubergine canvas with soft orchid & cyan ambient glow.
            HueBlurBackground(
                base = if (glass.dark) AuroraColors.Surface else AuroraColors.LightSurface,
                colors = if (glass.dark) {
                    listOf(AuroraColors.Orchid, AuroraColors.Cyan, AuroraColors.Iris)
                } else {
                    listOf(AuroraColors.LightOrchid, AuroraColors.LightCyan, AuroraColors.LightIris)
                },
                intensity = AuroraMath.backdropGlowAlpha(glass.auroraRimGlow, glass.dark),
                animated = false,
            )
        }
        CompositionLocalProvider(LocalGlass provides glass.copy(hazeState = if (glass.active) appHaze else null)) {
            AppContent(vm, contactsGranted, requestMissingPermissions, requestDefaultDialer, transparentRoot)
        }

        // First-run Welcome Setup Screen (mirrors LauncherMaterialPlus; also re-openable from About)
        AnimatedVisibility(
            visible = !settings.hasCompletedOnboarding,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            WelcomeOnboardingScreen(
                settings = settings,
                isDefaultDialer = isDefaultDialer,
                hasContactsPermission = contactsGranted,
                isLargeScreen = isLargeScreen,
                onSelectDesignSystem = vm::setDesignSystem,
                onSelectDarkTheme = vm::setDarkTheme,
                onSetHueBackground = vm::setHueBackground,
                onSetGrayscaleCallerPhoto = vm::setGrayscaleCallerPhoto,
                onRequestDefaultDialer = requestDefaultDialer,
                onRequestPermissions = requestMissingPermissions,
                onComplete = { vm.setOnboardingCompleted(true) },
            )
        }

        // Proactive GitHub Releases update dialog (active after onboarding completes)
        GitHubUpdateDialogHost(enabled = settings.hasCompletedOnboarding)
    }
}

@Composable
private fun AppContent(
    vm: DialerViewModel,
    contactsGranted: Boolean,
    requestMissingPermissions: () -> Unit,
    requestDefaultDialer: () -> Unit,
    glassActive: Boolean,
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = if (glassActive) Color.Transparent else MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        // Unfolded foldables and tablets: Home becomes a list pane with a detail pane beside it.
        // Landscape phones stay single-pane (too short for two useful panes).
        val adaptive = currentWindowAdaptiveInfoV2()
        val twoPane = adaptive.windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND) &&
            adaptive.windowSizeClass.isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND)
        if (vm.twoPane != twoPane) vm.twoPane = twoPane

        val current = vm.backStack.last()
        val depth = vm.backStack.size
        var lastDepth by remember { mutableIntStateOf(depth) }
        val forward = depth >= lastDepth
        SideEffect { lastDepth = depth }
        val inPanes = twoPane && current.isPaneRoute()
        AnimatedContent(
            targetState = if (inPanes) PANES else current,
            transitionSpec = {
                if (forward) {
                    (slideInHorizontally(M3ExpressiveMotion.defaultSpatial()) { it / 4 } + fadeIn(M3ExpressiveMotion.defaultEffects()))
                        .togetherWith(fadeOut(M3ExpressiveMotion.fastEffects()))
                } else {
                    fadeIn(M3ExpressiveMotion.defaultEffects())
                        .togetherWith(slideOutHorizontally(M3ExpressiveMotion.fastSpatial()) { it / 4 } + fadeOut(M3ExpressiveMotion.fastEffects()))
                }
            },
            label = "nav",
        ) { screen ->
            if (screen == PANES) {
                TwoPaneHome(vm, glassActive, adaptive) { route ->
                    RouteScreen(vm, route, contactsGranted, requestMissingPermissions, requestDefaultDialer)
                }
            } else {
                RouteScreen(vm, screen as Route, contactsGranted, requestMissingPermissions, requestDefaultDialer)
            }
        }
    }
}

private const val PANES = "panes"

private fun Route.isPaneRoute() = this == Route.Home || this is Route.ContactDetail || this is Route.CallHistory

@Composable
private fun RouteScreen(
    vm: DialerViewModel,
    route: Route,
    contactsGranted: Boolean,
    requestMissingPermissions: () -> Unit,
    requestDefaultDialer: () -> Unit,
) {
    val back: () -> Unit = { vm.back() }
    when (route) {
        Route.Home -> HomeScreen(
            vm = vm,
            hasContactsPermission = contactsGranted,
            onRequestPermissions = requestMissingPermissions,
            onRequestDefaultDialer = requestDefaultDialer,
        )
        Route.Search -> SearchScreen(vm, onBack = back, onOpenContact = { vm.openDetail(Route.ContactDetail(it)) })
        is Route.ContactDetail -> ContactDetailScreen(
            vm = vm,
            contactId = route.contactId,
            onBack = back,
            onOpenHistory = { vm.navigate(Route.CallHistory(it)) },
        )
        is Route.CallHistory -> CallHistoryScreen(
            vm = vm,
            number = route.number,
            onBack = back,
            onOpenContact = { vm.navigate(Route.ContactDetail(it)) },
        )
        Route.Settings -> SettingsScreen(vm, onBack = back, onRequestDefaultDialer = requestDefaultDialer)
        Route.BlockedNumbers -> BlockedNumbersScreen(vm, onBack = back)
        Route.QuickResponses -> QuickResponsesScreen(vm, onBack = back)
        Route.SpamScreening -> com.rafyvitto.phoneplus.ui.settings.SpamScreeningScreen(vm, onBack = back)
        Route.About -> AboutScreen(
            onBack = back,
            onOpenCredits = { vm.navigate(Route.Credits) },
            onOpenWelcome = { vm.setOnboardingCompleted(false) },
        )
        Route.Credits -> com.rafyvitto.phoneplus.ui.settings.CreditsScreen(onBack = back)
        Route.CallRecording -> com.rafyvitto.phoneplus.ui.settings.CallRecordingScreen(vm, onBack = back)
        Route.CoverScreen -> com.rafyvitto.phoneplus.ui.settings.CoverScreenSettingsScreen(vm, onBack = back)
    }
}

/**
 * Unfolded layout: Home (with its nav rail or glass bar) as the list pane, and a detail pane on
 * the right showing the selected contact / call history, the dialpad, or a hint. On a half-open
 * book-style foldable the split follows the hinge so nothing sits in the crease.
 */
@Composable
private fun TwoPaneHome(
    vm: DialerViewModel,
    glassActive: Boolean,
    adaptive: androidx.compose.material3.adaptive.WindowAdaptiveInfo,
    routeScreen: @Composable (Route) -> Unit,
) {
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val total = maxWidth
        val hinge = adaptive.windowPosture.hingeList.firstOrNull { it.isVertical && (it.isSeparating || it.isOccluding) }
        val split = TwoPaneMath.split(
            totalDp = total.value,
            railDp = if (glassActive) 0f else 80f,
            hingeStartDp = hinge?.let { with(density) { it.bounds.left.toDp().value } },
            hingeEndDp = hinge?.let { with(density) { it.bounds.right.toDp().value } },
        )
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.width(split.listDp.dp).fillMaxHeight()) {
                routeScreen(Route.Home)
            }
            if (split.gapDp > 0f) {
                Spacer(Modifier.width(split.gapDp.dp))
            } else {
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            }
            Box(Modifier.weight(1f).fillMaxHeight()) {
                val top = vm.backStack.last()
                val paneKey: Any = when {
                    top != Route.Home -> top
                    vm.dialpadOpen -> DETAIL_DIALPAD
                    else -> DETAIL_EMPTY
                }
                AnimatedContent(
                    targetState = paneKey,
                    transitionSpec = {
                        (fadeIn(M3ExpressiveMotion.defaultEffects()) + slideInHorizontally(M3ExpressiveMotion.defaultSpatial()) { it / 8 })
                            .togetherWith(fadeOut(M3ExpressiveMotion.fastEffects()))
                    },
                    label = "detailPane",
                ) { key ->
                    when (key) {
                        is Route -> {
                            // The first page beside the list needs no back arrow; deeper pages keep it.
                            val first = vm.backStack.indexOf(key) <= 1
                            CompositionLocalProvider(LocalHideBackArrow provides first) { routeScreen(key) }
                        }
                        DETAIL_DIALPAD -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                            HomeDialpad(vm, Modifier.widthIn(max = 520.dp))
                        }
                        else -> Box(
                            Modifier.fillMaxSize().statusBarsPadding().padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            EmptyState(
                                icon = Icons.Filled.TouchApp,
                                title = "Nothing selected",
                                message = "Pick a call or contact to see it here, or open the dialpad.",
                            )
                        }
                    }
                }
            }
        }
    }
}

private const val DETAIL_DIALPAD = "dialpad"
private const val DETAIL_EMPTY = "empty"

/** Pane widths for the two-pane layout (pure, unit-tested). */
internal object TwoPaneMath {
    data class Split(val listDp: Float, val gapDp: Float)

    /**
     * List pane width. A separating/occluding vertical hinge wins (list ends at the hinge, the
     * detail starts after it). Otherwise the content areas are balanced: the list pane also holds
     * the nav rail, so it gets half the rail extra, clamped to a sensible list width.
     */
    fun split(totalDp: Float, railDp: Float, hingeStartDp: Float?, hingeEndDp: Float?): Split {
        if (hingeStartDp != null && hingeEndDp != null && hingeStartDp > 0f && hingeEndDp < totalDp) {
            return Split(hingeStartDp, (hingeEndDp - hingeStartDp).coerceAtLeast(0f))
        }
        val balanced = (totalDp + railDp) / 2f
        val minList = 280f + railDp
        val maxList = minOf(560f + railDp, totalDp - 280f)
        val list = if (maxList <= minList) totalDp / 2f else balanced.coerceIn(minList, maxList)
        return Split(list, 0f)
    }
}
