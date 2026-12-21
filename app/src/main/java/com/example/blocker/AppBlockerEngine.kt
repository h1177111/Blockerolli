package com.example.blocker

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

object AppBlockerEngine {
    enum class EnforcementOutcome {
        NONE,
        BLOCKED,
        DELAYED
    }

    private const val TAG = "BlockerAppGuard"
    private val lock = Any()

    private var activeForegroundPackage: String? = null
    private var lastEventQueryAt: Long = 0L
    private var tempAllowActiveFor: String? = null
    private var lastUsageHandledPackage: String = ""
    private var lastUsageHandledAt: Long = 0L
    private var lastAccHandledPackage: String = ""
    private var lastAccHandledAt: Long = 0L
    private var suppressedPackage: String = ""
    private var suppressedUntil: Long = 0L

    fun suppressPackageBriefly(pkg: String, durationMillis: Long) {
        val norm = pkg.trim().lowercase()
        if (norm.isEmpty()) return
        synchronized(lock) {
            suppressedPackage = norm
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
            var resumedInBatch: String? = null
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                if (event.timeStamp > newestEventTs) {
                    newestEventTs = event.timeStamp
                }
                val evPkg = event.packageName?.trim()?.lowercase().orEmpty()
                if (evPkg.isEmpty()) continue
                when (event.eventType) {
                    resumedType -> {
                        activeForegroundPackage = evPkg
                        resumedInBatch = evPkg
                    }
                    pausedType -> {
                        if (activeForegroundPackage == evPkg && resumedInBatch != evPkg) {
                            activeForegroundPackage = null
                        }
                    }
                }
            }
            if (newestEventTs > 0L) {
                lastEventQueryAt = newestEventTs + 1L
            }
            if (activeForegroundPackage == null) {
                try {
                    val recent = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 60_000L, now)
                    val top = recent
                        ?.filter { it.lastTimeUsed >= now - 8_000L && !it.packageName.isNullOrBlank() }
                        ?.maxByOrNull { it.lastTimeUsed }
                    if (top != null) {
                        activeForegroundPackage = top.packageName.trim().lowercase()
                    }
                } catch (_: Exception) {
                }
            }
            activeForegroundPackage
        }
        val pkg = pkgToCheck ?: return
        evaluateForegroundPackage(context, pkg, now, fromAccessibility = false)
    }

    fun onAccessibilityPackage(
        context: Context,
        rawPkg: String,
        onForceHome: (() -> Unit)? = null,
        onFallbackOverlay: ((String, Boolean) -> Unit)? = null
    ): EnforcementOutcome {
        val pkg = rawPkg.trim().lowercase()
        if (pkg.isEmpty() || !AppRules.hasRestrictedApps(context)) return EnforcementOutcome.NONE
        synchronized(lock) {
            activeForegroundPackage = pkg
        }
        return evaluateForegroundPackage(
            context = context,
            pkg = pkg,
            now = System.currentTimeMillis(),
            fromAccessibility = true,
            onForceHome = onForceHome,
            onFallbackOverlay = onFallbackOverlay
        )
    }

    private fun evaluateForegroundPackage(
        context: Context,
        pkg: String,
        now: Long,
        fromAccessibility: Boolean,
        onForceHome: (() -> Unit)? = null,
        onFallbackOverlay: ((String, Boolean) -> Unit)? = null
    ): EnforcementOutcome {
        val ownPkg = context.packageName.trim().lowercase()
        if (pkg == ownPkg || AppRules.isProtectedApp(context, pkg)) return EnforcementOutcome.NONE
        val mode = AppRules.getMode(context, pkg, now)
        if (mode == AppMode.ALLOW) return EnforcementOutcome.NONE

        val shouldLaunch = synchronized(lock) {
            if (pkg == suppressedPackage && now < suppressedUntil) {
                return@synchronized false
            }
            if (mode == AppMode.DELAY && AppRules.hasTempAllow(context, pkg, now)) {
                tempAllowActiveFor = pkg
                if (lastUsageHandledPackage == pkg) {
                    lastUsageHandledPackage = ""
                    lastUsageHandledAt = 0L
                }
                if (lastAccHandledPackage == pkg) {
                    lastAccHandledPackage = ""
                    lastAccHandledAt = 0L
                }
                return@synchronized false
            }
            val justExpired = (tempAllowActiveFor == pkg)
            tempAllowActiveFor = null

            val cooldownMs = if (BlockActivity.isVisible) 2500L else 1100L
            if (fromAccessibility) {
                if (!justExpired && pkg == lastAccHandledPackage && now - lastAccHandledAt < cooldownMs) {
                    return@synchronized false
                }
                lastAccHandledPackage = pkg
                lastAccHandledAt = now
            } else {
                if (!justExpired && pkg == lastUsageHandledPackage && now - lastUsageHandledAt < 2500L) {
                    return@synchronized false
                }
                lastUsageHandledPackage = pkg
                lastUsageHandledAt = now
            }
            true
        }
        if (!shouldLaunch) {
            return if (mode == AppMode.BLOCK) EnforcementOutcome.BLOCKED else EnforcementOutcome.DELAYED
        }

        val bedtimeActive = SetupPrefs.isBedtimeActiveNow(context)
        val tempBlockRem = AppRules.getEffectiveTempBlockRemainingMillis(context, pkg, now)
        BlockerLog.d(TAG) { "Enforcing mode=$mode fromAcc=$fromAccessibility bedtime=$bedtimeActive tempBlockRem=$tempBlockRem on package=$pkg" }

        // For strict BLOCK via AccessibilityService, immediately kick the blocked app to Home first
        // so strict OEM background-activity restrictions (e.g., OnePlus OxygenOS) can never let it stay open.
        if (fromAccessibility && mode == AppMode.BLOCK) {
            onForceHome?.invoke()
        }

        if (!fromAccessibility && !Settings.canDrawOverlays(context)) {
            BlockerLog.w(TAG, "Overlay permission missing; skipping background BlockActivity launch from non-accessibility context")
            return if (mode == AppMode.BLOCK) EnforcementOutcome.BLOCKED else EnforcementOutcome.DELAYED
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
            BlockerLog.w(TAG, "Unable to launch BlockActivity; invoking fallback", e)
            if (fromAccessibility) {
                onForceHome?.invoke()
                onFallbackOverlay?.invoke(AppRules.labelForPackage(context, pkg), mode == AppMode.BLOCK)
            }
        }
        return if (mode == AppMode.BLOCK) EnforcementOutcome.BLOCKED else EnforcementOutcome.DELAYED
    }
}
