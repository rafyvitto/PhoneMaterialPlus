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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import com.rafyvitto.phoneplus.ui.contact.CallHistoryScreen
import com.rafyvitto.phoneplus.ui.contact.ContactDetailScreen
import com.rafyvitto.phoneplus.ui.home.HomeScreen
import com.rafyvitto.phoneplus.ui.search.SearchScreen
import com.rafyvitto.phoneplus.ui.settings.AboutScreen
import com.rafyvitto.phoneplus.ui.settings.BlockedNumbersScreen
import com.rafyvitto.phoneplus.ui.settings.QuickResponsesScreen
import com.rafyvitto.phoneplus.ui.settings.SettingsScreen
import com.rafyvitto.phoneplus.ui.theme.HueBlurBackground
import com.rafyvitto.phoneplus.ui.theme.LocalGlass
import com.rafyvitto.phoneplus.ui.theme.M3ExpressiveMotion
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

    // First launch: ask for the dialer role (which pre-grants most permissions), then the rest.
    LaunchedEffect(Unit) {
        if (!vm.isDefaultDialer.value) requestDefaultDialer() else requestMissingPermissions()
    }
    LifecycleResumeEffect(Unit) {
        contactsGranted = context.hasPermission(Manifest.permission.READ_CONTACTS)
        vm.onPermissionsChanged()
        onPauseOrDispose { }
    }

    BackHandler(enabled = vm.backStack.size > 1 || vm.dialpadOpen) { vm.back() }

    val glass = LocalGlass.current
    val appHaze = rememberHazeState()
    Box(Modifier.fillMaxSize()) {
        if (glass.active) {
            // Frosted / Liquid Glass: a soft hue field the see-through surfaces sit on. Static here
            // (the dialer stays open a long time); the in-call screen uses the animated version.
            val opaque = glass.opaqueScheme ?: MaterialTheme.colorScheme
            HueBlurBackground(
                base = opaque.surface,
                colors = listOf(opaque.primary, opaque.tertiary, opaque.secondary),
                intensity = if (glass.dark) 0.34f else 0.30f,
                animated = false,
                modifier = Modifier.hazeSource(appHaze, zIndex = 0f),
            )
        }
        CompositionLocalProvider(LocalGlass provides glass.copy(hazeState = if (glass.active) appHaze else null)) {
            AppContent(vm, contactsGranted, requestMissingPermissions, requestDefaultDialer, glass.active)
        }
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
        val current = vm.backStack.last()
        val depth = vm.backStack.size
        var lastDepth by remember { mutableIntStateOf(depth) }
        val forward = depth >= lastDepth
        SideEffect { lastDepth = depth }
        AnimatedContent(
            targetState = current,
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
        ) { route ->
            val back: () -> Unit = { vm.back() }
            when (route) {
                Route.Home -> HomeScreen(
                    vm = vm,
                    hasContactsPermission = contactsGranted,
                    onRequestPermissions = requestMissingPermissions,
                    onRequestDefaultDialer = requestDefaultDialer,
                )
                Route.Search -> SearchScreen(vm, onBack = back, onOpenContact = { vm.navigate(Route.ContactDetail(it)) })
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
                Route.About -> AboutScreen(onBack = back)
            }
        }
    }
}
