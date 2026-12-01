package com.adventdigital.hisword.ui.screens.bookmarks

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.adventdigital.hisword.data.repository.SwordBibleReader
import com.adventdigital.hisword.data.sword.SwordManager
import com.adventdigital.hisword.data.sword.osis.OsisTextFilter
import com.adventdigital.hisword.domain.model.ProgressMark
import com.adventdigital.hisword.domain.repository.ProgressRepository
import com.adventdigital.hisword.ui.screens.bible.BibleReaderScreen
import com.adventdigital.hisword.ui.screens.bible.BibleReaderViewModel
import com.adventdigital.hisword.util.Ari
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * Reading Progress Marks / Pins screen (PS.10 + AB.7):
 * - 5 distinct colored preset pin badges + up to 50 custom reading pins
 * - Verse text snippet + last-modified timestamp preview
 * - Live `ProgressMarkHistory` move timeline viewer with tap-to-jump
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

    private val presetColors = listOf(
        Color(0xFF1E88E5),
        Color(0xFF43A047),
        Color(0xFFFB8C00),
        Color(0xFF8E24AA),
        Color(0xFFE53935),
    )

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val progressRepo: ProgressRepository = koinInject()
        val swordManager: SwordManager = koinInject()
        val scope = rememberCoroutineScope()

        val marks by progressRepo.getProgressMarks().collectAsState(initial = emptyList())
        val marksByPreset = remember(marks) { marks.associateBy { it.preset } }
        val defaultBible = remember { swordManager.getBibleModules().keys.firstOrNull() }
        var editingPreset by remember { mutableStateOf<Int?>(null) }
        var captionInput by remember { mutableStateOf("") }
        var historyMark by remember { mutableStateOf<ProgressMark?>(null) }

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
                    ) { Text("+ Add Pin") }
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
                        "Keep up to $MAX_PINS reading pins. Tap an active pin to jump to its passage, or tap History to inspect its previous locations.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                }

                items(displayedPresets, key = { it }) { preset ->
                    val mark = marksByPreset[preset]
                    val fallbackName = defaultPresetNames.getOrNull(preset) ?: "Pin ${preset + 1}"
                    val title = mark?.caption?.takeIf { it.isNotBlank() } ?: fallbackName
                    val badgeColor = presetColors[preset % presetColors.size]
                    val refText = mark?.let { Ari.referenceString(it.ari) } ?: "Not set yet"
                    val snippet = remember(mark?.ari, defaultBible) {
                        if (mark != null && defaultBible != null) {
                            val def = SwordBibleReader.bookDefForId(Ari.decodeBook(mark.ari))
                            if (def != null) {
                                OsisTextFilter.stripMarkup(
                                    swordManager.readVerse(defaultBible, def.osisId, Ari.decodeChapter(mark.ari), Ari.decodeVerse(mark.ari)),
                                ).trim()
                            } else ""
                        } else ""
                    }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = mark != null) {
                                mark?.let { navigator.push(BibleReaderScreen(initialAri = it.ari)) }
                            },
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier.size(32.dp).clip(CircleShape).background(badgeColor),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("${preset + 1}", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = refText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (mark != null) badgeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    val modDate = mark?.modifyTime?.take(10)
                                    if (!modDate.isNullOrBlank()) {
                                        Text("Updated $modDate", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            if (snippet.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    snippet,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                if (mark != null) {
                                    TextButton(onClick = { historyMark = mark }) { Text("History") }
                                }
                                TextButton(
                                    onClick = {
                                        captionInput = mark?.caption ?: fallbackName
                                        editingPreset = preset
                                    },
                                ) { Text(if (mark != null) "Update" else "Set") }
                                if (mark != null) {
                                    TextButton(
                                        onClick = { scope.launch { progressRepo.deleteProgressMark(mark.id) } },
                                    ) { Text("Clear", color = MaterialTheme.colorScheme.error) }
                                }
                            }
                        }
                    }
                }
            }
        }

        val targetPreset = editingPreset
        if (targetPreset != null) {
            val targetRef = Ari.referenceString(currentAri)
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

        historyMark?.let { mark ->
            val historyEntries by progressRepo.getHistory(mark.id).collectAsState(initial = emptyList())
            AlertDialog(
                onDismissRequest = { historyMark = null },
                title = { Text("${mark.caption} — Move History") },
                text = {
                    if (historyEntries.isEmpty()) {
                        Text("No previous positions recorded yet. Move this pin to build history.")
                    } else {
                        LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                            items(historyEntries, key = { it.id }) { h ->
                                ListItem(
                                    headlineContent = { Text(Ari.referenceString(h.ari)) },
                                    supportingContent = { Text(h.createdAt?.take(16)?.replace('T', ' ').orEmpty()) },
                                    modifier = Modifier.clickable {
                                        historyMark = null
                                        navigator.push(BibleReaderScreen(initialAri = h.ari))
                                    },
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { historyMark = null }) { Text("Close") }
                },
            )
        }
    }

    companion object {
        const val MAX_PINS = 50
    }
}
