package com.example.blocker

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Telephony
import android.telecom.TelecomManager
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicLong

object AppRules {
    private const val PREFS = "blocker_prefs"
    private const val KEY_MODES = "app_modes"
    private const val KEY_TEMP_PASS = "app_temp_pass"
    private const val KEY_TEMP_BLOCK = "app_temp_block"
    private const val KEY_FOCUS_TEMP_BLOCK_UNTIL = "focus_temp_block_until"
    private const val KEY_PROTECTION_ENABLED = "protection_enabled"

    const val DELAY_SECONDS = 15
    private const val TEMP_ALLOW_MILLIS = 10 * 60 * 1000L
    private const val SYSTEM_CACHE_TTL_MS = 30_000L

    private val lock = Any()
    private val versionCounter = AtomicLong(1L)

    val rulesVersion: Long
        get() = versionCounter.get()

    private var modesCache: HashMap<String, AppMode>? = null
    private var tempPassCache: HashMap<String, Long>? = null
    private var tempBlockCache: HashMap<String, Long>? = null

    @Volatile
    private var cachedSystemProtected: Set<String>? = null
    @Volatile
    private var cachedSystemProtectedAt: Long = 0L

    @Volatile
    private var cachedHasInstalledVpn: Boolean? = null
    @Volatile
    private var cachedHasInstalledVpnAt: Long = 0L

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

    fun invalidateSystemCaches() {
        cachedSystemProtected = null
        cachedSystemProtectedAt = 0L
        cachedHasInstalledVpn = null
        cachedHasInstalledVpnAt = 0L
        versionCounter.incrementAndGet()
    }

