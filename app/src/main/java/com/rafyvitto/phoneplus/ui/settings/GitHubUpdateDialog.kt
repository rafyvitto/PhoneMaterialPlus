package com.rafyvitto.phoneplus.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafyvitto.phoneplus.ui.theme.ExpressiveButton
import com.rafyvitto.phoneplus.ui.theme.ExpressiveButtonSize
import com.rafyvitto.phoneplus.ui.theme.ExpressiveButtonVariant
import com.rafyvitto.phoneplus.ui.theme.ExpressiveHeroBadge
import com.rafyvitto.phoneplus.ui.theme.ExpressiveLoadingIndicator
import com.rafyvitto.phoneplus.ui.theme.M3ExpressivePolygons
import com.rafyvitto.phoneplus.ui.theme.popupDialogColor
import com.rafyvitto.phoneplus.update.GitHubRelease
import com.rafyvitto.phoneplus.update.GitHubUpdateManager
import com.rafyvitto.phoneplus.update.GitHubUpdateMath
import com.rafyvitto.phoneplus.update.InAppApkInstaller
import com.rafyvitto.phoneplus.update.InAppInstallStage
import kotlin.math.roundToInt

/**
 * Proactive GitHub Releases update host mounted at the app root ([com.rafyvitto.phoneplus.ui.PhonePlusApp])
 * covering Home and Settings. Checks at most once every 12 hours after onboarding finishes and
 * automatically resumes pending installations after returning from "Install unknown apps" settings.
 */
@Composable
fun GitHubUpdateDialogHost(
    enabled: Boolean = true,
) {
    if (!InAppApkInstaller.isSupported || !enabled) return

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val installedVersion = remember(context) { installedAppVersion(context) }
    val uiState by GitHubUpdateManager.state.collectAsStateWithLifecycle()

    LaunchedEffect(installedVersion) {
        GitHubUpdateManager.maybeAutoCheck(
            context = context,
            installedVersion = installedVersion,
        )
    }

    // Resume installation automatically when the user returns from "Install unknown apps" settings.
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                GitHubUpdateManager.retryInstallAfterPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val release = uiState.dialogRelease ?: return
    val isBusy = uiState.installStage is InAppInstallStage.Downloading ||
        uiState.installStage is InAppInstallStage.Installing

    Dialog(
        onDismissRequest = {
            if (!isBusy) GitHubUpdateManager.dismissDialogForSession()
        },
        properties = DialogProperties(
            dismissOnBackPress = !isBusy,
            dismissOnClickOutside = !isBusy,
            usePlatformDefaultWidth = true,
        ),
    ) {
        GitHubUpdateDialogCard(
            installedVersion = installedVersion,
            release = release,
            installStage = uiState.installStage,
            onStartUpdate = { GitHubUpdateManager.startUpdate(context, release) },
            onCancelDownload = { GitHubUpdateManager.cancelDownload() },
            onRequestInstallPermission = { openUnknownAppsPermission(context) },
            onDismissLater = { GitHubUpdateManager.dismissDialogForSession() },
            onSkipVersion = { GitHubUpdateManager.skipVersion(context, release.tagName) },
            onOpenUrl = { url -> openExternalUpdateUrl(context, url) },
        )
    }
}

