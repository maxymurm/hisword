package com.adventdigital.hisword.ui.screens.study

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.russhwolf.settings.Settings
import com.adventdigital.hisword.data.andbible.AndBibleStore
import com.adventdigital.hisword.data.andbible.WindowDocType
import com.adventdigital.hisword.data.andbible.WindowPaneEntity
import com.adventdigital.hisword.data.andbible.WorkspaceEntity
import com.adventdigital.hisword.ui.screens.bible.BibleReaderScreen
import com.adventdigital.hisword.ui.screens.bible.SplitReaderScreen
import kotlinx.datetime.Clock
import org.koin.compose.koinInject

private val WORKSPACE_COLORS = listOf(
    0xFF4F46E5L,
    0xFF0F766EL,
    0xFF1D4ED8L,
    0xFFB45309L,
    0xFF9333EAL,
    0xFFBE123CL,
    0xFF15803DL,
    0xFF334155L,
)

/**
 * Unlimited Named Workspaces & Multi-Window Split Manager (AN.5 + AN.6 — AndBible parity):
 * - Unlimited named/ordered persisted workspaces with color tint, reorder ▲/▼, transactional Clone, Delete
 * - Arbitrary N-pane window manager per workspace (Bible, Commentary, Dictionary, GenBook, Compare, MyNotes, StudyPad, Memorize)
 * - Pin / Minimize / Maximize states, 6 independent Sync Groups (1–6), Dedicated Links Window toggle
 * - 1-tap open into multi-window reader
 */
class WorkspaceScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val settings: Settings = koinInject()
        val workspaces by AndBibleStore.workspaces.collectAsState()
        val activeWorkspaceId by AndBibleStore.activeWorkspaceId.collectAsState()

        var showCreateDialog by remember { mutableStateOf(false) }
        var editingWorkspace by remember { mutableStateOf<WorkspaceEntity?>(null) }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Workspaces (${workspaces.size})") },
                    navigationIcon = {
                        TextButton(onClick = { navigator.pop() }) { Text("\u2190 Back") }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                )
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(onClick = { showCreateDialog = true }) {
                    Text("+ New Workspace")
                }
            },
        ) { padding ->
            LazyColumn(
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(workspaces, key = { _, ws -> ws.id }) { index, ws ->
                    val isActive = ws.id == activeWorkspaceId
                    val tint = Color(ws.workspaceColorArgb)

                    Card(
                        modifier = Modifier.fillMaxWidth().clickable {
                            AndBibleStore.setActiveWorkspace(settings, ws.id)
                            if (ws.windows.size <= 1 && ws.windows.firstOrNull()?.docType == WindowDocType.BIBLE) {
                                navigator.push(BibleReaderScreen())
                            } else {
                                navigator.push(SplitReaderScreen())
                            }
                        },
                        colors = CardDefaults.cardColors(
                            containerColor = if (isActive) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                        ),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(tint))
                                    Column {
                                        Text(
                                            ws.name + if (isActive) " (Active)" else "",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            ws.contentsSummary(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                        )
                                    }
                                }
                                Text(
                                    "${ws.windows.size} win",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            // Window chips bar (showing Pin, Minimize, Links, Sync Group 1-6)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(ws.windows, key = { it.id }) { win ->
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (win.isMinimized) MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)
                                        else MaterialTheme.colorScheme.surface,
                                    ) {
                                        val badges = buildString {
                                            if (win.isLinksWindow) append("\uD83D\uDD17 ")
                                            if (win.isPinned) append("\uD83D\uDCCC")
                                            if (win.isMinimized) append("[Min] ")
                                            append(win.docType.label)
                                            if (win.syncGroup > 0) append(" [G${win.syncGroup}]")
                                        }
                                        Text(
                                            badges,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    TextButton(
                                        onClick = { AndBibleStore.moveWorkspace(settings, index, -1) },
                                        enabled = index > 0,
                                        contentPadding = PaddingValues(horizontal = 6.dp),
                                    ) { Text("\u25B2") }
                                    TextButton(
                                        onClick = { AndBibleStore.moveWorkspace(settings, index, 1) },
                                        enabled = index < workspaces.lastIndex,
                                        contentPadding = PaddingValues(horizontal = 6.dp),
                                    ) { Text("\u25BC") }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(
                                        onClick = { editingWorkspace = ws },
                                        contentPadding = PaddingValues(horizontal = 8.dp),
                                    ) { Text("Windows") }
                                    TextButton(
                                        onClick = { AndBibleStore.cloneWorkspace(settings, ws.id) },
                                        contentPadding = PaddingValues(horizontal = 8.dp),
                                    ) { Text("Clone") }
                                    if (workspaces.size > 1) {
                                        TextButton(
                                            onClick = { AndBibleStore.deleteWorkspace(settings, ws.id) },
                                            contentPadding = PaddingValues(horizontal = 8.dp),
                                        ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showCreateDialog) {
            var name by remember { mutableStateOf("") }
            var selectedColor by remember { mutableStateOf(WORKSPACE_COLORS.first()) }
            AlertDialog(
                onDismissRequest = { showCreateDialog = false },
                title = { Text("Create Workspace") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Workspace Name") },
                            placeholder = { Text("e.g. Sermon Prep, Greek Study") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text("Toolbar Accent Color", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(WORKSPACE_COLORS) { argb ->
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(Color(argb))
                                        .clickable { selectedColor = argb },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (selectedColor == argb) Text("\u2713", color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = name.isNotBlank(),
                        onClick = {
                            val created = AndBibleStore.createWorkspace(settings, name, selectedColor)
                            AndBibleStore.setActiveWorkspace(settings, created.id)
                            showCreateDialog = false
                        },
                    ) { Text("Create") }
                },
                dismissButton = {
                    TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
                },
            )
        }

        editingWorkspace?.let { target ->
            val currentWs = workspaces.find { it.id == target.id } ?: target
            WorkspaceWindowsEditorDialog(
                workspace = currentWs,
                onUpdate = { updated -> AndBibleStore.updateWorkspace(settings, updated) },
                onDismiss = { editingWorkspace = null },
            )
        }
    }
}

@Composable
private fun WorkspaceWindowsEditorDialog(
    workspace: WorkspaceEntity,
    onUpdate: (WorkspaceEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${workspace.name} — Windows (${workspace.windows.size})") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Auto-Pin New Windows", style = MaterialTheme.typography.bodySmall)
                    Switch(
                        checked = workspace.autoPin,
                        onCheckedChange = { onUpdate(workspace.copy(autoPin = it)) },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Reverse Split Orientation", style = MaterialTheme.typography.bodySmall)
                    Switch(
                        checked = workspace.reverseSplitMode,
                        onCheckedChange = { onUpdate(workspace.copy(reverseSplitMode = it)) },
                    )
                }

                Text("Add Window Pane:", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(WindowDocType.entries) { type ->
                        AssistChip(
                            onClick = {
                                val newWin = WindowPaneEntity(
                                    id = "win_${Clock.System.now().toEpochMilliseconds()}",
                                    docType = type,
                                    isPinned = workspace.autoPin,
                                    syncGroup = 1,
                                )
                                onUpdate(workspace.copy(windows = workspace.windows + newWin))
                            },
                            label = { Text("+ ${type.label}") },
                        )
                    }
                }

                HorizontalDivider()

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(workspace.windows, key = { it.id }) { win ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "${win.docType.label} (${win.moduleKey})",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    if (workspace.windows.size > 1) {
                                        TextButton(
                                            onClick = {
                                                onUpdate(workspace.copy(windows = workspace.windows.filterNot { it.id == win.id }))
                                            },
                                            contentPadding = PaddingValues(horizontal = 4.dp),
                                        ) { Text("\u00D7", color = MaterialTheme.colorScheme.error) }
                                    }
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    item {
                                        FilterChip(
                                            selected = win.isPinned,
                                            onClick = {
                                                onUpdate(
                                                    workspace.copy(
                                                        windows = workspace.windows.map {
                                                            if (it.id == win.id) it.copy(isPinned = !it.isPinned) else it
                                                        },
                                                    ),
                                                )
                                            },
                                            label = { Text("Pin") },
                                        )
                                    }
                                    item {
                                        FilterChip(
                                            selected = win.isMinimized,
                                            onClick = {
                                                onUpdate(
                                                    workspace.copy(
                                                        windows = workspace.windows.map {
                                                            if (it.id == win.id) it.copy(isMinimized = !it.isMinimized) else it
                                                        },
                                                    ),
                                                )
                                            },
                                            label = { Text("Min") },
                                        )
                                    }
                                    item {
                                        FilterChip(
                                            selected = win.isLinksWindow,
                                            onClick = {
                                                onUpdate(
                                                    workspace.copy(
                                                        windows = workspace.windows.map {
                                                            if (it.id == win.id) it.copy(isLinksWindow = !it.isLinksWindow) else it
                                                        },
                                                    ),
                                                )
                                            },
                                            label = { Text("Links") },
                                        )
                                    }
                                    item {
                                        AssistChip(
                                            onClick = {
                                                val nextGroup = (win.syncGroup + 1) % 7
                                                onUpdate(
                                                    workspace.copy(
                                                        windows = workspace.windows.map {
                                                            if (it.id == win.id) it.copy(syncGroup = nextGroup) else it
                                                        },
                                                    ),
                                                )
                                            },
                                            label = { Text(if (win.syncGroup == 0) "Unsynced" else "Group ${win.syncGroup}") },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        },
    )
}
