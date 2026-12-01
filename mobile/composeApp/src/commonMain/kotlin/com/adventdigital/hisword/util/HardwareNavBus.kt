package com.adventdigital.hisword.util

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

enum class HardwareNavDirection {
    PREVIOUS,
    NEXT,
    OPEN_SEARCH,
    OPEN_GOTO,
    OPEN_WORKSPACES,
    TOGGLE_SPEAK,
}

/**
 * Hardware volume-button, D-pad, and external keyboard navigation event bus
 * (AndroidBible + AndBible parity).
 * Guarded against active music / TTS playback so volume keys never hijack audio volume.
 */
object HardwareNavBus {
    private val _events = MutableSharedFlow<HardwareNavDirection>(extraBufferCapacity = 8)
    val events: SharedFlow<HardwareNavDirection> = _events.asSharedFlow()

    var isReaderActive: Boolean = false
    var isTtsPlaying: Boolean = false

    fun emit(direction: HardwareNavDirection) {
        _events.tryEmit(direction)
    }
}
