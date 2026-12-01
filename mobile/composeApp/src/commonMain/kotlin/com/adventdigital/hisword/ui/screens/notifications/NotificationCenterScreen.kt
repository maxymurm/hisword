package com.adventdigital.hisword.ui.screens.notifications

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

data class AppNotificationItem(
    val id: String,
    val title: String,
    val body: String,
    val category: String,
    val timestamp: String,
    val isRead: Boolean = false,
)

object NotificationInboxStore {
    private val _items = kotlinx.coroutines.flow.MutableStateFlow(
        listOf(
            AppNotificationItem("welcome", "Welcome to HisWord", "Your offline SWORD library (KJV, MHCC, Strong's & Robinson) is ready for study.", "System", "Today"),
            AppNotificationItem("votd", "Daily Verse Reminder", "Tap to meditate on today's Verse of the Day.", "Devotion", "Today"),
            AppNotificationItem("sync_info", "Offline-First Study", "All bookmarks, highlights & notes work 100% offline. Enable Cloud Sync anytime in Settings.", "Sync", "Today"),
        ),
    )
    val items: kotlinx.coroutines.flow.StateFlow<List<AppNotificationItem>> = _items

    fun markRead(id: String) {
        _items.value = _items.value.map { if (it.id == id) it.copy(isRead = true) else it }
    }

    fun markAllRead() {
        _items.value = _items.value.map { it.copy(isRead = true) }
    }

    fun clearAll() {
        _items.value = emptyList()
    }
}

/**
 * In-App Notification Center Screen (PS.13).
 */
class NotificationCenterScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val items by NotificationInboxStore.items.collectAsState()

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Notifications") },
                    navigationIcon = {
                        TextButton(onClick = { navigator.pop() }) { Text("\u2190") }
                    },
                    actions = {
                        if (items.isNotEmpty()) {
                            TextButton(onClick = { NotificationInboxStore.markAllRead() }) { Text("Read All") }
                            TextButton(onClick = { NotificationInboxStore.clearAll() }) { Text("Clear") }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                )
            },
        ) { padding ->
            if (items.isEmpty()) {
                Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No notifications", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.padding(padding).fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(items, key = { it.id }) { item ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { NotificationInboxStore.markRead(item.id) },
                            colors = CardDefaults.cardColors(
                                containerColor = if (item.isRead) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.secondaryContainer,
                            ),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = if (item.isRead) FontWeight.Normal else FontWeight.Bold)
                                    Text("${item.category} · ${item.timestamp}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                Text(item.body, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
