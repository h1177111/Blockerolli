package com.example.blocker

import android.content.Context
import org.json.JSONArray

data class Passage(
    val text: String,
    val source: String,
    val language: String = "en",
    val topic: String = "bible"
) {
    fun format(): String = "$text\n\n$source"
}

object Passages {
    private val fallback = Passage(
        text = "Keep thy heart with all diligence; for out of it are the issues of life.",
        source = "Proverbs 4:23 (KJV)",
        language = "en",
        topic = "bible"
    )

    fun load(context: Context): List<Passage> {
        return try {
            val raw = context.assets.open("passages.json").bufferedReader().use { it.readText() }
            val arr = JSONArray(raw)
            val list = ArrayList<Passage>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val text = obj.optString("text").trim()
                val source = obj.optString("source").trim()
                if (text.isNotEmpty() && source.isNotEmpty()) {
                    list.add(
                        Passage(
                            text = text,
                            source = source,
                            language = obj.optString("language", "en"),
                            topic = obj.optString("topic", "bible")
                        )
                    )
                }
            }
            if (list.isEmpty()) listOf(fallback) else list
        } catch (_: Exception) {
            listOf(fallback)
        }
    }

    fun random(context: Context): Passage {
        val all = load(context)
        val selected = SetupPrefs.getSelectedCategories(context)
        val filtered = all.filter { it.topic in selected }
        return (if (filtered.isNotEmpty()) filtered else all).random()
    }

    fun randomStory(context: Context): Passage {
        val all = load(context)
        val stories = all.filter { it.topic == "stories" }
        return (if (stories.isNotEmpty()) stories else all).random()
    }

    fun randomPassageOnly(context: Context): Passage {
        val all = load(context)
        val selected = SetupPrefs.getSelectedCategories(context).filter { it != "stories" }.toSet()
        val filtered = if (selected.isNotEmpty()) {
            all.filter { it.topic in selected }
        } else {
            all.filter { it.topic != "stories" }
        }
        return (if (filtered.isNotEmpty()) filtered else all).random()
    }
}
