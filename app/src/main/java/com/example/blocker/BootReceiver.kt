package com.example.blocker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.util.Log

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != "android.intent.action.QUICKBOOT_POWERON"
        ) {
            return
        }
        if (!AppRules.isProtectionEnabled(context)) return
        if (VpnService.prepare(context) != null) return

        try {
            context.startService(Intent(context, BlockVpnService::class.java))
        } catch (e: Exception) {
            Log.w("BlockerBoot", "Unable to restart VPN protection after boot", e)
        }
    }
}
