package com.adventdigital.hisword.util

import kotlinx.coroutines.flow.StateFlow

/**
 * Native platform Text-to-Speech (TTS) audio Bible reader.
 * - Android: android.speech.tts.TextToSpeech
 * - iOS: AVFoundation.AVSpeechSynthesizer
 */
expect class BibleTtsPlayer {
    val isSpeaking: StateFlow<Boolean>
    val currentVerseNumber: StateFlow<Int?>

    fun speakChapter(verses: List<Pair<Int, String>>, startVerse: Int = 1, speechRate: Float = 1.0f)
    fun stop()
    fun shutdown()
}
