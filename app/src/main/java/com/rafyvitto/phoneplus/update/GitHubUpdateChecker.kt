package com.rafyvitto.phoneplus.update

import android.content.Context
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/** A published GitHub release of PhoneMaterial+. */
@Immutable
data class GitHubRelease(
    val tagName: String,
    val name: String,
    val body: String,
    val htmlUrl: String,
    val publishedAt: String?,
    val isPrerelease: Boolean,
    val isDraft: Boolean,
    val apkUrl: String?,
    val apkSize: Long?,
    val apkAssetName: String? = null,
)

/** A downloadable file attached to a release. */
data class ReleaseAsset(val name: String, val downloadUrl: String, val size: Long)

@Immutable
sealed interface UpdateStatus {
    data object Idle : UpdateStatus
    data object Checking : UpdateStatus
    data class UpToDate(val latest: GitHubRelease) : UpdateStatus
    data class UpdateAvailable(val release: GitHubRelease) : UpdateStatus
    data class Error(val message: String) : UpdateStatus
}

sealed interface InstallLaunchResult {
    data object Started : InstallLaunchResult
    data object NeedsPermission : InstallLaunchResult
    data class Error(val message: String) : InstallLaunchResult
}

@Immutable
sealed interface InAppInstallStage {
    data object Idle : InAppInstallStage
    data class Downloading(
        val releaseTag: String,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : InAppInstallStage

    data class NeedsInstallPermission(
        val release: GitHubRelease,
        val apkFilePath: String,
    ) : InAppInstallStage

    data class Installing(
        val releaseTag: String,
    ) : InAppInstallStage

    data class Failed(
        val releaseTag: String,
        val message: String,
    ) : InAppInstallStage
}

@Immutable
data class GitHubUpdateUiState(
    val status: UpdateStatus = UpdateStatus.Idle,
    val installStage: InAppInstallStage = InAppInstallStage.Idle,
    val dialogRelease: GitHubRelease? = null,
)

/**
 * Pure update logic (ported from LauncherMaterialPlus's `GitHubReleaseUpdateMath`), JVM unit-testable.
 *
 * Differences from LauncherMaterialPlus: PhoneMaterial+ ships pre-releases while it's in alpha, so it
 * reads the release list (which includes pre-releases) instead of `/releases/latest`, and
 * pre-release tags compare SemVer-style (`alpha.10` > `alpha.2`).
 */
object GitHubUpdateMath {
    const val REPO_OWNER = "rafyvitto"
    const val REPO_NAME = "PhoneMaterialPlus"
    const val REPO_URL = "https://github.com/$REPO_OWNER/$REPO_NAME"
    const val RELEASES_URL = "$REPO_URL/releases"
    const val ISSUES_URL = "$REPO_URL/issues"
    const val RELEASES_API_URL = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases?per_page=15"
    const val DEVELOPER_AVATAR_URL = "https://avatars.githubusercontent.com/$REPO_OWNER"
    const val AUTO_CHECK_INTERVAL_MS = 12L * 60L * 60L * 1000L

    private val UNSAFE_FILE_CHARS = Regex("[^A-Za-z0-9._-]+")

    private data class ParsedVersion(val core: List<Int>, val pre: List<String>?)

