package com.example.blocker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class PackageInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_PACKAGE_ADDED) return
        if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return
        val pkg = intent.data?.schemeSpecificPart?.trim().orEmpty()
        if (pkg.isEmpty()) return

        BlockerLog.d("BlockerInstall") { "New package installed: $pkg (newAppMode=${SetupPrefs.getNewAppLockMode(context)})" }
        SetupPrefs.handleNewlyInstalledPackage(context, pkg)
        AppBlockerEngine.syncServices(context)
        if (BlockVpnService.isRunning) {
            BlockVpnService.reload(context)
        }
    }
}
