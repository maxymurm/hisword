package com.adventdigital.hisword.util

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

enum class HardwareNavDirection { PREVIOUS, NEXT }

/**
 * Hardware volume-button & D-pad navigation event bus (AndroidBible `settings_usage.xml` parity).
 * Observed by `BibleReaderScreen` when `ReaderPreferences.volumeButtonNavigation != NONE`.
 */
object HardwareNavBus {
    private val _events = MutableSharedFlow<HardwareNavDirection>(extraBufferCapacity = 4)
    val events: SharedFlow<HardwareNavDirection> = _events.asSharedFlow()

    var isReaderActive: Boolean = false

    fun emit(direction: HardwareNavDirection) {
        _events.tryEmit(direction)
    }
}
