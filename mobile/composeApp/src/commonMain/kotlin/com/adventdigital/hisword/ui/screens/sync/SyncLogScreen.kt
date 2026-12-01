package com.adventdigital.hisword.ui.screens.sync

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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.adventdigital.hisword.data.sync.SyncEventLog
import com.adventdigital.hisword.data.sync.SyncLogEntry
import com.adventdigital.hisword.data.sync.SyncLogLevel
import com.adventdigital.hisword.util.PlatformShareManager
import org.koin.compose.koinInject

/**
 * Diagnostic Sync Event Log viewer (AB.12), mirroring AndroidBible's `SyncLogActivity`:
 * displays up to 500 timestamped push/pull/conflict/error entries with level filtering,
 * clipboard export, share sheet export, and clear action.
 */
class SyncLogScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val entries by SyncEventLog.entries.collectAsState()
        val shareManager: PlatformShareManager = koinInject()
        val clipboard = LocalClipboardManager.current
        var levelFilter by remember { mutableStateOf<SyncLogLevel?>(null) }

        val visibleEntries = remember(entries, levelFilter) {
            if (levelFilter == null) entries else entries.filter { it.level == levelFilter }
        }

        fun formatLogText(list: List<SyncLogEntry>): String = buildString {
            appendLine("HisWord Sync Diagnostic Log (${list.size} entries)")
            appendLine("=".repeat(44))
            list.forEach { e ->
                appendLine("[${e.timestamp}] [${e.level.name}] [${e.category}] ${e.message}")
            }
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Sync Event Log (${visibleEntries.size})") },
                    navigationIcon = {
                        TextButton(onClick = { navigator.pop() }) { Text("\u2190 Back") }
                    },
                    actions = {
                        if (visibleEntries.isNotEmpty()) {
                            TextButton(onClick = {
                                clipboard.setText(AnnotatedString(formatLogText(visibleEntries)))
                            }) { Text("Copy") }
                            TextButton(onClick = {
                                shareManager.shareText(formatLogText(visibleEntries), "HisWord Sync Log")
                            }) { Text("Share") }
                            TextButton(onClick = { SyncEventLog.clear() }) { Text("Clear") }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                )
            },
        ) { padding ->
            Column(modifier = Modifier.padding(padding).fillMaxSize()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        FilterChip(
                            selected = levelFilter == null,
                            onClick = { levelFilter = null },
                            label = { Text("All (${entries.size})") },
                        )
                    }
                    items(SyncLogLevel.entries) { lvl ->
                        val count = entries.count { it.level == lvl }
                        FilterChip(
                            selected = levelFilter == lvl,
                            onClick = { levelFilter = if (levelFilter == lvl) null else lvl },
                            label = { Text("${lvl.name} ($count)") },
                        )
                    }
                }

                if (visibleEntries.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "No sync events recorded yet.\nTrigger Sync Now to view push/pull telemetry.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(visibleEntries) { entry ->
                            SyncLogCard(entry)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncLogCard(entry: SyncLogEntry) {
    val badgeColor = when (entry.level) {
        SyncLogLevel.INFO -> Color(0xFF1976D2)
        SyncLogLevel.SUCCESS -> Color(0xFF2E7D32)
        SyncLogLevel.WARNING -> Color(0xFFEF6C00)
        SyncLogLevel.ERROR -> Color(0xFFC62828)
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = badgeColor.copy(alpha = 0.16f),
                    ) {
                        Text(
                            entry.level.name,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor,
                        )
                    }
                    Text(
                        entry.category,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(
                    entry.timestamp.take(19).replace('T', ' '),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                entry.message,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
