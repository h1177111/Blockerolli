package com.example.blocker

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Telephony
import android.telecom.TelecomManager
import org.json.JSONObject

object AppRules {
    private const val PREFS = "blocker_prefs"
    private const val KEY_MODES = "app_modes"
    private const val KEY_TEMP_PASS = "app_temp_pass"
    private const val KEY_PROTECTION_ENABLED = "protection_enabled"

    const val DELAY_SECONDS = 15
    private const val TEMP_ALLOW_MILLIS = 10 * 60 * 1000L

    private val lock = Any()

    private data class TargetSpec(
        val packageName: String,
        val label: String,
        val domains: Set<String>
    )

    private val targets = listOf(
        TargetSpec(
            "com.zhiliaoapp.musically",
            "TikTok",
            setOf("tiktok.com", "tiktokv.com", "tiktokcdn.com", "musical.ly")
        ),
        TargetSpec(
            "com.ss.android.ugc.trill",
            "TikTok (Global)",
            setOf("tiktok.com", "tiktokv.com", "tiktokcdn.com", "musical.ly")
        ),
        TargetSpec(
            "com.discord",
            "Discord",
            setOf("discord.com", "discordapp.com", "discord.gg", "discordapp.net")
        ),
        TargetSpec(
            "com.snapchat.android",
            "Snapchat",
            setOf("snapchat.com", "sc-cdn.net", "snap-dev.net")
        ),
        TargetSpec(
            "com.twitter.android",
            "X (Twitter)",
            setOf("x.com", "twitter.com", "twimg.com", "t.co")
        )
    )

    fun systemProtectedPackages(context: Context): Set<String> {
        val pkgs = mutableSetOf<String>()
        pkgs.add(context.packageName.trim().lowercase())
        try {
            context.getSystemService(TelecomManager::class.java)
                ?.defaultDialerPackage
                ?.trim()
                ?.lowercase()
                ?.takeIf { it.isNotEmpty() }
                ?.let { pkgs.add(it) }
        } catch (_: Exception) {
        }
        try {
            Telephony.Sms.getDefaultSmsPackage(context)
                ?.trim()
                ?.lowercase()
                ?.takeIf { it.isNotEmpty() }
                ?.let { pkgs.add(it) }
        } catch (_: Exception) {
        }
        return pkgs
    }

    fun isProtectedApp(context: Context, packageName: String): Boolean =
        ProtectionPolicy.isProtectedPackage(
            packageName = packageName,
            ownPackageName = context.packageName,
            extraProtectedPackages = systemProtectedPackages(context)
        )

    fun isProtectedDomain(host: String): Boolean =
        ProtectionPolicy.isProtectedDomain(host)

