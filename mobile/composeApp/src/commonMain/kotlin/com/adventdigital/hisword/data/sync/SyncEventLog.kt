package com.adventdigital.hisword.data.sync

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.Clock

enum class SyncLogLevel { INFO, SUCCESS, WARNING, ERROR }

data class SyncLogEntry(
    val timestamp: String,
    val level: SyncLogLevel,
    val category: String,
    val message: String,
)

/**
 * In-memory ring buffer (up to 500 entries) mirroring AndroidBible's `SyncRecorder`
 * so users and developers can inspect push/pull/conflict/error sync activity in `SyncLogScreen`.
 */
object SyncEventLog {
    private const val MAX_ENTRIES = 500

    private val _entries = MutableStateFlow<List<SyncLogEntry>>(emptyList())
    val entries: StateFlow<List<SyncLogEntry>> = _entries.asStateFlow()

    fun record(level: SyncLogLevel, category: String, message: String) {
        val entry = SyncLogEntry(
            timestamp = Clock.System.now().toString(),
            level = level,
            category = category,
            message = message,
        )
        val current = _entries.value
        _entries.value = (listOf(entry) + current).take(MAX_ENTRIES)
    }

    fun clear() {
        _entries.value = emptyList()
    }
}
