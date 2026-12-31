package com.rafyvitto.phoneplus.ui.settings

import android.Manifest
import android.provider.Settings
import android.telecom.TelecomManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PhotoFilter
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Voicemail
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafyvitto.phoneplus.R
import com.rafyvitto.phoneplus.telecom.CoverScreenDisplay
import com.rafyvitto.phoneplus.telecom.IncomingCallPolicy
import com.rafyvitto.phoneplus.ui.DialerViewModel
import com.rafyvitto.phoneplus.ui.Route
import com.rafyvitto.phoneplus.ui.call.GlassCallPopup
import com.rafyvitto.phoneplus.ui.components.PageScaffold
import com.rafyvitto.phoneplus.ui.components.PhoneIntents
import com.rafyvitto.phoneplus.ui.theme.AccentColorOption
import com.rafyvitto.phoneplus.ui.theme.ColorStyleOption
import com.rafyvitto.phoneplus.ui.theme.DarkThemeOption
import com.rafyvitto.phoneplus.ui.theme.DesignSystem
import com.rafyvitto.phoneplus.ui.theme.LocalGlass
import com.rafyvitto.phoneplus.ui.theme.M3ExpressiveMotion
import com.rafyvitto.phoneplus.ui.theme.M3ExpressivePolygons
import com.rafyvitto.phoneplus.ui.theme.RedCrimsonAccentPreset
import com.rafyvitto.phoneplus.ui.theme.RedCrimsonMath
import com.rafyvitto.phoneplus.ui.theme.RedCrimsonSurfaceMode
import com.rafyvitto.phoneplus.ui.theme.auroraAccentBrush
import com.rafyvitto.phoneplus.ui.theme.generateStyledColorScheme
import com.rafyvitto.phoneplus.ui.theme.redCrimsonAccentBrush
import com.rafyvitto.phoneplus.ui.theme.resolveBadgeShape
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: DialerViewModel, onBack: () -> Unit, onRequestDefaultDialer: () -> Unit) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val isDefault by vm.isDefaultDialer.collectAsStateWithLifecycle()
    val blocked by vm.blocked.collectAsStateWithLifecycle()
    val theme = settings.theme
    val cs = MaterialTheme.colorScheme
    val glass = LocalGlass.current
    val appName = stringResource(R.string.app_name)
    val versionName = remember(context) { installedAppVersion(context) }
    val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    val hasCoverScreen = remember(context) {
        runCatching { CoverScreenDisplay.hasCoverScreenHardware(context) }.getOrDefault(false)
    }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    val q = searchQuery.trim()
    fun matches(vararg terms: String): Boolean =
        q.isEmpty() || terms.any { it.contains(q, ignoreCase = true) }

    // Re-checked on every resume, so coming back from the system screen hides granted setup prompts.
    var usageAccess by remember { mutableStateOf(IncomingCallPolicy.hasUsageAccess(context)) }
    var overlayAllowed by remember { mutableStateOf(GlassCallPopup.canDrawOverlays(context)) }
    LifecycleResumeEffect(Unit) {
        usageAccess = IncomingCallPolicy.hasUsageAccess(context)
        overlayAllowed = GlassCallPopup.canDrawOverlays(context)
        onPauseOrDispose { }
    }

    val needsOverlay = !overlayAllowed && (theme.designSystem.isGlass || hasCoverScreen)
    val showSetupGroup = q.isEmpty() && (!isDefault || !usageAccess || needsOverlay)

    val showAppearance = matches(
        "appearance", "theme", "design system", "red crimson", "crimson", "obsidian", "oled", "pulse",
        "aurora", "frosted", "liquid", "glass",
        "dark", "light", "system", "navigation bar", "one ui", "pill", "rounded", "squared",
        "accent", "color", "hue", "rim", "glow", "scalloped", "badges",
    )
    val showDisplay = matches(
        "display", "sort", "last name", "surname", "caller location", "monochrome",
        "grayscale", "caller photo", "nearby places", "openstreetmap", "search",
    )
    val showCalls = matches(
        "calls", "cover screen", "flip", "blocked", "spam", "screening", "voicemail",
        "recording", "shizuku", "quick responses", "calling accounts", "sim", "sounds",
        "vibration", "ringtone", "accessibility", "tty",
    )
    val showDialpad = matches("dialpad", "tones", "haptics", "vibrate", "keypad")
    val showSystem = matches("about", "version", "updates", "github", "credits", "welcome", "guide", appName)

    PageScaffold(title = "Settings", onBack = onBack) { padding ->
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(top = 4.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                SettingsSearchPill(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search settings",
                )

                // ---- Setup prompts (grouped, each disappears once granted) ----------------------
                if (showSetupGroup) {
                    SettingsSectionGroup(title = "Setup needed") {
                        var addedAny = false
                        if (!isDefault) {
                            addedAny = true
                            SettingsMenuRow(
                                title = "Set as default phone app",
                                subtitle = "Required to make and answer calls",
                                icon = Icons.Filled.Phone,
                                iconTint = cs.error,
                                onClick = onRequestDefaultDialer,
                            )
                        }
                        if (!usageAccess) {
                            if (addedAny) SettingsRowDivider()
                            addedAny = true
                            SettingsMenuRow(
                                title = "Full-screen calls on home screen",
                                subtitle = "Allow \"Usage access\" so $appName knows when you're on the home screen",
                                icon = Icons.Filled.Fullscreen,
                                iconTint = cs.primary,
                                onClick = {
                                    runCatching { context.startActivity(IncomingCallPolicy.usageAccessIntent(context)) }
                                        .recoverCatching { context.startActivity(IncomingCallPolicy.usageAccessFallbackIntent()) }
                                },
                            )
                        }
                        if (needsOverlay) {
                            if (addedAny) SettingsRowDivider()
                            SettingsMenuRow(
                                title = when {
                                    hasCoverScreen && theme.designSystem.isGlass -> "Cover screen & ${theme.designSystem.label} pop-up"
                                    hasCoverScreen -> "Cover screen incoming calls"
                                    else -> "${theme.designSystem.label} call pop-up"
                                },
                                subtitle = when {
                                    hasCoverScreen -> "Allow \"Display over other apps\" so incoming calls appear on the folded cover screen"
                                    else -> "Allow \"Display over other apps\" for the ${theme.designSystem.label} incoming-call pop-up"
                                },
                                icon = if (hasCoverScreen) Icons.Filled.PhoneAndroid else Icons.Filled.AcUnit,
                                iconTint = cs.tertiary,
                                onClick = {
                                    runCatching { context.startActivity(GlassCallPopup.overlaySettingsIntent(context)) }
                                        .recoverCatching { context.startActivity(GlassCallPopup.overlaySettingsFallbackIntent()) }
                                },
                            )
                        }
                    }
                }

                // ---- Appearance (Hero Banner + grouped Foldate card) ----------------------------
                if (showAppearance) {
                    SettingsHeroBanner(
                        title = theme.designSystem.label,
                        subtitle = theme.designSystem.description,
                        icon = designSystemIcon(theme.designSystem),
                        brush = designSystemHeroBrush(theme.designSystem, cs),
                        badgeText = when (theme.darkTheme) {
                            DarkThemeOption.SYSTEM -> "Auto"
                            DarkThemeOption.LIGHT -> "Light"
                            DarkThemeOption.DARK -> "Dark"
                        },
                        iconShape = resolveBadgeShape(glass, M3ExpressivePolygons.Cookie9Sided),
                    )

                    SettingsSectionGroup(title = "Appearance") {
                        // Design system wrap choice pills
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Design system",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onSurface,
                            )
                            SettingsChoicePills(
                                options = DesignSystem.entries,
                                selected = theme.designSystem,
                                label = { it.label },
                                onPick = vm::setDesignSystem,
                            )
                        }

                        SettingsRowDivider(inset = 16.dp)

                        // Theme mode raised segmented pill track
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Color mode",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onSurface,
                            )
                            SettingsSegmentedTrack(
                                options = DarkThemeOption.entries,
                                selected = theme.darkTheme,
                                label = { option ->
                                    when (option) {
                                        DarkThemeOption.SYSTEM -> "Follow system"
                                        DarkThemeOption.LIGHT -> "Light"
                                        DarkThemeOption.DARK -> "Dark"
                                    }
                                },
                                onPick = vm::setDarkTheme,
                            )
                        }

                        if (theme.designSystem.isRedCrimson) {
                            SettingsRowDivider(inset = 16.dp)
                            CrimsonPulseGlowRow(
                                preset = theme.crimsonAccent,
                                value = theme.crimsonPulseGlow,
                                onValueChange = vm::setCrimsonPulseGlow,
                            )
                            SettingsRowDivider(inset = 16.dp)
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "Surface depth",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cs.onSurface,
                                )
                                SettingsSegmentedTrack(
                                    options = RedCrimsonSurfaceMode.entries,
                                    selected = theme.crimsonSurfaceMode,
                                    label = { it.label },
                                    onPick = vm::setCrimsonSurfaceMode,
                                )
                            }
                            SettingsRowDivider(inset = 16.dp)
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Pulse accent",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = cs.onSurface,
                                    )
                                    Text(
                                        text = theme.crimsonAccent.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = cs.primary,
                                    )
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    RedCrimsonAccentPreset.entries.forEach { preset ->
                                        CrimsonPresetSwatch(
                                            preset = preset,
                                            selected = theme.crimsonAccent == preset,
                                            onClick = { vm.setCrimsonAccent(preset) },
                                        )
                                    }
                                }
                            }
                            SettingsRowDivider()
                            SettingsToggleRow(
                                title = "Crimson ambient glow",
                                subtitle = "Subtle electric telemetry glow over the obsidian canvas",
                                icon = Icons.Filled.Gradient,
                                checked = theme.hueBackground,
                                iconTint = cs.primary,
                                onCheckedChange = vm::setHueBackground,
                            )
                        } else if (theme.designSystem.isAurora) {
                            SettingsRowDivider(inset = 16.dp)
                            AuroraRimGlowRow(
                                value = theme.auroraRimGlow,
                                onValueChange = vm::setAuroraRimGlow,
                            )
                            SettingsRowDivider()
                            SettingsToggleRow(
                                title = "Scalloped M3E badges",
                                subtitle = "Use scalloped Cookie medallions in Settings & About",
                                icon = Icons.Filled.AutoAwesome,
                                checked = theme.scallopedBadges,
                                iconTint = cs.tertiary,
                                onCheckedChange = vm::setScallopedBadges,
                            )
                            SettingsRowDivider()
                            SettingsToggleRow(
                                title = "Aurora backdrop glow",
                                subtitle = "Subtle orchid-cyan ambient glow over the velvet plum canvas",
                                icon = Icons.Filled.Gradient,
                                checked = theme.hueBackground,
                                iconTint = cs.primary,
                                onCheckedChange = vm::setHueBackground,
                            )
                        } else if (theme.designSystem.isGlass) {
                            SettingsRowDivider(inset = 16.dp)
                            SettingsToggleRow(
                                title = "Hue background",
                                subtitle = "Soft colour glow behind the app. Off uses a plain backdrop (call screens aren't affected)",
                                icon = Icons.Filled.Gradient,
                                checked = theme.hueBackground,
                                iconTint = cs.primary,
                                onCheckedChange = vm::setHueBackground,
                            )
                        }

                        SettingsRowDivider(inset = 16.dp)

                        // Navigation bar style
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Navigation bar style",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onSurface,
                            )
                            SettingsSegmentedTrack(
                                options = listOf(false, true),
                                selected = settings.oneUiNavBar,
                                label = { oneUi -> if (oneUi) "One UI pill" else "Default" },
                                onPick = vm::setOneUiNavBar,
                            )
                            Text(
                                text = if (settings.oneUiNavBar) {
                                    "Floating One UI pill with a blurred bottom edge that fades on scroll"
                                } else {
                                    "Uses the active design system's default navigation bar"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        }

                        SettingsRowDivider(inset = 16.dp)

                        // Search & navigation bar shape
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Search & bar shape",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onSurface,
                            )
                            SettingsSegmentedTrack(
                                options = listOf(false, true),
                                selected = settings.squareBars,
                                label = { squared -> if (squared) "Squared" else "Rounded" },
                                onPick = vm::setSquareBars,
                            )
                            Text(
                                text = when {
                                    settings.oneUiNavBar -> "Applies to the search bar (One UI navigation uses a floating pill)"
                                    theme.designSystem.usesFloatingChrome -> "Applies to the search bar and the floating navigation bar"
                                    else -> "Applies to the search bar"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        }

                        if (!theme.designSystem.isAurora && !theme.designSystem.isRedCrimson) {
                            SettingsRowDivider(inset = 16.dp)
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Accent color",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = cs.onSurface,
                                    )
                                    Text(
                                        text = theme.accent.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant,
                                    )
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    AccentColorOption.entries.forEach { option ->
                                        AccentSwatch(option, selected = theme.accent == option) { vm.setAccent(option) }
                                    }
                                }
                            }

                            SettingsRowDivider(inset = 16.dp)
                            Column(
                                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                            ) {
                                Text(
                                    text = "Color style",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cs.onSurface,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                                )
                                ColorStyleOption.entries.forEachIndexed { idx, style ->
                                    if (idx > 0) SettingsRowDivider(inset = 58.dp)
                                    ColorStyleRow(
                                        style = style,
                                        selected = theme.colorStyle == style,
                                        onClick = { vm.setColorStyle(style) },
                                    )
                                }
                            }
                        }
                    }
                }

                // ---- Display options ------------------------------------------------------------
                if (showDisplay) {
                    SettingsSectionGroup(title = "Display") {
                        SettingsToggleRow(
                            title = "Sort by last name",
                            subtitle = "Contacts are ordered by surname",
                            icon = Icons.Filled.SortByAlpha,
                            checked = settings.sortByLastName,
                            iconTint = cs.primary,
                            onCheckedChange = vm::setSortByLastName,
                        )
                        SettingsRowDivider()
                        SettingsToggleRow(
                            title = "Show caller location",
                            subtitle = "City or country for unknown numbers",
                            icon = Icons.Filled.LocationOn,
                            checked = settings.showCallerLocation,
                            iconTint = cs.secondary,
                            onCheckedChange = vm::setShowCallerLocation,
                        )
                        SettingsRowDivider()
                        SettingsToggleRow(
                            title = "Monochrome caller photo",
                            subtitle = "Black & white photo on the incoming call screen",
                            icon = Icons.Filled.PhotoFilter,
                            checked = settings.grayscaleCallerPhoto,
                            iconTint = cs.tertiary,
                            onCheckedChange = vm::setGrayscaleCallerPhoto,
                        )
                        SettingsRowDivider()
                        SettingsToggleRow(
                            title = "Nearby places in search",
                            subtitle = "Find businesses on OpenStreetMap using approximate location",
                            icon = Icons.Filled.TravelExplore,
                            checked = settings.nearbyPlaces,
                            iconTint = cs.primary,
                            onCheckedChange = { on ->
                                vm.setNearbyPlaces(on)
                                if (on && !vm.hasLocationPermission()) {
                                    locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                }
                            },
                        )
                    }
                }

                // ---- Calls ----------------------------------------------------------------------
                if (showCalls) {
                    SettingsSectionGroup(title = "Calls") {
                        if (hasCoverScreen) {
                            SettingsMenuRow(
                                title = "Cover screen",
                                icon = Icons.Filled.PhoneAndroid,
                                value = settings.coverAnswerStyle.label,
                                iconTint = cs.tertiary,
                                onClick = { vm.navigate(Route.CoverScreen) },
                            )
                            SettingsRowDivider()
                        }
                        SettingsMenuRow(
                            title = "Blocked numbers",
                            icon = Icons.Filled.Block,
                            value = if (blocked.isEmpty()) "None" else "${blocked.size} blocked",
                            iconTint = cs.error,
                            onClick = { vm.navigate(Route.BlockedNumbers) },
                        )
                        SettingsRowDivider()
                        SettingsMenuRow(
                            title = "Spam & call screening",
                            icon = Icons.Filled.Shield,
                            value = if (!settings.screening.active) "Off" else "Active",
                            subtitle = screeningSummary(settings.screening),
                            iconTint = cs.primary,
                            onClick = { vm.navigate(Route.SpamScreening) },
                        )
                        SettingsRowDivider()
                        SettingsMenuRow(
                            title = "Voicemail",
                            icon = Icons.Filled.Voicemail,
                            subtitle = "Call voicemail, notifications & carrier app",
                            iconTint = cs.secondary,
                            onClick = vm::openVoicemail,
                        )
                        SettingsRowDivider()
                        SettingsMenuRow(
                            title = "Call recording",
                            icon = Icons.Filled.FiberManualRecord,
                            value = if (!settings.callRecording) "Off" else settings.autoRecord.label,
                            subtitle = if (!settings.callRecording) "Uses Shizuku" else "Auto-record: ${settings.autoRecord.label}",
                            iconTint = cs.error,
                            onClick = { vm.navigate(Route.CallRecording) },
                        )
                        SettingsRowDivider()
                        SettingsMenuRow(
                            title = "Quick responses",
                            icon = Icons.AutoMirrored.Filled.Message,
                            subtitle = settings.quickResponses.first(),
                            iconTint = cs.primary,
                            onClick = { vm.navigate(Route.QuickResponses) },
                        )
                        SettingsRowDivider()
                        SettingsMenuRow(
                            title = "Calling accounts",
                            icon = Icons.Filled.SimCard,
                            subtitle = "SIMs, Wi-Fi calling & call forwarding",
                            iconTint = cs.secondary,
                            onClick = { PhoneIntents.open(context, TelecomManager.ACTION_CHANGE_PHONE_ACCOUNTS) },
                        )
                        SettingsRowDivider()
                        SettingsMenuRow(
                            title = "Sounds and vibration",
                            icon = Icons.AutoMirrored.Filled.VolumeUp,
                            subtitle = "Ringtone and vibrate for calls",
                            iconTint = cs.tertiary,
                            onClick = { PhoneIntents.open(context, Settings.ACTION_SOUND_SETTINGS) },
                        )
                        SettingsRowDivider()
                        SettingsMenuRow(
                            title = "Accessibility",
                            icon = Icons.Filled.Accessibility,
                            subtitle = "TTY, hearing aids & real-time text",
                            iconTint = cs.primary,
                            onClick = { PhoneIntents.open(context, Settings.ACTION_ACCESSIBILITY_SETTINGS) },
                        )
                    }
                }

                // ---- Dialpad --------------------------------------------------------------------
                if (showDialpad) {
                    SettingsSectionGroup(title = "Dialpad") {
                        SettingsToggleRow(
                            title = "Dialpad tones",
                            subtitle = "Play tones when keys are pressed",
                            icon = Icons.Filled.Dialpad,
                            checked = settings.dialpadTones,
                            iconTint = cs.primary,
                            onCheckedChange = vm::setDialpadTones,
                        )
                        SettingsRowDivider()
                        SettingsToggleRow(
                            title = "Dialpad haptics",
                            subtitle = "Vibrate when keys are pressed",
                            icon = Icons.Filled.Vibration,
                            checked = settings.dialpadHaptics,
                            iconTint = cs.secondary,
                            onCheckedChange = vm::setDialpadHaptics,
                        )
                    }
                }

                // ---- System / About -------------------------------------------------------------
                if (showSystem) {
                    SettingsSectionGroup(title = "System") {
                        SettingsMenuRow(
                            title = "About $appName",
                            icon = Icons.Filled.Info,
                            value = "v$versionName",
                            subtitle = "App updates, setup guide, GitHub & credits",
                            iconTint = cs.primary,
                            onClick = { vm.navigate(Route.About) },
                        )
                    }
                }

                if (!showAppearance && !showDisplay && !showCalls && !showDialpad && !showSystem) {
                    SettingsSectionGroup {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 28.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "No settings match \"$q\"",
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Pulse rim glow slider for Red Crimson (0%..120%). */
@Composable
private fun CrimsonPulseGlowRow(
    preset: RedCrimsonAccentPreset,
    value: Float,
    onValueChange: (Float) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val clamped = RedCrimsonMath.clampPulseGlow(value)
    val fraction = (clamped / RedCrimsonMath.MAX_PULSE_GLOW).coerceIn(0f, 1f)
    val pct = (clamped * 100f).roundToInt()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Pulse rim glow",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
            )
            Text(
                text = "$pct%",
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = cs.primary,
            )
        }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .semantics { contentDescription = "Pulse rim glow $pct percent" }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        if (size.width > 0) {
                            onValueChange(((offset.x / size.width).coerceIn(0f, 1f)) * RedCrimsonMath.MAX_PULSE_GLOW)
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        if (size.width > 0) {
                            onValueChange(((change.position.x / size.width).coerceIn(0f, 1f)) * RedCrimsonMath.MAX_PULSE_GLOW)
                        }
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            val trackHeight = 10.dp
            val thumbWidth = 4.dp
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
                    .clip(CircleShape)
                    .background(cs.surfaceContainerHighest),
            ) {
                if (fraction > 0.005f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .height(trackHeight)
                            .clip(CircleShape)
                            .background(redCrimsonAccentBrush(preset)),
                    )
                }
            }
            val usableWidth = (maxWidth - thumbWidth).coerceAtLeast(0.dp)
            Box(
                modifier = Modifier
                    .offset { IntOffset((usableWidth * fraction).roundToPx(), 0) }
                    .size(width = thumbWidth, height = 26.dp)
                    .clip(CircleShape)
                    .background(cs.onSurface),
            )
        }
    }
}

