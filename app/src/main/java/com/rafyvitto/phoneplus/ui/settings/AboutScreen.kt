package com.rafyvitto.phoneplus.ui.settings

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rafyvitto.phoneplus.R
import com.rafyvitto.phoneplus.ui.components.PageScaffold
import com.rafyvitto.phoneplus.ui.theme.ExpressiveButton
import com.rafyvitto.phoneplus.ui.theme.ExpressiveButtonSize
import com.rafyvitto.phoneplus.ui.theme.ExpressiveButtonVariant
import com.rafyvitto.phoneplus.ui.theme.ExpressiveHeroBadge
import com.rafyvitto.phoneplus.ui.theme.ExpressiveLoadingIndicator
import com.rafyvitto.phoneplus.ui.theme.LocalGlass
import com.rafyvitto.phoneplus.ui.theme.M3ExpressivePolygons
import com.rafyvitto.phoneplus.ui.theme.glassBorder
import com.rafyvitto.phoneplus.ui.theme.glassSheen
import com.rafyvitto.phoneplus.update.GitHubRelease
import com.rafyvitto.phoneplus.update.GitHubUpdateManager
import com.rafyvitto.phoneplus.update.GitHubUpdateMath
import com.rafyvitto.phoneplus.update.InAppInstallStage
import com.rafyvitto.phoneplus.update.UpdateStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

private const val KOFI_URL = "https://ko-fi.com/rafyvitto"

/**
 * About page (ported from MotoFoldCher's `AboutSettingsContent`): developer card with Ko-fi and
 * GitHub buttons, the GitHub Releases update card, and a link to the Credits sub-page.
 */
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onOpenCredits: () -> Unit,
    onOpenWelcome: () -> Unit,
) {
    val context = LocalContext.current
    val versionName = remember { installedAppVersion(context) }
    val updateUiState by GitHubUpdateManager.state.collectAsStateWithLifecycle()
    val status = updateUiState.status
    val installStage = updateUiState.installStage

    fun check(force: Boolean) {
        if (status is UpdateStatus.Checking) return
        GitHubUpdateManager.checkNow(
            context = context,
            installedVersion = versionName,
            forceRefresh = force,
        )
    }
    // Check once when About opens (reuses cached result for the rest of the session).
    LaunchedEffect(versionName) { if (status is UpdateStatus.Idle) check(force = false) }

    PageScaffold(title = "About", onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            DeveloperCard(versionName)
            UpdateCard(
                versionName = versionName,
                status = status,
                installStage = installStage,
                onCheck = ::check,
                onStartUpdate = { release -> GitHubUpdateManager.startUpdate(context, release) },
                onCancelDownload = { GitHubUpdateManager.cancelDownload() },
                onRequestInstallPermission = { openUnknownAppsPermission(context) },
            )
            SupportCard()
            WelcomeGuideEntryCard(onClick = onOpenWelcome)
            CreditsEntryCard(onClick = onOpenCredits)
        }
    }
}

/** Credits sub-page: the open-source projects PhoneMaterial+ builds on, each opening its repo. */
@Composable
fun CreditsScreen(onBack: () -> Unit) {
    PageScaffold(title = "Credits", onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "PhoneMaterial+ stands on the shoulders of these projects. Tap one to open it. Each keeps its own license.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 4.dp),
            )
            CREDITS.forEach { CreditCard(it) }
        }
    }
}

/** Row on About that re-opens the welcome & setup guide. */
@Composable
private fun WelcomeGuideEntryCard(onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    AboutCard(shape = RoundedCornerShape(24.dp), onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            ExpressiveHeroBadge(
                Icons.Filled.AutoAwesome,
                size = 48.dp,
                shape = M3ExpressivePolygons.Cookie9Sided,
                containerColor = cs.primaryContainer,
                contentColor = cs.onPrimaryContainer,
            )
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text("Welcome & setup guide", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Tour, design system, restricted settings & usage access walkthrough",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = cs.onSurfaceVariant)
        }
    }
}

/** Row on About that opens [CreditsScreen]. */
@Composable
private fun CreditsEntryCard(onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    AboutCard(shape = RoundedCornerShape(24.dp), onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            ExpressiveHeroBadge(
                Icons.Filled.Code,
                size = 48.dp,
                shape = M3ExpressivePolygons.Cookie9Sided,
                containerColor = cs.secondaryContainer,
                contentColor = cs.onSecondaryContainer,
            )
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text("Credits", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "${CREDITS.size} open-source projects this app builds on",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = cs.onSurfaceVariant)
        }
    }
}

