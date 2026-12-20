package com.example.blocker

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

object AppBlockerEngine {
    private const val TAG = "BlockerAppGuard"
    private val lock = Any()

    private var activeForegroundPackage: String? = null
    private var lastEventQueryAt: Long = 0L
    private var tempAllowActiveFor: String? = null
    private var lastHandledPackage: String = ""
    private var lastHandledAt: Long = 0L
    private var suppressedPackage: String = ""
    private var suppressedUntil: Long = 0L

    fun suppressPackageBriefly(pkg: String, durationMillis: Long) {
        if (pkg.isEmpty()) return
        synchronized(lock) {
            suppressedPackage = pkg
            suppressedUntil = System.currentTimeMillis() + durationMillis.coerceAtLeast(0L)
        }
    }

    fun isMonitoringActive(context: Context): Boolean =
        BlockVpnService.isRunning ||
            AppGuardService.isRunning ||
            SetupPrefs.isAccessibilityServiceEnabled(context)

    fun syncServices(context: Context) {
        val restricted = AppRules.hasRestrictedApps(context)
        if (!restricted || BlockVpnService.isRunning) {
            if (AppGuardService.isRunning) {
                context.stopService(Intent(context, AppGuardService::class.java))
            }
            return
        }
        if (AppRules.hasUsageAccess(context) && !AppGuardService.isRunning) {
            try {
                BlockerNotifications.startForegroundServiceCompat(
                    context,
                    Intent(context, AppGuardService::class.java)
                )
                BlockerLog.d(TAG) { "Started AppGuardService (VPN inactive, restricted apps active)" }
            } catch (e: Exception) {
                BlockerLog.w(TAG, "Unable to start AppGuardService", e)
            }
        }
    }

    fun checkUsageStats(context: Context) {
        val pm = context.getSystemService(PowerManager::class.java)
        if (pm != null && !pm.isInteractive) return
        val now = System.currentTimeMillis()
        if (!AppRules.hasRestrictedApps(context) || !AppRules.hasUsageAccess(context)) return
        val usm = context.getSystemService(UsageStatsManager::class.java) ?: return
        val pkgToCheck: String? = synchronized(lock) {
            val queryStart = if (lastEventQueryAt == 0L) now - 15 * 60_000L else lastEventQueryAt
            val events = usm.queryEvents(queryStart, now)
            val event = UsageEvents.Event()
            val resumedType = if (Build.VERSION.SDK_INT >= 29) {
                UsageEvents.Event.ACTIVITY_RESUMED
            } else {
                @Suppress("DEPRECATION")
                UsageEvents.Event.MOVE_TO_FOREGROUND
            }
            val pausedType = if (Build.VERSION.SDK_INT >= 29) {
                UsageEvents.Event.ACTIVITY_PAUSED
            } else {
                @Suppress("DEPRECATION")
                UsageEvents.Event.MOVE_TO_BACKGROUND
            }
            var newestEventTs = 0L
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                if (event.timeStamp > newestEventTs) {
                    newestEventTs = event.timeStamp
                }
                when (event.eventType) {
                    resumedType -> activeForegroundPackage = event.packageName
                    pausedType -> {
                        if (activeForegroundPackage == event.packageName) {
                            activeForegroundPackage = null
                        }
                    }
                }
            }
            if (newestEventTs > 0L) {
                lastEventQueryAt = newestEventTs + 1L
            }
            activeForegroundPackage
        }
        val pkg = pkgToCheck ?: return
        evaluateForegroundPackage(context, pkg, now)
    }

    fun onAccessibilityPackage(context: Context, pkg: String) {
        if (pkg.isEmpty() || !AppRules.hasRestrictedApps(context)) return
        synchronized(lock) {
            activeForegroundPackage = pkg
        }
        evaluateForegroundPackage(context, pkg, System.currentTimeMillis())
    }

    private fun evaluateForegroundPackage(context: Context, pkg: String, now: Long) {
        if (pkg == context.packageName || AppRules.isProtectedApp(context, pkg)) return
        val mode = AppRules.getMode(context, pkg)
        if (mode == AppMode.ALLOW) return

        val shouldLaunch = synchronized(lock) {
            if (pkg == suppressedPackage && now < suppressedUntil) {
                return@synchronized false
            }
            if (mode == AppMode.DELAY && AppRules.hasTempAllow(context, pkg, now)) {
                tempAllowActiveFor = pkg
                if (lastHandledPackage == pkg) {
                    lastHandledPackage = ""
                    lastHandledAt = 0L
                }
                return@synchronized false
            }
            val justExpired = (tempAllowActiveFor == pkg)
            tempAllowActiveFor = null
            if (!justExpired && pkg == lastHandledPackage && now - lastHandledAt < 3500L) {
                return@synchronized false
            }
            lastHandledPackage = pkg
            lastHandledAt = now
            true
        }
        if (!shouldLaunch) return

        val bedtimeActive = SetupPrefs.isBedtimeActiveNow(context)
        val tempBlockRem = AppRules.getEffectiveTempBlockRemainingMillis(context, pkg, now)
        BlockerLog.d(TAG) { "Enforcing mode=$mode bedtime=$bedtimeActive tempBlockRem=$tempBlockRem on package=$pkg" }
        if (!Settings.canDrawOverlays(context)) {
            BlockerLog.w(TAG, "Overlay permission missing; skipping background BlockActivity launch")
            return
        }
        val intent = Intent(context, BlockActivity::class.java).apply {
            putExtra(BlockActivity.EXTRA_PACKAGE, pkg)
            putExtra(BlockActivity.EXTRA_DELAY_MODE, mode == AppMode.DELAY)
            putExtra(BlockActivity.EXTRA_BEDTIME, bedtimeActive)
            putExtra(BlockActivity.EXTRA_TEMP_BLOCK_REMAINING_MS, tempBlockRem)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
        }
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            BlockerLog.w(TAG, "Unable to launch BlockActivity from background; grant overlay permission", e)
        }
    }
}
