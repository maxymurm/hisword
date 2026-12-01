package com.adventdigital.hisword.util

import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

actual class CrashDiagnosticsManager(private val context: Context) {

    private val crashDir: File get() = File(context.filesDir, "crash_diagnostics").apply { mkdirs() }
    private val prefs get() = context.getSharedPreferences("hisword_crash_diag", Context.MODE_PRIVATE)

    actual fun installHandler() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val now = System.currentTimeMillis()
                File(crashDir, "last_stacktrace.txt").writeText(
                    "Timestamp: $now\nThread: ${thread.name}\n\n${sw}",
                )
                val lastTs = prefs.getLong("last_crash_ts", 0L)
                val prevCount = if (now - lastTs < 3_600_000L) prefs.getInt("crash_count_1h", 0) else 0
                prefs.edit()
                    .putLong("last_crash_ts", now)
                    .putInt("crash_count_1h", prevCount + 1)
                    .apply()
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    actual fun loadDiagnosticBundle(installedModules: List<String>): CrashDiagnosticBundle {
        val traceFile = File(crashDir, "last_stacktrace.txt")
        val stacktrace = if (traceFile.exists()) traceFile.readText().take(8000) else ""
        val now = System.currentTimeMillis()
        val lastTs = prefs.getLong("last_crash_ts", 0L)
        val count = if (now - lastTs < 3_600_000L) prefs.getInt("crash_count_1h", 0) else 0

        val logcat = runCatching {
            val proc = Runtime.getRuntime().exec(arrayOf("logcat", "-d", "-t", "100", "-v", "time"))
            proc.inputStream.bufferedReader().readText().takeLast(6000)
        }.getOrDefault("(logcat unavailable)")

        val rt = Runtime.getRuntime()
        val usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024)
        val maxMb = rt.maxMemory() / (1024 * 1024)
        val freeStorageMb = context.filesDir.usableSpace / (1024 * 1024)

        val summary = buildString {
            appendLine("=== HisWord Diagnostic Bundle ===")
            appendLine("App Package: ${context.packageName}")
            appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Memory: ${usedMb}MB / ${maxMb}MB · Free Storage: ${freeStorageMb}MB")
            appendLine("Installed SWORD Modules (${installedModules.size}): ${installedModules.joinToString(", ")}")
            appendLine("Crashes (last hour): $count")
            if (stacktrace.isNotBlank()) {
                appendLine("\n--- Last Uncaught Stacktrace ---")
                appendLine(stacktrace)
            }
            appendLine("\n--- Recent Logcat ---")
            appendLine(logcat)
        }

        return CrashDiagnosticBundle(
            hasRecentCrash = stacktrace.isNotBlank(),
            crashCountLastHour = count,
            lastStacktrace = stacktrace,
            diagnosticsSummary = summary,
        )
    }

    actual fun clearCrashLogs() {
        runCatching { File(crashDir, "last_stacktrace.txt").delete() }
        prefs.edit().remove("crash_count_1h").remove("last_crash_ts").apply()
    }
}
