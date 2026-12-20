package com.example.blocker

import android.content.Context
import android.content.Intent
import java.util.Calendar

object SetupPrefs {
    private const val PREFS = "blocker_prefs"
    private const val KEY_SETUP_DONE = "setup_complete"
    private const val KEY_CATEGORIES = "passage_categories"
    private const val KEY_LANGUAGES = "passage_languages"
    private const val KEY_QURAN_ARABIC_DEFAULT = "quran_arabic_default"
    private const val KEY_GAME_ENABLED = "block_game_enabled"
    private const val KEY_SAFESEARCH = "force_safesearch"
    private const val KEY_SCREEN_SHIELD = "screen_shield_enabled"
    private const val KEY_PERSONAL_KEYWORDS = "personal_keywords"
    private const val KEY_GUARD_VPN_APPS = "guard_vpn_apps"
    private const val KEY_BLOCK_WEB_PROXIES = "block_web_proxies"
    private const val KEY_SETTINGS_GUARD = "settings_guard_enabled"
    private const val KEY_SETTINGS_PAUSE_UNTIL = "settings_guard_pause_until"
    private const val KEY_NEW_APP_MODE = "new_app_lock_mode"
    private const val KEY_KNOWN_PACKAGES = "known_packages"
    private const val KEY_KNOWN_APPS_INIT = "known_packages_init"
    private const val KEY_BEDTIME_ENABLED = "bedtime_enabled"
    private const val KEY_BEDTIME_START = "bedtime_start_min"
    private const val KEY_BEDTIME_END = "bedtime_end_min"
    private const val KEY_DEVICE_ADMIN_ACTIVATE_UNTIL = "device_admin_activate_until"
    private const val KEY_VISUAL_NUDITY_SHIELD = "visual_nudity_shield_enabled"
    private const val KEY_VISUAL_NUDITY_SENSITIVITY = "visual_nudity_sensitivity"

    private const val SETTINGS_PAUSE_MILLIS = 5 * 60_000L
    private const val DEVICE_ADMIN_ACTIVATE_GRACE_MILLIS = 90_000L
    private val installLock = Any()

    val allCategories = listOf(
        "quran" to "Quran",
        "torah" to "Torah",
        "bible" to "Bible",
        "quotes" to "Inspirational quotes",
        "stories" to "Short stories"
    )

    val allLanguages = listOf(
        "en" to "English",
        "ar" to "العربية · Arabic",
        "ru" to "Русский · Russian",
        "es" to "Español · Spanish",
        "ur" to "اردو · Urdu",
        "id" to "Bahasa Indonesia",
        "ms" to "Bahasa Melayu",
        "tl" to "Tagalog"
    )

    fun isSetupComplete(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_SETUP_DONE, false)