    fun systemProtectedPackages(context: Context): Set<String> {
        val now = System.currentTimeMillis()
        val cached = cachedSystemProtected
        if (cached != null && now - cachedSystemProtectedAt < SYSTEM_CACHE_TTL_MS) {
            return cached
        }
        val pkgs = HashSet<String>(4)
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
        cachedSystemProtected = pkgs
        cachedSystemProtectedAt = now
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

    private fun ensureModesLocked(context: Context): HashMap<String, AppMode> {
        modesCache?.let { return it }
        val parsed = HashMap<String, AppMode>()
        val obj = loadJson(context, KEY_MODES)
        val keys = obj.keys()
        while (keys.hasNext()) {
            val pkg = keys.next()
            val raw = obj.optString(pkg, "")
            if (raw.isNotEmpty()) {
                try {
                    parsed[pkg] = AppMode.valueOf(raw)
                } catch (_: Exception) {
                }
            }
        }
        modesCache = parsed
        return parsed
    }

    private fun ensureTempPassLocked(context: Context): HashMap<String, Long> {
        tempPassCache?.let { return it }
        val parsed = HashMap<String, Long>()
        val obj = loadJson(context, KEY_TEMP_PASS)
        val keys = obj.keys()
        while (keys.hasNext()) {
            val pkg = keys.next()
            val until = obj.optLong(pkg, 0L)
            if (until > 0L) parsed[pkg] = until
        }
        tempPassCache = parsed
        return parsed
    }

    private fun ensureTempBlockLocked(context: Context): HashMap<String, Long> {
        tempBlockCache?.let { return it }
        val parsed = HashMap<String, Long>()
        val obj = loadJson(context, KEY_TEMP_BLOCK)
        val keys = obj.keys()
        while (keys.hasNext()) {
            val pkg = keys.next()
            val until = obj.optLong(pkg, 0L)
            if (until > 0L) parsed[pkg] = until
        }
        tempBlockCache = parsed
        return parsed
    }

    private fun persistModesLocked(context: Context, map: Map<String, AppMode>) {
        val obj = JSONObject()
        for ((k, v) in map) obj.put(k, v.name)
        saveJson(context, KEY_MODES, obj)
    }

    private fun persistLongMapLocked(context: Context, key: String, map: Map<String, Long>) {
        val obj = JSONObject()
        for ((k, v) in map) obj.put(k, v)
        saveJson(context, key, obj)
    }

    fun getRawStoredMode(context: Context, packageName: String): AppMode? {
        synchronized(lock) {
            return ensureModesLocked(context)[packageName]
        }
    }

    fun getMode(context: Context, packageName: String, now: Long = System.currentTimeMillis()): AppMode {
        val protected = isProtectedApp(context, packageName)
        if (protected) return AppMode.ALLOW
        val stored = getRawStoredMode(context, packageName) ?: AppMode.ALLOW
        return BypassGuardPolicy.effectiveAppMode(
            baseMode = stored,
            isProtected = false,
            isKnownVpn = BypassGuardPolicy.isKnownVpnPackage(packageName),
            guardVpnApps = SetupPrefs.isGuardVpnAppsEnabled(context),
            isBedtimeActive = SetupPrefs.isBedtimeActiveNow(context),
            isTempBlocked = isTempBlocked(context, packageName, now),
            isFocusTempBlockActive = isFocusTempBlockActive(context, now)
        )
    }

    fun setMode(context: Context, packageName: String, mode: AppMode) {
        if (isProtectedApp(context, packageName)) return
        synchronized(lock) {
            val modes = ensureModesLocked(context)
            if (mode == AppMode.ALLOW) {
                modes.remove(packageName)
            } else {
                modes[packageName] = mode
            }
            persistModesLocked(context, modes)
            if (mode != AppMode.DELAY) {
                val passMap = ensureTempPassLocked(context)
                if (passMap.remove(packageName) != null) {
                    persistLongMapLocked(context, KEY_TEMP_PASS, passMap)
                }
            }
            versionCounter.incrementAndGet()
        }
    }

    fun setTempBlock(
        context: Context,
        packageName: String,
        minutes: Int,
        now: Long = System.currentTimeMillis()
    ) {
        if (isProtectedApp(context, packageName)) return
        val expiry = TempBlockPolicy.computeExpiryMillis(now, minutes)
        synchronized(lock) {
            val blocks = ensureTempBlockLocked(context)
            blocks[packageName] = expiry
            persistLongMapLocked(context, KEY_TEMP_BLOCK, blocks)
            val passMap = ensureTempPassLocked(context)
            if (passMap.remove(packageName) != null) {
                persistLongMapLocked(context, KEY_TEMP_PASS, passMap)
            }
            versionCounter.incrementAndGet()
        }
    }

    fun clearTempBlock(context: Context, packageName: String) {
        synchronized(lock) {
            val blocks = ensureTempBlockLocked(context)
            if (blocks.remove(packageName) != null) {
                persistLongMapLocked(context, KEY_TEMP_BLOCK, blocks)
                versionCounter.incrementAndGet()
            }
        }
    }

    fun getTempBlockRemainingMillis(
        context: Context,
        packageName: String,
        now: Long = System.currentTimeMillis()
    ): Long {
        synchronized(lock) {
            val blocks = ensureTempBlockLocked(context)
            val until = blocks[packageName] ?: return 0L
            if (until <= now) {
                blocks.remove(packageName)
                persistLongMapLocked(context, KEY_TEMP_BLOCK, blocks)
                versionCounter.incrementAndGet()
                return 0L
            }
            return TempBlockPolicy.remainingMillis(until, now)
        }
    }

    fun isTempBlocked(
        context: Context,
        packageName: String,
        now: Long = System.currentTimeMillis()
    ): Boolean = getTempBlockRemainingMillis(context, packageName, now) > 0L

    fun getActiveTempBlockedCount(
        context: Context,
        now: Long = System.currentTimeMillis()
    ): Int {
        synchronized(lock) {
            val blocks = ensureTempBlockLocked(context)
            if (blocks.isEmpty()) return 0
            var count = 0
            var dirty = false
            val it = blocks.entries.iterator()
            while (it.hasNext()) {
                val (pkg, until) = it.next()
                if (until > now && !isProtectedApp(context, pkg)) {
                    count++
                } else {
                    it.remove()
                    dirty = true
                }
            }
            if (dirty) {
                persistLongMapLocked(context, KEY_TEMP_BLOCK, blocks)
                versionCounter.incrementAndGet()
            }
            return count
        }
    }

    fun setFocusTempBlock(
        context: Context,
        minutes: Int,
        now: Long = System.currentTimeMillis()
    ) {
        val expiry = TempBlockPolicy.computeExpiryMillis(now, minutes)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_FOCUS_TEMP_BLOCK_UNTIL, expiry)
            .apply()
        versionCounter.incrementAndGet()
    }

