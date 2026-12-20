package com.example.blocker

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object Passages {
    private const val MAX_SEEN_BUCKETS = 8
    private val seenByBucket = LinkedHashMap<String, MutableSet<String>>(MAX_SEEN_BUCKETS, 0.75f, true)
    private val deckLock = Any()
    private val cacheLock = Any()

    private sealed class RawPassageEntry {
        data class Quran(
            val arabic: String,
            val translations: Map<String, String>,
            val source: String
        ) : RawPassageEntry()

        data class Standard(val passage: Passage) : RawPassageEntry()
    }

    @Volatile
    private var cachedRawEntries: List<RawPassageEntry>? = null

    private val fallback = Passage(
        text = "Keep thy heart with all diligence; for out of it are the issues of life.",
        source = "Proverbs 4:23 (KJV)",
        language = "en",
        topic = "bible"
    )

    fun resolveQuranDisplay(
        arabicText: String,
        translations: Map<String, String>,
        source: String,
        selectedLanguages: Set<String>,
        quranArabicDefault: Boolean
    ): Passage = ProtectionPolicy.resolveQuranDisplay(
        arabicText = arabicText,
        translations = translations,
        source = source,
        selectedLanguages = selectedLanguages,
        quranArabicDefault = quranArabicDefault
    )

    private fun loadRawEntries(context: Context): List<RawPassageEntry> {
        cachedRawEntries?.let { return it }
        synchronized(cacheLock) {
            cachedRawEntries?.let { return it }
            val parsed = try {
                val raw = context.assets.open("passages.json").bufferedReader().use { it.readText() }
                val arr = JSONArray(raw)
                val list = ArrayList<RawPassageEntry>(arr.length())
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val topic = obj.optString("topic", "bible").trim()
                    val source = obj.optString("source").trim()
                    if (source.isEmpty()) continue

                    if (topic == "quran" && obj.has("arabic")) {
                        val arabic = obj.optString("arabic").trim()
                        val transObj = obj.optJSONObject("translations") ?: JSONObject()
                        val transMap = LinkedHashMap<String, String>()
                        val keys = transObj.keys()
                        while (keys.hasNext()) {
                            val langKey = keys.next()
                            val value = transObj.optString(langKey).trim()
                            if (value.isNotEmpty()) {
                                transMap[langKey] = value
                            }
                        }
                        if (arabic.isNotEmpty() || transMap.isNotEmpty()) {
                            list.add(RawPassageEntry.Quran(arabic, transMap, source))
                        }
                    } else {
                        val text = obj.optString("text").trim()
                        val lang = obj.optString("language", "en").trim()
                        val translation = obj.optString("translation", "").trim()
                        val translationLang = obj.optString("translationLanguage", "en").trim()
                        if (text.isNotEmpty()) {
                            list.add(
                                RawPassageEntry.Standard(
                                    Passage(
                                        text = text,
                                        source = source,
                                        language = lang,
                                        topic = topic,
                                        translation = translation,
                                        translationLanguage = translationLang
                                    )
                                )
                            )
                        }
                    }
                }
                list
            } catch (_: Exception) {
                emptyList()
            }
            if (parsed.isNotEmpty()) {
                cachedRawEntries = parsed
            }
            return parsed
        }
    }

    fun load(context: Context): List<Passage> {
        val selectedLanguages = SetupPrefs.getSelectedLanguages(context)
        val quranArabicDefault = SetupPrefs.isQuranArabicDefault(context)
        val rawEntries = loadRawEntries(context)
        if (rawEntries.isEmpty()) return listOf(fallback)
        val list = ArrayList<Passage>(rawEntries.size)
        for (entry in rawEntries) {
            when (entry) {
                is RawPassageEntry.Quran -> list.add(
                    resolveQuranDisplay(
                        arabicText = entry.arabic,
                        translations = entry.translations,
                        source = entry.source,
                        selectedLanguages = selectedLanguages,
                        quranArabicDefault = quranArabicDefault
                    )
                )
                is RawPassageEntry.Standard -> list.add(entry.passage)
            }
        }
        return if (list.isEmpty()) listOf(fallback) else list
    }

    private fun pickWithoutImmediateRepeat(bucketKey: String, candidates: List<Passage>): Passage {
        if (candidates.isEmpty()) return fallback
        synchronized(deckLock) {
            var seen = seenByBucket[bucketKey]
            if (seen == null) {
                if (seenByBucket.size >= MAX_SEEN_BUCKETS) {
                    val oldestKey = seenByBucket.entries.firstOrNull()?.key
                    if (oldestKey != null) seenByBucket.remove(oldestKey)
                }
                seen = HashSet()
                seenByBucket[bucketKey] = seen
            }
            var remaining = candidates.filter { "${it.topic}|${it.language}|${it.source}" !in seen }
            if (remaining.isEmpty()) {
                seen.clear()
                remaining = candidates
            }
            val chosen = remaining.random()
            seen.add("${chosen.topic}|${chosen.language}|${chosen.source}")
            return chosen
        }
    }

    private fun filterByLanguagesAndTopics(
        all: List<Passage>,
        topics: Set<String>,
        selectedLanguages: Set<String>
    ): List<Passage> {
        val byTopic = if (topics.isEmpty()) all else all.filter { it.topic in topics }
        val pool = if (byTopic.isNotEmpty()) byTopic else all
        val byLang = pool.filter { it.topic == "quran" || it.language in selectedLanguages }
        return if (byLang.isNotEmpty()) byLang else pool
    }

    fun random(context: Context): Passage {
        val all = load(context)
        val selectedTopics = SetupPrefs.getSelectedCategories(context)
        val selectedLanguages = SetupPrefs.getSelectedLanguages(context)
        val candidates = filterByLanguagesAndTopics(all, selectedTopics, selectedLanguages)
        return pickWithoutImmediateRepeat("all_${selectedTopics}_${selectedLanguages}", candidates)
    }

    fun randomStory(context: Context): Passage {
        val all = load(context)
        val selectedLanguages = SetupPrefs.getSelectedLanguages(context)
        val candidates = filterByLanguagesAndTopics(all, setOf("stories"), selectedLanguages)
        return pickWithoutImmediateRepeat("stories_${selectedLanguages}", candidates)
    }

    fun randomPassageOnly(context: Context): Passage {
        val all = load(context)
        val selectedTopics = SetupPrefs.getSelectedCategories(context).filter { it != "stories" }.toSet()
        val effectiveTopics = if (selectedTopics.isNotEmpty()) {
            selectedTopics
        } else {
            SetupPrefs.allCategories.map { it.first }.filter { it != "stories" }.toSet()
        }
        val selectedLanguages = SetupPrefs.getSelectedLanguages(context)
        val candidates = filterByLanguagesAndTopics(all, effectiveTopics, selectedLanguages)
        return pickWithoutImmediateRepeat("passages_${effectiveTopics}_${selectedLanguages}", candidates)
    }
}
