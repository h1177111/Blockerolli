package com.example.blocker

import android.content.Context
import org.json.JSONObject

data class AllowlistEntry(
    val domain: String,
    val readyAtMillis: Long
) {
    fun remainingMillis(now: Long = System.currentTimeMillis()): Long =
        (readyAtMillis - now).coerceAtLeast(0L)

    fun isActive(now: Long = System.currentTimeMillis()): Boolean =
        now >= readyAtMillis
}

object Allowlist {
    private const val PREFS = "blocker_prefs"
    private const val KEY_ENTRIES = "allowlist_entries"
    const val DELAY_MILLIS = 5 * 60 * 1000L // 5-minute cooling-off delay

    private val lock = Any()

    fun normalizeDomain(raw: String): String {
        val cleaned = raw.trim().lowercase()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .substringBefore("?")
            .substringBefore("#")
            .substringBefore(":")
            .trim('.')
        return if (cleaned.contains('.') && !cleaned.any { it.isWhitespace() }) cleaned else ""
    }

    fun requestAllow(context: Context, rawDomain: String, now: Long = System.currentTimeMillis()): AllowlistEntry? {
        val domain = normalizeDomain(rawDomain)
        if (domain.isEmpty()) return null
        synchronized(lock) {
            val map = loadMap(context)
            val existing = map.optLong(domain, -1L)
            if (existing > 0L) {
                return AllowlistEntry(domain, existing)
            }
            val readyAt = now + DELAY_MILLIS
            map.put(domain, readyAt)
            saveMap(context, map)
            return AllowlistEntry(domain, readyAt)
        }
    }

    fun remove(context: Context, domain: String) {
        synchronized(lock) {
            val map = loadMap(context)
            if (map.has(domain)) {
                map.remove(domain)
                saveMap(context, map)
            }
        }
    }

    fun list(context: Context): List<AllowlistEntry> {
        synchronized(lock) {
            val map = loadMap(context)
            val entries = mutableListOf<AllowlistEntry>()
            val keys = map.keys()
            while (keys.hasNext()) {
                val domain = keys.next()
                val readyAt = map.optLong(domain, 0L)
                if (readyAt > 0L) {
                    entries.add(AllowlistEntry(domain, readyAt))
                }
            }
            return entries.sortedBy { it.domain }
        }
    }

    fun isAllowed(context: Context, host: String, now: Long = System.currentTimeMillis()): Boolean {
        val normalizedHost = host.trim().lowercase().trim('.')
        if (normalizedHost.isEmpty()) return false
        return list(context).any { entry ->
            entry.isActive(now) &&
                (normalizedHost == entry.domain || normalizedHost.endsWith(".${entry.domain}"))
        }
    }

    private fun loadMap(context: Context): JSONObject {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_ENTRIES, null) ?: return JSONObject()
        return try {
            JSONObject(raw)
        } catch (_: Exception) {
            JSONObject()
        }
    }

    private fun saveMap(context: Context, map: JSONObject) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ENTRIES, map.toString())
            .apply()
    }
}