    fun clearFocusTempBlock(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_FOCUS_TEMP_BLOCK_UNTIL)
            .apply()
        versionCounter.incrementAndGet()
    }

    fun getFocusTempBlockRemainingMillis(
        context: Context,
        now: Long = System.currentTimeMillis()
    ): Long {
        val until = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_FOCUS_TEMP_BLOCK_UNTIL, 0L)
        return TempBlockPolicy.remainingMillis(until, now)
    }

    fun isFocusTempBlockActive(
        context: Context,
        now: Long = System.currentTimeMillis()
    ): Boolean = getFocusTempBlockRemainingMillis(context, now) > 0L

    fun getEffectiveTempBlockRemainingMillis(
        context: Context,
        packageName: String,
        now: Long = System.currentTimeMillis()
    ): Long {
        val direct = getTempBlockRemainingMillis(context, packageName, now)
        if (direct > 0L) return direct
        val focusRem = getFocusTempBlockRemainingMillis(context, now)
        if (focusRem <= 0L) return 0L
        val stored = getRawStoredMode(context, packageName) ?: AppMode.ALLOW
        val baseEffective = BypassGuardPolicy.effectiveAppMode(
            baseMode = stored,
            isProtected = isProtectedApp(context, packageName),
            isKnownVpn = BypassGuardPolicy.isKnownVpnPackage(packageName),
            guardVpnApps = SetupPrefs.isGuardVpnAppsEnabled(context),
            isBedtimeActive = false
        )
        return if (baseEffective == AppMode.DELAY) focusRem else 0L
    }

    fun grantTempAllow(context: Context, packageName: String, now: Long = System.currentTimeMillis()) {
        synchronized(lock) {
            val passMap = ensureTempPassLocked(context)
            passMap[packageName] = now + TEMP_ALLOW_MILLIS
            persistLongMapLocked(context, KEY_TEMP_PASS, passMap)
            versionCounter.incrementAndGet()
        }
    }

    fun revokeTempAllow(context: Context, packageName: String) {
        if (packageName.isEmpty()) return
        synchronized(lock) {
            val passMap = ensureTempPassLocked(context)
            if (passMap.remove(packageName) != null) {
                persistLongMapLocked(context, KEY_TEMP_PASS, passMap)
                versionCounter.incrementAndGet()
            }
        }
    }

    fun hasTempAllow(context: Context, packageName: String, now: Long = System.currentTimeMillis()): Boolean {
        synchronized(lock) {
            val passMap = ensureTempPassLocked(context)
            val until = passMap[packageName] ?: return false
            if (until <= now) {
                passMap.remove(packageName)
                persistLongMapLocked(context, KEY_TEMP_PASS, passMap)
                versionCounter.incrementAndGet()
                return false
            }
            return true
        }
    }

    private fun hasAnyInstalledKnownVpn(context: Context, now: Long): Boolean {
        val cached = cachedHasInstalledVpn
        if (cached != null && now - cachedHasInstalledVpnAt < SYSTEM_CACHE_TTL_MS) {
            return cached
        }
        val pm = context.packageManager
        var found = false
        for (vpnPkg in BypassGuardPolicy.knownVpnPackages) {
            try {
                pm.getPackageInfo(vpnPkg, 0)
                found = true
                break
            } catch (_: Exception) {
            }
        }
        cachedHasInstalledVpn = found
        cachedHasInstalledVpnAt = now
        return found
    }

    fun hasRestrictedApps(context: Context): Boolean {
        val now = System.currentTimeMillis()
        if (getActiveTempBlockedCount(context, now) > 0) return true
        synchronized(lock) {
            val modes = ensureModesLocked(context)
            for ((pkg, mode) in modes) {
                if ((mode == AppMode.BLOCK || mode == AppMode.DELAY) && !isProtectedApp(context, pkg)) {
                    return true
                }
            }
        }
        if (SetupPrefs.isGuardVpnAppsEnabled(context) && hasAnyInstalledKnownVpn(context, now)) {
            return true
        }
        return false
    }

    fun disallowedPackages(context: Context): Set<String> =
        ProtectionPolicy.protectedPackages + systemProtectedPackages(context)

    fun blockedDomains(context: Context): Set<String> {
        val domains = HashSet<String>()
        val now = System.currentTimeMillis()
        val bedtimeActive = SetupPrefs.isBedtimeActiveNow(context)
        val focusActive = isFocusTempBlockActive(context, now)
        for (spec in targets) {
            val mode = getMode(context, spec.packageName, now)
            val tempBlocked = isTempBlocked(context, spec.packageName, now)
            val tempAllowed = !bedtimeActive && !focusActive && !tempBlocked &&
                mode == AppMode.DELAY && hasTempAllow(context, spec.packageName, now)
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
