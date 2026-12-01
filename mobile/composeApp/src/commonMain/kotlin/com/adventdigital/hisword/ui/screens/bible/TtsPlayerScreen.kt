package com.adventdigital.hisword.ui.screens.bible

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.adventdigital.hisword.util.BibleTtsPlayer
import com.adventdigital.hisword.util.TtsState
import org.koin.compose.koinInject

/**
 * Dedicated Audio / TTS Bible Player screen (PS.7):
 * - Auto-scrolls to the currently spoken verse with highlight
 * - Play / Pause / Resume / Stop / Prev / Next verse skip
 * - Live speech rate slider (0.5x – 2.5x)
 * - Voice selector dialog
 */
class TtsPlayerScreen(
    private val title: String,
    private val verses: List<Pair<Int, String>>,
    private val initialVerse: Int = 1,
) : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val ttsPlayer: BibleTtsPlayer = koinInject()
        val ttsState by ttsPlayer.ttsState.collectAsState()
        val currentVerse by ttsPlayer.currentVerseNumber.collectAsState()
        val rate by ttsPlayer.speechRate.collectAsState()
        val voices by ttsPlayer.availableVoices.collectAsState()
        val selectedVoice by ttsPlayer.selectedVoiceId.collectAsState()
        var showVoices by remember { mutableStateOf(false) }

        val listState = rememberLazyListState()

        LaunchedEffect(currentVerse) {
            val v = currentVerse ?: return@LaunchedEffect
            val idx = verses.indexOfFirst { it.first == v }
            if (idx >= 0) listState.animateScrollToItem(idx)
        }

        val progress = remember(currentVerse, verses) {
            if (verses.isEmpty() || currentVerse == null) 0f
            else {
                val idx = verses.indexOfFirst { it.first == currentVerse }.coerceAtLeast(0)
                (idx + 1).toFloat() / verses.size.toFloat()
            }
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Listen — $title") },
                    navigationIcon = {
                        TextButton(onClick = { navigator.pop() }) { Text("\u2190") }
                    },
                    actions = {
                        if (voices.isNotEmpty()) {
                            TextButton(onClick = { showVoices = true }) { Text("Voice") }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                )
            },
            bottomBar = {
                Surface(shadowElevation = 8.dp, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = currentVerse?.let { "Verse $it of ${verses.size}" } ?: "Ready (${verses.size} verses)",
                                style = MaterialTheme.typography.labelMedium,
                            )
                            Text(
                                text = "Speed: ${(rate * 10).toInt() / 10.0}×",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Slider(
                            value = rate,
                            onValueChange = { ttsPlayer.setRate(it) },
                            valueRange = 0.5f..2.5f,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FilledTonalButton(onClick = { ttsPlayer.skipPrevious() }) { Text("\u23EE Prev") }
                            Button(
                                onClick = {
                                    when (ttsState) {
                                        TtsState.PLAYING -> ttsPlayer.pause()
                                        TtsState.PAUSED -> ttsPlayer.resume()
                                        TtsState.IDLE -> ttsPlayer.speakChapter(verses, currentVerse ?: initialVerse, rate)
                                    }
                                },
                            ) {
                                Text(
                                    when (ttsState) {
                                        TtsState.PLAYING -> "Pause"
                                        TtsState.PAUSED -> "Resume"
                                        TtsState.IDLE -> "Play"
                                    },
                                )
                            }
                            OutlinedButton(onClick = { ttsPlayer.stop() }) { Text("Stop") }
                            FilledTonalButton(onClick = { ttsPlayer.skipNext() }) { Text("Next \u23ED") }
                        }
                    }
                }
            },
        ) { padding ->
            LazyColumn(
                state = listState,
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(verses, key = { it.first }) { (verseNum, text) ->
                    val isActive = verseNum == currentVerse
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isActive) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surface,
                            )
                            .clickable { ttsPlayer.speakChapter(verses, verseNum, rate) }
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "$verseNum",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
                        )
                    }
                }
            }
        }

        if (showVoices) {
            AlertDialog(
                onDismissRequest = { showVoices = false },
                title = { Text("Select TTS Voice") },
                text = {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(voices, key = { it.id }) { voice ->
                            ListItem(
                                headlineContent = { Text(voice.name) },
                                supportingContent = { Text(voice.language) },
                                trailingContent = {
                                    if (voice.id == selectedVoice) Text("\u2713", color = MaterialTheme.colorScheme.primary)
                                },
                                modifier = Modifier.clickable {
                                    ttsPlayer.setVoice(voice.id)
                                    showVoices = false
                                },
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showVoices = false }) { Text("Close") }
                },
            )
        }
    }
}
