package com.adventdigital.hisword.ui.screens.study

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.russhwolf.settings.Settings
import com.adventdigital.hisword.data.andbible.AndBibleStore
import com.adventdigital.hisword.data.andbible.StudyPadEntryItem
import com.adventdigital.hisword.data.andbible.StudyPadEntryType
import com.adventdigital.hisword.domain.model.Label
import com.adventdigital.hisword.domain.repository.MarkerRepository
import com.adventdigital.hisword.ui.screens.bible.BibleReaderScreen
import com.adventdigital.hisword.util.PassageReferenceParser
import com.adventdigital.hisword.util.PlatformShareManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.koin.compose.koinInject

/**
 * Label-Backed Interleaved StudyPad Screen (AN.7 — AndBible StudyPadDocument parity):
 * - Every Label acts as an interactive StudyPad interleaving:
 *     1. Freeform rich-text journal blocks (with clickable 66-book Bible refs)
 *     2. Live linked Bible Bookmarks
 *     3. Live linked Generic Bookmarks (Commentaries/GenBooks/Dictionaries/ePubs)
 * - 3-level indentation (`indentLevel 0..2`), expand/collapse toggle, Move ▲/▼ reorder
 * - Green StudyPad Insertion Cursor (new entries/bookmarks insert right at cursor)
 * - Cross-StudyPad full-text search & HTML / portable JSON export
 */