@Composable
internal fun GitHubUpdateDialogCard(
    installedVersion: String,
    release: GitHubRelease,
    installStage: InAppInstallStage,
    onStartUpdate: () -> Unit,
    onCancelDownload: () -> Unit,
    onRequestInstallPermission: () -> Unit,
    onDismissLater: () -> Unit,
    onSkipVersion: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val metadataLine = remember(installedVersion, release) {
        buildList {
            add("v$installedVersion → ${release.tagName}")
            GitHubUpdateMath.formatSize(release.apkSize)?.let { add(it) }
            GitHubUpdateMath.formatDate(release.publishedAt)?.let { add(it) }
        }.joinToString(" • ")
    }
    val notes = remember(release.body) { GitHubUpdateMath.plainNotes(release.body) }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = popupDialogColor(),
        border = BorderStroke(1.25.dp, cs.primary.copy(alpha = 0.45f)),
        tonalElevation = 6.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ExpressiveHeroBadge(
                    icon = Icons.Filled.NewReleases,
                    shape = M3ExpressivePolygons.Sunny,
                    containerColor = cs.primary,
                    contentColor = cs.onPrimary,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "Update available",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = metadataLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }

            if (notes.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cs.surfaceContainerLow,
                    border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "WHAT'S NEW IN ${release.tagName.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = cs.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }
            }

            InAppUpdateActionBlock(
                release = release,
                installStage = installStage,
                onStartUpdate = onStartUpdate,
                onCancelDownload = onCancelDownload,
                onRequestInstallPermission = onRequestInstallPermission,
                onOpenUrl = onOpenUrl,
            )

            val isBusy = installStage is InAppInstallStage.Downloading ||
                installStage is InAppInstallStage.Installing
            if (!isBusy) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onSkipVersion) {
                        Text(
                            text = "Skip ${release.tagName}",
                            style = MaterialTheme.typography.labelLarge,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TextButton(onClick = onDismissLater) {
                        Text(
                            text = "Later",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Shared in-app download, permission prompt, progress bar, and install launcher controls used by
 * both [GitHubUpdateDialogCard] and **Settings → About**.
 */
@Composable
fun InAppUpdateActionBlock(
    release: GitHubRelease,
    installStage: InAppInstallStage,
    onStartUpdate: () -> Unit,
    onCancelDownload: () -> Unit,
    onRequestInstallPermission: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val canInstallInApp = InAppApkInstaller.isSupported && release.apkUrl != null
    val fallbackUrl = remember(release) { GitHubUpdateMath.downloadUrl(release) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when (installStage) {
            is InAppInstallStage.Downloading -> {
                val fraction = GitHubUpdateMath.downloadFraction(
                    downloadedBytes = installStage.downloadedBytes,
                    totalBytes = installStage.totalBytes,
                )
                val downloadedText = GitHubUpdateMath.formatSize(installStage.downloadedBytes) ?: "0 KB"
                val totalText = GitHubUpdateMath.formatSize(installStage.totalBytes)
                val progressLabel = when {
                    fraction != null && totalText != null ->
                        "Downloading update… $downloadedText / $totalText (${(fraction * 100f).roundToInt()}%)"
                    else -> "Downloading update… $downloadedText"
                }

                Text(
                    text = progressLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                if (fraction != null) {
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                ExpressiveButton(
                    onClick = onCancelDownload,
                    variant = ExpressiveButtonVariant.TONAL,
                    size = ExpressiveButtonSize.S,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cancel download", fontWeight = FontWeight.SemiBold)
                }
            }

            is InAppInstallStage.NeedsInstallPermission -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cs.secondaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Security,
                            contentDescription = null,
                            tint = cs.onSecondaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Allow PhoneMaterial+ to install updates in Android settings. Installation will resume automatically when you return.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSecondaryContainer,
                        )
                    }
                }
                ExpressiveButton(
                    onClick = onRequestInstallPermission,
                    variant = ExpressiveButtonVariant.FILLED,
                    size = ExpressiveButtonSize.M,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Allow app installs",
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            is InAppInstallStage.Installing -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ExpressiveLoadingIndicator(size = 32.dp)
                    Text(
                        text = "Opening Android installer for ${installStage.releaseTag}…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurface,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            is InAppInstallStage.Failed, InAppInstallStage.Idle -> {
                if (installStage is InAppInstallStage.Failed) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = cs.errorContainer.copy(alpha = 0.72f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = installStage.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }

                if (canInstallInApp) {
                    ExpressiveButton(
                        onClick = onStartUpdate,
                        variant = ExpressiveButtonVariant.FILLED,
                        size = ExpressiveButtonSize.M,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (installStage is InAppInstallStage.Failed) {
                                "Retry in-app update"
                            } else {
                                "Update now"
                            },
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = "Or download manually in browser",
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.primary,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .clickable { onOpenUrl(fallbackUrl) }
                            .padding(vertical = 2.dp),
                    )
                } else {
                    ExpressiveButton(
                        onClick = { onOpenUrl(fallbackUrl) },
                        variant = ExpressiveButtonVariant.FILLED,
                        size = ExpressiveButtonSize.M,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Open release in browser",
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                    }
                }
            }
        }
    }
}

internal fun installedAppVersion(context: Context): String =
    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
        .getOrNull()
        ?.takeIf { it.isNotBlank() }
        ?: "1.0"

internal fun openUnknownAppsPermission(context: Context) {
    val intent = InAppApkInstaller.createInstallPermissionIntent(context) ?: return
    runCatching {
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(context, "Unable to open install settings", Toast.LENGTH_SHORT).show()
    }
}

internal fun openExternalUpdateUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
    }.onFailure {
        Toast.makeText(context, "Unable to open link", Toast.LENGTH_SHORT).show()
    }
}
