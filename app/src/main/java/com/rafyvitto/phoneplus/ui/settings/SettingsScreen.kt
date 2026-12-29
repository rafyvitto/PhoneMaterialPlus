package com.rafyvitto.phoneplus.ui.settings

import android.provider.Settings
import android.telecom.TelecomManager
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.CropSquare
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material.icons.filled.Voicemail
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.PhotoFilter
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rafyvitto.phoneplus.telecom.IncomingCallPolicy
import com.rafyvitto.phoneplus.ui.call.GlassCallPopup
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafyvitto.phoneplus.ui.DialerViewModel
import com.rafyvitto.phoneplus.ui.Route
import com.rafyvitto.phoneplus.ui.components.PageScaffold
import com.rafyvitto.phoneplus.ui.components.PhoneIntents
import com.rafyvitto.phoneplus.ui.components.SectionHeader
import com.rafyvitto.phoneplus.ui.theme.AccentColorOption
import com.rafyvitto.phoneplus.ui.theme.ColorStyleOption
import com.rafyvitto.phoneplus.ui.theme.DarkThemeOption
import com.rafyvitto.phoneplus.ui.theme.DesignSystem
import com.rafyvitto.phoneplus.ui.theme.ExpressiveButtonGroupItem
import com.rafyvitto.phoneplus.ui.theme.ExpressiveConnectedButtonGroup
import com.rafyvitto.phoneplus.ui.theme.ExpressiveSegmentedColumn
import com.rafyvitto.phoneplus.ui.theme.ExpressiveSegmentedRow
import com.rafyvitto.phoneplus.ui.theme.ExpressiveSwitch
import com.rafyvitto.phoneplus.ui.theme.M3ExpressiveMotion
import com.rafyvitto.phoneplus.ui.theme.M3ExpressivePolygons
import com.rafyvitto.phoneplus.ui.theme.generateStyledColorScheme

