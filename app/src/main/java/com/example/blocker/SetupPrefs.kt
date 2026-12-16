package com.example.blocker

import android.content.Context

object SetupPrefs {
    private const val PREFS = "blocker_prefs"
    private const val KEY_SETUP_DONE = "setup_complete"
    private const val KEY_CATEGORIES = "passage_categories"
    private const val KEY_LANGUAGES = "passage_languages"
    private const val KEY_QURAN_ARABIC_DEFAULT = "quran_arabic_default"
    private const val KEY_GAME_ENABLED = "block_game_enabled"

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

    fun labelForTopic(topic: String): String =
        allCategories.firstOrNull { it.first == topic }?.second ?: topic

    fun labelForLanguage(code: String): String =
        allLanguages.firstOrNull { it.first == code }?.second ?: code

    fun isRtlLanguage(code: String): Boolean = code == "ar" || code == "ur"
}
