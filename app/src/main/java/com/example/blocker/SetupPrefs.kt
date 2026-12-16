package com.example.blocker

import android.content.Context

object SetupPrefs {
    private const val PREFS = "blocker_prefs"
    private const val KEY_SETUP_DONE = "setup_complete"
    private const val KEY_CATEGORIES = "passage_categories"
    private const val KEY_GAME_ENABLED = "block_game_enabled"

    val allCategories = listOf(
        "quran" to "Quran",
        "torah" to "Torah",
        "bible" to "Bible",
        "quotes" to "Inspirational quotes",
        "stories" to "Short stories"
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
}
