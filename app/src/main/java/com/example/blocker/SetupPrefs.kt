package com.example.blocker

import android.content.Context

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

    fun labelForLanguage(code: String): String =
        allLanguages.firstOrNull { it.first == code }?.second ?: code

    fun isRtlLanguage(code: String): Boolean = code == "ar" || code == "ur"
}
