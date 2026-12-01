package com.adventdigital.hisword.util

actual class CrashDiagnosticsManager {
    actual fun installHandler() = Unit

    actual fun loadDiagnosticBundle(installedModules: List<String>): CrashDiagnosticBundle {
        val summary = buildString {
            appendLine("=== HisWord iOS Diagnostic Bundle ===")
            appendLine("Installed SWORD Modules (${installedModules.size}): ${installedModules.joinToString(", ")}")
        }
        return CrashDiagnosticBundle(diagnosticsSummary = summary)
    }

    actual fun clearCrashLogs() = Unit
}