@Composable
fun SettingsScreen(vm: DialerViewModel, onBack: () -> Unit, onRequestDefaultDialer: () -> Unit) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val isDefault by vm.isDefaultDialer.collectAsStateWithLifecycle()
    val blocked by vm.blocked.collectAsStateWithLifecycle()
    val theme = settings.theme
    val appName = androidx.compose.ui.res.stringResource(com.rafyvitto.phoneplus.R.string.app_name)
    val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    val hasCoverScreen = remember(context) {
        com.rafyvitto.phoneplus.telecom.CoverScreenDisplay.hasCoverScreenHardware(context)
    }

    PageScaffold(title = "Settings", onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
        ) {
            // ---- Setup prompts: each one disappears once its permission is granted -----------
            // Re-checked on every resume, so coming back from the system screen hides the row.
            var usageAccess by remember { mutableStateOf(IncomingCallPolicy.hasUsageAccess(context)) }
            var overlayAllowed by remember { mutableStateOf(GlassCallPopup.canDrawOverlays(context)) }
            androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
                usageAccess = IncomingCallPolicy.hasUsageAccess(context)
                overlayAllowed = GlassCallPopup.canDrawOverlays(context)
                onPauseOrDispose { }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Default phone app
                if (!isDefault) {
                    ExpressiveSegmentedRow(
                        index = 0,
                        count = 1,
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        onClick = onRequestDefaultDialer,
                    ) {
                        SettingIcon(Icons.Filled.Phone, highlighted = true)
                        SettingText(
                            title = "Set as default phone app",
                            summary = "Required to make and answer calls",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Full-screen incoming calls on the home screen (needs Usage access)
                if (!usageAccess) {
                    ExpressiveSegmentedRow(
                        index = 0,
                        count = 1,
                        onClick = {
                            runCatching { context.startActivity(IncomingCallPolicy.usageAccessIntent(context)) }
                                .recoverCatching { context.startActivity(IncomingCallPolicy.usageAccessFallbackIntent()) }
                        },
                    ) {
                        SettingIcon(Icons.Filled.Fullscreen, highlighted = true)
                        SettingText(
                            title = "Full-screen calls on the home screen",
                            summary = "Allow \"Usage access\" so $appName can tell when you're on the home screen. Until then, unlocked calls use the pop-up",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Overlay permission ("Display over other apps"): powers both the glass incoming
                // call pop-up and the full-screen cover call UI on flip phones (e.g. Z Flip 5/6).
                if (!overlayAllowed && (theme.designSystem.isGlass || hasCoverScreen)) {
                    ExpressiveSegmentedRow(
                        index = 0,
                        count = 1,
                        onClick = {
                            runCatching { context.startActivity(GlassCallPopup.overlaySettingsIntent(context)) }
                                .recoverCatching { context.startActivity(GlassCallPopup.overlaySettingsFallbackIntent()) }
                        },
                    ) {
                        SettingIcon(Icons.Filled.AcUnit, highlighted = true)
                        SettingText(
                            title = when {
                                hasCoverScreen && theme.designSystem.isGlass -> "Cover screen & ${theme.designSystem.label} call pop-up"
                                hasCoverScreen -> "Cover screen incoming calls"
                                else -> "${theme.designSystem.label} call pop-up"
                            },
                            summary = when {
                                hasCoverScreen -> "Allow \"Display over other apps\" so incoming calls appear directly on the outer cover screen when folded"
                                else -> "Allow \"Display over other apps\" so the incoming-call pop-up can use your glass design. Until then, Android's standard pop-up is used"
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // ---- Appearance ------------------------------------------------------------------
            SectionHeader("Appearance")
            ExpressiveConnectedButtonGroup(
                items = listOf(
                    ExpressiveButtonGroupItem(DarkThemeOption.SYSTEM, "System", Icons.Filled.BrightnessAuto),
                    ExpressiveButtonGroupItem(DarkThemeOption.LIGHT, "Light", Icons.Filled.LightMode),
                    ExpressiveButtonGroupItem(DarkThemeOption.DARK, "Dark", Icons.Filled.DarkMode),
                ),
                selectedValue = theme.darkTheme,
                onSelect = vm::setDarkTheme,
                height = 48.dp,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "Design system",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp, bottom = 8.dp),
            )
            ExpressiveSegmentedColumn {
                DesignSystem.entries.forEachIndexed { i, system ->
                    ExpressiveSegmentedRow(
                        index = i,
                        count = DesignSystem.entries.size,
                        selected = theme.designSystem == system,
                        onClick = { vm.setDesignSystem(system) },
                    ) {
                        SettingIcon(
                            when (system) {
                                DesignSystem.AURORA -> Icons.Filled.AutoAwesome
                                DesignSystem.EXPRESSIVE -> Icons.Filled.Palette
                                DesignSystem.FROSTED -> Icons.Filled.AcUnit
                                DesignSystem.LIQUID -> Icons.Filled.WaterDrop
                            },
                            highlighted = theme.designSystem == system,
                        )
                        SettingText(system.label, system.description, Modifier.weight(1f))
                        if (theme.designSystem == system) Icon(Icons.Filled.Check, contentDescription = "Selected")
                    }
                }
            }
            if (theme.designSystem.isAurora) {
                Spacer(Modifier.height(12.dp))
                ExpressiveSegmentedColumn {
                    AuroraRimGlowRow(
                        index = 0,
                        count = 3,
                        value = theme.auroraRimGlow,
                        onValueChange = vm::setAuroraRimGlow,
                    )
                    ToggleRow(
                        1,
                        3,
                        Icons.Filled.AutoAwesome,
                        "Scalloped M3E badges",
                        "Use scalloped Cookie medallions in Settings & About",
                        theme.scallopedBadges,
                        vm::setScallopedBadges,
                    )
                    ToggleRow(
                        2,
                        3,
                        Icons.Filled.Gradient,
                        "Aurora backdrop glow",
                        "Subtle orchid-cyan ambient glow over the velvet plum canvas",
                        theme.hueBackground,
                        vm::setHueBackground,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Navigation bar style",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp, bottom = 8.dp),
            )
            ExpressiveConnectedButtonGroup(
                items = listOf(
                    ExpressiveButtonGroupItem(false, "Default", Icons.Outlined.CropSquare),
                    ExpressiveButtonGroupItem(true, "One UI", Icons.Outlined.Circle),
                ),
                selectedValue = settings.oneUiNavBar,
                onSelect = vm::setOneUiNavBar,
                height = 48.dp,
            )
            Text(
                if (settings.oneUiNavBar) {
                    "Floating One UI pill with a blurred bottom edge that fades out when scrolling down and back in when scrolling up"
                } else {
                    "Uses the active design system's default navigation bar"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp, top = 4.dp),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "Search & navigation bar shape",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp, bottom = 8.dp),
            )
            ExpressiveConnectedButtonGroup(
                items = listOf(
                    ExpressiveButtonGroupItem(false, "Rounded", Icons.Outlined.Circle),
                    ExpressiveButtonGroupItem(true, "Squared", Icons.Outlined.CropSquare),
                ),
                selectedValue = settings.squareBars,
                onSelect = vm::setSquareBars,
                height = 48.dp,
            )
            Text(
                when {
                    settings.oneUiNavBar -> "Applies to the search bar (One UI navigation uses a floating pill)"
                    theme.designSystem.usesFloatingChrome -> "Applies to the search bar and the floating navigation bar"
                    else -> "Applies to the search bar (the navigation bar is the standard Material one on this design)"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp, top = 4.dp),
            )
            if (theme.designSystem.isGlass) {
                // Only the glass designs draw a hue backdrop behind the app; call screens keep theirs.
                Spacer(Modifier.height(12.dp))
                ExpressiveSegmentedColumn {
                    ToggleRow(
                        0, 1, Icons.Filled.Gradient, "Hue background",
                        "Soft colour glow behind the app. Off uses a plain dark grey background (call screens aren't affected)",
                        theme.hueBackground, vm::setHueBackground,
                    )
                }
            }
            if (!theme.designSystem.isAurora) {
                Spacer(Modifier.height(12.dp))
                Text(
                    "Accent color",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp, bottom = 8.dp),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                ) {
                    AccentColorOption.entries.forEach { option ->
                        AccentSwatch(option, selected = theme.accent == option) { vm.setAccent(option) }
                    }
                }
                Text(
                    theme.accent.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp, top = 4.dp),
                )
                Spacer(Modifier.height(12.dp))
                ExpressiveSegmentedColumn {
                    ColorStyleOption.entries.forEachIndexed { i, style ->
                        ExpressiveSegmentedRow(
                            index = i,
                            count = ColorStyleOption.entries.size,
                            selected = theme.colorStyle == style,
                            onClick = { vm.setColorStyle(style) },
                        ) {
                            StylePreview(style)
                            SettingText(style.label, style.description, Modifier.weight(1f))
                            if (theme.colorStyle == style) Icon(Icons.Filled.Check, contentDescription = "Selected")
                        }
                    }
                }
            }

            // ---- Display options -------------------------------------------------------------
            SectionHeader("Display options")
            ExpressiveSegmentedColumn {
                ToggleRow(0, 4, Icons.Filled.SortByAlpha, "Sort by last name", "Contacts are ordered by surname", settings.sortByLastName, vm::setSortByLastName)
                ToggleRow(1, 4, Icons.Filled.LocationOn, "Show caller location", "City or country for unknown numbers", settings.showCallerLocation, vm::setShowCallerLocation)
                ToggleRow(2, 4, Icons.Filled.PhotoFilter, "Monochrome caller photo", "Black & white photo on the incoming call screen", settings.grayscaleCallerPhoto, vm::setGrayscaleCallerPhoto)
                ToggleRow(
                    3,
                    4,
                    Icons.Filled.TravelExplore,
                    "Nearby places in search",
                    "Find businesses on OpenStreetMap. Sends your search and approximate location",
                    settings.nearbyPlaces,
                ) { on ->
                    vm.setNearbyPlaces(on)
                    if (on && !vm.hasLocationPermission()) locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
            }

            // ---- Calls -------------------------------------------------------------------------
            SectionHeader("Calls")
            ExpressiveSegmentedColumn {
                val callsCount = if (hasCoverScreen) 9 else 8
                var callRow = 0
                if (hasCoverScreen) {
                    NavRow(
                        callRow++,
                        callsCount,
                        Icons.Filled.PhoneAndroid,
                        "Cover screen",
                        settings.coverAnswerStyle.label,
                    ) {
                        vm.navigate(Route.CoverScreen)
                    }
                }
                NavRow(callRow++, callsCount, Icons.Filled.Block, "Blocked numbers", if (blocked.isEmpty()) "No blocked numbers" else "${blocked.size} blocked") {
                    vm.navigate(Route.BlockedNumbers)
                }
                NavRow(callRow++, callsCount, Icons.Filled.Shield, "Spam & call screening", screeningSummary(settings.screening)) {
                    vm.navigate(Route.SpamScreening)
                }
                NavRow(callRow++, callsCount, Icons.Filled.Voicemail, "Voicemail", "Call voicemail, notifications and your carrier's app") {
                    vm.openVoicemail()
                }
                NavRow(
                    callRow++, callsCount, Icons.Filled.FiberManualRecord, "Call recording",
                    if (!settings.callRecording) "Off · uses Shizuku" else "On · auto-record: ${settings.autoRecord.label}",
                ) { vm.navigate(Route.CallRecording) }
                NavRow(callRow++, callsCount, Icons.AutoMirrored.Filled.Message, "Quick responses", settings.quickResponses.first()) {
                    vm.navigate(Route.QuickResponses)
                }
                NavRow(callRow++, callsCount, Icons.Filled.SimCard, "Calling accounts", "SIMs, Wi-Fi calling and call forwarding") {
                    PhoneIntents.open(context, TelecomManager.ACTION_CHANGE_PHONE_ACCOUNTS)
                }
                NavRow(callRow++, callsCount, Icons.AutoMirrored.Filled.VolumeUp, "Sounds and vibration", "Ringtone and vibrate for calls") {
                    PhoneIntents.open(context, Settings.ACTION_SOUND_SETTINGS)
                }
                NavRow(callRow, callsCount, Icons.Filled.Accessibility, "Accessibility", "TTY, hearing aids and real-time text") {
                    PhoneIntents.open(context, Settings.ACTION_ACCESSIBILITY_SETTINGS)
                }
            }

            // ---- Dialpad -----------------------------------------------------------------------
            SectionHeader("Dialpad")
            ExpressiveSegmentedColumn {
                ToggleRow(0, 2, Icons.Filled.Dialpad, "Dialpad tones", "Play tones when keys are pressed", settings.dialpadTones, vm::setDialpadTones)
                ToggleRow(1, 2, Icons.Filled.Vibration, "Dialpad haptics", "Vibrate when keys are pressed", settings.dialpadHaptics, vm::setDialpadHaptics)
            }

            // ---- About -------------------------------------------------------------------------
            SectionHeader("About")
            ExpressiveSegmentedColumn {
                NavRow(
                    0,
                    1,
                    Icons.Filled.Info,
                    "About $appName",
                    "Version ${runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "1.0"} · App updates, setup guide, GitHub & credits",
                ) { vm.navigate(Route.About) }
            }
        }
    }
}

@Composable
private fun AuroraRimGlowRow(
    index: Int,
    count: Int,
    value: Float,
    onValueChange: (Float) -> Unit,
) {
    val glass = com.rafyvitto.phoneplus.ui.theme.LocalGlass.current
    val clamped = value.coerceIn(0f, 1f)
    val pct = (clamped * 100f).roundToInt()
    ExpressiveSegmentedRow(index = index, count = count) {
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Aurora rim glow",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "$pct%",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.tertiary,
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
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                ) {
                    if (clamped > 0.005f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(clamped)
                                .height(trackHeight)
                                .clip(CircleShape)
                                .background(com.rafyvitto.phoneplus.ui.theme.auroraAccentBrush(dark = glass.dark)),
                        )
                    }
                }
                val usableWidth = (maxWidth - thumbWidth).coerceAtLeast(0.dp)
                Box(
                    modifier = Modifier
                        .offset { IntOffset((usableWidth * clamped).roundToPx(), 0) }
                        .size(width = thumbWidth, height = 26.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface),
                )
            }
        }
    }
}

@Composable
private fun SettingIcon(icon: ImageVector, highlighted: Boolean = false) {
    val glass = com.rafyvitto.phoneplus.ui.theme.LocalGlass.current
    val shape = com.rafyvitto.phoneplus.ui.theme.resolveBadgeShape(glass, M3ExpressivePolygons.Cookie9Sided)
    val bg = when {
        glass.isAurora && highlighted -> MaterialTheme.colorScheme.primaryContainer
        highlighted -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val tint = when {
        glass.isAurora && highlighted -> MaterialTheme.colorScheme.tertiary
        highlighted -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    val rim = if (glass.isAurora && highlighted) com.rafyvitto.phoneplus.ui.theme.glassBorder(glass, emphasized = true) else null
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(shape)
            .background(bg)
            .then(if (rim != null) Modifier.border(rim, shape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun SettingText(title: String, summary: String?, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 14.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (!summary.isNullOrBlank()) {
            Text(
                summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ToggleRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    summary: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    ExpressiveSegmentedRow(index = index, count = count, onClick = { onChange(!checked) }, contentPadding = PaddingValues(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp)) {
        SettingIcon(icon)
        SettingText(title, summary, Modifier.weight(1f))
        ExpressiveSwitch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun NavRow(index: Int, count: Int, icon: ImageVector, title: String, summary: String?, onClick: () -> Unit) {
    ExpressiveSegmentedRow(index = index, count = count, onClick = onClick) {
        SettingIcon(icon)
        SettingText(title, summary, Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Accent swatch: circle at rest, morphs into a 9-sided cookie when selected. */
@Composable
private fun AccentSwatch(option: AccentColorOption, selected: Boolean, onClick: () -> Unit) {
    val ring by animateDpAsState(if (selected) 3.dp else 0.dp, M3ExpressiveMotion.fastSpatial(), label = "ring")
    val shape = if (selected) M3ExpressivePolygons.Cookie9Sided else CircleShape
    Box(
        modifier = Modifier
            .size(52.dp)
            .border(BorderStroke(ring, MaterialTheme.colorScheme.primary), CircleShape)
            .padding(5.dp)
            .clip(shape)
            .background(
                if (option == AccentColorOption.WALLPAPER) MaterialTheme.colorScheme.primary else Color(option.seedColorArgb),
            )
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = option.label
                this.selected = selected
            },
        contentAlignment = Alignment.Center,
    ) {
        when {
            selected -> Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            option == AccentColorOption.WALLPAPER -> Icon(
                Icons.Filled.Wallpaper,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(18.dp),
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
