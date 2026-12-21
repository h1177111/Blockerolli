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
            "com.google.android.youtube",
            "YouTube",
            AppFamilyPolicy.domainsFor(AppFamily.YOUTUBE)
        ),
        TargetSpec(
            "com.instagram.android",
            "Instagram",
            AppFamilyPolicy.domainsFor(AppFamily.INSTAGRAM)
        ),
        TargetSpec(
            "com.reddit.frontpage",
            "Reddit",
            AppFamilyPolicy.domainsFor(AppFamily.REDDIT)
        ),
        TargetSpec(
            "com.zhiliaoapp.musically",
            "TikTok",
            AppFamilyPolicy.domainsFor(AppFamily.TIKTOK)
        ),
        TargetSpec(
            "com.ss.android.ugc.trill",
            "TikTok (Global)",
            AppFamilyPolicy.domainsFor(AppFamily.TIKTOK)
        ),
        TargetSpec(
            "com.discord",
            "Discord",
            AppFamilyPolicy.domainsFor(AppFamily.DISCORD)
        ),
        TargetSpec(
            "com.snapchat.android",
            "Snapchat",
            AppFamilyPolicy.domainsFor(AppFamily.SNAPCHAT)
        ),
        TargetSpec(
            "com.twitter.android",
            "X (Twitter)",
            AppFamilyPolicy.domainsFor(AppFamily.TWITTER)
        )
    )

    private fun normPkg(packageName: String): String = packageName.trim().lowercase()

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
            val rawKey = keys.next()
            val pkg = normPkg(rawKey)
            val raw = obj.optString(rawKey, "")
            if (pkg.isNotEmpty() && raw.isNotEmpty()) {
                try {
                    val mode = AppMode.valueOf(raw)
                    val prev = parsed[pkg]
                    if (prev == null || mode.strictness > prev.strictness) {
                        parsed[pkg] = mode
                    }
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
            val rawKey = keys.next()
            val pkg = normPkg(rawKey)
            val until = obj.optLong(rawKey, 0L)
            if (pkg.isNotEmpty() && until > 0L) {
                val prev = parsed[pkg] ?: 0L
                if (until > prev) parsed[pkg] = until
            }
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
            val rawKey = keys.next()
            val pkg = normPkg(rawKey)
            val until = obj.optLong(rawKey, 0L)
            if (pkg.isNotEmpty() && until > 0L) {
                val prev = parsed[pkg] ?: 0L
                if (until > prev) parsed[pkg] = until
            }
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
        val pkg = normPkg(packageName)
        if (pkg.isEmpty()) return null
        val family = AppFamilyPolicy.familyOf(pkg)
        synchronized(lock) {
            val modes = ensureModesLocked(context)
            var best = modes[pkg]
            if (family != null) {
                for ((otherPkg, otherMode) in modes) {
                    if (otherPkg != pkg && AppFamilyPolicy.familyOf(otherPkg) == family) {
                        if (best == null || otherMode.strictness > best.strictness) {
                            best = otherMode
                        }
                    }
                }
            }
            return best
        }
    }

    fun getMode(context: Context, packageName: String, now: Long = System.currentTimeMillis()): AppMode {
        val pkg = normPkg(packageName)
        if (pkg.isEmpty()) return AppMode.ALLOW
        val isProtected = isProtectedApp(context, pkg)
        if (isProtected) return AppMode.ALLOW
        val stored = getRawStoredMode(context, pkg) ?: AppMode.ALLOW
        return BypassGuardPolicy.effectiveAppMode(
            baseMode = stored,
            isProtected = false,
            isKnownVpn = BypassGuardPolicy.isKnownVpnPackage(pkg),
            guardVpnApps = SetupPrefs.isGuardVpnAppsEnabled(context),
            isBedtimeActive = SetupPrefs.isBedtimeActiveNow(context),
            isTempBlocked = isTempBlocked(context, pkg, now),
            isFocusTempBlockActive = isFocusTempBlockActive(context, now)
        )
    }

    fun setMode(context: Context, packageName: String, mode: AppMode) {
        val pkg = normPkg(packageName)
        if (pkg.isEmpty() || isProtectedApp(context, pkg)) return
        val family = AppFamilyPolicy.familyOf(pkg)
        synchronized(lock) {
            val modes = ensureModesLocked(context)
            if (mode == AppMode.ALLOW) {
                modes.remove(pkg)
                if (family != null) {
                    val it = modes.keys.iterator()
                    while (it.hasNext()) {
                        if (AppFamilyPolicy.familyOf(it.next()) == family) it.remove()
                    }
                }
            } else {
                modes[pkg] = mode
                if (family != null) {
                    for (otherPkg in modes.keys.toList()) {
                        if (otherPkg != pkg && AppFamilyPolicy.familyOf(otherPkg) == family) {
                            modes[otherPkg] = mode
                        }
                    }
                }
            }
            persistModesLocked(context, modes)
            if (mode != AppMode.DELAY) {
                val passMap = ensureTempPassLocked(context)
                var passDirty = passMap.remove(pkg) != null
                if (family != null) {
                    val it = passMap.keys.iterator()
                    while (it.hasNext()) {
                        if (AppFamilyPolicy.familyOf(it.next()) == family) {
                            it.remove()
                            passDirty = true
                        }
                    }
                }
                if (passDirty) {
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
        val pkg = normPkg(packageName)
        if (pkg.isEmpty() || isProtectedApp(context, pkg)) return
        val family = AppFamilyPolicy.familyOf(pkg)
        val expiry = TempBlockPolicy.computeExpiryMillis(now, minutes)
        synchronized(lock) {
            val blocks = ensureTempBlockLocked(context)
            blocks[pkg] = expiry
            persistLongMapLocked(context, KEY_TEMP_BLOCK, blocks)
            val passMap = ensureTempPassLocked(context)
            var passDirty = passMap.remove(pkg) != null
            if (family != null) {
                val it = passMap.keys.iterator()
                while (it.hasNext()) {
                    if (AppFamilyPolicy.familyOf(it.next()) == family) {
                        it.remove()
                        passDirty = true
                    }
                }
            }
            if (passDirty) {
                persistLongMapLocked(context, KEY_TEMP_PASS, passMap)
            }
            versionCounter.incrementAndGet()
        }
    }

    fun clearTempBlock(context: Context, packageName: String) {
        val pkg = normPkg(packageName)
        if (pkg.isEmpty()) return
        val family = AppFamilyPolicy.familyOf(pkg)
        synchronized(lock) {
            val blocks = ensureTempBlockLocked(context)
            var dirty = blocks.remove(pkg) != null
            if (family != null) {
                val it = blocks.keys.iterator()
                while (it.hasNext()) {
                    if (AppFamilyPolicy.familyOf(it.next()) == family) {
                        it.remove()
                        dirty = true
                    }
                }
            }
            if (dirty) {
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
        val pkg = normPkg(packageName)
        if (pkg.isEmpty()) return 0L
        val family = AppFamilyPolicy.familyOf(pkg)
        synchronized(lock) {
            val blocks = ensureTempBlockLocked(context)
            var maxRem = 0L
            var dirty = false
            val it = blocks.entries.iterator()
            while (it.hasNext()) {
                val (entryPkg, until) = it.next()
                val matches = entryPkg == pkg || (family != null && AppFamilyPolicy.familyOf(entryPkg) == family)
                if (!matches) continue
                if (until <= now) {
                    it.remove()
                    dirty = true
                } else {
                    val rem = TempBlockPolicy.remainingMillis(until, now)
                    if (rem > maxRem) maxRem = rem
                }
            }
            if (dirty) {
                persistLongMapLocked(context, KEY_TEMP_BLOCK, blocks)
                versionCounter.incrementAndGet()
            }
            return maxRem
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
        val pkg = normPkg(packageName)
        if (pkg.isEmpty()) return
        synchronized(lock) {
            val passMap = ensureTempPassLocked(context)
            passMap[pkg] = now + TEMP_ALLOW_MILLIS
            persistLongMapLocked(context, KEY_TEMP_PASS, passMap)
            versionCounter.incrementAndGet()
        }
    }

    fun revokeTempAllow(context: Context, packageName: String) {
        val pkg = normPkg(packageName)
        if (pkg.isEmpty()) return
        val family = AppFamilyPolicy.familyOf(pkg)
        synchronized(lock) {
            val passMap = ensureTempPassLocked(context)
            var dirty = passMap.remove(pkg) != null
            if (family != null) {
                val it = passMap.keys.iterator()
                while (it.hasNext()) {
                    if (AppFamilyPolicy.familyOf(it.next()) == family) {
                        it.remove()
                        dirty = true
                    }
                }
            }
            if (dirty) {
                persistLongMapLocked(context, KEY_TEMP_PASS, passMap)
                versionCounter.incrementAndGet()
            }
        }
    }

    fun hasTempAllow(context: Context, packageName: String, now: Long = System.currentTimeMillis()): Boolean {
        val pkg = normPkg(packageName)
        if (pkg.isEmpty()) return false
        val family = AppFamilyPolicy.familyOf(pkg)
        synchronized(lock) {
            val passMap = ensureTempPassLocked(context)
            var active = false
            var dirty = false
            val it = passMap.entries.iterator()
            while (it.hasNext()) {
                val (entryPkg, until) = it.next()
                val matches = entryPkg == pkg || (family != null && AppFamilyPolicy.familyOf(entryPkg) == family)
                if (!matches) continue
                if (until <= now) {
                    it.remove()
                    dirty = true
                } else {
                    active = true
                }
            }
            if (dirty) {
                persistLongMapLocked(context, KEY_TEMP_PASS, passMap)
                versionCounter.incrementAndGet()
            }
            return active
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

        val candidatePackages = HashSet<String>()
        for (spec in targets) candidatePackages.add(spec.packageName)
        synchronized(lock) {
            candidatePackages.addAll(ensureModesLocked(context).keys)
            candidatePackages.addAll(ensureTempBlockLocked(context).keys)
        }

        for (pkg in candidatePackages) {
            val pkgDomains = AppFamilyPolicy.domainsForPackage(pkg)
            if (pkgDomains.isEmpty()) continue
            val mode = getMode(context, pkg, now)
            val tempBlocked = isTempBlocked(context, pkg, now)
            val tempAllowed = !bedtimeActive && !focusActive && !tempBlocked &&
                mode == AppMode.DELAY && hasTempAllow(context, pkg, now)
            if (mode == AppMode.BLOCK || (mode == AppMode.DELAY && !tempAllowed)) {
                domains.addAll(pkgDomains)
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
            val isInstalled = installedMap.containsKey(spec.packageName)
            if (!isInstalled && spec.packageName in setOf(
                    "com.ss.android.ugc.trill",
                    "com.google.android.youtube",
                    "com.instagram.android",
                    "com.reddit.frontpage"
                )
            ) {
                // Only pin YouTube/Instagram/Reddit/TikTok-Global to top if that stock package is installed
                // (Morphe/ReVanced patched packages appear directly from installedMap with their real package ID).
                continue
            }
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
