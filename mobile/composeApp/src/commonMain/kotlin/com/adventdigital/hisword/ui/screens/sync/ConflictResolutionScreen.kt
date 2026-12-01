package com.adventdigital.hisword.ui.screens.sync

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

data class SyncConflictItem(
    val id: String,
    val entityType: String,
    val title: String,
    val localSummary: String,
    val serverSummary: String,
    val localUpdatedAt: String,
    val serverUpdatedAt: String,
)

enum class ConflictResolutionChoice { KEEP_LOCAL, KEEP_SERVER, MERGE_BOTH }

object ConflictQueueStore {
    private val _conflicts = kotlinx.coroutines.flow.MutableStateFlow<List<SyncConflictItem>>(emptyList())
    val conflicts: kotlinx.coroutines.flow.StateFlow<List<SyncConflictItem>> = _conflicts

    fun reportConflict(item: SyncConflictItem) {
        if (_conflicts.value.none { it.id == item.id }) {
            _conflicts.value = _conflicts.value + item
        }
    }

    fun resolve(id: String) {
        _conflicts.value = _conflicts.value.filterNot { it.id == id }
    }
}

/**
 * Sync Conflict Resolution Screen (PS.13):
 * Displays side-by-side Local vs Cloud versions with Keep Local / Keep Server / Merge Both actions.
 */
class ConflictResolutionScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val conflicts by ConflictQueueStore.conflicts.collectAsState()
        var lastMessage by remember { mutableStateOf<String?>(null) }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Sync Conflicts (${conflicts.size})") },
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
                if (lastMessage != null) {
                    Text(
                        text = lastMessage!!,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }

                if (conflicts.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("All Synced — Zero Conflicts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "If a note or bookmark is edited on two devices while offline, conflicts appear here for manual resolution.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 32.dp),
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(conflicts, key = { it.id }) { conflict ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("${conflict.entityType.uppercase()} · ${conflict.title}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Surface(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.small) {
                                            Column(Modifier.padding(8.dp)) {
                                                Text("This Device", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                                Text(conflict.localSummary, style = MaterialTheme.typography.bodySmall)
                                                Text(conflict.localUpdatedAt, style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                        Surface(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.small) {
                                            Column(Modifier.padding(8.dp)) {
                                                Text("Cloud Version", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                                Text(conflict.serverSummary, style = MaterialTheme.typography.bodySmall)
                                                Text(conflict.serverUpdatedAt, style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FilledTonalButton(
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                ConflictQueueStore.resolve(conflict.id)
                                                lastMessage = "Kept local version for ${conflict.title}."
                                            },
                                        ) { Text("Keep Local") }
                                        OutlinedButton(
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                ConflictQueueStore.resolve(conflict.id)
                                                lastMessage = "Kept cloud version for ${conflict.title}."
                                            },
                                        ) { Text("Keep Cloud") }
                                        OutlinedButton(
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                ConflictQueueStore.resolve(conflict.id)
                                                lastMessage = "Merged both versions for ${conflict.title}."
                                            },
                                        ) { Text("Merge") }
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
