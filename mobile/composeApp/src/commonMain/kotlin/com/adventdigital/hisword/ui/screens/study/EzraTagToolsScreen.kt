package com.adventdigital.hisword.ui.screens.study

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import com.adventdigital.hisword.data.ezra.EzraStore
import com.adventdigital.hisword.domain.usecase.EzraExportService
import com.adventdigital.hisword.ui.screens.bible.BibleReaderScreen
import com.adventdigital.hisword.ui.screens.bible.BibleReaderViewModel
import com.adventdigital.hisword.util.Ari
import com.adventdigital.hisword.util.PlatformShareManager
import org.koin.compose.koinInject

/**
 * EzraTagToolsScreen (`EZ.11` & `EZ.13`):
 * Unified Mobile Ezra Study Hub for:
 * - Tag Groups CRUD & filtering + Tag Intro/Conclusion Notes
 * - Per-Book Tag Statistics (Most/Less frequent clusters)
 * - 2D Tag x Bible Book Distribution Heatmap Matrix + Copy HTML Table
 * - Switchable Note Files (Notebooks) + Ezra CSV / Markdown / DOCX export
 */
class EzraTagToolsScreen(
    private val currentBookId: Int = 43, // Default John
) : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val ezraStore: EzraStore = koinInject()
        val exportService: EzraExportService = koinInject()
        val shareManager: PlatformShareManager = koinInject()
        val snap by ezraStore.state.collectAsState()

        var selectedTab by remember { mutableStateOf(0) }
        var bookId by remember { mutableStateOf(currentBookId) }
        var newGroupTitle by remember { mutableStateOf("") }
        var newNoteFileTitle by remember { mutableStateOf("") }
        var editingTagNoteId by remember { mutableStateOf<String?>(null) }
        var introDraft by remember { mutableStateOf("") }
        var conclusionDraft by remember { mutableStateOf("") }
        var snackbarMsg by remember { mutableStateOf<String?>(null) }

        val bookName = BibleReaderViewModel.getBookName(bookId)
        val bookStats = remember(snap, bookId) { ezraStore.computeBookTagStatistics(bookId) }
        val matrix = remember(snap) { ezraStore.computeDistributionMatrix() }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Ezra Study Analytics & Notebooks") },
                    navigationIcon = { TextButton(onClick = { navigator.pop() }) { Text("Back") } },
                    actions = {
                        TextButton(onClick = {
                            val csv = exportService.exportEzraCsv()
                            shareManager.shareText(csv, "HisWord Ezra User Data CSV")
                        }) { Text("CSV") }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                )
            },
        ) { padding ->
            Column(modifier = Modifier.padding(padding).fillMaxSize()) {
                TabRow(selectedTabIndex = selectedTab) {
                    listOf("Groups", "Book Stats", "Matrix", "Note Files").forEachIndexed { idx, title ->
                        Tab(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            text = { Text(title, maxLines = 1) },
                        )
                    }
                }

                snackbarMsg?.let { msg ->
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
                        Text(msg, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }

                when (selectedTab) {
                    // 0. TAG GROUPS & TAG NOTES
                    0 -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = newGroupTitle,
                                    onValueChange = { newGroupTitle = it },
                                    label = { Text("New Tag Group") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                )
                                Button(onClick = {
                                    if (newGroupTitle.isNotBlank()) {
                                        ezraStore.createTagGroup(newGroupTitle)
                                        newGroupTitle = ""
                                        snackbarMsg = "Tag group created"
                                    }
                                }) { Text("Add") }
                            }
                        }
                        item {
                            FilterChip(
                                selected = snap.activeTagGroupId == null,
                                onClick = { ezraStore.setActiveTagGroup(null) },
                                label = { Text("All Tag Groups (${snap.verseTags.map { it.tagId }.distinct().size} tags)") },
                            )
                        }
                        items(snap.tagGroups, key = { it.id }) { group ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f).clickable { ezraStore.setActiveTagGroup(group.id) }) {
                                        Text(
                                            group.title + if (snap.activeTagGroupId == group.id) " ✓" else "",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text("${group.tagIds.size} member tags", style = MaterialTheme.typography.bodySmall)
                                    }
                                    TextButton(onClick = { ezraStore.deleteTagGroup(group.id) }) { Text("Delete") }
                                }
                            }
                        }

                        // Unique Tags with Intro/Conclusion Note Editor trigger
                        val uniqueTags = snap.verseTags.distinctBy { it.tagId }
                        if (uniqueTags.isNotEmpty()) {
                            item {
                                Text("Tag Introduction & Conclusion Notes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            items(uniqueTags, key = { it.tagId }) { vt ->
                                val note = ezraStore.getTagNote(vt.tagId)
                                val count = snap.verseTags.count { it.tagId == vt.tagId }
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${vt.tagName} ($count verses)", fontWeight = FontWeight.SemiBold)
                                            if (note != null) {
                                                Text(
                                                    "Intro: ${note.introduction.take(40)}…",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        TextButton(onClick = {
                                            editingTagNoteId = vt.tagId
                                            introDraft = note?.introduction.orEmpty()
                                            conclusionDraft = note?.conclusion.orEmpty()
                                        }) { Text("Edit Notes") }
                                    }
                                }
                            }
                        }
                    }

                    // 1. BOOK TAG STATISTICS
                    1 -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("$bookName (${bookStats.overallTagCount} tags)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    OutlinedButton(onClick = { if (bookId > 1) bookId-- }) { Text("◀") }
                                    OutlinedButton(onClick = { if (bookId < 66) bookId++ }) { Text("▶") }
                                }
                            }
                        }
                        if (bookStats.mostFrequent.isNotEmpty()) {
                            item {
                                Text("Most Frequently Used", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            }
                            items(bookStats.mostFrequent) { row ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(row.tagName, fontWeight = FontWeight.Bold)
                                        Text("${row.count} (${row.percentage}%)")
                                    }
                                }
                            }
                        }
                        if (bookStats.lessFrequent.isNotEmpty()) {
                            item {
                                Text("Less Frequently Used", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            items(bookStats.lessFrequent) { row ->
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(row.tagName)
                                        Text("${row.count} (${row.percentage}%)")
                                    }
                                }
                            }
                        }
                        if (bookStats.overallTagCount == 0) {
                            item { Text("No directly tagged verses in $bookName yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }

                    // 2. 2D TAG x BOOK DISTRIBUTION MATRIX
                    2 -> Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Tag × Book Heatmap", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            FilledTonalButton(onClick = {
                                val html = exportService.buildDistributionMatrixHtml()
                                shareManager.shareText(html, "Tag Distribution Matrix HTML")
                            }) { Text("Copy HTML Table") }
                        }
                        if (matrix.rows.isEmpty()) {
                            Text("Tag verses across books to populate the 2D distribution matrix.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("Tag", modifier = Modifier.width(100.dp), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
                                        matrix.bookIds.forEach { b ->
                                            Text(
                                                BibleReaderViewModel.getBookName(b).take(4),
                                                modifier = Modifier.width(36.dp),
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        }
                                        Text("Σ", modifier = Modifier.width(32.dp), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
                                    }
                                    matrix.rows.forEach { row ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(row.tagName, modifier = Modifier.width(100.dp), maxLines = 1, style = MaterialTheme.typography.bodySmall)
                                            row.cells.forEach { cell ->
                                                val bg = when (cell.intensity) {
                                                    1 -> Color(0xFFDADADA)
                                                    2 -> Color(0xFFB4C1CE)
                                                    3 -> Color(0xFF8CA8C2)
                                                    4 -> Color(0xFF6190B6)
                                                    5 -> Color(0xFF2779AA)
                                                    else -> Color.Transparent
                                                }
                                                Box(
                                                    modifier = Modifier.size(36.dp, 26.dp).clip(RoundedCornerShape(4.dp)).background(bg).clickable {
                                                        if (cell.count > 0) navigator.push(BibleReaderScreen(initialAri = Ari.encode(cell.bookId, 1, 1)))
                                                    },
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text(
                                                        if (cell.count > 0) cell.count.toString() else "·",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (cell.intensity >= 4) Color.White else MaterialTheme.colorScheme.onSurface,
                                                    )
                                                }
                                            }
                                            Text(row.total.toString(), modifier = Modifier.width(32.dp), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 3. NOTE FILES (SWITCHABLE NOTEBOOKS)
                    3 -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = newNoteFileTitle,
                                    onValueChange = { newNoteFileTitle = it },
                                    label = { Text("New Note File (e.g. Sermon Prep)") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                )
                                Button(onClick = {
                                    if (newNoteFileTitle.isNotBlank()) {
                                        ezraStore.createNoteFile(newNoteFileTitle)
                                        newNoteFileTitle = ""
                                        snackbarMsg = "Note file created"
                                    }
                                }) { Text("Create") }
                            }
                        }
                        item {
                            Card(
                                colors = if (snap.activeNoteFileId == null) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                                else CardDefaults.cardColors(),
                                modifier = Modifier.fillMaxWidth().clickable { ezraStore.setActiveNoteFile(null) },
                            ) {
                                Text(
                                    "Standard Note File" + if (snap.activeNoteFileId == null) " (Active)" else "",
                                    modifier = Modifier.padding(14.dp),
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        items(snap.noteFiles, key = { it.id }) { nf ->
                            Card(
                                colors = if (snap.activeNoteFileId == nf.id) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                                else CardDefaults.cardColors(),
                                modifier = Modifier.fillMaxWidth().clickable { ezraStore.setActiveNoteFile(nf.id) },
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        nf.title + if (snap.activeNoteFileId == nf.id) " (Active)" else "",
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    TextButton(onClick = { ezraStore.deleteNoteFile(nf.id) }) { Text("Delete") }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Tag Intro / Conclusion Editor Dialog
        editingTagNoteId?.let { tid ->
            AlertDialog(
                onDismissRequest = { editingTagNoteId = null },
                title = { Text("Tag Intro & Conclusion Notes") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = introDraft,
                            onValueChange = { introDraft = it },
                            label = { Text("Introduction (Markdown)") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = conclusionDraft,
                            onValueChange = { conclusionDraft = it },
                            label = { Text("Conclusion (Markdown)") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        ezraStore.upsertTagNote(tid, introDraft, conclusionDraft)
                        editingTagNoteId = null
                        snackbarMsg = "Tag notes saved"
                    }) { Text("Save") }
                },
                dismissButton = { TextButton(onClick = { editingTagNoteId = null }) { Text("Cancel") } },
            )
        }
    }
}
