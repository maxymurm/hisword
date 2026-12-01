package com.adventdigital.hisword.util

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

actual class BibleTtsPlayer(context: Context) {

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

    private var ttsReady = false
    private var currentVerses: List<Pair<Int, String>> = emptyList()
    private var pausedAtVerse: Int? = null
    private var pendingStartVerse: Int? = null
    private var lastUtteranceId: String? = null

    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            tts.language = Locale.getDefault()
            refreshVoices()
            pendingStartVerse?.let { start ->
                pendingStartVerse = null
                enqueueFromVerse(start)
            }
        }
    }.apply {
        setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                val verseNum = utteranceId?.removePrefix("v_")?.toIntOrNull()
                _currentVerseNumber.value = verseNum
                _isSpeaking.value = true
                _ttsState.value = TtsState.PLAYING
            }

            override fun onDone(utteranceId: String?) {
                if (utteranceId == lastUtteranceId) {
                    _isSpeaking.value = false
                    _ttsState.value = TtsState.IDLE
                    _currentVerseNumber.value = null
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _isSpeaking.value = false
                _ttsState.value = TtsState.IDLE
                _currentVerseNumber.value = null
            }
        })
    }

    private fun refreshVoices() {
        runCatching {
            val voices = tts.voices.orEmpty()
                .filter { !it.isNetworkConnectionRequired }
                .sortedBy { it.locale.displayName }
                .take(30)
                .map { v ->
                    TtsVoice(
                        id = v.name,
                        name = "${v.locale.displayLanguage} (${v.name.takeLast(12)})",
                        language = v.locale.toLanguageTag(),
                    )
                }
            _availableVoices.value = voices
            if (_selectedVoiceId.value == null) {
                _selectedVoiceId.value = tts.voice?.name
            }
        }
    }

    actual fun speakChapter(verses: List<Pair<Int, String>>, startVerse: Int, speechRate: Float) {
        if (verses.isEmpty()) return
        currentVerses = verses
        _speechRate.value = speechRate.coerceIn(0.5f, 2.5f)
        pausedAtVerse = null

        if (!ttsReady) {
            pendingStartVerse = startVerse
            return
        }
        enqueueFromVerse(startVerse)
    }

    private fun enqueueFromVerse(startVerse: Int) {
        val slice = currentVerses.filter { it.first >= startVerse }
        if (slice.isEmpty()) return
        tts.stop()
        tts.setSpeechRate(_speechRate.value.coerceIn(0.5f, 2.5f))
        _isSpeaking.value = true
        _ttsState.value = TtsState.PLAYING

        slice.forEachIndexed { idx, (verseNum, text) ->
            val uttId = "v_$verseNum"
            if (idx == slice.lastIndex) lastUtteranceId = uttId
            val mode = if (idx == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            tts.speak(text, mode, Bundle(), uttId)
        }
    }

    actual fun pause() {
        if (_ttsState.value != TtsState.PLAYING) return
        pausedAtVerse = _currentVerseNumber.value ?: currentVerses.firstOrNull()?.first
        tts.stop()
        _isSpeaking.value = false
        _ttsState.value = TtsState.PAUSED
    }

    actual fun resume() {
        val target = pausedAtVerse ?: _currentVerseNumber.value ?: currentVerses.firstOrNull()?.first ?: return
        pausedAtVerse = null
        enqueueFromVerse(target)
    }

    actual fun setRate(rate: Float) {
        val clamped = rate.coerceIn(0.5f, 2.5f)
        _speechRate.value = clamped
        if (ttsReady) {
            tts.setSpeechRate(clamped)
            if (_ttsState.value == TtsState.PLAYING) {
                val cur = _currentVerseNumber.value ?: currentVerses.firstOrNull()?.first ?: return
                enqueueFromVerse(cur)
            }
        }
    }

    actual fun setVoice(voiceId: String) {
        _selectedVoiceId.value = voiceId
        if (!ttsReady) return
        runCatching {
            val match = tts.voices?.firstOrNull { it.name == voiceId }
            if (match != null) {
                tts.voice = match
                if (_ttsState.value == TtsState.PLAYING) {
                    val cur = _currentVerseNumber.value ?: return
                    enqueueFromVerse(cur)
                }
            }
        }
    }

    actual fun skipNext() {
        val cur = _currentVerseNumber.value ?: pausedAtVerse ?: return
        val next = currentVerses.firstOrNull { it.first > cur }?.first ?: return
        pausedAtVerse = null
        enqueueFromVerse(next)
    }

    actual fun skipPrevious() {
        val cur = _currentVerseNumber.value ?: pausedAtVerse ?: return
        val prev = currentVerses.lastOrNull { it.first < cur }?.first ?: currentVerses.firstOrNull()?.first ?: return
        pausedAtVerse = null
        enqueueFromVerse(prev)
    }

    actual fun stop() {
        pendingStartVerse = null
        pausedAtVerse = null
        tts.stop()
        _isSpeaking.value = false
        _ttsState.value = TtsState.IDLE
        _currentVerseNumber.value = null
    }

    actual fun shutdown() {
        stop()
        tts.shutdown()
    }
}
