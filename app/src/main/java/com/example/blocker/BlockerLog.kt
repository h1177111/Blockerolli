package com.example.blocker

import android.util.Log

/**
 * Developer/contributor diagnostics enabled only when [BuildConfig.DEBUG] is true.
 *
 * Privacy boundary: never pass Accessibility window/node text, passwords,
 * or saved personal keywords into log messages.
 */
object BlockerLog {
    inline fun d(tag: String, message: () -> String) {
        if (BuildConfig.DEBUG) {
            Log.d(tag, message())
        }
    }

    fun w(tag: String, message: String, error: Throwable? = null) {
        if (BuildConfig.DEBUG) {
            if (error != null) Log.w(tag, message, error) else Log.w(tag, message)
        } else if (error == null) {
            Log.w(tag, message)
        } else {
            Log.w(tag, "$message (${error.javaClass.simpleName})")
        }
    }
}