    fun setSetupComplete(context: Context, done: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SETUP_DONE, done)
            .apply()
    }

    fun getSelectedCategories(context: Context): Set<String> {
        val saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY_CATEGORIES, null)
        return if (saved.isNullOrEmpty()) {
            allCategories.map { it.first }.toSet()
        } else {
            saved.toSet()
        }
    }

    fun setSelectedCategories(context: Context, categories: Set<String>) {
        if (categories.isEmpty()) return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_CATEGORIES, HashSet(categories))
            .apply()
    }

    fun getSelectedLanguages(context: Context): Set<String> {
        val saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY_LANGUAGES, null)
        return if (saved.isNullOrEmpty()) {
            setOf("en")
        } else {
            saved.toSet()
        }
    }

    fun setSelectedLanguages(context: Context, languages: Set<String>) {
        if (languages.isEmpty()) return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_LANGUAGES, HashSet(languages))
            .apply()
    }

    fun isQuranArabicDefault(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_QURAN_ARABIC_DEFAULT, true)

    fun setQuranArabicDefault(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_QURAN_ARABIC_DEFAULT, enabled)
            .apply()
    }

    fun isGameEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_GAME_ENABLED, true)

    fun setGameEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_GAME_ENABLED, enabled)
            .apply()
    }

    fun isSafeSearchEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_SAFESEARCH, true)

    fun setSafeSearchEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SAFESEARCH, enabled)
            .apply()
    }

    fun isScreenShieldEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_SCREEN_SHIELD, true)

    fun setScreenShieldEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SCREEN_SHIELD, enabled)
            .apply()
    }

    fun isVisualNudityShieldEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_VISUAL_NUDITY_SHIELD, true)

    fun setVisualNudityShieldEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_VISUAL_NUDITY_SHIELD, enabled)
            .apply()
    }

    fun getVisualNuditySensitivity(context: Context): VisualNuditySensitivity {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_VISUAL_NUDITY_SENSITIVITY, VisualNuditySensitivity.MEDIUM.name)
        return VisualNuditySensitivity.fromName(raw)
    }

    fun setVisualNuditySensitivity(context: Context, sensitivity: VisualNuditySensitivity) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_VISUAL_NUDITY_SENSITIVITY, sensitivity.name)
            .apply()
    }

    fun getPersonalKeywords(context: Context): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY_PERSONAL_KEYWORDS, emptySet())
            ?.toSet() ?: emptySet()

    fun addPersonalKeyword(context: Context, raw: String): Boolean {
        val kw = raw.trim().lowercase()
        if (kw.length < 3) return false
        val updated = getPersonalKeywords(context).toMutableSet()
        updated.add(kw)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_PERSONAL_KEYWORDS, HashSet(updated))
            .apply()
        return true
    }

    fun clearPersonalKeywords(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_PERSONAL_KEYWORDS)
            .apply()
    }

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        val enabled = android.provider.Settings.Secure.getString(
            context.contentResolver,
            android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val target = "${context.packageName}/${BlockerAccessibilityService::class.java.name}"
        val shortTarget = "${context.packageName}/.BlockerAccessibilityService"
        return enabled.split(':').any {
            it.equals(target, ignoreCase = true) || it.equals(shortTarget, ignoreCase = true)
        }
    }

    fun labelForTopic(topic: String): String =
        allCategories.firstOrNull { it.first == topic }?.second ?: topic

    fun isRtlLanguage(code: String): Boolean = code == "ar" || code == "ur"

    fun isGuardVpnAppsEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_GUARD_VPN_APPS, true)

    fun setGuardVpnAppsEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_GUARD_VPN_APPS, enabled)
            .apply()
    }

    fun isBlockWebProxiesEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_BLOCK_WEB_PROXIES, true)

    fun setBlockWebProxiesEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_BLOCK_WEB_PROXIES, enabled)
            .apply()
    }

    fun isSettingsGuardEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_SETTINGS_GUARD, true)

    fun setSettingsGuardEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SETTINGS_GUARD, enabled)
            .apply()
    }

    fun getSettingsMaintenanceRemainingMillis(
        context: Context,
        now: Long = System.currentTimeMillis()
    ): Long {
        val until = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_SETTINGS_PAUSE_UNTIL, 0L)
        return (until - now).coerceAtLeast(0L)
    }

    fun isSettingsMaintenancePauseActive(
        context: Context,
        now: Long = System.currentTimeMillis()
    ): Boolean = getSettingsMaintenanceRemainingMillis(context, now) > 0L

    fun grantSettingsMaintenancePause(
        context: Context,
        now: Long = System.currentTimeMillis()
    ) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_SETTINGS_PAUSE_UNTIL, now + SETTINGS_PAUSE_MILLIS)
            .apply()
    }

    fun clearSettingsMaintenancePause(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_SETTINGS_PAUSE_UNTIL)
            .apply()
    }

    fun markDeviceAdminActivationPending(
        context: Context,
        now: Long = System.currentTimeMillis()
    ) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_DEVICE_ADMIN_ACTIVATE_UNTIL, now + DEVICE_ADMIN_ACTIVATE_GRACE_MILLIS)
            .apply()
    }

    fun isDeviceAdminActivationPending(
        context: Context,
        now: Long = System.currentTimeMillis()
    ): Boolean {
        val until = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_DEVICE_ADMIN_ACTIVATE_UNTIL, 0L)
        return until > now
    }

    fun getNewAppLockMode(context: Context): AppMode {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_NEW_APP_MODE, AppMode.DELAY.name) ?: AppMode.DELAY.name
        return try {
            AppMode.valueOf(raw)
        } catch (_: Exception) {
            AppMode.DELAY
        }
    }

    fun setNewAppLockMode(context: Context, mode: AppMode) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_NEW_APP_MODE, mode.name)
            .apply()
    }

    fun isBedtimeEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_BEDTIME_ENABLED, false)

    fun setBedtimeEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_BEDTIME_ENABLED, enabled)
            .apply()
    }

    fun getBedtimeStartMinute(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_BEDTIME_START, 22 * 60)

    fun getBedtimeEndMinute(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_BEDTIME_END, 7 * 60)

    fun setBedtimeWindow(context: Context, startMinuteOfDay: Int, endMinuteOfDay: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_BEDTIME_START, ((startMinuteOfDay % 1440) + 1440) % 1440)
            .putInt(KEY_BEDTIME_END, ((endMinuteOfDay % 1440) + 1440) % 1440)
            .apply()
    }

    fun isBedtimeActiveNow(context: Context, now: Calendar = Calendar.getInstance()): Boolean {
        val currentMinute = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        return BedtimePolicy.isWithinBedtime(
            enabled = isBedtimeEnabled(context),
            startMinuteOfDay = getBedtimeStartMinute(context),
            endMinuteOfDay = getBedtimeEndMinute(context),
            currentMinuteOfDay = currentMinute
        )
    }

    fun syncNewInstalledApps(context: Context): List<String> {
        synchronized(installLock) {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val pm = context.packageManager
            val launchIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            @Suppress("DEPRECATION")
            val resolved = pm.queryIntentActivities(launchIntent, 0)
            val currentPkgs = resolved.mapNotNull { it.activityInfo?.packageName?.trim()?.lowercase() }
                .filter { it.isNotEmpty() }
                .toSet()

            if (!prefs.getBoolean(KEY_KNOWN_APPS_INIT, false)) {
                prefs.edit()
                    .putStringSet(KEY_KNOWN_PACKAGES, HashSet(currentPkgs))
                    .putBoolean(KEY_KNOWN_APPS_INIT, true)
                    .apply()
                return emptyList()
            }

            val known = prefs.getStringSet(KEY_KNOWN_PACKAGES, emptySet())?.toMutableSet() ?: mutableSetOf()
            val added = currentPkgs.filter { it !in known }
            if (added.isNotEmpty()) {
                known.addAll(currentPkgs)
                prefs.edit().putStringSet(KEY_KNOWN_PACKAGES, HashSet(known)).apply()
                val lockMode = getNewAppLockMode(context)
                for (pkg in added) {
                    applyNewAppPolicyIfNeeded(context, pkg, lockMode)
                }
            }
            return added
        }
    }

    fun handleNewlyInstalledPackage(context: Context, rawPkg: String) {
        val pkg = rawPkg.trim().lowercase()
        if (pkg.isEmpty()) return
        synchronized(installLock) {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            if (!prefs.getBoolean(KEY_KNOWN_APPS_INIT, false)) {
                syncNewInstalledApps(context)
            }
            val known = prefs.getStringSet(KEY_KNOWN_PACKAGES, emptySet())?.toMutableSet() ?: mutableSetOf()
            val isNew = pkg !in known
            if (isNew) {
                known.add(pkg)
                prefs.edit().putStringSet(KEY_KNOWN_PACKAGES, HashSet(known)).apply()
                applyNewAppPolicyIfNeeded(context, pkg, getNewAppLockMode(context))
            }
        }
    }

    private fun applyNewAppPolicyIfNeeded(context: Context, pkg: String, lockMode: AppMode) {
        if (AppRules.isProtectedApp(context, pkg)) return
        if (AppRules.getRawStoredMode(context, pkg) != null) return
        if (lockMode != AppMode.ALLOW) {
            AppRules.setMode(context, pkg, lockMode)
        }
    }
}