/** Curated preset swatch for Red Crimson (circle at rest, morphs to 9-sided cookie when selected). */
@Composable
private fun CrimsonPresetSwatch(
    preset: RedCrimsonAccentPreset,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val ring by animateDpAsState(if (selected) 2.5.dp else 0.dp, M3ExpressiveMotion.fastSpatial(), label = "crimsonRing")
    val shape = if (selected) M3ExpressivePolygons.Cookie9Sided else CircleShape
    val tint = preset.primaryColor
    val checkTint = if (tint.luminance() > 0.55f) Color(0xFF140C0E) else Color.White
    Box(
        modifier = Modifier
            .size(46.dp)
            .border(BorderStroke(ring, tint), CircleShape)
            .padding(4.dp)
            .clip(shape)
            .background(tint)
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = preset.label
                this.selected = selected
            },
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = checkTint, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun AuroraRimGlowRow(
    value: Float,
    onValueChange: (Float) -> Unit,
) {
    val glass = LocalGlass.current
    val cs = MaterialTheme.colorScheme
    val clamped = value.coerceIn(0f, 1f)
    val pct = (clamped * 100f).roundToInt()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Aurora rim glow",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
            )
            Text(
                text = "$pct%",
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = cs.tertiary,
            )
        }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .semantics { contentDescription = "Aurora rim glow $pct percent" }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        if (size.width > 0) onValueChange((offset.x / size.width).coerceIn(0f, 1f))
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        if (size.width > 0) onValueChange((change.position.x / size.width).coerceIn(0f, 1f))
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            val trackHeight = 10.dp
            val thumbWidth = 4.dp
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
                    .clip(CircleShape)
                    .background(cs.surfaceContainerHighest),
            ) {
                if (clamped > 0.005f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(clamped)
                            .height(trackHeight)
                            .clip(CircleShape)
                            .background(auroraAccentBrush(dark = glass.dark)),
                    )
                }
            }
            val usableWidth = (maxWidth - thumbWidth).coerceAtLeast(0.dp)
            Box(
                modifier = Modifier
                    .offset { IntOffset((usableWidth * clamped).roundToPx(), 0) }
                    .size(width = thumbWidth, height = 26.dp)
                    .clip(CircleShape)
                    .background(cs.onSurface),
            )
        }
    }
}

