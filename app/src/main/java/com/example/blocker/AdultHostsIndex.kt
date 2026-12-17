package com.example.blocker

import android.content.Context
import android.util.Log
import java.util.zip.GZIPInputStream

object AdultHostsIndex {
    private const val TAG = "AdultHostsIndex"
    private const val ASSET_NAME = "adult_hosts.txt.gz"

    @Volatile
    private var cached: HostBlockIndex? = null
    private val lock = Any()

    fun preloadAsync(context: Context) {
        if (cached != null) return
        val appContext = context.applicationContext
        Thread {
            ensureLoaded(appContext)
        }.apply {
            isDaemon = true
            name = "blockerolli-hosts-loader"
            start()
        }
    }

    fun ensureLoaded(context: Context): HostBlockIndex {
        cached?.let { return it }
        synchronized(lock) {
            cached?.let { return it }
            val loaded = try {
                GZIPInputStream(context.assets.open(ASSET_NAME)).use { gz ->
                    HostBlockIndex.fromStream(gz)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Unable to load $ASSET_NAME", e)
                HostBlockIndex.EMPTY
            }
            cached = loaded
            return loaded
        }
    }

    fun isAdultHost(context: Context, host: String): Boolean =
        ensureLoaded(context).containsHostOrParent(host)
}
