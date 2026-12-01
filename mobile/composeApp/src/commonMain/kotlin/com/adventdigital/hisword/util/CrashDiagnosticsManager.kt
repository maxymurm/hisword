package com.adventdigital.hisword.util

data class CrashDiagnosticBundle(
    val hasRecentCrash: Boolean = false,
    val crashCountLastHour: Int = 0,
    val lastStacktrace: String = "",
    val diagnosticsSummary: String = "",
)

/**
 * Local Crash Capture & Rich Diagnostic Report Generator (AN.15 — AndBible ErrorReportControl parity).
 */
expect class CrashDiagnosticsManager {
    fun installHandler()
    fun loadDiagnosticBundle(installedModules: List<String> = emptyList()): CrashDiagnosticBundle
    fun clearCrashLogs()
}
