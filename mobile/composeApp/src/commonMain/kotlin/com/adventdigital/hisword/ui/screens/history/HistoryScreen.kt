package com.adventdigital.hisword.ui.screens.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.adventdigital.hisword.data.repository.HistoryRepository
import com.adventdigital.hisword.data.repository.ReadingHistoryItem
import com.adventdigital.hisword.ui.screens.bible.BibleReaderScreen
import com.adventdigital.hisword.ui.screens.bible.BibleReaderViewModel
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.koinInject

/**
 * Date-grouped Reading History screen (Today / Yesterday / Earlier) with delete & clear-all.
 */
class HistoryScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val historyRepo: HistoryRepository = koinInject()
        var items by remember { mutableStateOf(historyRepo.getRecentHistory(200)) }
        var showClearDialog by remember { mutableStateOf(false) }

        val todayStr = remember {
            Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date.toString()
        }
        val yesterdayStr = remember {
            val todayEpoch = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date.toEpochDays()
            kotlinx.datetime.LocalDate.fromEpochDays(todayEpoch - 1).toString()
        }

        val grouped = remember(items) {
            val today = mutableListOf<ReadingHistoryItem>()
            val yesterday = mutableListOf<ReadingHistoryItem>()
            val earlier = mutableListOf<ReadingHistoryItem>()
            items.forEach { entry ->
                val day = entry.visitedAt.take(10)
                when (day) {
                    todayStr -> today += entry
                    yesterdayStr -> yesterday += entry
                    else -> earlier += entry
                }
            }
            listOf(
                "Today" to today,
                "Yesterday" to yesterday,
                "Earlier" to earlier,
            ).filter { it.second.isNotEmpty() }
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Reading History") },
                    navigationIcon = {
                        TextButton(onClick = { navigator.pop() }) { Text("\u2190") }
                    },
                    actions = {
                        if (items.isNotEmpty()) {
                            TextButton(onClick = { showClearDialog = true }) {
                                Text("Clear All")
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                )
            },
        ) { padding ->
            if (items.isEmpty()) {
                Box(
                    modifier = Modifier.padding(padding).fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No reading history yet", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Chapters you read will automatically appear here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.padding(padding).fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    grouped.forEach { (section, entries) ->
                        item(key = "hdr_$section") {
                            Text(
                                text = section,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                            )
                        }
                        items(entries, key = { it.id }) { entry ->
                            val bookName = BibleReaderViewModel.getBookName(entry.bookId)
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        navigator.push(BibleReaderScreen(initialAri = entry.ari))
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "$bookName ${entry.chapter}" + if (entry.verse > 1) ":${entry.verse}" else "",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = "${entry.moduleKey.ifBlank { "Bible" }} · ${entry.visitedAt.replace('T', ' ').take(16)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    TextButton(
                                        onClick = {
                                            historyRepo.deleteEntry(entry.id)
                                            items = historyRepo.getRecentHistory(200)
                                        },
                                    ) {
                                        Text("Remove", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showClearDialog) {
            AlertDialog(
                onDismissRequest = { showClearDialog = false },
                title = { Text("Clear Reading History") },
                text = { Text("Remove all entries from your reading history?") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            historyRepo.clearAll()
                            items = emptyList()
                            showClearDialog = false
                        },
                    ) {
                        Text("Clear", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
                },
            )
        }
    }
}