class StudyPadScreen(
    private val initialLabelId: Long? = null,
) : Screen {

    @OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val settings: Settings = koinInject()
        val markerRepo: MarkerRepository = koinInject()
        val shareManager: PlatformShareManager = koinInject()
        val scope = rememberCoroutineScope()

        val allEntries by AndBibleStore.studyPadEntries.collectAsState()
        val cursors by AndBibleStore.studyPadCursors.collectAsState()
        val genericBookmarks by AndBibleStore.genericBookmarks.collectAsState()

        var labels by remember { mutableStateOf<List<Label>>(emptyList()) }
        var activeLabelId by remember { mutableStateOf(initialLabelId ?: 0L) }
        var searchQuery by remember { mutableStateOf("") }
        var showAddTextDialog by remember { mutableStateOf(false) }
        var showLinkBookmarkDialog by remember { mutableStateOf(false) }
        var editingEntry by remember { mutableStateOf<StudyPadEntryItem?>(null) }

        LaunchedEffect(Unit) {
            markerRepo.getLabels().collect { list ->
                labels = list
                if (activeLabelId == 0L && list.isNotEmpty() && initialLabelId == null) {
                    activeLabelId = list.first().id
                }
            }
        }

        val activeLabelName = labels.find { it.id == activeLabelId }?.title ?: "General StudyPad"
        val entriesForLabel = remember(allEntries, activeLabelId) {
            allEntries.filter { it.labelId == activeLabelId }.sortedBy { it.orderNumber }
        }
        val searchHits = remember(allEntries, searchQuery) {
            if (searchQuery.isBlank()) emptyList() else AndBibleStore.searchStudyPadEntries(searchQuery)
        }
        val cursorIdx = cursors[activeLabelId]

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("StudyPad: $activeLabelName") },
                    navigationIcon = {
                        TextButton(onClick = { navigator.pop() }) { Text("\u2190 Back") }
                    },
                    actions = {
                        TextButton(onClick = { showLinkBookmarkDialog = true }) { Text("+ Ref") }
                        TextButton(onClick = {
                            val html = buildString {
                                appendLine("<html><body><h1>$activeLabelName</h1>")
                                entriesForLabel.forEach { e ->
                                    val pad = e.indentLevel * 24
                                    appendLine("<div style='margin-left:${pad}px;margin-bottom:12px;'>")
                                    if (e.referenceLabel.isNotBlank()) appendLine("<strong>${e.referenceLabel}</strong><br/>")
                                    appendLine("<p>${e.content.replace("\n", "<br/>")}</p></div>")
                                }
                                appendLine("</body></html>")
                            }
                            shareManager.shareText(html, "$activeLabelName StudyPad (HTML)")
                        }) { Text("HTML") }
                        TextButton(onClick = {
                            val exported = Json { prettyPrint = true }.encodeToString(entriesForLabel)
                            shareManager.shareText(exported, "$activeLabelName StudyPad (JSON)")
                        }) { Text("JSON") }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                )
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(onClick = { showAddTextDialog = true }) {
                    Text("+ Text Entry")
                }
            },
        ) { padding ->
            Column(modifier = Modifier.padding(padding).fillMaxSize()) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search across all StudyPads...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            TextButton(onClick = { searchQuery = "" }) { Text("Clear") }
                        }
                    },
                )

                // Label / StudyPad switcher chips
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    item {
                        FilterChip(
                            selected = activeLabelId == 0L,
                            onClick = { activeLabelId = 0L },
                            label = { Text("General") },
                        )
                    }
                    items(labels, key = { it.id }) { lbl ->
                        FilterChip(
                            selected = activeLabelId == lbl.id,
                            onClick = { activeLabelId = lbl.id },
                            label = { Text(lbl.title) },
                        )
                    }
                }

                if (searchQuery.isNotBlank()) {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(searchHits, key = { it.id }) { hit ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    activeLabelId = hit.labelId
                                    searchQuery = ""
                                },
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    val lblTitle = labels.find { it.id == hit.labelId }?.title ?: "General"
                                    Text("$lblTitle · ${hit.referenceLabel.ifBlank { hit.entryType.name }}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    Text(hit.content.take(160), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (entriesForLabel.isEmpty()) {
                            item {
                                Text(
                                    "This StudyPad is empty. Tap '+ Text Entry' to write notes or '+ Ref' to embed Bible / Generic bookmarks with indentation and live ordering.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        itemsIndexed(entriesForLabel, key = { _, e -> e.id }) { idx, entry ->
                            if (cursorIdx == idx) {
                                HorizontalDivider(thickness = 3.dp, color = Color(0xFF2E7D32))
                                Text(
                                    "Insert Cursor (new entries insert here)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF2E7D32),
                                )
                            }
                            val inlineRefs = remember(entry.content, entry.referenceLabel) {
                                PassageReferenceParser.extractInlineReferences("${entry.referenceLabel}\n${entry.content}")
                            }
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = (entry.indentLevel * 18).dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = when (entry.entryType) {
                                        StudyPadEntryType.BIBLE_BOOKMARK -> MaterialTheme.colorScheme.secondaryContainer
                                        StudyPadEntryType.GENERIC_BOOKMARK -> MaterialTheme.colorScheme.tertiaryContainer
                                        StudyPadEntryType.TEXT -> MaterialTheme.colorScheme.surfaceVariant
                                    },
                                ),
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            when (entry.entryType) {
                                                StudyPadEntryType.BIBLE_BOOKMARK -> "\uD83D\uDD16 ${entry.referenceLabel.ifBlank { "Bible Bookmark" }}"
                                                StudyPadEntryType.GENERIC_BOOKMARK -> "\uD83D\uDCD5 ${entry.referenceLabel.ifBlank { "Generic Bookmark" }}"
                                                StudyPadEntryType.TEXT -> "\u270F\uFE0F Note"
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        TextButton(
                                            onClick = {
                                                AndBibleStore.updateStudyPadEntry(settings, entry.copy(expandContent = !entry.expandContent))
                                            },
                                            contentPadding = PaddingValues(horizontal = 4.dp),
                                        ) { Text(if (entry.expandContent) "Collapse" else "Expand") }
                                    }

                                    if (entry.expandContent) {
                                        Text(entry.content, style = MaterialTheme.typography.bodyMedium)
                                        if (inlineRefs.isNotEmpty()) {
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                inlineRefs.forEach { det ->
                                                    SuggestionChip(
                                                        onClick = { navigator.push(BibleReaderScreen(initialAri = det.ref.startAri)) },
                                                        label = { Text("\uD83D\uDCD6 ${det.ref.displayText}") },
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row {
                                            TextButton(
                                                onClick = { AndBibleStore.moveStudyPadEntry(settings, activeLabelId, entry.id, -1) },
                                                enabled = idx > 0,
                                                contentPadding = PaddingValues(horizontal = 4.dp),
                                            ) { Text("\u25B2") }
                                            TextButton(
                                                onClick = { AndBibleStore.moveStudyPadEntry(settings, activeLabelId, entry.id, 1) },
                                                enabled = idx < entriesForLabel.lastIndex,
                                                contentPadding = PaddingValues(horizontal = 4.dp),
                                            ) { Text("\u25BC") }
                                            TextButton(
                                                onClick = {
                                                    val nextIndent = (entry.indentLevel - 1).coerceAtLeast(0)
                                                    AndBibleStore.updateStudyPadEntry(settings, entry.copy(indentLevel = nextIndent))
                                                },
                                                enabled = entry.indentLevel > 0,
                                                contentPadding = PaddingValues(horizontal = 4.dp),
                                            ) { Text("\u2190") }
                                            TextButton(
                                                onClick = {
                                                    val nextIndent = (entry.indentLevel + 1).coerceAtMost(2)
                                                    AndBibleStore.updateStudyPadEntry(settings, entry.copy(indentLevel = nextIndent))
                                                },
                                                enabled = entry.indentLevel < 2,
                                                contentPadding = PaddingValues(horizontal = 4.dp),
                                            ) { Text("\u2192") }
                                        }
                                        Row {
                                            TextButton(
                                                onClick = { AndBibleStore.setStudyPadCursor(settings, activeLabelId, idx + 1) },
                                                contentPadding = PaddingValues(horizontal = 4.dp),
                                            ) { Text("Cursor") }
                                            TextButton(
                                                onClick = { editingEntry = entry },
                                                contentPadding = PaddingValues(horizontal = 4.dp),
                                            ) { Text("Edit") }
                                            TextButton(
                                                onClick = { AndBibleStore.deleteStudyPadEntry(settings, entry.id) },
                                                contentPadding = PaddingValues(horizontal = 4.dp),
                                            ) { Text("Del", color = MaterialTheme.colorScheme.error) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showAddTextDialog || editingEntry != null) {
            val target = editingEntry
            var refInput by remember(target) { mutableStateOf(target?.referenceLabel ?: "") }
            var bodyInput by remember(target) { mutableStateOf(target?.content ?: "") }
            AlertDialog(
                onDismissRequest = {
                    showAddTextDialog = false
                    editingEntry = null
                },
                title = { Text(if (target == null) "Add StudyPad Note" else "Edit Entry") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = refInput,
                            onValueChange = { refInput = it },
                            label = { Text("Heading / Scripture Ref (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = bodyInput,
                            onValueChange = { bodyInput = it },
                            label = { Text("Study note content") },
                            minLines = 4,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                },
                confirmButton = {
                    Button(
                        enabled = bodyInput.isNotBlank() || refInput.isNotBlank(),
                        onClick = {
                            if (target == null) {
                                AndBibleStore.addStudyPadEntry(
                                    settings,
                                    StudyPadEntryItem(
                                        id = "",
                                        labelId = activeLabelId,
                                        entryType = StudyPadEntryType.TEXT,
                                        referenceLabel = refInput.trim(),
                                        content = bodyInput.trim(),
                                    ),
                                )
                            } else {
                                AndBibleStore.updateStudyPadEntry(
                                    settings,
                                    target.copy(referenceLabel = refInput.trim(), content = bodyInput.trim()),
                                )
                            }
                            showAddTextDialog = false
                            editingEntry = null
                        },
                    ) { Text("Save") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showAddTextDialog = false
                        editingEntry = null
                    }) { Text("Cancel") }
                },
            )
        }

        if (showLinkBookmarkDialog) {
            var bibleMarkers by remember { mutableStateOf<List<com.adventdigital.hisword.domain.model.Marker>>(emptyList()) }
            LaunchedEffect(Unit) {
                bibleMarkers = runCatching { markerRepo.getAllMarkersSnapshot() }.getOrDefault(emptyList())
            }
            AlertDialog(
                onDismissRequest = { showLinkBookmarkDialog = false },
                title = { Text("Embed Bookmark into StudyPad") },
                text = {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(bibleMarkers.take(25), key = { "bm_${it.id}" }) { bm ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.fillMaxWidth().clickable {
                                    AndBibleStore.addStudyPadEntry(
                                        settings,
                                        StudyPadEntryItem(
                                            id = "",
                                            labelId = activeLabelId,
                                            entryType = StudyPadEntryType.BIBLE_BOOKMARK,
                                            markerId = bm.id,
                                            referenceLabel = bm.caption.ifBlank { "ARI ${bm.ari}" },
                                            content = bm.caption,
                                        ),
                                    )
                                    showLinkBookmarkDialog = false
                                },
                            ) {
                                Text("\uD83D\uDD16 ${bm.caption.ifBlank { "Bookmark #${bm.id}" }}", modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        items(genericBookmarks.take(25), key = { "gb_${it.id}" }) { gb ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                modifier = Modifier.fillMaxWidth().clickable {
                                    AndBibleStore.addStudyPadEntry(
                                        settings,
                                        StudyPadEntryItem(
                                            id = "",
                                            labelId = activeLabelId,
                                            entryType = StudyPadEntryType.GENERIC_BOOKMARK,
                                            genericBookmarkId = gb.id,
                                            referenceLabel = "${gb.moduleKey}: ${gb.entryKey}",
                                            content = gb.notes.ifBlank { gb.caption },
                                        ),
                                    )
                                    showLinkBookmarkDialog = false
                                },
                            ) {
                                Text("\uD83D\uDCD5 ${gb.moduleKey}: ${gb.entryKey}", modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showLinkBookmarkDialog = false }) { Text("Close") } },
            )
        }
    }
}

@kotlinx.serialization.Serializable
data class StudyPad(
    val id: String,
    val title: String,
    val content: String = "",
    val createdAt: String = "",
    val updatedAt: String = "",
)

fun parseVerseReference(ref: String): Int {
    val trimmed = ref.trim()
    if (trimmed.isEmpty()) return 0
    val parsed = PassageReferenceParser.parse(trimmed) ?: return 0
    val hasVerse = trimmed.contains(':') || trimmed.split(Regex("\\s+")).count { it.all { c -> c.isDigit() } } >= 2
    val verse = if (hasVerse) parsed.verseStart else 0
    return com.adventdigital.hisword.util.Ari.encode(parsed.bookId, parsed.chapter, verse)
}