    private fun parse(version: String): ParsedVersion {
        val clean = version.trim().removePrefix("v").removePrefix("V").substringBefore('+')
        val coreText = clean.substringBefore('-')
        val pre = clean.substringAfter('-', "").takeIf { it.isNotBlank() }?.split('.')
        val core = coreText.split('.').map { segment -> segment.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        return ParsedVersion(core, pre)
    }

    /** Negative when [a] is older than [b], zero when equal, positive when newer. */
    fun compareVersions(a: String, b: String): Int {
        val va = parse(a)
        val vb = parse(b)
        for (i in 0 until maxOf(va.core.size, vb.core.size)) {
            val diff = va.core.getOrElse(i) { 0 }.compareTo(vb.core.getOrElse(i) { 0 })
            if (diff != 0) return diff
        }
        val pa = va.pre
        val pb = vb.pre
        return when {
            pa == null && pb == null -> 0
            pa == null -> 1 // stable beats any pre-release of the same version
            pb == null -> -1
            else -> comparePrerelease(pa, pb)
        }
    }

    private fun comparePrerelease(a: List<String>, b: List<String>): Int {
        for (i in 0 until minOf(a.size, b.size)) {
            val na = a[i].toIntOrNull()
            val nb = b[i].toIntOrNull()
            val diff = when {
                na != null && nb != null -> na.compareTo(nb)
                na != null -> -1 // numeric identifiers sort before text (SemVer)
                nb != null -> 1
                else -> a[i].compareTo(b[i], ignoreCase = true)
            }
            if (diff != 0) return diff
        }
        return a.size.compareTo(b.size)
    }

    fun isUpdateAvailable(installed: String, remoteTag: String): Boolean =
        remoteTag.isNotBlank() && compareVersions(installed, remoteTag) < 0

    fun normalizeTag(tag: String?): String =
        tag?.trim()?.removePrefix("v")?.removePrefix("V")?.trim()?.lowercase(Locale.US).orEmpty()

    fun shouldAutoCheck(
        lastCheckedAtMs: Long,
        nowMs: Long,
        intervalMs: Long = AUTO_CHECK_INTERVAL_MS,
    ): Boolean {
        if (lastCheckedAtMs <= 0L) return true
        if (nowMs < lastCheckedAtMs) return true
        return (nowMs - lastCheckedAtMs) >= intervalMs
    }

    fun shouldShowUpdateDialog(
        availableTag: String,
        skippedTag: String?,
        sessionDismissedTag: String?,
    ): Boolean {
        val normalized = normalizeTag(availableTag)
        if (normalized.isEmpty()) return false
        if (normalized == normalizeTag(skippedTag)) return false
        if (normalized == normalizeTag(sessionDismissedTag)) return false
        return true
    }

    fun sanitizeHttpsUrl(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        return trimmed.takeIf { it.startsWith("https://", ignoreCase = true) && it.length > "https://".length }
    }

    fun sanitizeApkFileName(assetName: String?, tagName: String): String {
        val leaf = assetName
            ?.substringAfterLast('/')
            ?.substringAfterLast('\\')
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: "PhoneMaterialPlus-${tagName.trim().ifEmpty { "update" }}.apk"
        val cleaned = leaf
            .replace("..", "_")
            .replace(UNSAFE_FILE_CHARS, "_")
            .trim('_')
            .ifEmpty { "PhoneMaterialPlus-update.apk" }
        return if (cleaned.endsWith(".apk", ignoreCase = true)) cleaned else "$cleaned.apk"
    }

    fun downloadFraction(downloadedBytes: Long, totalBytes: Long): Float? {
        if (totalBytes <= 0L) return null
        return (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
    }

    /** Prefers the app's own APK (named PhoneMaterialPlus...), else the first .apk. */
    fun pickApk(assets: List<ReleaseAsset>): ReleaseAsset? {
        val apks = assets.filter { it.name.endsWith(".apk", ignoreCase = true) && it.downloadUrl.startsWith("https://") }
        return apks.firstOrNull { it.name.contains(REPO_NAME, ignoreCase = true) } ?: apks.firstOrNull()
    }

    /** The newest published (non-draft) release by version. */
    fun newest(releases: List<GitHubRelease>): GitHubRelease? =
        releases.filterNot { it.isDraft }.maxWithOrNull { a, b -> compareVersions(a.tagName, b.tagName) }

    fun statusFor(installed: String, releases: List<GitHubRelease>): UpdateStatus {
        val latest = newest(releases) ?: return UpdateStatus.Error(NO_RELEASES)
        return if (isUpdateAvailable(installed, latest.tagName)) UpdateStatus.UpdateAvailable(latest) else UpdateStatus.UpToDate(latest)
    }

    /** Where "Download" should go: the APK itself, else the release page. */
    fun downloadUrl(release: GitHubRelease): String = release.apkUrl ?: release.htmlUrl

    /** Light Markdown cleanup so release notes read well as plain text. */
    fun plainNotes(markdown: String): String = markdown.lines()
        .filterNot { it.trim().equals("> [!WARNING]", ignoreCase = true) || it.trim().equals("> [!NOTE]", ignoreCase = true) }
        .joinToString("\n") { line ->
            line.trimEnd()
                .replace(Regex("^>\\s?"), "")
                .replace(Regex("^#{1,6}\\s*"), "")
                .replace(Regex("^\\s*[-*]\\s+"), "• ")
                .replace("**", "")
                .replace("`", "")
                .replace(Regex("\\[([^]]+)]\\([^)]+\\)"), "$1")
        }
        .replace(Regex("\n{3,}"), "\n\n")
        .trim()

    fun formatSize(bytes: Long?): String? = bytes?.takeIf { it > 0 }?.let {
        if (it >= 1_000_000) String.format(Locale.US, "%.1f MB", it / 1_000_000.0) else "${it / 1000} KB"
    }

    /** `2026-12-22T21:20:00Z` → `2026-12-22`. */
    fun formatDate(iso: String?): String? = iso?.takeIf { it.length >= 10 }?.substring(0, 10)

    const val NO_RELEASES = "No releases have been published yet."
    const val RATE_LIMITED = "GitHub rate limit reached. Try again later or open Releases in your browser."
    const val OFFLINE = "Unable to check GitHub right now. Check your internet connection and try again."
}

/** Checks GitHub Releases for a newer PhoneMaterial+ build. Results are cached for the session. */
object GitHubUpdateChecker {
    @Volatile private var cache: Pair<String, UpdateStatus>? = null

    fun peekCached(installed: String): UpdateStatus? = cache?.takeIf { it.first == installed }?.second

    suspend fun check(installed: String, forceRefresh: Boolean = false): UpdateStatus {
        if (!forceRefresh) peekCached(installed)?.let { return it }
        val status = withContext(Dispatchers.IO) { fetch(installed) }
        if (status is UpdateStatus.UpToDate || status is UpdateStatus.UpdateAvailable) cache = installed to status
        return status
    }

    private fun fetch(installed: String): UpdateStatus = runCatching {
        val connection = (URL(GitHubUpdateMath.RELEASES_API_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "PhoneMaterialPlus/$installed")
        }
        try {
            when (val code = connection.responseCode) {
                in 200..299 -> {
                    val text = connection.inputStream.bufferedReader().use { it.readText() }
                    GitHubUpdateMath.statusFor(installed, parseReleases(text))
                }
                404 -> UpdateStatus.Error(GitHubUpdateMath.NO_RELEASES)
                403, 429 -> UpdateStatus.Error(GitHubUpdateMath.RATE_LIMITED)
                else -> UpdateStatus.Error("GitHub returned HTTP $code. Try opening Releases in your browser.")
            }
        } finally {
            connection.disconnect()
        }
    }.getOrElse { UpdateStatus.Error(GitHubUpdateMath.OFFLINE) }

    private fun parseReleases(json: String): List<GitHubRelease> {
        val array = JSONArray(json)
        return (0 until array.length()).mapNotNull { i -> array.optJSONObject(i)?.let(::parseRelease) }
    }

    private fun parseRelease(o: JSONObject): GitHubRelease? {
        val tag = o.optString("tag_name").takeIf { it.isNotBlank() } ?: return null
        val assets = o.optJSONArray("assets")?.let { list ->
            (0 until list.length()).mapNotNull { j ->
                list.optJSONObject(j)?.let { a ->
                    ReleaseAsset(a.optString("name"), a.optString("browser_download_url"), a.optLong("size"))
                }
            }
        }.orEmpty()
        val apk = GitHubUpdateMath.pickApk(assets)
        return GitHubRelease(
            tagName = tag,
            name = o.optString("name").ifBlank { tag },
            body = o.optString("body"),
            htmlUrl = o.optString("html_url").takeIf { it.startsWith("https://") } ?: GitHubUpdateMath.RELEASES_URL,
            publishedAt = o.optString("published_at").takeIf { it.isNotBlank() && it != "null" },
            isPrerelease = o.optBoolean("prerelease"),
            isDraft = o.optBoolean("draft"),
            apkUrl = apk?.downloadUrl,
            apkSize = apk?.size?.takeIf { it > 0 },
            apkAssetName = apk?.name,
        )
    }
}

/**
 * Process-wide coordinator for the proactive GitHub update check, Home/Settings dialog,
 * and in-app APK download/install lifecycle.
 */
object GitHubUpdateManager {
    private const val PREFS_NAME = "github_updater_prefs"
    private const val KEY_LAST_AUTO_CHECK_MS = "last_auto_check_ms"
    private const val KEY_SKIPPED_TAG = "skipped_tag"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(GitHubUpdateUiState())
    val state: StateFlow<GitHubUpdateUiState> = _state.asStateFlow()

    @Volatile
    private var sessionDismissedTag: String? = null
    private var checkJob: Job? = null
    private var downloadJob: Job? = null

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Runs at most once per [GitHubUpdateMath.AUTO_CHECK_INTERVAL_MS] (12 h) and pops the
     * update dialog if a newer release is available and has not been skipped or dismissed in this
     * session.
     */
    fun maybeAutoCheck(context: Context, installedVersion: String) {
        if (!InAppApkInstaller.isSupported) return

        val appContext = context.applicationContext
        val p = prefs(appContext)
        val skippedTag = p.getString(KEY_SKIPPED_TAG, null)

        // Reuse session cache immediately without hitting the network again.
        GitHubUpdateChecker.peekCached(installedVersion)?.let { cached ->
            _state.update { cur ->
                val showDialog = cached is UpdateStatus.UpdateAvailable &&
                    GitHubUpdateMath.shouldShowUpdateDialog(
                        availableTag = cached.release.tagName,
                        skippedTag = skippedTag,
                        sessionDismissedTag = sessionDismissedTag,
                    )
                cur.copy(
                    status = cached,
                    dialogRelease = if (showDialog) cached.release else cur.dialogRelease,
                )
            }
            return
        }

        val now = System.currentTimeMillis()
        val lastCheck = p.getLong(KEY_LAST_AUTO_CHECK_MS, 0L)
        if (!GitHubUpdateMath.shouldAutoCheck(lastCheck, now)) return
        if (checkJob?.isActive == true) return

        p.edit().putLong(KEY_LAST_AUTO_CHECK_MS, now).apply()
        checkJob = scope.launch {
            val result = GitHubUpdateChecker.check(
                installed = installedVersion,
                forceRefresh = false,
            )
            _state.update { cur ->
                val showDialog = result is UpdateStatus.UpdateAvailable &&
                    GitHubUpdateMath.shouldShowUpdateDialog(
                        availableTag = result.release.tagName,
                        skippedTag = p.getString(KEY_SKIPPED_TAG, null),
                        sessionDismissedTag = sessionDismissedTag,
                    )
                cur.copy(
                    status = result,
                    dialogRelease = if (showDialog) result.release else cur.dialogRelease,
                )
            }
        }
    }

    /**
     * Explicit check triggered from **Settings → About**. Always updates [state] and clears any
     * prior skipped-version suppression when [forceRefresh] is true.
     */
    fun checkNow(
        context: Context,
        installedVersion: String,
        forceRefresh: Boolean = true,
    ) {
        if (checkJob?.isActive == true && !forceRefresh) return

        val appContext = context.applicationContext
        if (forceRefresh) {
            prefs(appContext).edit()
                .putLong(KEY_LAST_AUTO_CHECK_MS, System.currentTimeMillis())
                .remove(KEY_SKIPPED_TAG)
                .apply()
            sessionDismissedTag = null
        }

        checkJob?.cancel()
        _state.update { it.copy(status = UpdateStatus.Checking) }
        checkJob = scope.launch {
            val result = GitHubUpdateChecker.check(
                installed = installedVersion,
                forceRefresh = forceRefresh,
            )
            _state.update { it.copy(status = result) }
        }
    }

    /**
     * Downloads the release APK in-app with live progress and hands it straight to Android's
     * package installer (or requests "Install unknown apps" permission first if needed).
     */
    fun startUpdate(context: Context, release: GitHubRelease) {
        if (!InAppApkInstaller.isSupported) return

        val appContext = context.applicationContext
        downloadJob?.cancel()
        _state.update {
            it.copy(
                installStage = InAppInstallStage.Downloading(
                    releaseTag = release.tagName,
                    downloadedBytes = 0L,
                    totalBytes = release.apkSize ?: -1L,
                ),
            )
        }

        downloadJob = scope.launch {
            try {
                val downloadResult = InAppApkInstaller.downloadApk(
                    context = appContext,
                    release = release,
                    onProgress = { downloaded, total ->
                        _state.update { cur ->
                            if (cur.installStage is InAppInstallStage.Downloading) {
                                cur.copy(
                                    installStage = InAppInstallStage.Downloading(
                                        releaseTag = release.tagName,
                                        downloadedBytes = downloaded,
                                        totalBytes = total,
                                    ),
                                )
                            } else {
                                cur
                            }
                        }
                    },
                )

                val apkFile = downloadResult.getOrElse { err ->
                    _state.update {
                        it.copy(
                            installStage = InAppInstallStage.Failed(
                                releaseTag = release.tagName,
                                message = err.message?.takeIf { m -> m.isNotBlank() }
                                    ?: "Couldn't download the update APK.",
                            ),
                        )
                    }
                    return@launch
                }

                launchInstallForFile(appContext, release, apkFile)
            } catch (_: CancellationException) {
                _state.update { it.copy(installStage = InAppInstallStage.Idle) }
            }
        }
    }

    /**
     * Automatically resumes installation when the user returns from Android's
     * "Install unknown apps" settings screen after granting permission.
     */
    fun retryInstallAfterPermission(context: Context) {
        if (!InAppApkInstaller.isSupported) return
        val stage = _state.value.installStage as? InAppInstallStage.NeedsInstallPermission ?: return
        val appContext = context.applicationContext
        if (!InAppApkInstaller.canInstallPackages(appContext)) return

        val apkFile = File(stage.apkFilePath)
        if (!apkFile.isFile || apkFile.length() <= 0L) {
            startUpdate(appContext, stage.release)
            return
        }

        downloadJob?.cancel()
        downloadJob = scope.launch {
            launchInstallForFile(appContext, stage.release, apkFile)
        }
    }

    private suspend fun launchInstallForFile(
        appContext: Context,
        release: GitHubRelease,
        apkFile: File,
    ) {
        if (!InAppApkInstaller.canInstallPackages(appContext)) {
            _state.update {
                it.copy(
                    installStage = InAppInstallStage.NeedsInstallPermission(
                        release = release,
                        apkFilePath = apkFile.absolutePath,
                    ),
                )
            }
            return
        }

        _state.update { it.copy(installStage = InAppInstallStage.Installing(release.tagName)) }
        when (val result = InAppApkInstaller.installApk(appContext, apkFile)) {
            InstallLaunchResult.Started -> Unit
            InstallLaunchResult.NeedsPermission -> {
                _state.update {
                    it.copy(
                        installStage = InAppInstallStage.NeedsInstallPermission(
                            release = release,
                            apkFilePath = apkFile.absolutePath,
                        ),
                    )
                }
            }
            is InstallLaunchResult.Error -> {
                _state.update {
                    it.copy(
                        installStage = InAppInstallStage.Failed(
                            releaseTag = release.tagName,
                            message = result.message,
                        ),
                    )
                }
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        _state.update { it.copy(installStage = InAppInstallStage.Idle) }
    }

    fun dismissDialogForSession() {
        val tag = _state.value.dialogRelease?.tagName
        if (!tag.isNullOrBlank()) {
            sessionDismissedTag = tag
        }
        _state.update { it.copy(dialogRelease = null) }
    }

    fun skipVersion(context: Context, tagName: String) {
        downloadJob?.cancel()
        downloadJob = null
        sessionDismissedTag = tagName
        prefs(context).edit().putString(KEY_SKIPPED_TAG, tagName).apply()
        _state.update {
            it.copy(
                dialogRelease = null,
                installStage = InAppInstallStage.Idle,
            )
        }
    }

    fun onInstallSucceeded() {
        _state.update {
            it.copy(
                dialogRelease = null,
                installStage = InAppInstallStage.Idle,
            )
        }
    }

    fun onInstallCancelled() {
        _state.update { it.copy(installStage = InAppInstallStage.Idle) }
    }

    fun onInstallFailed(message: String) {
        val tag = (_state.value.status as? UpdateStatus.UpdateAvailable)?.release?.tagName
            ?: _state.value.dialogRelease?.tagName
            ?: ""
        _state.update {
            it.copy(
                installStage = InAppInstallStage.Failed(
                    releaseTag = tag,
                    message = message,
                ),
            )
        }
    }
}