/** "Support development" card: tertiary-tinted, heart badge, and a full-width Ko-fi pill. */
@Composable
private fun SupportCard() {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    AboutCard(shape = RoundedCornerShape(24.dp), color = cs.tertiaryContainer.copy(alpha = 0.36f)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ExpressiveHeroBadge(
                    Icons.Filled.Favorite,
                    size = 48.dp,
                    shape = M3ExpressivePolygons.Cookie9Sided,
                    containerColor = cs.tertiaryContainer,
                    contentColor = cs.onTertiaryContainer,
                )
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text("Support development", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "${stringResource(R.string.app_name)} is free and open source. If you enjoy it, you can buy me a coffee.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
            Surface(
                onClick = {
                    haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.ContextClick)
                    openUrl(context, KOFI_URL)
                },
                shape = RoundedCornerShape(50),
                color = cs.primaryContainer,
                contentColor = cs.onPrimaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.LocalCafe, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Support me on Ko-fi", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

// ---- Developer & GitHub ----------------------------------------------------------------------

@Composable
private fun DeveloperCard(versionName: String) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    AboutCard(shape = RoundedCornerShape(24.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DeveloperAvatar(onClick = { openUrl(context, GitHubUpdateMath.REPO_URL) })
            Spacer(Modifier.size(4.dp))
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("by ${GitHubUpdateMath.REPO_OWNER} • v$versionName", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
            Text(
                "A Material 3 Expressive phone app with Frosted & Liquid Glass.",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Surface(shape = RoundedCornerShape(50), color = cs.tertiaryContainer, contentColor = cs.onTertiaryContainer) {
                Text(
                    "Early alpha • in heavy development",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
            Spacer(Modifier.size(6.dp))
            ExpressiveButton(
                onClick = { openUrl(context, GitHubUpdateMath.REPO_URL) },
                variant = ExpressiveButtonVariant.TONAL,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "GitHub • ${GitHubUpdateMath.REPO_OWNER}/${GitHubUpdateMath.REPO_NAME}",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
            }
            ExpressiveButton(
                onClick = { openUrl(context, GitHubUpdateMath.ISSUES_URL) },
                variant = ExpressiveButtonVariant.OUTLINED,
                size = ExpressiveButtonSize.S,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.BugReport, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Report a bug or request a feature")
            }
        }
    }
}

/** Process-wide cache so the avatar isn't re-downloaded every time About opens. */
private var cachedAvatar: ImageBitmap? = null

@Composable
private fun DeveloperAvatar(onClick: () -> Unit) {
    val avatar by produceState(initialValue = cachedAvatar) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                runCatching {
                    val connection = (URL(GitHubUpdateMath.DEVELOPER_AVATAR_URL).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 8000
                        readTimeout = 8000
                        instanceFollowRedirects = true
                    }
                    try {
                        connection.inputStream.use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
                    } finally {
                        connection.disconnect()
                    }
                }.getOrNull()
            }?.also { cachedAvatar = it }
        }
    }
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(76.dp)
            .clip(CircleShape)
            .border(2.dp, cs.primary, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        val bitmap = avatar
        if (bitmap != null) {
            Image(bitmap, contentDescription = "Developer on GitHub", contentScale = ContentScale.Crop, modifier = Modifier.size(76.dp))
        } else {
            ExpressiveHeroBadge(icon = Icons.Filled.Code, size = 76.dp, iconSize = 32.dp, shape = CircleShape)
        }
    }
}

// ---- Updates -----------------------------------------------------------------------------------

@Composable
private fun UpdateCard(
    versionName: String,
    status: UpdateStatus,
    installStage: InAppInstallStage,
    onCheck: (force: Boolean) -> Unit,
    onStartUpdate: (GitHubRelease) -> Unit,
    onCancelDownload: () -> Unit,
    onRequestInstallPermission: () -> Unit,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val available = status is UpdateStatus.UpdateAvailable
    AboutCard(
        shape = RoundedCornerShape(24.dp),
        color = if (available) cs.primaryContainer.copy(alpha = 0.36f) else cs.surfaceContainerLow,
        borderWidth = if (available) 1.25f else 1f,
    ) {
        Column(Modifier.fillMaxWidth().padding(18.dp).animateContentSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AnimatedContent(status::class, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "updateBadge") { kind ->
                    when (kind) {
                        UpdateStatus.Checking::class -> Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { ExpressiveLoadingIndicator(size = 44.dp) }
                        UpdateStatus.UpdateAvailable::class -> ExpressiveHeroBadge(Icons.Filled.NewReleases, size = 48.dp, shape = M3ExpressivePolygons.Sunny)
                        UpdateStatus.UpToDate::class -> ExpressiveHeroBadge(
                            Icons.Filled.CheckCircle,
                            size = 48.dp,
                            shape = M3ExpressivePolygons.Clover4Leaf,
                            containerColor = cs.secondaryContainer,
                            contentColor = cs.onSecondaryContainer,
                        )
                        UpdateStatus.Error::class -> ExpressiveHeroBadge(
                            Icons.Filled.ErrorOutline,
                            size = 48.dp,
                            containerColor = cs.errorContainer,
                            contentColor = cs.onErrorContainer,
                        )
                        else -> ExpressiveHeroBadge(Icons.Filled.SystemUpdate, size = 48.dp)
                    }
                }
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(updateTitle(status), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        updateSubtitle(versionName, status),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (status is UpdateStatus.Error) cs.error else cs.onSurfaceVariant,
                    )
                }
            }

            if (status is UpdateStatus.UpdateAvailable) ReleaseNotes(status.release)

            when (status) {
                is UpdateStatus.UpdateAvailable -> {
                    InAppUpdateActionBlock(
                        release = status.release,
                        installStage = installStage,
                        onStartUpdate = { onStartUpdate(status.release) },
                        onCancelDownload = onCancelDownload,
                        onRequestInstallPermission = onRequestInstallPermission,
                        onOpenUrl = { url -> openUrl(context, url) },
                    )
                    val isBusy = installStage is InAppInstallStage.Downloading ||
                        installStage is InAppInstallStage.Installing
                    if (!isBusy) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            ExpressiveButton(
                                onClick = { openUrl(context, status.release.htmlUrl) },
                                variant = ExpressiveButtonVariant.OUTLINED,
                                size = ExpressiveButtonSize.S,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Release page", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                            }
                            ExpressiveButton(
                                onClick = { onCheck(true) },
                                variant = ExpressiveButtonVariant.TONAL,
                                size = ExpressiveButtonSize.S,
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Recheck", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Recheck", maxLines = 1)
                            }
                        }
                    }
                }
                is UpdateStatus.UpToDate -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ExpressiveButton(onClick = { onCheck(true) }, variant = ExpressiveButtonVariant.TONAL, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Check again", maxLines = 1)
                        }
                        ExpressiveButton(onClick = { openUrl(context, status.latest.htmlUrl) }, variant = ExpressiveButtonVariant.OUTLINED) {
                            Text("Release notes", maxLines = 1)
                        }
                    }
                }
                is UpdateStatus.Error -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ExpressiveButton(onClick = { onCheck(true) }, variant = ExpressiveButtonVariant.TONAL, modifier = Modifier.weight(1f)) {
                            Text("Try again", maxLines = 1)
                        }
                        ExpressiveButton(onClick = { openUrl(context, GitHubUpdateMath.RELEASES_URL) }, variant = ExpressiveButtonVariant.OUTLINED) {
                            Text("Open Releases", maxLines = 1)
                        }
                    }
                }
                UpdateStatus.Checking -> Unit
                UpdateStatus.Idle -> {
                    ExpressiveButton(onClick = { onCheck(true) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Check for updates", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReleaseNotes(release: GitHubRelease) {
    val notes = remember(release.body) { GitHubUpdateMath.plainNotes(release.body) }
    if (notes.isBlank()) return
    var expanded by rememberSaveable { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(16.dp), color = cs.surfaceContainerHigh.copy(alpha = 0.78f), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp).animateContentSize()) {
            Text(
                "WHAT'S NEW IN ${release.tagName.uppercase()}",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = cs.primary,
            )
            Spacer(Modifier.size(6.dp))
            Text(
                notes,
                style = MaterialTheme.typography.bodySmall,
                maxLines = if (expanded) Int.MAX_VALUE else 6,
                overflow = TextOverflow.Ellipsis,
            )
            if (notes.length > 260) {
                TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Show less" else "Show more") }
            }
        }
    }
}

