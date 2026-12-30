package com.rafyvitto.phoneplus.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * In-app APK downloader and installer for GitHub Releases.
 *
 * Streams release APKs into `cacheDir/updates/`, verifies the downloaded archive matches this
 * application's package name, and installs via Android's [PackageInstaller] session API (with
 * Android 12+ `USER_ACTION_NOT_REQUIRED` self-update support) and `FileProvider` fallback.
 */
object InAppApkInstaller {
    const val isSupported: Boolean = true
    private const val UPDATES_SUBDIR = "updates"
    private const val BUFFER_BYTES = 32 * 1024
    private const val PROGRESS_EMIT_STEP_BYTES = 64 * 1024L

    fun canInstallPackages(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()
    }

    fun createInstallPermissionIntent(context: Context): Intent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        return Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /**
     * Streams the release `.apk` into `cacheDir/updates/`, cleans up older cached APKs, verifies
     * that the archive's `packageName` matches this app, and returns the ready-to-install [File].
     */
    suspend fun downloadApk(
        context: Context,
        release: GitHubRelease,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        val downloadUrl = GitHubUpdateMath.sanitizeHttpsUrl(release.apkUrl)
            ?: return@withContext Result.failure(IllegalArgumentException("Release has no HTTPS APK asset."))

        val updatesDir = File(context.cacheDir, UPDATES_SUBDIR).apply { mkdirs() }
        val fileName = GitHubUpdateMath.sanitizeApkFileName(
            assetName = release.apkAssetName,
            tagName = release.tagName,
        )
        val targetFile = File(updatesDir, fileName)
        val partFile = File(updatesDir, "$fileName.part")

        // Remove stale APKs from previous update attempts so cache stays small.
        updatesDir.listFiles()?.forEach { existing ->
            if (existing.name != fileName && existing.name != partFile.name) {
                runCatching { existing.delete() }
            }
        }

        // Reuse an already-downloaded valid APK for this exact release if present.
        if (targetFile.isFile && targetFile.length() > 0L &&
            (release.apkSize == null || targetFile.length() == release.apkSize) &&
            isValidMatchingApk(context, targetFile)
        ) {
            onProgress(targetFile.length(), targetFile.length())
            return@withContext Result.success(targetFile)
        }

        var conn: HttpURLConnection? = null
        try {
            conn = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15_000
                readTimeout = 30_000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/vnd.android.package-archive, application/octet-stream")
                setRequestProperty("User-Agent", "PhoneMaterialPlus-Updater")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(IllegalStateException("GitHub returned HTTP $code while downloading APK."))
            }

            val totalBytes = conn.contentLengthLong.takeIf { it > 0L }
                ?: release.apkSize
                ?: -1L

            if (partFile.exists()) partFile.delete()
            var downloaded = 0L
            var lastReported = 0L
            onProgress(0L, totalBytes)

            conn.inputStream.use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(BUFFER_BYTES)
                    while (true) {
                        ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (downloaded - lastReported >= PROGRESS_EMIT_STEP_BYTES) {
                            lastReported = downloaded
                            onProgress(downloaded, totalBytes)
                        }
                    }
                    output.flush()
                }
            }
            onProgress(downloaded, if (totalBytes > 0L) totalBytes else downloaded)

            if (downloaded <= 0L) {
                partFile.delete()
                return@withContext Result.failure(IllegalStateException("Downloaded APK file was empty."))
            }

            if (targetFile.exists()) targetFile.delete()
            if (!partFile.renameTo(targetFile)) {
                partFile.copyTo(targetFile, overwrite = true)
                partFile.delete()
            }

            if (!isValidMatchingApk(context, targetFile)) {
                targetFile.delete()
                return@withContext Result.failure(
                    IllegalStateException("Downloaded file is not a valid update for this app."),
                )
            }

            Result.success(targetFile)
        } catch (ce: CancellationException) {
            runCatching { partFile.delete() }
            throw ce
        } catch (t: Throwable) {
            runCatching { partFile.delete() }
            Result.failure(t)
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Installs [apkFile] using Android's [PackageInstaller] session API (with Android 12+
     * `USER_ACTION_NOT_REQUIRED` self-update support), falling back to a `FileProvider` install
     * intent if the session cannot be opened.
     */
    suspend fun installApk(context: Context, apkFile: File): InstallLaunchResult = withContext(Dispatchers.IO) {
        if (!canInstallPackages(context)) {
            return@withContext InstallLaunchResult.NeedsPermission
        }
        if (!apkFile.isFile || apkFile.length() <= 0L) {
            return@withContext InstallLaunchResult.Error("Update file is missing. Please download again.")
        }

        val sessionResult = runCatching {
            val installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(context.packageName)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                }
            }
            val sessionId = installer.createSession(params)
            installer.openSession(sessionId).use { session ->
                session.openWrite("PhoneMaterialPlus-update.apk", 0L, apkFile.length()).use { out ->
                    FileInputStream(apkFile).use { input ->
                        input.copyTo(out, BUFFER_BYTES)
                    }
                    session.fsync(out)
                }
                val callbackIntent = Intent(context, GitHubInstallResultReceiver::class.java).apply {
                    action = GitHubInstallResultReceiver.ACTION_INSTALL_RESULT
                    `package` = context.packageName
                }
                val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                } else {
                    PendingIntent.FLAG_UPDATE_CURRENT
                }
                val statusSender = PendingIntent.getBroadcast(
                    context,
                    sessionId,
                    callbackIntent,
                    flags,
                ).intentSender
                session.commit(statusSender)
            }
            InstallLaunchResult.Started
        }

        if (sessionResult.isSuccess) {
            return@withContext InstallLaunchResult.Started
        }

        // Fallback: FileProvider ACTION_VIEW install sheet
        return@withContext runCatching {
            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.files",
                apkFile,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            InstallLaunchResult.Started
        }.getOrElse { fallbackErr ->
            InstallLaunchResult.Error(
                fallbackErr.message ?: sessionResult.exceptionOrNull()?.message
                    ?: "Couldn't launch Android package installer.",
            )
        }
    }

    private fun isValidMatchingApk(context: Context, apkFile: File): Boolean = runCatching {
        val pm = context.packageManager
        val archiveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(apkFile.absolutePath, 0)
        }
        archiveInfo != null && archiveInfo.packageName == context.packageName
    }.getOrDefault(false)
}

/**
 * Receives [PackageInstaller] session commit results for the in-app updater and forwards
 * user-confirmation prompts or errors back to [GitHubUpdateManager].
 */
class GitHubInstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                if (confirmIntent != null) {
                    runCatching {
                        context.startActivity(
                            confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }.onFailure { err ->
                        GitHubUpdateManager.onInstallFailed(
                            err.message ?: "Couldn't open installer confirmation.",
                        )
                    }
                } else {
                    GitHubUpdateManager.onInstallFailed("Installer confirmation dialog was unavailable.")
                }
            }
            PackageInstaller.STATUS_SUCCESS -> {
                GitHubUpdateManager.onInstallSucceeded()
            }
            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                GitHubUpdateManager.onInstallCancelled()
            }
            else -> {
                GitHubUpdateManager.onInstallFailed(
                    message?.takeIf { it.isNotBlank() } ?: "Installation failed (code $status).",
                )
            }
        }
    }

    companion object {
        const val ACTION_INSTALL_RESULT = "com.rafyvitto.phoneplus.ACTION_GITHUB_INSTALL_RESULT"
    }
}
