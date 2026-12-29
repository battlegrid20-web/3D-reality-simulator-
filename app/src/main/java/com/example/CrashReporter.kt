package com.example

import android.content.Context
import android.util.Log

/**
 * Lightweight uncaught crash recorder that stores the last fatal exception summary
 * synchronously so users can view/copy the exact error on next launch if a device-specific
 * crash occurs (zero UI impact on normal launches).
 */
object CrashReporter {
    private const val PREFS_NAME = "strikecam_crash_log"
    private const val KEY_LAST_CRASH = "last_crash_summary"
    private const val TAG = "CrashReporter"

    @Volatile
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        synchronized(this) {
            if (installed) return
            installed = true
            val appCtx = context.applicationContext
            val previous = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                runCatching {
                    val summary = formatCrash(thread, throwable)
                    Log.e(TAG, "Captured fatal crash:\n$summary", throwable)
                    appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .edit()
                        .putString(KEY_LAST_CRASH, summary)
                        .commit()
                }
                previous?.uncaughtException(thread, throwable)
            }
        }
    }

    fun readLastCrash(context: Context): String? {
        return runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_LAST_CRASH, null)
                ?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    fun clearLastCrash(context: Context) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_LAST_CRASH)
                .apply()
        }
    }

    private fun formatCrash(thread: Thread, t: Throwable): String = buildString {
        appendLine("Thread: ${thread.name}")
        appendLine("${t::class.java.simpleName}: ${t.message.orEmpty()}")
        t.stackTrace.take(8).forEach { frame ->
            appendLine("  at ${frame.className}.${frame.methodName}(${frame.fileName}:${frame.lineNumber})")
        }
        val cause = t.cause
        if (cause != null && cause !== t) {
            appendLine("Caused by: ${cause::class.java.simpleName}: ${cause.message.orEmpty()}")
            cause.stackTrace.take(6).forEach { frame ->
                appendLine("  at ${frame.className}.${frame.methodName}(${frame.fileName}:${frame.lineNumber})")
            }
        }
    }.trim()
}
