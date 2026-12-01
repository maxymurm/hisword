package com.adventdigital.hisword.ui.screens.bookmarks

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
import kotlinx.coroutines.launch
import com.adventdigital.hisword.domain.model.ProgressMark
import com.adventdigital.hisword.domain.repository.ProgressRepository
import com.adventdigital.hisword.ui.screens.bible.BibleReaderScreen
import com.adventdigital.hisword.ui.screens.bible.BibleReaderViewModel
import com.adventdigital.hisword.util.Ari
import org.koin.compose.koinInject

/**
 * Reading Progress Marks / Pins screen (PS.10 upgraded):
 * Supports up to 50 custom reading pins synced via [ProgressRepository].
 */
class PinsScreen(
    private val currentAri: Int = Ari.encode(1, 1, 1),
) : Screen {

    private val defaultPresetNames = listOf(
        "Pin 1 — Daily Reading",
        "Pin 2 — Bible Study",
        "Pin 3 — Devotion",
        "Pin 4 — Teaching / Notes",
        "Pin 5 — Reference",
    )

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val progressRepo: ProgressRepository = koinInject()
        val scope = rememberCoroutineScope()

        val marks by progressRepo.getProgressMarks().collectAsState(initial = emptyList())
        val marksByPreset = remember(marks) { marks.associateBy { it.preset } }
        var editingPreset by remember { mutableStateOf<Int?>(null) }
        var captionInput by remember { mutableStateOf("") }

        // Always show presets 0..4 plus any custom pins created up to 50 total
        val displayedPresets = remember(marks) {
            ((0 until 5) + marks.map { it.preset }).distinct().sorted().take(MAX_PINS)
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Pins (${marks.size}/$MAX_PINS)") },
                    navigationIcon = {
                        IconButton(onClick = { navigator.pop() }) {
                            Text("\u2190", style = MaterialTheme.typography.titleLarge)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                )
            },
            floatingActionButton = {
                if (displayedPresets.size < MAX_PINS) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            val nextPreset = (0 until MAX_PINS).firstOrNull { it !in marksByPreset.keys } ?: return@ExtendedFloatingActionButton
                            captionInput = "Pin ${nextPreset + 1}"
                            editingPreset = nextPreset
                        },
                    ) {
                        Text("+ Add Pin")
                    }
                }
            },
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Text(
                        "Keep up to $MAX_PINS custom reading pins across your Bible study. Tap any active pin to jump straight to its passage.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                }

                items(displayedPresets, key = { it }) { preset ->
                    val mark = marksByPreset[preset]
                    val fallbackName = defaultPresetNames.getOrNull(preset) ?: "Pin ${preset + 1}"
                    val title = mark?.caption?.takeIf { it.isNotBlank() } ?: fallbackName
                    val refText = mark?.let { m ->
                        val book = BibleReaderViewModel.getBookName(Ari.decodeBook(m.ari))
                        "$book ${Ari.decodeChapter(m.ari)}:${Ari.decodeVerse(m.ari)}"
                    } ?: "Not set yet"

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = mark != null) {
                                mark?.let { navigator.push(BibleReaderScreen(initialAri = it.ari)) }
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(text = "#${preset + 1}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = refText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (mark != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(
                                onClick = {
                                    captionInput = mark?.caption ?: fallbackName
                                    editingPreset = preset
                                },
                            ) {
                                Text(if (mark != null) "Update" else "Set")
                            }
                            if (mark != null) {
                                TextButton(
                                    onClick = { scope.launch { progressRepo.deleteProgressMark(mark.id) } },
                                ) {
                                    Text("Clear", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }

        val targetPreset = editingPreset
        if (targetPreset != null) {
            val targetRef = "${BibleReaderViewModel.getBookName(Ari.decodeBook(currentAri))} ${Ari.decodeChapter(currentAri)}:${Ari.decodeVerse(currentAri)}"
            AlertDialog(
                onDismissRequest = { editingPreset = null },
                title = { Text("Set Pin ${targetPreset + 1}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Position: $targetRef", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        OutlinedTextField(
                            value = captionInput,
                            onValueChange = { captionInput = it },
                            label = { Text("Pin Label") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            scope.launch {
                                progressRepo.createOrUpdate(
                                    ProgressMark(
                                        preset = targetPreset,
                                        ari = currentAri,
                                        caption = captionInput.trim().ifBlank { "Pin ${targetPreset + 1}" },
                                    ),
                                )
                                editingPreset = null
                            }
                        },
                    ) { Text("Save Pin") }
                },
                dismissButton = {
                    TextButton(onClick = { editingPreset = null }) { Text("Cancel") }
                },
            )
        }
    }

    companion object {
        const val MAX_PINS = 50
    }
}
