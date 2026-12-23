package com.rafyvitto.phoneplus.telecom

import android.app.AppOpsManager
import android.app.KeyguardManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.PowerManager
import android.os.Process
import android.provider.Settings

/**
 * Decides how a ringing call is presented:
 * - **Full screen** when the phone is on the home screen (launcher in front), locked or the screen is off.
 * - **Heads-up pop-up** (CallStyle notification) while you're using any other app.
 *
 * Android doesn't tell apps what's on screen, so spotting the home screen needs "Usage access"
 * (PACKAGE_USAGE_STATS, granted by the user in system settings). Without it, unlocked calls use
 * the heads-up pop-up.
 */
object IncomingCallPolicy {

    /** Packages that host a HOME activity but aren't a real home screen. */
    private val NOT_A_LAUNCHER = setOf("android", "com.android.settings")

    /** How far back to look for the latest "app came to the front" event. */
    private const val LOOKBACK_MS = 6L * 60 * 60 * 1000

    fun shouldShowFullScreen(context: Context): Boolean =
        decide(
            screenOn = context.getSystemService(PowerManager::class.java)?.isInteractive ?: true,
            locked = context.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked ?: false,
            foreground = if (hasUsageAccess(context)) foregroundPackage(context) else null,
            launchers = launcherPackages(context),
        )

    /** Pure decision so it can be unit tested. [foreground] is null when it can't be determined. */
    fun decide(screenOn: Boolean, locked: Boolean, foreground: String?, launchers: Set<String>): Boolean =
        !screenOn || locked || (foreground != null && foreground in launchers)

    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java) ?: return false
        @Suppress("DEPRECATION")
        val mode = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return if (mode == AppOpsManager.MODE_DEFAULT) {
            context.checkSelfPermission(android.Manifest.permission.PACKAGE_USAGE_STATS) == PackageManager.PERMISSION_GRANTED
        } else {
            mode == AppOpsManager.MODE_ALLOWED
        }
    }

    /** Opens the system "Usage access" screen (directly on our app where the OS supports it). */
    fun usageAccessIntent(context: Context): Intent =
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            .setData(android.net.Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun usageAccessFallbackIntent(): Intent =
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** The package of the most recently resumed activity, or null if unknown. */
    @android.annotation.SuppressLint("MissingPermission") // only called after hasUsageAccess()
    private fun foregroundPackage(context: Context): String? = runCatching {
        val usm = context.getSystemService(UsageStatsManager::class.java) ?: return null
        val now = System.currentTimeMillis()
        val events = usm.queryEvents(now - LOOKBACK_MS, now)
        val event = UsageEvents.Event()
        var latest: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) latest = event.packageName
        }
        latest
    }.getOrNull()

    private fun launcherPackages(context: Context): Set<String> {
        val pm = context.packageManager
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val default = pm.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
        if (default != null && default !in NOT_A_LAUNCHER) return setOf(default)
        // No default launcher chosen yet: treat every installed home app as "the home screen".
        return pm.queryIntentActivities(home, 0)
            .mapNotNull { it.activityInfo?.packageName }
            .filterNot { it in NOT_A_LAUNCHER }
            .toSet()
    }
}
