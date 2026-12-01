package com.adventdigital.hisword.ui.screens.study

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.russhwolf.settings.Settings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

enum class MemorizationMode(val label: String) {
    WORD_BLUR("Word Blur"),
    WORD_SCRAMBLE("Word Scramble"),
    FIRST_LETTER("First Letter"),
    TYPE_IN("Type-In"),
    FLASHCARD("Flashcard"),
}

data class MemoryVerseItem(
    val reference: String,
    val text: String,
)

/**
 * Scripture Memorization Studio (PS.9 + AN.10 — AndBible WordBlur & WordScramble parity):
 * - Word Blur with 5 progressive blur levels + 2-second temporary auto-reblur peek
 * - Interactive Word Scramble tile-assembly puzzle with duplicate word counts & hold-to-peek
 * - First-Letter hints, Type-In live accuracy %, and Flashcard flip
 * - Accepts optional `initialReference` + `initialText` directly from `BibleReaderScreen` selection
 * - Persists mastered references in Settings
 */
class MemorizationScreen(
    private val initialReference: String? = null,
    private val initialText: String? = null,
) : Screen {

    @OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val settings: Settings = koinInject()
        val scope = rememberCoroutineScope()

        val starterVerses = remember(initialReference, initialText) {
            val base = BUILTIN_MEMORY_VERSES.toMutableList()
            if (!initialReference.isNullOrBlank() && !initialText.isNullOrBlank()) {
                base.add(0, MemoryVerseItem(initialReference, initialText))
            }
            base
        }

        var selectedVerse by remember { mutableStateOf(starterVerses.first()) }
        var mode by remember { mutableStateOf(MemorizationMode.WORD_BLUR) }
        var blurLevel by remember { mutableStateOf(2) } // 1..5
        var peekingIndices by remember { mutableStateOf<Set<Int>>(emptySet()) }
        var placedCount by remember { mutableStateOf(0) }
        var wrongTile by remember { mutableStateOf<String?>(null) }
        var showPeekOverlay by remember { mutableStateOf(false) }
        var typedInput by remember { mutableStateOf("") }
        var flashcardFlipped by remember { mutableStateOf(false) }
        var masteredRefs by remember {
            mutableStateOf(
                settings.getStringOrNull(KEY_MASTERED_REFS)?.split("|")?.filter { it.isNotBlank() }?.toSet() ?: emptySet(),
            )
        }

        val words = remember(selectedVerse) {
            selectedVerse.text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        }
        val blurredIndices = remember(words, blurLevel) {
            computeBlurredWordIndices(words.size, blurLevel)
        }
        val scrambleTiles = remember(words, placedCount) {
            buildScrambleTileCounts(words, placedCount)
        }

        LaunchedEffect(selectedVerse, mode) {
            placedCount = 0
            typedInput = ""
            flashcardFlipped = false
            peekingIndices = emptySet()
            showPeekOverlay = false
        }

        fun markMastered(ref: String) {
            val next = masteredRefs + ref
            masteredRefs = next
            settings.putString(KEY_MASTERED_REFS, next.joinToString("|"))
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Scripture Memorization") },
                    navigationIcon = {
                        TextButton(onClick = { navigator.pop() }) { Text("\u2190 Back") }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                )
            },
        ) { padding ->
            LazyColumn(
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(starterVerses) { item ->
                            val isMastered = item.reference in masteredRefs
                            FilterChip(
                                selected = selectedVerse.reference == item.reference,
                                onClick = { selectedVerse = item },
                                label = { Text((if (isMastered) "\u2713 " else "") + item.reference) },
                            )
                        }
                    }
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(MemorizationMode.entries) { m ->
                            FilterChip(
                                selected = mode == m,
                                onClick = { mode = m },
                                label = { Text(m.label) },
                            )
                        }
                    }
                }

                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    selectedVerse.reference,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                if (selectedVerse.reference in masteredRefs) {
                                    Text("Mastered \u2713", style = MaterialTheme.typography.labelMedium, color = Color(0xFF2E7D32))
                                }
                            }

                            when (mode) {
                                MemorizationMode.WORD_BLUR -> {
                                    Text("Blur Level: $blurLevel / 5 (Tap any hidden word to peek for 2 seconds)", style = MaterialTheme.typography.labelSmall)
                                    Slider(
                                        value = blurLevel.toFloat(),
                                        onValueChange = { blurLevel = it.toInt().coerceIn(1, 5) },
                                        valueRange = 1f..5f,
                                        steps = 3,
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        words.forEachIndexed { idx, word ->
                                            val hidden = idx in blurredIndices && idx !in peekingIndices
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = if (hidden) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent,
                                                modifier = Modifier.clickable {
                                                    if (hidden) {
                                                        peekingIndices = peekingIndices + idx
                                                        scope.launch {
                                                            delay(2000)
                                                            peekingIndices = peekingIndices - idx
                                                        }
                                                    }
                                                },
                                            ) {
                                                Text(
                                                    text = if (hidden) "\u2588".repeat(word.length.coerceIn(3, 8)) else word,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = if (hidden) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                                    else MaterialTheme.colorScheme.onSurface,
                                                )
                                            }
                                        }
                                    }
                                }

                                MemorizationMode.WORD_SCRAMBLE -> {
                                    val completed = placedCount >= words.size
                                    LaunchedEffect(completed) {
                                        if (completed && words.isNotEmpty()) markMastered(selectedVerse.reference)
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = if (showPeekOverlay) {
                                                selectedVerse.text
                                            } else {
                                                val placed = words.take(placedCount).joinToString(" ")
                                                if (completed) "$placed \u2713" else "$placed ___"
                                            },
                                            modifier = Modifier.padding(12.dp),
                                            style = MaterialTheme.typography.bodyLarge,
                                        )
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        scrambleTiles.forEach { (token, count) ->
                                            val isWrong = wrongTile == token
                                            FilledTonalButton(
                                                onClick = {
                                                    if (placedCount < words.size && words[placedCount] == token) {
                                                        placedCount++
                                                        wrongTile = null
                                                    } else {
                                                        wrongTile = token
                                                        scope.launch {
                                                            delay(450)
                                                            if (wrongTile == token) wrongTile = null
                                                        }
                                                    }
                                                },
                                                colors = ButtonDefaults.filledTonalButtonColors(
                                                    containerColor = if (isWrong) MaterialTheme.colorScheme.errorContainer
                                                    else MaterialTheme.colorScheme.secondaryContainer,
                                                ),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            ) {
                                                Text(if (count > 1) "$token \u00D7$count" else token)
                                            }
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = {
                                            showPeekOverlay = true
                                            scope.launch {
                                                delay(2000)
                                                showPeekOverlay = false
                                            }
                                        }) { Text("Peek 2s") }
                                        OutlinedButton(onClick = { placedCount = 0 }) { Text("Reset") }
                                    }
                                }

                                MemorizationMode.FIRST_LETTER -> {
                                    val hinted = words.joinToString(" ") { w ->
                                        if (w.length > 1) w.first() + "_".repeat((w.length - 1).coerceAtMost(5)) else w
                                    }
                                    Text(
                                        hinted,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontFamily = FontFamily.Monospace,
                                    )
                                }

                                MemorizationMode.TYPE_IN -> {
                                    val accuracy = computeTypeRecallAccuracy(words, typedInput)
                                    LaunchedEffect(accuracy) {
                                        if (accuracy >= 95 && typedInput.length > 10) markMastered(selectedVerse.reference)
                                    }
                                    OutlinedTextField(
                                        value = typedInput,
                                        onValueChange = { typedInput = it },
                                        label = { Text("Type verse from memory...") },
                                        minLines = 3,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text("Accuracy: $accuracy%", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                        TextButton(onClick = { typedInput = "" }) { Text("Clear") }
                                    }
                                }

                                MemorizationMode.FLASHCARD -> {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 140.dp)
                                            .clickable { flashcardFlipped = !flashcardFlipped },
                                    ) {
                                        Box(modifier = Modifier.padding(20.dp), contentAlignment = Alignment.Center) {
                                            Text(
                                                text = if (flashcardFlipped) selectedVerse.text else "${selectedVerse.reference}\n\n(Tap to reveal verse)",
                                                style = MaterialTheme.typography.titleMedium,
                                                textAlign = TextAlign.Center,
                                            )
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

    companion object {
        private const val KEY_MASTERED_REFS = "hisword_memorized_refs"

        val BUILTIN_MEMORY_VERSES = listOf(
            MemoryVerseItem("John 3:16", "For God so loved the world, that he gave his only begotten Son, that whosoever believeth in him should not perish, but have everlasting life."),
            MemoryVerseItem("Psalm 23:1", "The LORD is my shepherd; I shall not want."),
            MemoryVerseItem("Proverbs 3:5-6", "Trust in the LORD with all thine heart; and lean not unto thine own understanding. In all thy ways acknowledge him, and he shall direct thy paths."),
            MemoryVerseItem("Romans 8:28", "And we know that all things work together for good to them that love God, to them who are the called according to his purpose."),
            MemoryVerseItem("Philippians 4:13", "I can do all things through Christ which strengtheneth me."),
            MemoryVerseItem("Psalm 119:105", "Thy word is a lamp unto my feet, and a light unto my path."),
        )

        fun computeBlurredWordIndices(wordCount: Int, level: Int): Set<Int> {
            val clamped = level.coerceIn(1, 5)
            val ratio = clamped * 0.2f
            return (0 until wordCount).filter { idx ->
                clamped >= 5 || (((idx * 37 + 13) % 100) / 100f) < ratio
            }.toSet()
        }

        fun buildScrambleTileCounts(words: List<String>, placedCount: Int): List<Pair<String, Int>> {
            return words.drop(placedCount.coerceIn(0, words.size))
                .groupingBy { it }
                .eachCount()
                .entries
                .sortedBy { it.key.lowercase() }
                .map { it.key to it.value }
        }

        fun computeTypeRecallAccuracy(expectedWords: List<String>, typed: String): Int {
            if (expectedWords.isEmpty()) return 0
            val cleanExpected = expectedWords.map { it.lowercase().filter { c -> c.isLetterOrDigit() } }
            val cleanTyped = typed.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
                .map { it.lowercase().filter { c -> c.isLetterOrDigit() } }
            if (cleanTyped.isEmpty()) return 0
            var hits = 0
            cleanTyped.forEachIndexed { idx, w ->
                if (idx < cleanExpected.size && cleanExpected[idx] == w) hits++
            }
            return ((hits * 100) / expectedWords.size).coerceIn(0, 100)
        }
    }
}