    fun isProtectionEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_PROTECTION_ENABLED, false)

    fun setProtectionEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_PROTECTION_ENABLED, enabled)
            .apply()
    }

    fun getRawStoredMode(context: Context, packageName: String): AppMode? {
        synchronized(lock) {
            val map = loadJson(context, KEY_MODES)
            val raw = map.optString(packageName, "")
            if (raw.isEmpty()) return null
            return try {
                AppMode.valueOf(raw)
            } catch (_: Exception) {
                null
            }
        }
    }

    fun getMode(context: Context, packageName: String): AppMode {
        val protected = isProtectedApp(context, packageName)
        if (protected) return AppMode.ALLOW
        val stored = getRawStoredMode(context, packageName) ?: AppMode.ALLOW
        return BypassGuardPolicy.effectiveAppMode(
            baseMode = stored,
            isProtected = false,
            isKnownVpn = BypassGuardPolicy.isKnownVpnPackage(packageName),
            guardVpnApps = SetupPrefs.isGuardVpnAppsEnabled(context),
            isBedtimeActive = SetupPrefs.isBedtimeActiveNow(context)
        )
    }

    fun setMode(context: Context, packageName: String, mode: AppMode) {
        if (isProtectedApp(context, packageName)) return
        synchronized(lock) {
            val map = loadJson(context, KEY_MODES)
            if (mode == AppMode.ALLOW) {
                map.remove(packageName)
            } else {
                map.put(packageName, mode.name)
            }
            saveJson(context, KEY_MODES, map)
            if (mode != AppMode.DELAY) {
                val passMap = loadJson(context, KEY_TEMP_PASS)
                if (passMap.has(packageName)) {
                    passMap.remove(packageName)
                    saveJson(context, KEY_TEMP_PASS, passMap)
                }
            }
        }
    }

    fun grantTempAllow(context: Context, packageName: String, now: Long = System.currentTimeMillis()) {
        synchronized(lock) {
            val map = loadJson(context, KEY_TEMP_PASS)
            map.put(packageName, now + TEMP_ALLOW_MILLIS)
            saveJson(context, KEY_TEMP_PASS, map)
        }
    }

    fun hasTempAllow(context: Context, packageName: String, now: Long = System.currentTimeMillis()): Boolean {
        synchronized(lock) {
            val map = loadJson(context, KEY_TEMP_PASS)
            val until = map.optLong(packageName, 0L)
            return until > now
        }
    }

    fun hasRestrictedApps(context: Context): Boolean {
        synchronized(lock) {
            val map = loadJson(context, KEY_MODES)
            val keys = map.keys()
            while (keys.hasNext()) {
                val pkg = keys.next()
                if (!isProtectedApp(context, pkg)) {
                    val mode = map.optString(pkg, AppMode.ALLOW.name)
                    if (mode == AppMode.BLOCK.name || mode == AppMode.DELAY.name) {
                        return true
                    }
                }
            }
        }
        if (SetupPrefs.isGuardVpnAppsEnabled(context)) {
            val pm = context.packageManager
            for (vpnPkg in BypassGuardPolicy.knownVpnPackages) {
                try {
                    pm.getPackageInfo(vpnPkg, 0)
                    return true
                } catch (_: Exception) {
                }
            }
        }
        return false
    }

    fun disallowedPackages(context: Context): Set<String> =
        ProtectionPolicy.protectedPackages + systemProtectedPackages(context)

    fun blockedDomains(context: Context): Set<String> {
        val domains = mutableSetOf<String>()
        val bedtimeActive = SetupPrefs.isBedtimeActiveNow(context)
        for (spec in targets) {
            val mode = getMode(context, spec.packageName)
            val tempAllowed = !bedtimeActive && mode == AppMode.DELAY && hasTempAllow(context, spec.packageName)
            if (mode == AppMode.BLOCK || (mode == AppMode.DELAY && !tempAllowed)) {
                domains.addAll(spec.domains)
            }
        }
        if (SetupPrefs.isBlockWebProxiesEnabled(context)) {
            domains.addAll(BypassGuardPolicy.knownProxyDomains)
        }
        return domains
    }

    fun getManagedApps(context: Context): List<ManagedApp> {
        val pm = context.packageManager
        val launchIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        val resolved = pm.queryIntentActivities(launchIntent, 0)
        val installedMap = LinkedHashMap<String, String>()
        for (info in resolved) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (isProtectedApp(context, pkg)) continue
            if (!installedMap.containsKey(pkg)) {
                installedMap[pkg] = info.loadLabel(pm).toString()
            }
        }

        val list = mutableListOf<ManagedApp>()
        val seen = mutableSetOf<String>()

        for (spec in targets) {
            if (spec.packageName == "com.ss.android.ugc.trill" && !installedMap.containsKey(spec.packageName)) {
                continue
            }
            val isInstalled = installedMap.containsKey(spec.packageName)
            list.add(
                ManagedApp(
                    packageName = spec.packageName,
                    label = spec.label,
                    mode = getMode(context, spec.packageName),
                    installed = isInstalled
                )
            )
            seen.add(spec.packageName)
        }

        val others = installedMap.entries
            .filter { !seen.contains(it.key) }
            .sortedBy { it.value.lowercase() }
            .map { (pkg, label) ->
                ManagedApp(
                    packageName = pkg,
                    label = label,
                    mode = getMode(context, pkg),
                    installed = true
                )
            }
        list.addAll(others)
        return list
    }

    fun labelForPackage(context: Context, packageName: String): String {
        val target = targets.firstOrNull { it.packageName == packageName }
        if (target != null) return target.label
        return try {
            val pm = context.packageManager
            @Suppress("DEPRECATION")
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            packageName
        }
    }

    fun hasUsageAccess(context: Context): Boolean {
        val ops = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun loadJson(context: Context, key: String): JSONObject {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(key, null) ?: return JSONObject()
        return try {
            JSONObject(raw)
        } catch (_: Exception) {
            JSONObject()
        }
    }

    private fun saveJson(context: Context, key: String, obj: JSONObject) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(key, obj.toString())
            .apply()
    }
}
