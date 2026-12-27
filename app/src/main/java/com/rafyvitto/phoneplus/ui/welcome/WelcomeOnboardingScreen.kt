package com.rafyvitto.phoneplus.ui.welcome

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoFilter
import androidx.compose.material.icons.filled.SettingsApplications
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.rafyvitto.phoneplus.R
import com.rafyvitto.phoneplus.data.AppSettings
import com.rafyvitto.phoneplus.telecom.IncomingCallPolicy
import com.rafyvitto.phoneplus.ui.call.GlassCallPopup
import com.rafyvitto.phoneplus.ui.theme.DarkThemeOption
import com.rafyvitto.phoneplus.ui.theme.DesignSystem
import com.rafyvitto.phoneplus.ui.theme.ExpressiveButton
import com.rafyvitto.phoneplus.ui.theme.ExpressiveButtonGroupItem
import com.rafyvitto.phoneplus.ui.theme.ExpressiveButtonSize
import com.rafyvitto.phoneplus.ui.theme.ExpressiveButtonVariant
import com.rafyvitto.phoneplus.ui.theme.ExpressiveConnectedButtonGroup
import com.rafyvitto.phoneplus.ui.theme.ExpressiveHeroBadge
import com.rafyvitto.phoneplus.ui.theme.ExpressiveSwitch
import com.rafyvitto.phoneplus.ui.theme.M3ExpressiveMotion
import com.rafyvitto.phoneplus.ui.theme.M3ExpressivePolygons
import com.rafyvitto.phoneplus.ui.theme.OpaqueSurfaces

internal enum class WelcomeStep(
    val tag: String,
    val title: String,
    val subtitle: String,
) {
    FEATURE_TOUR(
        tag = "Tour",
        title = "Welcome to PhoneMaterial+",
        subtitle = "Swipe through what makes your new phone app tick — or jump straight into setup.",
    ),
    VISUAL_STYLE(
        tag = "Style",
        title = "Pick your design system",
        subtitle = "Choose a visual style for your dialer and call screens. You can change this anytime in Settings.",
    ),
    RESTRICTED_AND_USAGE(
        tag = "Access",
        title = "Restricted & Usage Access",
        subtitle = "Allow restricted settings and Usage access so incoming calls appear full-screen when you're on your home screen.",
    ),
    DEFAULT_DIALER(
        tag = "Ready",
        title = "Set as Default Phone App",
        subtitle = "Make PhoneMaterial+ your default phone app and grant call permissions so you're ready to place and receive calls.",
    ),
}

