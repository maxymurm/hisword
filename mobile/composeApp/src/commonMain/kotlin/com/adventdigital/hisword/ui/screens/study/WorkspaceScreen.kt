package com.adventdigital.hisword.ui.screens.study

import androidx.compose.foundation.clickable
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
import com.russhwolf.settings.Settings
import com.adventdigital.hisword.ui.screens.bible.BibleReaderScreen
import com.adventdigital.hisword.ui.screens.bible.SplitReaderScreen
import org.koin.compose.koinInject

data class StudyWorkspacePreset(
    val id: String,
    val title: String,
    val description: String,
    val paneCount: Int,
    val interleaved: Boolean = false,
)

/**
 * Multi-Pane Study Workspaces Screen (PS.8):
 * Presets for 1-pane Focused Reading, 2-pane Parallel / Commentary, 3-pane Translation Compare,
 * Interleaved Phone Parallel, and Sermon Prep StudyPad.
 */
class WorkspaceScreen : Screen {

    private val presets = listOf(
        StudyWorkspacePreset("focused", "Focused Reading", "Single-pane distraction-free Scripture reader", 1),
        StudyWorkspacePreset("dual_parallel", "Dual Parallel Bible", "Two Bible versions side-by-side with bidirectional scroll sync", 2),
        StudyWorkspacePreset("triple_compare", "3-Pane Translation Studio", "Compare 3 parallel translations or Bible + Commentary simultaneously", 3),
        StudyWorkspacePreset("interleaved", "Phone Interleaved Parallel", "Verse-by-verse interleaved translations ideal for narrow phone screens", 2, interleaved = true),
        StudyWorkspacePreset("sermon_prep", "Sermon Prep & Notes", "Jump straight to StudyPad research notebook with [[verse]] backlinks", 1),
    )

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val settings: Settings = koinInject()
        var activeId by remember { mutableStateOf(settings.getString("active_workspace_preset", "focused")) }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Study Workspaces") },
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
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(presets, key = { it.id }) { preset ->
                    val isActive = preset.id == activeId
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                activeId = preset.id
                                settings.putString("active_workspace_preset", preset.id)
                                when (preset.id) {
                                    "focused" -> navigator.push(BibleReaderScreen())
                                    "dual_parallel" -> navigator.push(SplitReaderScreen(initialPaneCount = 2, initialInterleaved = false))
                                    "triple_compare" -> navigator.push(SplitReaderScreen(initialPaneCount = 3, initialInterleaved = false))
                                    "interleaved" -> navigator.push(SplitReaderScreen(initialPaneCount = 2, initialInterleaved = true))
                                    "sermon_prep" -> navigator.push(StudyPadScreen())
                                }
                            },
                        colors = CardDefaults.cardColors(
                            containerColor = if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        ),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(preset.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                if (isActive) Text("Active", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            Text(preset.description, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}
