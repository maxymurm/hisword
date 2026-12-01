package com.adventdigital.hisword.ui.screens.study

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.adventdigital.hisword.ui.screens.history.HistoryScreen

private data class StudyToolItem(
    val title: String,
    val subtitle: String,
    val destination: () -> Screen,
)

/**
 * Unified Study & Reference Hub Screen (PS.9):
 * Central entry point to all advanced PocketSword / HisWord study tools.
 */
class StudyHubScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow

        val tools = listOf(
            StudyToolItem("Scripture Memorization", "Full, First-Letter, Word-Blur (0–100%) & Flashcard modes") { MemorizationScreen() },
            StudyToolItem("Verse & Passage Statistics", "Word frequency chart, unique words & stop-word filter") { VerseStatisticsScreen() },
            StudyToolItem("Study Workspaces", "Dual, 3-Pane, Interleaved Phone & Sermon Prep presets") { WorkspaceScreen() },
            StudyToolItem("Nave's Topical Bible", "Browse biblical themes with direct verse jump chips") { NavesTopicalScreen() },
            StudyToolItem("Bible Geography Atlas", "Biblical places, coordinates, regions & scripture links") { BibleGeographyScreen() },
            StudyToolItem("TSK Cross-References", "Forward & reverse cross-reference scripture graph") { TskScreen() },
            StudyToolItem("Reading Stats & Goals", "Daily chapter goals, streak & 7-day reading bar chart") { ReadingStatsScreen() },
            StudyToolItem("Reading History", "Date-grouped chapter history with quick jump") { HistoryScreen() },
            StudyToolItem("ePub & Literature Reader", "Read offline Christian classics & extracted ePub books") { EpubReaderScreen() },
            StudyToolItem("Word Study (Strong's)", "Hebrew & Greek lexicons with book distribution chart") { WordStudyScreen() },
            StudyToolItem("Dictionaries & Lexicons", "Browse all installed SWORD dictionaries") { DictionaryScreen() },
            StudyToolItem("General Books (GenBooks)", "SWORD confessions, catechisms & historical works") { GenBookScreen() },
            StudyToolItem("Parallel Passages", "Gospel harmonies & synoptic parallels") { ParallelPassagesScreen() },
            StudyToolItem("Study Pad", "Markdown research notebooks with [[verse]] backlinks") { StudyPadScreen() },
        )

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Study & Reference Hub") },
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
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(tools, key = { it.title }) { tool ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { navigator.push(tool.destination()) },
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(tool.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(tool.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