@Composable
private fun ColorStyleRow(
    style: ColorStyleOption,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val rowBg by animateColorAsState(
        targetValue = if (selected) cs.primary.copy(alpha = 0.12f) else Color.Transparent,
        animationSpec = tween(180),
        label = "ColorStyleRowBg",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 54.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StylePreview(style)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = style.label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) cs.primary else cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = style.description,
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(if (selected) cs.primary else cs.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "Selected",
                    tint = cs.onPrimary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

/** Accent swatch: circle at rest, morphs into a 9-sided cookie when selected. */
@Composable
private fun AccentSwatch(option: AccentColorOption, selected: Boolean, onClick: () -> Unit) {
    val ring by animateDpAsState(if (selected) 2.5.dp else 0.dp, M3ExpressiveMotion.fastSpatial(), label = "ring")
    val shape = if (selected) M3ExpressivePolygons.Cookie9Sided else CircleShape
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(46.dp)
            .border(BorderStroke(ring, cs.primary), CircleShape)
            .padding(4.dp)
            .clip(shape)
            .background(
                if (option == AccentColorOption.WALLPAPER) cs.primary else Color(option.seedColorArgb),
            )
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = option.label
                this.selected = selected
            },
        contentAlignment = Alignment.Center,
    ) {
        when {
            selected -> Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            option == AccentColorOption.WALLPAPER -> Icon(
                Icons.Filled.Wallpaper,
                contentDescription = null,
                tint = cs.onPrimary,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

/** Three-dot primary / secondary / tertiary preview of a palette style. */
@Composable
private fun StylePreview(style: ColorStyleOption) {
    val seed = MaterialTheme.colorScheme.primary
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val scheme = remember(seed, style, dark) { generateStyledColorScheme(seed, style, dark) }
    Row(
        horizontalArrangement = Arrangement.spacedBy((-6).dp),
        modifier = Modifier
            .clip(CircleShape)
            .background(scheme.surfaceContainerHighest)
            .padding(6.dp),
    ) {
        listOf(scheme.primary, scheme.secondary, scheme.tertiary).forEach {
            Box(
                Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(it),
            )
        }
    }
}
