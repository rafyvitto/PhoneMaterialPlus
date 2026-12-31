package com.rafyvitto.phoneplus.ui.welcome

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoFilter
import androidx.compose.material.icons.filled.SettingsApplications
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.rafyvitto.phoneplus.R
import com.rafyvitto.phoneplus.data.AppSettings
import com.rafyvitto.phoneplus.telecom.CoverScreenDisplay
import com.rafyvitto.phoneplus.telecom.IncomingCallPolicy
import com.rafyvitto.phoneplus.ui.call.GlassCallPopup
import com.rafyvitto.phoneplus.ui.settings.SettingsHeroBanner
import com.rafyvitto.phoneplus.ui.settings.SettingsIconTile
import com.rafyvitto.phoneplus.ui.settings.SettingsRowDivider
import com.rafyvitto.phoneplus.ui.settings.SettingsToggleRow
import com.rafyvitto.phoneplus.ui.settings.designSystemHeroBrush
import com.rafyvitto.phoneplus.ui.settings.designSystemIcon
import com.rafyvitto.phoneplus.ui.theme.DarkThemeOption
import com.rafyvitto.phoneplus.ui.theme.DesignSystem
import com.rafyvitto.phoneplus.ui.theme.ExpressiveButton
import com.rafyvitto.phoneplus.ui.theme.ExpressiveButtonSize
import com.rafyvitto.phoneplus.ui.theme.ExpressiveButtonVariant
import com.rafyvitto.phoneplus.ui.theme.ExpressiveHeroBadge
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
        subtitle = "Choose Red Crimson, Aurora Expressive, solid Material 3, Frosted acrylic, or Liquid Glass.",
    ),
    RESTRICTED_AND_USAGE(
        tag = "Permissions",
        title = "Unlock full-screen incoming calls",
        subtitle = "Because PhoneMaterial+ is installed outside the Play Store, Android requires a quick two-step unlock for Usage access.",
    ),
    DEFAULT_DIALER(
        tag = "Default Phone",
        title = "Set as your default phone app",
        subtitle = "Enable calling, caller ID, and full-screen incoming calls right away.",
    ),
}

/**
 * First-run Welcome & Setup experience (modernized to match LauncherMaterialPlus commit `7b34516`):
 * Foldate-inspired quiet onboarding chrome with 4-segment pill progress track, centered 720dp
 * column, studio-grade interactive feature showcase, Design System Hero Banner & grouped cards,
 * Restricted Settings + Usage Access walkthrough, and Default Phone App setup.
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

    val hasCoverScreen = remember(context) {
        runCatching { CoverScreenDisplay.hasCoverScreenHardware(context) }.getOrDefault(false)
    }

    var usageAccessGranted by remember { mutableStateOf(IncomingCallPolicy.hasUsageAccess(context)) }
    var overlayGranted by remember { mutableStateOf(GlassCallPopup.canDrawOverlays(context)) }

    LifecycleResumeEffect(Unit) {
        usageAccessGranted = IncomingCallPolicy.hasUsageAccess(context)
        overlayGranted = GlassCallPopup.canDrawOverlays(context)
        onPauseOrDispose { }
    }

    BackHandler(enabled = stepIndex > 0) {
        stepIndex -= 1
    }

    OpaqueSurfaces {
        val cs = MaterialTheme.colorScheme
        Surface(
            modifier = modifier.fillMaxSize(),
            color = cs.surface,
            contentColor = cs.onSurface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Centered readable column (Foldate PageColumn discipline on wide unfolded screens)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 720.dp)
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (isLargeScreen) 28.dp else 20.dp,
                            vertical = 14.dp,
                        ),
                ) {
                    // Quiet Foldate-style Step Eyebrow + Skip Pill
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(cs.primary.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = cs.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Text(
                                text = "STEP ${stepIndex + 1} OF ${steps.size} • ${currentStep.tag.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                color = cs.primary,
                            )
                        }

                        TextButton(onClick = onComplete) {
                            Text(
                                text = "Skip",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onSurfaceVariant,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // 4-Segment Pill Step Progress Track
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        steps.forEachIndexed { idx, _ ->
                            val reached = idx <= stepIndex
                            val pillColor by animateColorAsState(
                                targetValue = if (reached) cs.primary else cs.surfaceContainerHighest,
                                animationSpec = tween(220),
                                label = "WelcomeStepPill_$idx",
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(pillColor),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Text(
                        text = currentStep.title,
                        style = MaterialTheme.typography.headlineMedium,
                        fontSize = 28.sp,
                        lineHeight = 33.sp,
                        letterSpacing = (-0.5).sp,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = currentStep.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(18.dp))

                    AnimatedContent(
                        targetState = currentStep,
                        transitionSpec = {
                            val forward = targetState.ordinal >= initialState.ordinal
                            val slideIn = slideInHorizontally(
                                animationSpec = M3ExpressiveMotion.defaultSpatial(),
                            ) { fullWidth -> if (forward) fullWidth / 4 else -fullWidth / 4 }
                            val slideOut = slideOutHorizontally(
                                animationSpec = M3ExpressiveMotion.fastSpatial(),
                            ) { fullWidth -> if (forward) -fullWidth / 4 else fullWidth / 4 }
                            (slideIn + fadeIn(animationSpec = M3ExpressiveMotion.defaultEffects()))
                                .togetherWith(slideOut + fadeOut(animationSpec = M3ExpressiveMotion.fastEffects()))
                        },
                        label = "WelcomeStepContent",
                        modifier = Modifier.weight(1f),
                    ) { step ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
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
                                    hasCoverScreen = hasCoverScreen,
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

                // Clean bottom bar with subtle hairline divider
                HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.35f))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(cs.surface),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth()
                            .padding(
                                horizontal = if (isLargeScreen) 28.dp else 20.dp,
                                vertical = 14.dp,
                            ),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (stepIndex > 0) {
                            ExpressiveButton(
                                onClick = { stepIndex -= 1 },
                                size = ExpressiveButtonSize.M,
                                variant = ExpressiveButtonVariant.TONAL,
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
                            Spacer(modifier = Modifier.width(4.dp))
                        }

                        val isLast = stepIndex == steps.lastIndex
                        ExpressiveButton(
                            onClick = {
                                if (isLast) onComplete() else stepIndex += 1
                            },
                            size = ExpressiveButtonSize.M,
                            variant = ExpressiveButtonVariant.FILLED,
                        ) {
                            Text(
                                text = when {
                                    isLast -> "Finish & Launch"
                                    stepIndex == 0 -> "Get Started"
                                    else -> "Continue"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = if (isLast) Icons.Filled.Check else Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Foldate-style quiet grouped 24dp section card with optional uppercase kicker above. */