private fun updateTitle(status: UpdateStatus): String = when (status) {
    UpdateStatus.Idle -> "App updates"
    UpdateStatus.Checking -> "Checking GitHub Releases…"
    is UpdateStatus.UpToDate -> "You're up to date"
    is UpdateStatus.UpdateAvailable -> "Update available (${status.release.tagName})"
    is UpdateStatus.Error -> "Couldn't check for updates"
}

private fun updateSubtitle(installed: String, status: UpdateStatus): String = when (status) {
    UpdateStatus.Idle -> "Installed: v$installed • Check GitHub for newer APKs"
    UpdateStatus.Checking -> "Installed: v$installed"
    is UpdateStatus.UpToDate -> buildString {
        append("Installed v$installed matches ${status.latest.tagName}")
        GitHubUpdateMath.formatDate(status.latest.publishedAt)?.let { append(" ($it)") }
    }
    is UpdateStatus.UpdateAvailable -> listOfNotNull(
        "Installed v$installed",
        GitHubUpdateMath.formatSize(status.release.apkSize),
        GitHubUpdateMath.formatDate(status.release.publishedAt),
        if (status.release.isPrerelease) "Pre-release" else null,
    ).joinToString(" • ")
    is UpdateStatus.Error -> status.message
}

// ---- Credits -----------------------------------------------------------------------------------

