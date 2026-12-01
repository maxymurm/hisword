package com.adventdigital.hisword.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import platform.AVFAudio.AVSpeechBoundary
import platform.AVFAudio.AVSpeechSynthesisVoice
import platform.AVFAudio.AVSpeechSynthesizer
import platform.AVFAudio.AVSpeechSynthesizerDelegateProtocol
import platform.AVFAudio.AVSpeechUtterance
import platform.AVFAudio.AVSpeechUtteranceDefaultSpeechRate
import platform.darwin.NSObject

actual class BibleTtsPlayer {

    private val synthesizer = AVSpeechSynthesizer()
    private val utteranceToVerse = mutableMapOf<AVSpeechUtterance, Int>()
    private var currentVerses: List<Pair<Int, String>> = emptyList()
    private var lastVerseNum: Int? = null

    private val _isSpeaking = MutableStateFlow(false)
    actual val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _ttsState = MutableStateFlow(TtsState.IDLE)
    actual val ttsState: StateFlow<TtsState> = _ttsState.asStateFlow()

    private val _currentVerseNumber = MutableStateFlow<Int?>(null)
    actual val currentVerseNumber: StateFlow<Int?> = _currentVerseNumber.asStateFlow()

    private val _speechRate = MutableStateFlow(1.0f)
    actual val speechRate: StateFlow<Float> = _speechRate.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<TtsVoice>>(emptyList())
    actual val availableVoices: StateFlow<List<TtsVoice>> = _availableVoices.asStateFlow()

    private val _selectedVoiceId = MutableStateFlow<String?>(null)
    actual val selectedVoiceId: StateFlow<String?> = _selectedVoiceId.asStateFlow()

    private val delegate = object : NSObject(), AVSpeechSynthesizerDelegateProtocol {
        override fun speechSynthesizer(synthesizer: AVSpeechSynthesizer, didStartSpeechUtterance: AVSpeechUtterance) {
            val v = utteranceToVerse[didStartSpeechUtterance]
            if (v != null) _currentVerseNumber.value = v
            _isSpeaking.value = true
            _ttsState.value = TtsState.PLAYING
        }

        override fun speechSynthesizer(synthesizer: AVSpeechSynthesizer, didFinishSpeechUtterance: AVSpeechUtterance) {
            val v = utteranceToVerse.remove(didFinishSpeechUtterance)
            if (v != null && v == lastVerseNum) {
                _isSpeaking.value = false
                _ttsState.value = TtsState.IDLE
                _currentVerseNumber.value = null
            }
        }
    }

    init {
        synthesizer.delegate = delegate
        val voices = AVSpeechSynthesisVoice.speechVoices()
            .filterIsInstance<AVSpeechSynthesisVoice>()
            .take(30)
            .map { v -> TtsVoice(id = v.identifier, name = "${v.name} (${v.language})", language = v.language) }
        _availableVoices.value = voices
    }

    actual fun speakChapter(verses: List<Pair<Int, String>>, startVerse: Int, speechRate: Float) {
        if (verses.isEmpty()) return
        currentVerses = verses
        _speechRate.value = speechRate.coerceIn(0.5f, 2.5f)
        enqueueFromVerse(startVerse)
    }

    private fun enqueueFromVerse(startVerse: Int) {
        val slice = currentVerses.filter { it.first >= startVerse }
        if (slice.isEmpty()) return
        stop()
        _isSpeaking.value = true
        _ttsState.value = TtsState.PLAYING
        _currentVerseNumber.value = slice.first().first
        lastVerseNum = slice.last().first

        val rate = (AVSpeechUtteranceDefaultSpeechRate * _speechRate.value).coerceIn(0.25f, 0.85f)
        val voice = _selectedVoiceId.value?.let { AVSpeechSynthesisVoice.voiceWithIdentifier(it) }
        for ((verseNum, text) in slice) {
            val utterance = AVSpeechUtterance(string = text)
            utterance.rate = rate
            if (voice != null) utterance.voice = voice
            utteranceToVerse[utterance] = verseNum
            synthesizer.speakUtterance(utterance)
        }
    }

    actual fun pause() {
        if (synthesizer.isSpeaking()) {
            synthesizer.pauseSpeakingAtBoundary(AVSpeechBoundary.AVSpeechBoundaryWord)
            _isSpeaking.value = false
            _ttsState.value = TtsState.PAUSED
        }
    }

    actual fun resume() {
        if (synthesizer.isPaused()) {
            synthesizer.continueSpeaking()
            _isSpeaking.value = true
            _ttsState.value = TtsState.PLAYING
        }
    }

    actual fun setRate(rate: Float) {
        _speechRate.value = rate.coerceIn(0.5f, 2.5f)
        if (_ttsState.value == TtsState.PLAYING) {
            val cur = _currentVerseNumber.value ?: return
            enqueueFromVerse(cur)
        }
    }

    actual fun setVoice(voiceId: String) {
        _selectedVoiceId.value = voiceId
        if (_ttsState.value == TtsState.PLAYING) {
            val cur = _currentVerseNumber.value ?: return
            enqueueFromVerse(cur)
        }
    }

    actual fun skipNext() {
        val cur = _currentVerseNumber.value ?: return
        val next = currentVerses.firstOrNull { it.first > cur }?.first ?: return
        enqueueFromVerse(next)
    }

    actual fun skipPrevious() {
        val cur = _currentVerseNumber.value ?: return
        val prev = currentVerses.lastOrNull { it.first < cur }?.first ?: currentVerses.firstOrNull()?.first ?: return
        enqueueFromVerse(prev)
    }

    actual fun stop() {
        if (synthesizer.isSpeaking() || synthesizer.isPaused()) {
            synthesizer.stopSpeakingAtBoundary(AVSpeechBoundary.AVSpeechBoundaryImmediate)
        }
        utteranceToVerse.clear()
        _isSpeaking.value = false
        _ttsState.value = TtsState.IDLE
        _currentVerseNumber.value = null
    }

    actual fun shutdown() {
        stop()
    }
}