@Composable
private fun WelcomeSectionCard(
    title: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.7.sp,
                color = cs.onSurfaceVariant,
                modifier = Modifier.padding(start = 14.dp),
            )
        }
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = cs.surfaceContainerLow,
            contentColor = cs.onSurface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content,
            )
        }
    }
}

/** Foldate-style selectable row inside a grouped card with a tinted 34dp IconTile and check badge. */
@Composable
private fun WelcomeGroupedOptionRow(
    title: String,
    subtitle: String,
    icon: ImageVector?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val rowBg by animateColorAsState(
        targetValue = if (selected) cs.primary.copy(alpha = 0.12f) else Color.Transparent,
        animationSpec = tween(180),
        label = "WelcomeRowBg",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 58.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (selected) cs.primary.copy(alpha = 0.22f) else cs.primary.copy(alpha = 0.12f),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = cs.primary,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) cs.primary else cs.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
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
                    contentDescription = null,
                    tint = cs.onPrimary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

/** Foldate-style raised segmented pill track for 2–3 concise choices. */
@Composable
private fun <T> WelcomeSegmentedTrack(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(cs.surfaceContainerHigh)
            .padding(3.dp),
    ) {
        options.forEach { option ->
            val on = option == selected
            val bg by animateColorAsState(
                targetValue = if (on) cs.primary else Color.Transparent,
                animationSpec = tween(180),
                label = "WelcomeSegBg",
            )
            val fg by animateColorAsState(
                targetValue = if (on) cs.onPrimary else cs.onSurfaceVariant,
                animationSpec = tween(180),
                label = "WelcomeSegFg",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(bg)
                    .selectable(selected = on, role = Role.RadioButton) { onSelect(option) }
                    .padding(vertical = 9.dp, horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label(option),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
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
    val cs = MaterialTheme.colorScheme
    val active = settings.theme.designSystem

    SettingsHeroBanner(
        title = active.label,
        subtitle = active.description,
        icon = designSystemIcon(active),
        brush = designSystemHeroBrush(active, cs),
        badgeText = when (settings.theme.darkTheme) {
            DarkThemeOption.SYSTEM -> "Auto"
            DarkThemeOption.LIGHT -> "Light"
            DarkThemeOption.DARK -> "Dark"
        },
        iconShape = if (active.isAurora) M3ExpressivePolygons.Cookie9Sided else RoundedCornerShape(15.dp),
    )

    WelcomeSectionCard(title = "Design system") {
        DesignSystem.entries.forEachIndexed { idx, style ->
            if (idx > 0) SettingsRowDivider(inset = 64.dp)
            WelcomeGroupedOptionRow(
                title = style.label,
                subtitle = style.description,
                icon = designSystemIcon(style),
                selected = active == style,
                onClick = { onSelectDesignSystem(style) },
            )
        }
    }

    WelcomeSectionCard(title = "Color mode") {
        Box(modifier = Modifier.padding(14.dp)) {
            WelcomeSegmentedTrack(
                options = DarkThemeOption.entries,
                selected = settings.theme.darkTheme,
                label = { option ->
                    when (option) {
                        DarkThemeOption.SYSTEM -> "Follow system"
                        DarkThemeOption.LIGHT -> "Light"
                        DarkThemeOption.DARK -> "Dark"
                    }
                },
                onSelect = onSelectDarkTheme,
            )
        }
    }

    WelcomeSectionCard(title = "Backdrop & call photos") {
        if (active.isGlass || active.isAurora || active.isRedCrimson) {
            SettingsToggleRow(
                title = when {
                    active.isRedCrimson -> "Crimson ambient glow"
                    active.isAurora -> "Aurora backdrop glow"
                    else -> "Hue background"
                },
                subtitle = when {
                    active.isRedCrimson -> "Subtle electric telemetry glow over the pitch obsidian canvas"
                    active.isAurora -> "Subtle orchid-cyan ambient glow over the velvet plum canvas"
                    else -> "Soft ambient colour glow behind frosted and liquid glass surfaces"
                },
                icon = Icons.Filled.Gradient,
                checked = settings.theme.hueBackground,
                iconTint = cs.primary,
                onCheckedChange = onSetHueBackground,
            )
            SettingsRowDivider()
        }
        SettingsToggleRow(
            title = "Monochrome caller photo",
            subtitle = "Render full-screen incoming caller photos in sleek black & white",
            icon = Icons.Filled.PhotoFilter,
            checked = settings.grayscaleCallerPhoto,
            iconTint = cs.tertiary,
            onCheckedChange = onSetGrayscaleCallerPhoto,
        )
    }
}

@Composable
private fun WelcomeRestrictedAndUsageStep(
    appName: String,
    isGlass: Boolean,
    hasCoverScreen: Boolean,
    designLabel: String,
    usageAccessGranted: Boolean,
    overlayGranted: Boolean,
    onOpenUsageAccess: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme

    // Status banner
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = if (usageAccessGranted) cs.primaryContainer else cs.secondaryContainer,
        contentColor = if (usageAccessGranted) cs.onPrimaryContainer else cs.onSecondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ExpressiveHeroBadge(
                icon = if (usageAccessGranted) Icons.Filled.CheckCircle else Icons.Filled.Fullscreen,
                size = 46.dp,
                iconSize = 24.dp,
                shape = if (usageAccessGranted) M3ExpressivePolygons.Sunny else M3ExpressivePolygons.Cookie9Sided,
                containerColor = cs.primary,
                contentColor = cs.onPrimary,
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
    WelcomeSectionCard(title = "3-step unlock guide") {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            GuideStepItem(
                number = "1",
                icon = Icons.Filled.Fullscreen,
                title = "Open Usage Access first",
                body = "Tap $appName in Usage access and try toggling it on. If Android shows a \"Restricted setting\" pop-up, tap OK and return here — this tells Android to reveal the unlock menu.",
                actionLabel = if (usageAccessGranted) "Usage Access Active" else "Open Usage Access",
                actionDone = usageAccessGranted,
                onAction = onOpenUsageAccess,
            )

            SettingsRowDivider(inset = 0.dp)

            GuideStepItem(
                number = "2",
                icon = Icons.Filled.MoreVert,
                title = "Allow restricted settings in App Info",
                body = "Open $appName's App Info, tap the three-dot menu (⋮) in the top-right corner, and tap \"Allow restricted settings\" (confirm with your PIN or fingerprint). On newer Android versions it may also appear directly on the App Info page.",
                actionLabel = "Open App Info (⋮ Menu)",
                actionDone = usageAccessGranted,
                onAction = onOpenAppInfo,
            )

            SettingsRowDivider(inset = 0.dp)

            GuideStepItem(
                number = "3",
                icon = Icons.Filled.SettingsApplications,
                title = "Turn on Permit usage access",
                body = "Go back to Usage access, tap $appName, and switch \"Permit usage access\" ON. You'll still get compact pop-ups while using other apps, and full-screen calls on your home screen.",
                actionLabel = if (usageAccessGranted) "Usage Access Granted" else "Grant Usage Access",
                actionDone = usageAccessGranted,
                onAction = onOpenUsageAccess,
            )
        }
    }

    // Optional Display over other apps card when Glass or Cover Screen hardware is present
    if (isGlass || hasCoverScreen) {
        WelcomeSectionCard(title = if (hasCoverScreen) "Cover screen & pop-ups" else "Glass pop-ups") {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SettingsIconTile(
                        icon = if (overlayGranted) Icons.Filled.CheckCircle else Icons.Filled.Layers,
                        tint = if (overlayGranted) cs.primary else cs.tertiary,
                        size = 38.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                hasCoverScreen && isGlass -> "Cover screen & $designLabel pop-ups"
                                hasCoverScreen -> "Cover screen incoming calls"
                                else -> "Optional: $designLabel call pop-up"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = when {
                                overlayGranted -> "Display over other apps is enabled."
                                hasCoverScreen -> "Allow \"Display over other apps\" so incoming calls appear directly on the outer cover screen when folded."
                                else -> "Allow \"Display over other apps\" so incoming-call pop-ups use your $designLabel style."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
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
    val cs = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(11.dp),
                color = if (actionDone) cs.primary else cs.primary.copy(alpha = 0.16f),
                contentColor = if (actionDone) cs.onPrimary else cs.primary,
                modifier = Modifier.size(32.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (actionDone) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(17.dp))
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
                    color = cs.onSurface,
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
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
                imageVector = if (actionDone) Icons.Filled.CheckCircle else icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(actionLabel, style = MaterialTheme.typography.labelLarge)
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
    val cs = MaterialTheme.colorScheme

    // Hero default dialer status card (mirrors LauncherMaterialPlus WelcomeDefaultLauncherStep)
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = if (isDefaultDialer) cs.primaryContainer else cs.surfaceContainerLow,
        contentColor = if (isDefaultDialer) cs.onPrimaryContainer else cs.onSurface,
        border = BorderStroke(
            width = if (isDefaultDialer) 1.5.dp else 1.dp,
            color = if (isDefaultDialer) cs.primary else cs.outlineVariant.copy(alpha = 0.42f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ExpressiveHeroBadge(
                icon = if (isDefaultDialer) Icons.Filled.CheckCircle else Icons.Filled.Phone,
                size = 64.dp,
                iconSize = 32.dp,
                shape = M3ExpressivePolygons.Cookie9Sided,
                containerColor = if (isDefaultDialer) cs.primary else cs.primary.copy(alpha = 0.16f),
                contentColor = if (isDefaultDialer) cs.onPrimary else cs.primary,
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = if (isDefaultDialer) {
                        "$appName is your default phone app"
                    } else {
                        "Set $appName as default phone app"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = if (isDefaultDialer) {
                        "You're all set to place calls, screen spam, and receive full-screen incoming calls."
                    } else {
                        "Required by Android so $appName can handle incoming and outgoing calls."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = if (isDefaultDialer) cs.onPrimaryContainer.copy(alpha = 0.85f) else cs.onSurfaceVariant,
                )
            }

            if (!isDefaultDialer) {
                ExpressiveButton(
                    onClick = onRequestDefaultDialer,
                    size = ExpressiveButtonSize.M,
                    variant = ExpressiveButtonVariant.FILLED,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.Phone, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Set as Default Phone App", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // Contacts & Phone permissions
    WelcomeSectionCard(title = "Permissions") {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SettingsIconTile(
                    icon = if (hasContactsPermission) Icons.Filled.CheckCircle else Icons.Filled.Contacts,
                    tint = if (hasContactsPermission) cs.primary else cs.secondary,
                    size = 38.dp,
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
                        color = cs.onSurfaceVariant,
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
    WelcomeSectionCard(title = "Setup summary") {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SummaryCheckRow("Design system", settings.theme.designSystem.label, done = true)
            SettingsRowDivider(inset = 0.dp)
            SummaryCheckRow(
                "Usage access",
                if (usageAccessGranted) "Enabled" else "Optional — can enable later",
                done = usageAccessGranted,
            )
            SettingsRowDivider(inset = 0.dp)
            SummaryCheckRow(
                "Default phone app",
                if (isDefaultDialer) "Active" else "Not set yet",
                done = isDefaultDialer,
            )
            SettingsRowDivider(inset = 0.dp)
            SummaryCheckRow(
                "Contacts & phone",
                if (hasContactsPermission) "Granted" else "Not granted yet",
                done = hasContactsPermission,
            )
        }
    }
}

@Composable
private fun SummaryCheckRow(label: String, status: String, done: Boolean) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = if (done) Icons.Filled.CheckCircle else Icons.Filled.AdminPanelSettings,
                contentDescription = null,
                tint = if (done) cs.primary else cs.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Text(label, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
        }
        Text(
            text = status,
            style = MaterialTheme.typography.labelMedium,
            color = if (done) cs.primary else cs.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

private fun appDetailsSettingsIntent(context: Context): Intent =
    Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
