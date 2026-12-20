package com.example.blocker

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Intent
import android.os.IBinder
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

class AppGuardService : Service() {
    companion object {
        @Volatile
        var isRunning: Boolean = false
    }

    private var watcher: ScheduledExecutorService? = null
    private var installReceiver: BroadcastReceiver? = null

    override fun onCreate() {
        super.onCreate()
        installReceiver = PackageInstallMonitor.register(this)
        try {
            SetupPrefs.syncNewInstalledApps(this)
        } catch (_: Exception) {
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(
            BlockerNotifications.APP_GUARD_NOTIFICATION_ID,
            BlockerNotifications.buildServiceNotification(
                this,
                getString(R.string.app_guard_notification_title),
                getString(R.string.app_guard_notification_text)
            )
        )
        if (BlockVpnService.isRunning || !AppRules.hasRestrictedApps(this) || !AppRules.hasUsageAccess(this)) {
            stopGuard()
            stopSelf()
            return START_NOT_STICKY
        }
        isRunning = true
        if (watcher == null) {
            val sched = Executors.newSingleThreadScheduledExecutor { runnable ->
                Thread(runnable, "blockerolli-app-guard").apply { isDaemon = true }
            }
            watcher = sched
            sched.scheduleWithFixedDelay({
                try {
                    if (BlockVpnService.isRunning || !AppRules.hasRestrictedApps(this) || !AppRules.hasUsageAccess(this)) {
                        stopSelf()
                    } else {
                        AppBlockerEngine.checkUsageStats(this)
                    }
                } catch (_: Exception) {
                }
            }, 1500L, 1500L, TimeUnit.MILLISECONDS)
        }
        return START_STICKY
    }

    private fun stopGuard() {
        isRunning = false
        watcher?.shutdownNow()
        watcher = null
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    override fun onDestroy() {
        PackageInstallMonitor.unregister(this, installReceiver)
        installReceiver = null
        stopGuard()
        super.onDestroy()
    }
}
