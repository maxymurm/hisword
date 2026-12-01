package com.adventdigital.hisword.util

import kotlinx.coroutines.flow.StateFlow

enum class TtsState { IDLE, PLAYING, PAUSED }

data class TtsVoice(
    val id: String,
    val name: String,
    val language: String,
)

/**
 * Native platform Text-to-Speech (TTS) audio Bible reader (PS.7 upgraded):
 * - Android: android.speech.tts.TextToSpeech
 * - iOS: AVFoundation.AVSpeechSynthesizer + AVSpeechSynthesizerDelegateProtocol
 */
expect class BibleTtsPlayer {
    val isSpeaking: StateFlow<Boolean>
    val ttsState: StateFlow<TtsState>
    val currentVerseNumber: StateFlow<Int?>
    val speechRate: StateFlow<Float>
    val availableVoices: StateFlow<List<TtsVoice>>
    val selectedVoiceId: StateFlow<String?>

    fun speakChapter(verses: List<Pair<Int, String>>, startVerse: Int = 1, speechRate: Float = 1.0f)
    fun pause()
    fun resume()
    fun setRate(rate: Float)
    fun setVoice(voiceId: String)
    fun skipNext()
    fun skipPrevious()
    fun stop()
    fun shutdown()
}
