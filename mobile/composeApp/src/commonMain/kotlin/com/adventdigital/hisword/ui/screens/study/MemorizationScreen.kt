package com.adventdigital.hisword.ui.screens.study

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow

private enum class MemorizationMode(val label: String) {
    FULL("Full Text"),
    FIRST_LETTER("First Letters"),
    WORD_BLUR("Word Blur"),
    FLASHCARD("Flashcard"),
}

private data class SampleMemoryVerse(val reference: String, val text: String)

private val DEFAULT_MEMORY_VERSES = listOf(
    SampleMemoryVerse("John 3:16", "For God so loved the world, that he gave his only begotten Son, that whosoever believeth in him should not perish, but have everlasting life."),
    SampleMemoryVerse("Psalm 23:1", "The LORD is my shepherd; I shall not want."),
    SampleMemoryVerse("Romans 8:28", "And we know that all things work together for good to them that love God, to them who are the called according to his purpose."),
    SampleMemoryVerse("Philippians 4:13", "I can do all things through Christ which strengtheneth me."),
    SampleMemoryVerse("Proverbs 3:5-6", "Trust in the LORD with all thine heart; and lean not unto thine own understanding. In all thy ways acknowledge him, and he shall direct thy paths."),
    SampleMemoryVerse("Isaiah 41:10", "Fear thou not; for I am with thee: be not dismayed; for I am thy God: I will strengthen thee; yea, I will help thee."),
)

/**
 * Scripture Memorization Studio (PS.8):
 * Supports Full Text, First-Letter mask, progressive Word-Blur (0–100%) with tap-to-reveal,
 * and Flashcard Q&A quiz mode.
 */
class MemorizationScreen(
    private val initialReference: String? = null,
    private val initialText: String? = null,
) : Screen {

    @OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val deck = remember(initialReference, initialText) {
            if (!initialReference.isNullOrBlank() && !initialText.isNullOrBlank()) {
                listOf(SampleMemoryVerse(initialReference, initialText)) + DEFAULT_MEMORY_VERSES
            } else {
                DEFAULT_MEMORY_VERSES
            }
        }
        var deckIndex by remember { mutableStateOf(0) }
        var mode by remember { mutableStateOf(MemorizationMode.FULL) }
        var blurPercent by remember { mutableStateOf(50f) }
        var revealedIndices by remember { mutableStateOf(setOf<Int>()) }
        var flashcardFlipped by remember { mutableStateOf(false) }

        val current = deck[deckIndex]
        val words = remember(current.text) { current.text.split(Regex("\\s+")).filter { it.isNotBlank() } }

        LaunchedEffect(deckIndex, mode, blurPercent) {
            revealedIndices = emptySet()
            flashcardFlipped = false
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Scripture Memorization") },
                    navigationIcon = {
                        TextButton(onClick = { navigator.pop() }) { Text("\u2190") }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                )
            },
        ) { padding ->
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Mode selector
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MemorizationMode.entries.forEach { m ->
                        FilterChip(
                            selected = mode == m,
                            onClick = { mode = m },
                            label = { Text(m.label) },
                        )
                    }
                }

                // Deck selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        enabled = deckIndex > 0,
                        onClick = { deckIndex-- },
                    ) { Text("\u25C0 Prev") }
                    Text(
                        "${current.reference} (${deckIndex + 1}/${deck.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    TextButton(
                        enabled = deckIndex < deck.lastIndex,
                        onClick = { deckIndex++ },
                    ) { Text("Next \u25B6") }
                }

                // Word Blur difficulty slider
                if (mode == MemorizationMode.WORD_BLUR) {
                    Column {
                        Text("Hidden Words: ${blurPercent.toInt()}% (tap any blank word to reveal)", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = blurPercent,
                            onValueChange = { blurPercent = it },
                            valueRange = 0f..100f,
                        )
                    }
                }

                // Card body
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 200.dp)
                            .clickable(enabled = mode == MemorizationMode.FLASHCARD) { flashcardFlipped = !flashcardFlipped }
                            .padding(20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        when (mode) {
                            MemorizationMode.FULL -> {
                                Text(current.text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Start)
                            }
                            MemorizationMode.FIRST_LETTER -> {
                                val masked = words.joinToString(" ") { w ->
                                    val firstLetterIdx = w.indexOfFirst { it.isLetter() }
                                    if (firstLetterIdx < 0) w
                                    else w.substring(0, firstLetterIdx + 1) + "_".repeat((w.length - firstLetterIdx - 1).coerceAtLeast(1))
                                }
                                Text(masked, style = MaterialTheme.typography.bodyLarge)
                            }
                            MemorizationMode.WORD_BLUR -> {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    words.forEachIndexed { idx, word ->
                                        val hashBucket = ((idx * 37 + 13) % 100)
                                        val shouldHide = hashBucket < blurPercent.toInt() && idx !in revealedIndices
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (shouldHide) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                                            modifier = Modifier.clickable(enabled = shouldHide) {
                                                revealedIndices = revealedIndices + idx
                                            },
                                        ) {
                                            Text(
                                                text = if (shouldHide) "•".repeat(word.length.coerceIn(3, 8)) else word,
                                                style = MaterialTheme.typography.bodyLarge,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            MemorizationMode.FLASHCARD -> {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    if (!flashcardFlipped) {
                                        Text(
                                            current.reference,
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Spacer(Modifier.height(10.dp))
                                        Text(
                                            "Recite from memory, then tap card to flip",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    } else {
                                        Text(current.text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
