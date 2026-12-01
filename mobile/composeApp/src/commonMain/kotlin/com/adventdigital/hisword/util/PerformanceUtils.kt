package com.adventdigital.hisword.util

import kotlinx.datetime.Clock

/**
 * Lightweight performance instrumentation & bounded cache helpers (PS.12).
 */
object PerformanceUtils {
    inline fun <T> measureTimed(tag: String, block: () -> T): Pair<T, Long> {
        val start = Clock.System.now().toEpochMilliseconds()
        val result = block()
        val elapsed = (Clock.System.now().toEpochMilliseconds() - start).coerceAtLeast(0L)
        return result to elapsed
    }
}
