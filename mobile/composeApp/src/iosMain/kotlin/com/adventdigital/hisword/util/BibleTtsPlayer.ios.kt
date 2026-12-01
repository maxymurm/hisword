package com.adventdigital.hisword.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import platform.AVFAudio.AVSpeechBoundary
import platform.AVFAudio.AVSpeechSynthesizer
import platform.AVFAudio.AVSpeechUtterance
import platform.AVFAudio.AVSpeechUtteranceDefaultSpeechRate

actual class BibleTtsPlayer {

    private val synthesizer = AVSpeechSynthesizer()

    private val _isSpeaking = MutableStateFlow(false)
    actual val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _currentVerseNumber = MutableStateFlow<Int?>(null)
    actual val currentVerseNumber: StateFlow<Int?> = _currentVerseNumber.asStateFlow()

    actual fun speakChapter(verses: List<Pair<Int, String>>, startVerse: Int, speechRate: Float) {
        val slice = verses.filter { it.first >= startVerse }
        if (slice.isEmpty()) return

        stop()
        _isSpeaking.value = true
        _currentVerseNumber.value = slice.first().first

        val rate = (AVSpeechUtteranceDefaultSpeechRate * speechRate).coerceIn(0.25f, 0.75f)
        for ((_, text) in slice) {
            val utterance = AVSpeechUtterance(string = text)
            utterance.rate = rate
            synthesizer.speakUtterance(utterance)
        }
    }

    actual fun stop() {
        if (synthesizer.isSpeaking()) {
            synthesizer.stopSpeakingAtBoundary(AVSpeechBoundary.AVSpeechBoundaryImmediate)
        }
        _isSpeaking.value = false
        _currentVerseNumber.value = null
    }

    actual fun shutdown() {
        stop()
    }
}
