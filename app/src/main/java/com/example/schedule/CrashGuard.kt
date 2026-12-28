package com.example.schedule

import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Production crash handler and safe-mode boot guard.
 * - Records sanitized stack traces (redacting cookies, tokens, passwords) to internal storage.
 * - Detects rapid crash loops (2+ crashes within 10s of startup) and automatically disables
 *   heavy GPU/video/snow overlays on the next launch so the user can always open the app.
 */
object CrashGuard {
    private const val CRASH_FILE_NAME = "last_crash_report.txt"
    private const val PREFS_NAME = "crash_guard_prefs"
    private const val KEY_LAST_LAUNCH_MS = "last_launch_ms"
    private const val KEY_RAPID_CRASH_COUNT = "rapid_crash_count"
    private const val KEY_SAFE_MODE_TRIGGERED = "safe_mode_triggered"
    private const val RAPID_CRASH_WINDOW_MS = 10_000L

    private val sensitivePatterns = listOf(
        Regex("(?i)(JSESSIONID|SESSION|auth_token|password|Cookie|Authorization)\\s*[:=]\\s*[^\\s,;\"'&]+"),
        Regex("(?i)\"(password|auth_token|token|cookie)\"\\s*:\\s*\"[^\"]*\"")
    )

    internal fun redactSensitiveData(raw: String): String {
        var result = raw
        for (pattern in sensitivePatterns) {
            result = pattern.replace(result) { match ->
                val prefix = match.value.substringBefore("=").substringBefore(":")
                "$prefix=[REDACTED]"
            }
        }
        return result
    }

    fun install(context: Context) {
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val launchMs = System.currentTimeMillis()
        prefs.edit().putLong(KEY_LAST_LAUNCH_MS, launchMs).apply()

        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                handleCrash(appCtx, launchMs, thread.name, throwable)
            } catch (_: Throwable) {
            } finally {
                previousHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    private fun handleCrash(context: Context, launchMs: Long, threadName: String, throwable: Throwable) {
        val now = System.currentTimeMillis()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val elapsedSinceLaunch = now - launchMs
        if (elapsedSinceLaunch in 0L..RAPID_CRASH_WINDOW_MS) {
            val nextCount = prefs.getInt(KEY_RAPID_CRASH_COUNT, 0) + 1
            prefs.edit().putInt(KEY_RAPID_CRASH_COUNT, nextCount).commit()
            if (nextCount >= 2) {
                // Trigger safe mode: disable heavy video wallpaper & snow overlays to break crash loops
                context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean("bgVideoEnabled", false)
                    .putBoolean("particlesEnabled", false)
                    .putBoolean("intro_video_enabled", false)
                    .commit()
                prefs.edit()
                    .putBoolean(KEY_SAFE_MODE_TRIGGERED, true)
                    .putInt(KEY_RAPID_CRASH_COUNT, 0)
                    .commit()
            }
        } else {
            prefs.edit().putInt(KEY_RAPID_CRASH_COUNT, 0).commit()
        }

        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(now))
        val versionName = try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
        } catch (_: Exception) {
            "?"
        }
        val rawReport = buildString {
            appendLine("Time: $timestamp")
            appendLine("App: $versionName | Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Thread: $threadName")
            appendLine("---")
            append(sw.toString().take(8000))
        }
        val sanitized = redactSensitiveData(rawReport)
        val reportFile = File(context.filesDir, CRASH_FILE_NAME)
        val tmpFile = File(context.filesDir, "$CRASH_FILE_NAME.tmp")
        tmpFile.writeText(sanitized)
        if (!tmpFile.renameTo(reportFile)) {
            tmpFile.copyTo(reportFile, overwrite = true)
            tmpFile.delete()
        }
    }

    fun markHealthySession(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_RAPID_CRASH_COUNT, 0)
            .apply()
    }

    fun wasSafeModeTriggered(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SAFE_MODE_TRIGGERED, false)

    fun consumeSafeModeFlag(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SAFE_MODE_TRIGGERED, false)
            .apply()
    }

    fun readLastCrashReport(context: Context): String? {
        return try {
            val file = File(context.applicationContext.filesDir, CRASH_FILE_NAME)
            if (file.exists() && file.length() > 0L) file.readText() else null
        } catch (_: Exception) {
            null
        }
    }

    fun clearLastCrashReport(context: Context) {
        try {
            File(context.applicationContext.filesDir, CRASH_FILE_NAME).delete()
        } catch (_: Exception) {
        }
    }
}
