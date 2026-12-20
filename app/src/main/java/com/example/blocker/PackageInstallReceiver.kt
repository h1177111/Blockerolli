package com.example.blocker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build

class PackageInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_PACKAGE_ADDED) return
        if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return
        val pkg = intent.data?.schemeSpecificPart?.trim().orEmpty()
        if (pkg.isEmpty()) return

        BlockerLog.d("BlockerInstall") { "New package installed: $pkg (newAppMode=${SetupPrefs.getNewAppLockMode(context)})" }
        AppRules.invalidateSystemCaches()
        SetupPrefs.handleNewlyInstalledPackage(context, pkg)
        AppBlockerEngine.syncServices(context)
        if (BlockVpnService.isRunning && AppRules.isProtectedApp(context, pkg)) {
            BlockVpnService.reload(context)
        }
    }
}

object PackageInstallMonitor {
    fun register(context: Context): BroadcastReceiver? {
        val receiver = PackageInstallReceiver()
        val filter = IntentFilter(Intent.ACTION_PACKAGE_ADDED).apply {
            addDataScheme("package")
        }
        return try {
            if (Build.VERSION.SDK_INT >= 33) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                context.registerReceiver(receiver, filter)
            }
            receiver
        } catch (_: Exception) {
            null
        }
    }

    fun unregister(context: Context, receiver: BroadcastReceiver?) {
        if (receiver == null) return
        try {
            context.unregisterReceiver(receiver)
        } catch (_: Exception) {
        }
    }
}
