package com.adventdigital.hisword.ui.screens.study

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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

data class PassageStats(
    val totalWords: Int,
    val uniqueWords: Int,
    val totalChars: Int,
    val sentenceCount: Int,
    val avgWordLength: Double,
    val topWords: List<Pair<String, Int>>,
)

object VerseStatisticsAnalyzer {
    private val STOP_WORDS = setOf(
        "the", "and", "of", "to", "in", "that", "he", "for", "it", "with", "as", "his", "on", "be",
        "at", "by", "i", "this", "had", "not", "are", "but", "from", "or", "have", "an", "they",
        "which", "one", "you", "were", "her", "all", "she", "there", "would", "their", "we", "him",
        "been", "has", "when", "who", "will", "no", "if", "out", "so", "said", "what", "up", "its",
        "about", "into", "than", "them", "can", "only", "other", "new", "some", "could", "time",
        "these", "two", "may", "then", "do", "first", "any", "my", "now", "such", "like", "our",
        "unto", "shall", "thy", "thee", "thou", "ye", "hath", "was", "is", "a",
    )

    fun analyze(text: String, excludeStopWords: Boolean = true): PassageStats {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return PassageStats(0, 0, 0, 0, 0.0, emptyList())

        val tokens = Regex("[a-zA-Z'’-]+").findAll(cleaned.lowercase())
            .map { it.value.trim('\'', '’', '-') }
            .filter { it.isNotEmpty() }
            .toList()
        val sentences = cleaned.split(Regex("[.!?]+")).count { it.isNotBlank() }.coerceAtLeast(1)
        val filtered = if (excludeStopWords) tokens.filter { it !in STOP_WORDS && it.length >= 2 } else tokens
        val freq = filtered.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(20).map { it.key to it.value }
        val avgLen = if (tokens.isEmpty()) 0.0 else tokens.sumOf { it.length }.toDouble() / tokens.size

        return PassageStats(
            totalWords = tokens.size,
            uniqueWords = tokens.toSet().size,
            totalChars = cleaned.length,
            sentenceCount = sentences,
            avgWordLength = avgLen,
            topWords = freq,
        )
    }
}

/**
 * Passage & Verse Statistics Analyzer Screen (PS.8).
 */
class VerseStatisticsScreen(
    private val initialTitle: String = "Passage Analysis",
    private val initialText: String = "In the beginning God created the heaven and the earth. And the earth was without form, and void; and darkness was upon the face of the deep. And the Spirit of God moved upon the face of the waters. And God said, Let there be light: and there was light.",
) : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        var text by remember { mutableStateOf(initialText) }
        var excludeStopWords by remember { mutableStateOf(true) }
        val stats = remember(text, excludeStopWords) { VerseStatisticsAnalyzer.analyze(text, excludeStopWords) }
        val maxFreq = stats.topWords.firstOrNull()?.second?.coerceAtLeast(1) ?: 1

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(initialTitle) },
                    navigationIcon = {
                        TextButton(onClick = { navigator.pop() }) { Text("\u2190") }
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
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text("Passage text to analyze") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile("Words", stats.totalWords.toString(), Modifier.weight(1f))
                        StatTile("Unique", stats.uniqueWords.toString(), Modifier.weight(1f))
                        StatTile("Chars", stats.totalChars.toString(), Modifier.weight(1f))
                        StatTile("Sentences", stats.sentenceCount.toString(), Modifier.weight(1f))
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Avg word length: ${(stats.avgWordLength * 10).toInt() / 10.0} chars",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        FilterChip(
                            selected = excludeStopWords,
                            onClick = { excludeStopWords = !excludeStopWords },
                            label = { Text("Filter stop-words") },
                        )
                    }
                }

                item {
                    Text("Word Frequency", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }

                items(stats.topWords, key = { it.first }) { (word, count) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(word, modifier = Modifier.width(100.dp), style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(10.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(count.toFloat() / maxFreq.toFloat())
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                        }
                        Text(count.toString(), modifier = Modifier.width(28.dp), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
