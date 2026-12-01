package com.adventdigital.hisword.ui.screens.study

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.adventdigital.hisword.data.repository.SwordBibleReader
import com.adventdigital.hisword.ui.screens.bible.BibleReaderScreen
import com.adventdigital.hisword.util.Ari

object TskReverseIndex {
    // Forward cross-reference graph (key = "Osis ch:v" -> related refs)
    private val forwardLinks: Map<String, List<String>> = mapOf(
        "Gen 1:1" to listOf("John 1:1", "John 1:3", "Ps 33:6", "Heb 11:3", "Col 1:16", "Rev 4:11"),
        "Gen 3:15" to listOf("Rom 16:20", "Gal 4:4", "Rev 12:17", "1John 3:8"),
        "Exod 20:8" to listOf("Gen 2:2", "Deut 5:12", "Isa 58:13", "Mark 2:27", "Heb 4:9"),
        "Ps 23:1" to listOf("John 10:11", "Isa 40:11", "Ezek 34:11", "1Pet 2:25", "Rev 7:17"),
        "Isa 53:5" to listOf("1Pet 2:24", "Rom 4:25", "2Cor 5:21", "Matt 8:17"),
        "Jer 31:31" to listOf("Heb 8:8", "Heb 10:16", "Luke 22:20", "2Cor 3:6"),
        "Dan 7:13" to listOf("Matt 24:30", "Mark 14:62", "Rev 1:7", "Rev 14:14"),
        "John 1:1" to listOf("Gen 1:1", "Col 1:17", "1John 1:1", "Rev 19:13"),
        "John 3:16" to listOf("Rom 5:8", "1John 4:9", "Eph 2:4", "Rom 8:32"),
        "Rom 3:23" to listOf("Rom 6:23", "Isa 53:6", "1John 1:8", "Eccl 7:20"),
        "Rom 8:28" to listOf("Gen 50:20", "Eph 1:11", "Jer 29:11"),
        "Eph 2:8" to listOf("Rom 3:24", "Titus 3:5", "2Tim 1:9"),
        "Heb 11:1" to listOf("Rom 8:24", "2Cor 5:7", "2Cor 4:18"),
        "Rev 14:6" to listOf("Matt 24:14", "Gen 1:1", "Exod 20:11"),
        "Rev 21:4" to listOf("Isa 25:8", "Isa 65:19", "1Cor 15:26"),
    )

    val allKeys: List<String> = forwardLinks.keys.toList()

    fun getForward(ref: String): List<String> = forwardLinks[ref].orEmpty()

    /**
     * Reverse lookup: find all passages that point TO the given target reference.
     */
    fun getReverse(targetRef: String): List<String> =
        forwardLinks.entries.filter { (_, targets) ->
            targets.any { it.equals(targetRef, ignoreCase = true) }
        }.map { it.key }

    fun parseRefToAri(ref: String): Int? {
        val parts = ref.trim().split(" ")
        if (parts.size < 2) return null
        val bookId = SwordBibleReader.bookIdForOsis(parts[0]) ?: return null
        val cv = parts[1].split(":")
        val ch = cv.getOrNull(0)?.toIntOrNull() ?: return null
        val v = cv.getOrNull(1)?.toIntOrNull() ?: 1
        return Ari.encode(bookId, ch, v)
    }
}

/**
 * Treasury of Scripture Knowledge (TSK) Forward & Reverse Cross-Reference Explorer (PS.9).
 */
class TskScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        var query by remember { mutableStateOf("") }
        val filteredKeys = remember(query) {
            val q = query.trim().lowercase()
            if (q.isEmpty()) TskReverseIndex.allKeys
            else TskReverseIndex.allKeys.filter { key ->
                key.lowercase().contains(q) ||
                    TskReverseIndex.getForward(key).any { it.lowercase().contains(q) }
            }
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("TSK Cross-References") },
                    navigationIcon = {
                        TextButton(onClick = { navigator.pop() }) { Text("\u2190") }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                )
            },
        ) { padding ->
            Column(modifier = Modifier.padding(padding).fillMaxSize()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search verse ref (e.g. John 3:16, Gen 1:1)...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                )

                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(filteredKeys, key = { it }) { key ->
                        val forward = TskReverseIndex.getForward(key)
                        val reverse = TskReverseIndex.getReverse(key)
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(key, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    TextButton(onClick = {
                                        TskReverseIndex.parseRefToAri(key)?.let { navigator.push(BibleReaderScreen(initialAri = it)) }
                                    }) { Text("Open \u2192") }
                                }
                                Text("Forward Links (${forward.size})", style = MaterialTheme.typography.labelMedium)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    forward.forEach { ref ->
                                        AssistChip(
                                            onClick = {
                                                TskReverseIndex.parseRefToAri(ref)?.let { navigator.push(BibleReaderScreen(initialAri = it)) }
                                            },
                                            label = { Text(ref) },
                                        )
                                    }
                                }
                                if (reverse.isNotEmpty()) {
                                    Text("Reverse Links — Quoted/Referenced By (${reverse.size})", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        reverse.forEach { ref ->
                                            SuggestionChip(
                                                onClick = {
                                                    TskReverseIndex.parseRefToAri(ref)?.let { navigator.push(BibleReaderScreen(initialAri = it)) }
                                                },
                                                label = { Text(ref) },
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
}
