package com.rafyvitto.phoneplus.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** A published GitHub release of PhoneMaterial+. */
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
)

/** A downloadable file attached to a release. */
data class ReleaseAsset(val name: String, val downloadUrl: String, val size: Long)

sealed interface UpdateStatus {
    data object Idle : UpdateStatus
    data object Checking : UpdateStatus
    data class UpToDate(val latest: GitHubRelease) : UpdateStatus
    data class UpdateAvailable(val release: GitHubRelease) : UpdateStatus
    data class Error(val message: String) : UpdateStatus
}

/**
 * Pure update logic (ported from MotoFoldCher's `GitHubReleaseUpdateMath`), JVM unit-testable.
 *
 * Differences from MotoFoldCher: PhoneMaterial+ only ships pre-releases while it's in alpha, so it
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
        if (it >= 1_000_000) String.format(java.util.Locale.US, "%.1f MB", it / 1_000_000.0) else "${it / 1000} KB"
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
        )
    }
}