/** Opens the Android App Info screen for this app (where "Allow restricted settings" lives). */
fun appDetailsSettingsIntent(context: Context): Intent =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        .setData(Uri.fromParts("package", context.packageName, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

/**
 * Multi-step first-run onboarding wizard ported from LauncherMaterialPlus's WelcomeOnboardingScreen.
 * Uses solid opaque Material You surfaces so text and cards always keep crisp contrast even when
 * Frosted or Liquid Glass is selected.
 */
@Composable
fun WelcomeOnboardingScreen(
    settings: AppSettings,
    isDefaultDialer: Boolean,
    hasContactsPermission: Boolean,
    isLargeScreen: Boolean,
    onSelectDesignSystem: (DesignSystem) -> Unit,
    onSelectDarkTheme: (DarkThemeOption) -> Unit,
    onSetHueBackground: (Boolean) -> Unit,
    onSetGrayscaleCallerPhoto: (Boolean) -> Unit,
    onRequestDefaultDialer: () -> Unit,
    onRequestPermissions: () -> Unit,
    onComplete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val appName = stringResource(R.string.app_name)
    var stepIndex by remember { mutableIntStateOf(0) }
    val steps = WelcomeStep.entries
    val currentStep = steps[stepIndex]

    var usageAccessGranted by remember { mutableStateOf(IncomingCallPolicy.hasUsageAccess(context)) }
    var overlayGranted by remember { mutableStateOf(GlassCallPopup.canDrawOverlays(context)) }
    LifecycleResumeEffect(Unit) {
        usageAccessGranted = IncomingCallPolicy.hasUsageAccess(context)
        overlayGranted = GlassCallPopup.canDrawOverlays(context)
        onPauseOrDispose { }
    }

    BackHandler(enabled = stepIndex > 0) { stepIndex -= 1 }

    OpaqueSurfaces {
        Surface(
            modifier = modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding(),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(
                            horizontal = if (isLargeScreen) 32.dp else 20.dp,
                            vertical = 16.dp,
                        ),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = when (currentStep) {
                                        WelcomeStep.FEATURE_TOUR -> Icons.Default.AutoAwesome
                                        WelcomeStep.VISUAL_STYLE -> Icons.Default.Palette
                                        WelcomeStep.RESTRICTED_AND_USAGE -> Icons.Default.AdminPanelSettings
                                        WelcomeStep.DEFAULT_DIALER -> Icons.Default.Phone
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "Step ${stepIndex + 1} of ${steps.size} • ${currentStep.tag}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        TextButton(onClick = onComplete) {
                            Text("Skip", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { (stepIndex + 1f) / steps.size },
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                    )

                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        text = currentStep.title,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = currentStep.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(18.dp))

                    AnimatedContent(
                        targetState = currentStep,
                        transitionSpec = {
                            val forward = targetState.ordinal >= initialState.ordinal
                            (slideInHorizontally(M3ExpressiveMotion.defaultSpatial()) { if (forward) it / 4 else -it / 4 } +
                                fadeIn(M3ExpressiveMotion.defaultEffects())) togetherWith
                                (slideOutHorizontally(M3ExpressiveMotion.fastSpatial()) { if (forward) -it / 5 else it / 5 } +
                                    fadeOut(M3ExpressiveMotion.fastEffects()))
                        },
                        modifier = Modifier.weight(1f),
                        label = "WelcomeStepContent",
                    ) { step ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            when (step) {
                                WelcomeStep.FEATURE_TOUR -> {
                                    WelcomeFeatureShowcaseCard(isLargeScreen = isLargeScreen)
                                }
                                WelcomeStep.VISUAL_STYLE -> WelcomeStyleStep(
                                    settings = settings,
                                    onSelectDesignSystem = onSelectDesignSystem,
                                    onSelectDarkTheme = onSelectDarkTheme,
                                    onSetHueBackground = onSetHueBackground,
                                    onSetGrayscaleCallerPhoto = onSetGrayscaleCallerPhoto,
                                )
                                WelcomeStep.RESTRICTED_AND_USAGE -> WelcomeRestrictedAndUsageStep(
                                    appName = appName,
                                    isGlass = settings.theme.designSystem.isGlass,
                                    designLabel = settings.theme.designSystem.label,
                                    usageAccessGranted = usageAccessGranted,
                                    overlayGranted = overlayGranted,
                                    onOpenUsageAccess = {
                                        runCatching { context.startActivity(IncomingCallPolicy.usageAccessIntent(context)) }
                                            .recoverCatching { context.startActivity(IncomingCallPolicy.usageAccessFallbackIntent()) }
                                    },
                                    onOpenAppInfo = {
                                        runCatching { context.startActivity(appDetailsSettingsIntent(context)) }
                                    },
                                    onOpenOverlaySettings = {
                                        runCatching { context.startActivity(GlassCallPopup.overlaySettingsIntent(context)) }
                                            .recoverCatching { context.startActivity(GlassCallPopup.overlaySettingsFallbackIntent()) }
                                    },
                                )
                                WelcomeStep.DEFAULT_DIALER -> WelcomeDefaultDialerStep(
                                    appName = appName,
                                    settings = settings,
                                    isDefaultDialer = isDefaultDialer,
                                    hasContactsPermission = hasContactsPermission,
                                    usageAccessGranted = usageAccessGranted,
                                    onRequestDefaultDialer = onRequestDefaultDialer,
                                    onRequestPermissions = onRequestPermissions,
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = if (isLargeScreen) 32.dp else 20.dp,
                                vertical = 14.dp,
                            ),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (stepIndex > 0) {
                            ExpressiveButton(
                                onClick = { stepIndex -= 1 },
                                size = ExpressiveButtonSize.M,
                                variant = ExpressiveButtonVariant.OUTLINED,
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Back", style = MaterialTheme.typography.labelLarge)
                            }
                        } else {
                            Spacer(modifier = Modifier.width(8.dp))
                        }

                        if (stepIndex < steps.lastIndex) {
                            ExpressiveButton(
                                onClick = { stepIndex += 1 },
                                size = ExpressiveButtonSize.L,
                                variant = ExpressiveButtonVariant.FILLED,
                            ) {
                                Text(
                                    text = if (stepIndex == 0) "Get Started" else "Continue",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        } else {
                            ExpressiveButton(
                                onClick = onComplete,
                                size = ExpressiveButtonSize.L,
                                variant = ExpressiveButtonVariant.FILLED,
                            ) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    "Finish & Launch",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeOptionCard(
    title: String,
    subtitle: String,
    icon: ImageVector?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val primaryTextColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val secondaryTextColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        contentColor = primaryTextColor,
        border = if (selected) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                ExpressiveHeroBadge(
                    icon = icon,
                    size = 44.dp,
                    iconSize = 22.dp,
                    shape = if (selected) M3ExpressivePolygons.Cookie9Sided else RoundedCornerShape(14.dp),
                    containerColor = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    contentColor = if (selected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                Spacer(modifier = Modifier.width(14.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = primaryTextColor,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            RadioButton(
                selected = selected,
                onClick = onClick,
            )
        }
    }
}

@Composable
private fun WelcomeSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ExpressiveHeroBadge(
            icon = icon,
            size = 38.dp,
            iconSize = 19.dp,
            shape = M3ExpressivePolygons.Cookie9Sided,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ExpressiveSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun WelcomeStyleStep(
    settings: AppSettings,
    onSelectDesignSystem: (DesignSystem) -> Unit,
    onSelectDarkTheme: (DarkThemeOption) -> Unit,
    onSetHueBackground: (Boolean) -> Unit,
    onSetGrayscaleCallerPhoto: (Boolean) -> Unit,
) {
    val active = settings.theme.designSystem

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(46.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = when (active) {
                            DesignSystem.AURORA -> Icons.Default.AutoAwesome
                            DesignSystem.EXPRESSIVE -> Icons.Default.Palette
                            DesignSystem.FROSTED -> Icons.Default.AcUnit
                            DesignSystem.LIQUID -> Icons.Default.WaterDrop
                        },
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            Column {
                Text(
                    text = "Selected: ${active.label}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = active.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                )
            }
        }
    }

    DesignSystem.entries.forEach { style ->
        val icon = when (style) {
            DesignSystem.AURORA -> Icons.Default.AutoAwesome
            DesignSystem.EXPRESSIVE -> Icons.Default.Palette
            DesignSystem.FROSTED -> Icons.Default.AcUnit
            DesignSystem.LIQUID -> Icons.Default.WaterDrop
        }
        WelcomeOptionCard(
            title = style.label,
            subtitle = style.description,
            icon = icon,
            selected = active == style,
            onClick = { onSelectDesignSystem(style) },
        )
    }

    Text(
        text = "Theme mode",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
    )
    ExpressiveConnectedButtonGroup(
        items = listOf(
            ExpressiveButtonGroupItem(DarkThemeOption.SYSTEM, "System", Icons.Default.BrightnessAuto),
            ExpressiveButtonGroupItem(DarkThemeOption.LIGHT, "Light", Icons.Default.LightMode),
            ExpressiveButtonGroupItem(DarkThemeOption.DARK, "Dark", Icons.Default.DarkMode),
        ),
        selectedValue = settings.theme.darkTheme,
        onSelect = onSelectDarkTheme,
        height = 46.dp,
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (active.isGlass || active.isAurora) {
                WelcomeSwitchRow(
                    icon = Icons.Default.Gradient,
                    title = if (active.isAurora) "Aurora backdrop glow" else "Hue background",
                    subtitle = if (active.isAurora) {
                        "Subtle orchid-cyan ambient glow over the velvet plum canvas"
                    } else {
                        "Soft colour glow behind Frosted and Liquid Glass surfaces"
                    },
                    checked = settings.theme.hueBackground,
                    onCheckedChange = onSetHueBackground,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            WelcomeSwitchRow(
                icon = Icons.Default.PhotoFilter,
                title = "Monochrome caller photo",
                subtitle = "Show the full-screen incoming caller photo in black & white",
                checked = settings.grayscaleCallerPhoto,
                onCheckedChange = onSetGrayscaleCallerPhoto,
            )
        }
    }
}

@Composable
private fun WelcomeRestrictedAndUsageStep(
    appName: String,
    isGlass: Boolean,
    designLabel: String,
    usageAccessGranted: Boolean,
    overlayGranted: Boolean,
    onOpenUsageAccess: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
) {
    // Live permission status banner (updates automatically when returning from Android Settings)
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (usageAccessGranted) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        },
        contentColor = if (usageAccessGranted) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSecondaryContainer
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ExpressiveHeroBadge(
                icon = if (usageAccessGranted) Icons.Default.CheckCircle else Icons.Default.Fullscreen,
                size = 46.dp,
                iconSize = 24.dp,
                shape = if (usageAccessGranted) M3ExpressivePolygons.Sunny else M3ExpressivePolygons.Cookie9Sided,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (usageAccessGranted) "Usage access enabled" else "Why this is needed",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (usageAccessGranted) {
                        "$appName can now tell when you're on your home screen and show full-screen incoming calls."
                    } else {
                        "Android locks Usage access behind \"Restricted settings\" for apps installed outside the Play Store. Follow the 3 quick steps below to unlock it."
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }

    // 3-step interactive guide for Restricted Settings -> Usage Access
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            GuideStepItem(
                number = "1",
                icon = Icons.Default.Fullscreen,
                title = "Open Usage Access first",
                body = "Tap $appName in Usage access and try toggling it on. If Android shows a \"Restricted setting\" pop-up, tap OK and return here — this tells Android to reveal the unlock menu.",
                actionLabel = if (usageAccessGranted) "Usage Access Active" else "Open Usage Access",
                actionDone = usageAccessGranted,
                onAction = onOpenUsageAccess,
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            GuideStepItem(
                number = "2",
                icon = Icons.Default.MoreVert,
                title = "Allow restricted settings in App Info",
                body = "Open $appName's App Info, tap the three-dot menu (⋮) in the top-right corner, and tap \"Allow restricted settings\" (confirm with your PIN or fingerprint). On newer Android versions it may also appear directly on the App Info page.",
                actionLabel = "Open App Info (⋮ Menu)",
                actionDone = usageAccessGranted,
                onAction = onOpenAppInfo,
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            GuideStepItem(
                number = "3",
                icon = Icons.Default.SettingsApplications,
                title = "Turn on Permit usage access",
                body = "Go back to Usage access, tap $appName, and switch \"Permit usage access\" ON. You'll still get compact pop-ups while using other apps, and full-screen calls on your home screen.",
                actionLabel = if (usageAccessGranted) "Usage Access Granted" else "Grant Usage Access",
                actionDone = usageAccessGranted,
                onAction = onOpenUsageAccess,
            )
        }
    }

    // Optional Display over other apps card when a Glass design system is selected
    if (isGlass) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ExpressiveHeroBadge(
                        icon = if (overlayGranted) Icons.Default.CheckCircle else Icons.Default.Layers,
                        size = 40.dp,
                        iconSize = 20.dp,
                        shape = M3ExpressivePolygons.Cookie12Sided,
                        containerColor = if (overlayGranted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = if (overlayGranted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Optional: $designLabel call pop-up",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (overlayGranted) {
                                "Display over other apps is enabled for glass incoming-call pop-ups."
                            } else {
                                "Allow \"Display over other apps\" so incoming-call pop-ups while inside other apps use your $designLabel style."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (!overlayGranted) {
                    ExpressiveButton(
                        onClick = onOpenOverlaySettings,
                        size = ExpressiveButtonSize.S,
                        variant = ExpressiveButtonVariant.TONAL,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Allow Display Over Other Apps", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideStepItem(
    number: String,
    icon: ImageVector,
    title: String,
    body: String,
    actionLabel: String,
    actionDone: Boolean,
    onAction: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = M3ExpressivePolygons.Cookie9Sided,
                color = if (actionDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                contentColor = if (actionDone) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(34.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (actionDone) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    } else {
                        Text(number, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        ExpressiveButton(
            onClick = onAction,
            size = ExpressiveButtonSize.S,
            variant = if (actionDone) ExpressiveButtonVariant.OUTLINED else ExpressiveButtonVariant.TONAL,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                imageVector = if (actionDone) Icons.Default.Check else icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(actionLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun WelcomeDefaultDialerStep(
    appName: String,
    settings: AppSettings,
    isDefaultDialer: Boolean,
    hasContactsPermission: Boolean,
    usageAccessGranted: Boolean,
    onRequestDefaultDialer: () -> Unit,
    onRequestPermissions: () -> Unit,
) {
    // Primary action: Default Phone App
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (isDefaultDialer) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = if (isDefaultDialer) 1.5.dp else 1.dp,
            color = if (isDefaultDialer) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ExpressiveHeroBadge(
                    icon = if (isDefaultDialer) Icons.Default.CheckCircle else Icons.Default.Phone,
                    size = 46.dp,
                    iconSize = 22.dp,
                    shape = M3ExpressivePolygons.Cookie9Sided,
                    containerColor = if (isDefaultDialer) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                    contentColor = if (isDefaultDialer) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isDefaultDialer) "$appName is your default phone app" else "Default phone app",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (isDefaultDialer) {
                            "Ready to place, answer, and screen calls."
                        } else {
                            "Required by Android so $appName can handle incoming and outgoing calls."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (!isDefaultDialer) {
                ExpressiveButton(
                    onClick = onRequestDefaultDialer,
                    size = ExpressiveButtonSize.M,
                    variant = ExpressiveButtonVariant.FILLED,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Set $appName as Default Phone App", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // Contacts & Phone permissions
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ExpressiveHeroBadge(
                    icon = if (hasContactsPermission) Icons.Default.CheckCircle else Icons.Default.Contacts,
                    size = 44.dp,
                    iconSize = 21.dp,
                    shape = M3ExpressivePolygons.Cookie12Sided,
                    containerColor = if (hasContactsPermission) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = if (hasContactsPermission) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (hasContactsPermission) "Contacts & call permissions granted" else "Contacts & call permissions",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (hasContactsPermission) {
                            "Favorites, recents, contacts, and caller photos are ready."
                        } else {
                            "Allow Contacts, Call Log, and Notification permissions for caller ID and recents."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (!hasContactsPermission) {
                ExpressiveButton(
                    onClick = onRequestPermissions,
                    size = ExpressiveButtonSize.S,
                    variant = ExpressiveButtonVariant.TONAL,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Grant Contacts & Phone Permissions", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    // Quick setup recap
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Setup summary",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            SummaryCheckRow("Design system", settings.theme.designSystem.label, done = true)
            SummaryCheckRow("Restricted & usage access", if (usageAccessGranted) "Enabled" else "Optional — can enable later", done = usageAccessGranted)
            SummaryCheckRow("Default phone app", if (isDefaultDialer) "Active" else "Not set yet", done = isDefaultDialer)
            SummaryCheckRow("Contacts & phone access", if (hasContactsPermission) "Granted" else "Not granted yet", done = hasContactsPermission)
        }
    }
}

@Composable
private fun SummaryCheckRow(label: String, status: String, done: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = if (done) Icons.Default.CheckCircle else Icons.Default.AdminPanelSettings,
                contentDescription = null,
                tint = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
        Text(
            text = status,
            style = MaterialTheme.typography.labelMedium,
            color = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