private data class Credit(val title: String, val subtitle: String, val label: String, val url: String)

private val CREDITS = listOf(
    Credit(
        "MotoFoldCher (rafyvitto)",
        "Theming, Material 3 Expressive components & motion, and the Frosted / Liquid Glass engines",
        "rafyvitto/MotoFoldCher",
        "https://github.com/rafyvitto/MotoFoldCher",
    ),
    Credit(
        "QWEA0 — Liquid-Glass-Android",
        "AGSL lens-rim refraction & dispersion shader and the gravity-sensor specular light",
        "QWEA0/Liquid-Glass-Android",
        "https://github.com/QWEA0/Liquid-Glass-Android",
    ),
    Credit(
        "Chris Banes — Haze",
        "Real-time backdrop blur (hazeBlur) and refractive glass (hazeGlass)",
        "chrisbanes/haze",
        "https://github.com/chrisbanes/haze",
    ),
    Credit(
        "marodriguezd — material-3-frosted",
        "Material 3 Frosted design guidelines: translucent blurred chrome over M3 Expressive",
        "marodriguezd/material-3-frosted",
        "https://github.com/marodriguezd/material-3-frosted",
    ),
    Credit(
        "kotlalipopus — Expressive-launcher",
        "Liquid Glass & Material 3 Expressive design tokens and specular chrome",
        "kotlalipopus/expressive-launcher",
        "https://github.com/kotlalipopus/expressive-launcher",
    ),
    Credit(
        "kitsumed — ShizuCallRecorder",
        "How to capture call audio through a Shizuku user service, used for call recording",
        "kitsumed/ShizuCallRecorder",
        "https://github.com/kitsumed/ShizuCallRecorder",
    ),
    Credit(
        "Shizuku & Shizuku-Next",
        "Privileged access (ADB / shell) that makes call recording possible without root",
        "rushiranpise/Shizuku-Next",
        "https://github.com/rushiranpise/Shizuku-Next",
    ),
    Credit(
        "Google — libphonenumber",
        "Phone number formatting and caller location",
        "google/libphonenumber",
        "https://github.com/google/libphonenumber",
    ),
    Credit(
        "OpenStreetMap contributors",
        "Nearby-places data for search, via the Overpass API (ODbL)",
        "openstreetmap.org/copyright",
        "https://www.openstreetmap.org/copyright",
    ),
    Credit(
        "Coil",
        "Contact photo loading",
        "coil-kt/coil",
        "https://github.com/coil-kt/coil",
    ),
)

@Composable
private fun CreditCard(credit: Credit) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    AboutCard(shape = RoundedCornerShape(18.dp), borderAlpha = 0.45f, onClick = { openUrl(context, credit.url) }) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(credit.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(credit.subtitle, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                Text(credit.label, style = MaterialTheme.typography.labelSmall, color = cs.primary)
            }
            Icon(
                Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = "Open link",
                tint = cs.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp).size(18.dp),
            )
        }
    }
}

// ---- Shared ------------------------------------------------------------------------------------

/** MotoFoldCher-style card: tonal surface with a soft outline (glass rim + sheen on glass designs). */
@Composable
private fun AboutCard(
    shape: RoundedCornerShape,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surfaceContainerLow,
    borderWidth: Float = 1f,
    borderAlpha: Float = 0.55f,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val glass = LocalGlass.current
    val border = glassBorder(glass) ?: BorderStroke(borderWidth.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = borderAlpha))
    Surface(
        shape = shape,
        color = color,
        border = border,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .glassSheen(glass)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        content = content,
    )
}

private fun openUrl(context: Context, url: String) = openExternalUpdateUrl(context, url)
