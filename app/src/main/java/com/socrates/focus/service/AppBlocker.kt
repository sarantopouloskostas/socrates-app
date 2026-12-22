package com.socrates.focus.service

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.socrates.focus.FocusBlockActivity
import com.socrates.focus.domain.BlockPolicy
import com.socrates.focus.domain.ForegroundEvent
import java.util.concurrent.ConcurrentHashMap

data class BlockerPermissions(
    val usageAccess: Boolean,
    val overlayAccess: Boolean
) {
    val allGranted: Boolean get() = usageAccess && overlayAccess
}

/**
 * Play Store compliant helper for checking Usage Access & Overlay permissions,
 * detecting the current foreground package, and launching the Socrates intervention shield.
 */
object AppBlocker {
    private val consciousPasses = ConcurrentHashMap<String, Long>()

    fun grantConsciousPass(packageName: String, nowMillis: Long = System.currentTimeMillis()) {
        if (packageName.isNotBlank()) {
            consciousPasses[packageName] = nowMillis + BlockPolicy.CONSCIOUS_PASS_MILLIS
        }
    }

    fun clearConsciousPasses() {
        consciousPasses.clear()
    }

    fun activePassesSnapshot(): Map<String, Long> = HashMap(consciousPasses)

    fun checkPermissions(context: Context): BlockerPermissions = BlockerPermissions(
        usageAccess = hasUsageStatsPermission(context),
        overlayAccess = hasOverlayPermission(context)
    )

    fun hasUsageStatsPermission(context: Context): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return if (mode == AppOpsManager.MODE_DEFAULT) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.PACKAGE_USAGE_STATS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            mode == AppOpsManager.MODE_ALLOWED
        }
    }

    fun hasOverlayPermission(context: Context): Boolean =
        Settings.canDrawOverlays(context)

    fun openUsageAccessSettings(context: Context) {
        val pkgUri = Uri.parse("package:${context.packageName}")
        val specific = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, pkgUri)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val fallback = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(specific) }
            .onFailure { runCatching { context.startActivity(fallback) } }
    }

    fun openOverlaySettings(context: Context) {
        val pkgUri = Uri.parse("package:${context.packageName}")
        val specific = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkgUri)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val fallback = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(specific) }
            .onFailure { runCatching { context.startActivity(fallback) } }
    }

    fun detectForegroundPackage(
        context: Context,
        sinceMillis: Long,
        nowMillis: Long,
        previousPackage: String?
    ): String? {
        if (!hasUsageStatsPermission(context)) return null
        val manager = context.getSystemService(UsageStatsManager::class.java) ?: return previousPackage
        val usageEvents = manager.queryEvents(sinceMillis, nowMillis) ?: return previousPackage
        val collected = ArrayList<ForegroundEvent>()
        val event = UsageEvents.Event()
        while (usageEvents.hasNextEvent()) {
            usageEvents.getNextEvent(event)
            val pkg = event.packageName ?: continue
            val isResumed = event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
            val isPaused = event.eventType == UsageEvents.Event.ACTIVITY_PAUSED
            if (isResumed || isPaused) {
                collected.add(ForegroundEvent(pkg, event.timeStamp, isResumed))
            }
        }
        return BlockPolicy.resolveForegroundPackage(collected, previousPackage)
    }

    fun launchIntervention(
        context: Context,
        blockedPackage: String,
        displaySeconds: Int,
        countUp: Boolean
    ) {
        val pm = context.packageManager
        val appLabel = runCatching {
            val info = pm.getApplicationInfo(blockedPackage, 0)
            pm.getApplicationLabel(info).toString()
        }.getOrDefault(blockedPackage)

        val intent = Intent(context, FocusBlockActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(FocusBlockActivity.EXTRA_BLOCKED_PACKAGE, blockedPackage)
            putExtra(FocusBlockActivity.EXTRA_APP_LABEL, appLabel)
            putExtra(FocusBlockActivity.EXTRA_DISPLAY_SECONDS, displaySeconds)
            putExtra(FocusBlockActivity.EXTRA_COUNT_UP, countUp)
        }
        runCatching { context.startActivity(intent) }
    }
}
