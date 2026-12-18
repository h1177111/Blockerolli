package com.example.blocker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            action != "android.intent.action.QUICKBOOT_POWERON" &&
            action != "com.htc.intent.action.QUICKBOOT_POWERON"
        ) {
            return
        }
        BlockerLog.d("BlockerBoot") { "Received action=$action protectionEnabled=${AppRules.isProtectionEnabled(context)}" }

        if (AppRules.isProtectionEnabled(context) && VpnService.prepare(context) == null) {
            try {
                BlockVpnService.start(context)
                BlockerLog.d("BlockerBoot") { "Restarted BlockVpnService" }
                return
            } catch (e: Exception) {
                BlockerLog.w("BlockerBoot", "Unable to restart VPN protection after boot", e)
            }
        }

        if (AppRules.hasRestrictedApps(context) && AppRules.hasUsageAccess(context)) {
            try {
                AppBlockerEngine.syncServices(context)
                BlockerLog.d("BlockerBoot") { "Synced AppGuardService after boot" }
            } catch (e: Exception) {
                BlockerLog.w("BlockerBoot", "Unable to restart app guard after boot", e)
            }
        }
    }
}
