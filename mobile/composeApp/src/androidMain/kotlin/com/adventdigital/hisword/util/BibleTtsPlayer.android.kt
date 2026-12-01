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

    private val _currentVerseNumber = MutableStateFlow<Int?>(null)
    actual val currentVerseNumber: StateFlow<Int?> = _currentVerseNumber.asStateFlow()

    private var ttsReady = false
    private var pendingQueue: Triple<List<Pair<Int, String>>, Int, Float>? = null

    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            tts.language = Locale.getDefault()
            pendingQueue?.let { (verses, start, rate) ->
                pendingQueue = null
                enqueueVerses(verses, start, rate)
            }
        }
    }.apply {
        setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                val verseNum = utteranceId?.removePrefix("v_")?.toIntOrNull()
                _currentVerseNumber.value = verseNum
                _isSpeaking.value = true
            }

            override fun onDone(utteranceId: String?) {
                if (utteranceId == lastUtteranceId) {
                    _isSpeaking.value = false
                    _currentVerseNumber.value = null
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _isSpeaking.value = false
                _currentVerseNumber.value = null
            }
        })
    }

    private var lastUtteranceId: String? = null

    actual fun speakChapter(verses: List<Pair<Int, String>>, startVerse: Int, speechRate: Float) {
        val slice = verses.filter { it.first >= startVerse }
        if (slice.isEmpty()) return

        if (!ttsReady) {
            pendingQueue = Triple(slice, startVerse, speechRate)
            return
        }
        enqueueVerses(slice, startVerse, speechRate)
    }

    private fun enqueueVerses(verses: List<Pair<Int, String>>, startVerse: Int, speechRate: Float) {
        tts.stop()
        tts.setSpeechRate(speechRate.coerceIn(0.5f, 2.0f))
        _isSpeaking.value = true

        verses.forEachIndexed { idx, (verseNum, text) ->
            val uttId = "v_$verseNum"
            if (idx == verses.lastIndex) lastUtteranceId = uttId
            val mode = if (idx == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            tts.speak(text, mode, Bundle(), uttId)
        }
    }

    actual fun stop() {
        pendingQueue = null
        tts.stop()
        _isSpeaking.value = false
        _currentVerseNumber.value = null
    }

    actual fun shutdown() {
        stop()
        tts.shutdown()
    }
}
