package com.adventdigital.hisword.ui.screens.markers

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.adventdigital.hisword.ui.layout.LocalAdaptiveLayout
import com.adventdigital.hisword.ui.layout.ReadableWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.adventdigital.hisword.data.repository.BookmarkFolder
import com.adventdigital.hisword.data.repository.BookmarkFolderRepository
import com.adventdigital.hisword.data.repository.SwordBibleReader
import com.adventdigital.hisword.data.sword.SwordManager
import com.adventdigital.hisword.data.sword.osis.OsisTextFilter
import com.adventdigital.hisword.domain.model.Label
import com.adventdigital.hisword.domain.model.Marker
import com.adventdigital.hisword.domain.repository.MarkerRepository
import com.adventdigital.hisword.ui.screens.bible.BibleReaderScreen
import com.adventdigital.hisword.ui.screens.bible.BibleReaderViewModel
import com.adventdigital.hisword.ui.theme.HighlightPalette
import com.adventdigital.hisword.ui.theme.highlightColorForIndex
import com.adventdigital.hisword.util.Ari
import com.russhwolf.settings.Settings
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class BookmarksScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = rememberScreenModel { BookmarksScreenModel() }
        val state by screenModel.state.collectAsState()
        val clipboardManager = LocalClipboardManager.current
        val layout = LocalAdaptiveLayout.current

        var selectedTab by remember { mutableStateOf(0) }
        var showCreateLabelDialog by remember { mutableStateOf(false) }
        var showCreateFolderDialog by remember { mutableStateOf(false) }
        var showEditMarkerDialog by remember { mutableStateOf<Marker?>(null) }
        var showSortMenu by remember { mutableStateOf(false) }
        var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
        var pickedMarkerId by remember { mutableStateOf<Long?>(null) }

        val folderRepo: BookmarkFolderRepository = koinInject()
        var folders by remember { mutableStateOf(folderRepo.getAllFolders()) }
        var selectedFolderId by remember { mutableStateOf<Long?>(null) }
        val folderMarkerIds = remember(selectedFolderId, folders) {
            selectedFolderId?.let { folderRepo.getMarkerIdsInFolder(it) }
        }

        val displayedMarkers = remember(state.markers, folderMarkerIds) {
            if (folderMarkerIds != null) state.markers.filter { it.id in folderMarkerIds } else state.markers
        }

        Scaffold(
            topBar = {
                if (selectedIds.isNotEmpty()) {
                    TopAppBar(
                        title = { Text("${selectedIds.size} selected") },
                        navigationIcon = {
                            TextButton(onClick = { selectedIds = emptySet() }) { Text("Cancel") }
                        },
                        actions = {
                            TextButton(onClick = { selectedIds = displayedMarkers.map { it.id }.toSet() }) {
                                Text("All")
                            }
                            TextButton(onClick = {
                                val text = screenModel.formatBatchCopy(displayedMarkers.filter { it.id in selectedIds })
                                clipboardManager.setText(AnnotatedString(text))
                                selectedIds = emptySet()
                            }) { Text("Copy") }
                            TextButton(onClick = {
                                screenModel.deleteMarkers(selectedIds.toList())
                                selectedIds = emptySet()
                            }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        ),
                    )
                } else {
                    TopAppBar(
                        title = {
                            Text(
                                "Bookmarks & Notes",
                                style = MaterialTheme.typography.titleLarge,
                            )
                        },
                        navigationIcon = {
                            IconButton(onClick = { navigator.pop() }) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                        ),
                        actions = {
                            TextButton(onClick = { navigator.push(LabelManagerScreen()) }) { Text("Labels") }
                            Box {
                                IconButton(onClick = { showSortMenu = true }) {
                                    Text("\u2195", style = MaterialTheme.typography.titleLarge)
                                }
                                DropdownMenu(
                                    expanded = showSortMenu,
                                    onDismissRequest = { showSortMenu = false },
                                ) {
                                    SortOrder.entries.forEach { order ->
                                        DropdownMenuItem(
                                            text = { Text(order.label) },
                                            onClick = {
                                                screenModel.setSortOrder(order)
                                                showSortMenu = false
                                            },
                                            trailingIcon = {
                                                if (state.sortOrder == order) Text("\u2713")
                                            },
                                        )
                                    }
                                }
                            }
                            IconButton(onClick = { showCreateLabelDialog = true }) {
                                Text("+", style = MaterialTheme.typography.titleLarge)
                            }
                        },
                    )
                }
            },
        ) { padding ->
            Column(modifier = Modifier.padding(padding)) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = { screenModel.setSearchQuery(it) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    placeholder = { Text("Search captions or verse text...") },
                    singleLine = true,
                )

                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = {
                            selectedTab = 0
                            selectedIds = emptySet()
                            screenModel.filterByKind(Marker.KIND_BOOKMARK)
                        },
                        text = { Text("Bookmarks") },
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = {
                            selectedTab = 1
                            selectedIds = emptySet()
                            screenModel.filterByKind(Marker.KIND_NOTE)
                        },
                        text = { Text("Notes") },
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = {
                            selectedTab = 2
                            selectedIds = emptySet()
                            screenModel.filterByKind(Marker.KIND_HIGHLIGHT)
                        },
                        text = { Text("Highlights") },
                    )
                }

                // Bookmark Folders row on Bookmarks tab
                if (selectedTab == 0) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item {
                            FilterChip(
                                selected = selectedFolderId == null,
                                onClick = { selectedFolderId = null },
                                label = { Text("All Folders") },
                            )
                        }
                        items(folders, key = { it.id }) { folder ->
                            FilterChip(
                                selected = selectedFolderId == folder.id,
                                onClick = { selectedFolderId = if (selectedFolderId == folder.id) null else folder.id },
                                label = { Text(folder.name) },
                            )
                        }
                        item {
                            AssistChip(
                                onClick = { showCreateFolderDialog = true },
                                label = { Text("+ Folder") },
                            )
                        }
                    }
                }

                // Highlight 8-color filter chips on Highlights tab
                if (selectedTab == 2) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        item {
                            FilterChip(
                                selected = state.selectedColor == null,
                                onClick = { screenModel.filterByColor(null) },
                                label = { Text("All Colors") },
                            )
                        }
                        items(HighlightPalette) { (idx, color) ->
                            FilterChip(
                                selected = state.selectedColor == idx,
                                onClick = { screenModel.filterByColor(if (state.selectedColor == idx) null else idx) },
                                leadingIcon = { Box(Modifier.size(12.dp).clip(CircleShape).background(color)) },
                                label = { Text("#$idx") },
                            )
                        }
                    }
                }

                // Labels filter row (All / Unlabeled / each Label)
                if (state.labels.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        item {
                            FilterChip(
                                selected = state.selectedLabelId == null,
                                onClick = { screenModel.filterByLabel(null) },
                                label = { Text("All Labels") },
                            )
                        }
                        item {
                            FilterChip(
                                selected = state.selectedLabelId == UNLABELED_FILTER_ID,
                                onClick = { screenModel.filterByLabel(UNLABELED_FILTER_ID) },
                                label = { Text("Unlabeled") },
                            )
                        }
                        items(state.labels, key = { it.id }) { label ->
                            FilterChip(
                                selected = state.selectedLabelId == label.id,
                                onClick = { screenModel.filterByLabel(label.id) },
                                label = { Text(label.title) },
                            )
                        }
                    }
                }

                if (state.isLoading) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else if (displayedMarkers.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No items yet", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else if (layout.isWideLayout || layout.isBookMode) {
                    // Wide Layout & Foldable Book Mode Master-Detail Split View (hinge-aware when vertical fold separates panes)
                    val pickedMarker = remember(displayedMarkers, pickedMarkerId) {
                        displayedMarkers.firstOrNull { it.id == pickedMarkerId } ?: displayedMarkers.firstOrNull()
                    }
                    val hingeMasterWidthDp = layout.verticalHingeLeadingPaneWidthDp
                    val masterModifier = if (hingeMasterWidthDp != null) {
                        Modifier.width(hingeMasterWidthDp.dp).fillMaxHeight()
                    } else {
                        Modifier.widthIn(min = 320.dp, max = 380.dp).fillMaxHeight()
                    }
                    Row(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            modifier = masterModifier,
                            contentPadding = PaddingValues(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(displayedMarkers, key = { it.id }) { marker ->
                                val isBatchSelected = marker.id in selectedIds
                                val isPicked = pickedMarker?.id == marker.id
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (isPicked) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                            else Color.Transparent,
                                        ),
                                ) {
                                    MarkerCard(
                                        marker = marker,
                                        snippet = state.verseSnippets[marker.ari].orEmpty(),
                                        attachedLabels = state.markerLabels[marker.id].orEmpty(),
                                        isSelected = isBatchSelected,
                                        onClick = {
                                            if (selectedIds.isNotEmpty()) {
                                                selectedIds = if (isBatchSelected) selectedIds - marker.id else selectedIds + marker.id
                                            } else {
                                                pickedMarkerId = marker.id
                                            }
                                        },
                                        onLongClick = {
                                            selectedIds = if (isBatchSelected) selectedIds - marker.id else selectedIds + marker.id
                                        },
                                        onEdit = { showEditMarkerDialog = marker },
                                        onDelete = { screenModel.deleteMarker(marker.id) },
                                    )
                                }
                            }
                        }

                        if (layout.hasSeparatingVerticalHinge) {
                            // Physical foldable hinge crease avoidance gap
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(layout.verticalHingeGapDp.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .width(1.dp)
                                        .background(MaterialTheme.colorScheme.outlineVariant),
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(0.5.dp)
                                    .background(MaterialTheme.colorScheme.outlineVariant),
                            )
                        }

                        // Detail Pane
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(24.dp),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            if (pickedMarker != null) {
                                val snippet = state.verseSnippets[pickedMarker.ari].orEmpty()
                                val labels = state.markerLabels[pickedMarker.id].orEmpty()
                                val pBookName = BibleReaderViewModel.getBookName(Ari.decodeBook(pickedMarker.ari))
                                val pChapter = Ari.decodeChapter(pickedMarker.ari)
                                val pVerse = Ari.decodeVerse(pickedMarker.ari)
                                val pRefText = if (pickedMarker.verseCount > 1) {
                                    "$pBookName $pChapter:$pVerse-${pVerse + pickedMarker.verseCount - 1}"
                                } else {
                                    "$pBookName $pChapter:$pVerse"
                                }
                                val kindLabel = when (pickedMarker.kind) {
                                    Marker.KIND_BOOKMARK -> "Bookmark"
                                    Marker.KIND_NOTE -> "Study Note"
                                    Marker.KIND_HIGHLIGHT -> "Highlight"
                                    else -> "Saved"
                                }
                                val captionIsDuplicate =
                                    pickedMarker.caption.trim().equals(snippet.trim(), ignoreCase = true) ||
                                        pickedMarker.caption.trim().equals(pRefText, ignoreCase = true)

                                Column(
                                    modifier = Modifier
                                        .widthIn(max = ReadableWidth.Text)
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Text(
                                            text = pRefText,
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        AssistChip(onClick = {}, label = { Text(kindLabel) })
                                    }

                                    if (snippet.isNotBlank()) {
                                        val hlBg = if (pickedMarker.isHighlight) {
                                            highlightColorForIndex(pickedMarker.color)?.copy(alpha = 0.25f)
                                                ?: MaterialTheme.colorScheme.surfaceContainerLow
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerLow
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = hlBg,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = snippet,
                                                style = MaterialTheme.typography.bodyLarge,
                                                modifier = Modifier.padding(16.dp),
                                            )
                                        }
                                    }

                                    if (pickedMarker.caption.isNotBlank() && !captionIsDuplicate) {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = if (pickedMarker.kind == Marker.KIND_NOTE) "Note" else "Caption",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            Text(
                                                text = pickedMarker.caption,
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                        }
                                    }

                                    if (labels.isNotEmpty()) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            labels.forEach { lbl ->
                                                SuggestionChip(onClick = {}, label = { Text(lbl.title, maxLines = 1) })
                                            }
                                        }
                                    }

                                    HorizontalDivider()

                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Button(
                                            onClick = { navigator.push(BibleReaderScreen(initialAri = pickedMarker.ari)) },
                                        ) {
                                            Text("Open in Reader", maxLines = 1)
                                        }
                                        OutlinedButton(onClick = { showEditMarkerDialog = pickedMarker }) {
                                            Text("Edit", maxLines = 1)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                val copyText = screenModel.formatBatchCopy(listOf(pickedMarker))
                                                clipboardManager.setText(AnnotatedString(copyText))
                                            },
                                        ) {
                                            Text("Copy", maxLines = 1)
                                        }
                                        TextButton(
                                            onClick = {
                                                screenModel.deleteMarker(pickedMarker.id)
                                                pickedMarkerId = null
                                            },
                                        ) {
                                            Text("Delete", color = MaterialTheme.colorScheme.error, maxLines = 1)
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    "Select a bookmark, note, or highlight to view details",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(displayedMarkers, key = { it.id }) { marker ->
                            val isSelected = marker.id in selectedIds
                            MarkerCard(
                                marker = marker,
                                snippet = state.verseSnippets[marker.ari].orEmpty(),
                                attachedLabels = state.markerLabels[marker.id].orEmpty(),
                                isSelected = isSelected,
                                onClick = {
                                    if (selectedIds.isNotEmpty()) {
                                        selectedIds = if (isSelected) selectedIds - marker.id else selectedIds + marker.id
                                    } else {
                                        navigator.push(BibleReaderScreen(initialAri = marker.ari))
                                    }
                                },
                                onLongClick = {
                                    selectedIds = if (isSelected) selectedIds - marker.id else selectedIds + marker.id
                                },
                                onEdit = { showEditMarkerDialog = marker },
                                onDelete = { screenModel.deleteMarker(marker.id) },
                            )
                        }
                    }
                }
            }
        }

        if (showCreateLabelDialog) {
            var labelName by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { showCreateLabelDialog = false },
                title = { Text("Create Label") },
                text = {
                    OutlinedTextField(
                        value = labelName,
                        onValueChange = { labelName = it },
                        label = { Text("Label name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (labelName.isNotBlank()) screenModel.createLabel(labelName.trim())
                            showCreateLabelDialog = false
                        },
                    ) { Text("Create") }
                },
                dismissButton = {
                    TextButton(onClick = { showCreateLabelDialog = false }) { Text("Cancel") }
                },
            )
        }

        if (showCreateFolderDialog) {
            var folderName by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { showCreateFolderDialog = false },
                title = { Text("New Bookmark Folder") },
                text = {
                    OutlinedTextField(
                        value = folderName,
                        onValueChange = { folderName = it },
                        label = { Text("Folder name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (folderName.isNotBlank()) {
                                folderRepo.createFolder(folderName.trim())
                                folders = folderRepo.getAllFolders()
                            }
                            showCreateFolderDialog = false
                        },
                    ) { Text("Create") }
                },
                dismissButton = {
                    TextButton(onClick = { showCreateFolderDialog = false }) { Text("Cancel") }
                },
            )
        }

        showEditMarkerDialog?.let { marker ->
            val attached = state.markerLabels[marker.id].orEmpty()
            EditMarkerDialog(
                marker = marker,
                allLabels = state.labels,
                attachedLabels = attached,
                folders = folders,
                folderRepo = folderRepo,
                onDismiss = { showEditMarkerDialog = null },
                onSave = { caption, newColor ->
                    screenModel.updateMarker(marker.copy(caption = caption, color = newColor))
                    showEditMarkerDialog = null
                },
                onAttachLabel = { labelId -> screenModel.attachLabel(marker.id, labelId) },
                onDetachLabel = { labelId -> screenModel.detachLabel(marker.id, labelId) },
                onFolderChanged = { folders = folderRepo.getAllFolders() },
            )
        }
    }

    companion object {
        const val UNLABELED_FILTER_ID = -1L
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MarkerCard(
    marker: Marker,
    snippet: String,
    attachedLabels: List<Label>,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val bookId = Ari.decodeBook(marker.ari)
    val chapter = Ari.decodeChapter(marker.ari)
    val verse = Ari.decodeVerse(marker.ari)
    val bookName = BibleReaderViewModel.getBookName(bookId)
    val refText = if (marker.verseCount > 1) {
        "$bookName $chapter:$verse-${verse + marker.verseCount - 1}"
    } else {
        "$bookName $chapter:$verse"
    }
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            if (marker.isHighlight) {
                Box(
                    Modifier
                        .padding(top = 4.dp, end = 10.dp)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(highlightColorForIndex(marker.color) ?: Color.Yellow),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(refText, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                if (marker.caption.isNotBlank() && marker.caption != refText) {
                    Text(marker.caption, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                if (snippet.isNotBlank()) {
                    Text(
                        text = snippet,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (attachedLabels.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(attachedLabels, key = { it.id }) { lbl ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = labelColorFromIndex(lbl.backgroundColor).copy(alpha = 0.25f),
                            ) {
                                Text(
                                    lbl.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
                val dateStr = (marker.updatedAt ?: marker.createdAt)?.take(10).orEmpty()
                if (dateStr.isNotEmpty()) {
                    Text(dateStr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) { Text("\u22EE") }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(text = { Text("Edit") }, onClick = { menuExpanded = false; onEdit() })
                    DropdownMenuItem(text = { Text("Delete", color = MaterialTheme.colorScheme.error) }, onClick = { menuExpanded = false; onDelete() })
                }
            }
        }
    }
}

@Composable
fun EditMarkerDialog(
    marker: Marker,
    allLabels: List<Label>,
    attachedLabels: List<Label>,
    folders: List<BookmarkFolder>,
    folderRepo: BookmarkFolderRepository,
    onDismiss: () -> Unit,
    onSave: (String, Int?) -> Unit,
    onAttachLabel: (Long) -> Unit,
    onDetachLabel: (Long) -> Unit,
    onFolderChanged: () -> Unit,
) {
    var caption by remember { mutableStateOf(marker.caption) }
    var selectedColor by remember { mutableStateOf(marker.color) }
    val attachedIds = remember(attachedLabels) { attachedLabels.map { it.id }.toSet() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when {
                    marker.isHighlight -> "Edit Highlight"
                    marker.isNote -> "Edit Note"
                    else -> "Edit Bookmark"
                },
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (marker.isHighlight) {
                    Text("Highlight Color", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HighlightPalette.forEach { (idx, color) ->
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(
                                        width = if (selectedColor == idx) 3.dp else 1.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = CircleShape,
                                    )
                                    .clickable { selectedColor = idx },
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { caption = it },
                        label = { Text(if (marker.isNote) "Note text" else "Caption") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = if (marker.isNote) 3 else 1,
                    )
                }

                if (marker.isBookmark && folders.isNotEmpty()) {
                    Text("Folder", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(folders, key = { it.id }) { folder ->
                            val inFolder = marker.id in folderRepo.getMarkerIdsInFolder(folder.id)
                            FilterChip(
                                selected = inFolder,
                                onClick = {
                                    if (inFolder) folderRepo.detachMarker(folder.id, marker.id)
                                    else folderRepo.attachMarker(folder.id, marker.id)
                                    onFolderChanged()
                                },
                                label = { Text(folder.name) },
                            )
                        }
                    }
                }

                if (allLabels.isNotEmpty()) {
                    Text("Labels (tap to attach/detach)", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(allLabels, key = { it.id }) { label ->
                            val isAttached = label.id in attachedIds
                            FilterChip(
                                selected = isAttached,
                                onClick = {
                                    if (isAttached) onDetachLabel(label.id) else onAttachLabel(label.id)
                                },
                                label = { Text(if (isAttached) "${label.title} \u00D7" else label.title) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(caption, selectedColor) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

enum class SortOrder(val label: String) {
    NEWEST("Newest Created"),
    MODIFIED("Recently Modified"),
    OLDEST("Oldest First"),
    BOOK_ORDER("Book Order (ARI)"),
    CAPTION_AZ("Caption A–Z"),
    COLOR("Highlight Color"),
}

data class BookmarksState(
    val markers: List<Marker> = emptyList(),
    val labels: List<Label> = emptyList(),
    val markerLabels: Map<Long, List<Label>> = emptyMap(),
    val verseSnippets: Map<Int, String> = emptyMap(),
    val isLoading: Boolean = false,
    val currentKind: Int? = Marker.KIND_BOOKMARK,
    val selectedLabelId: Long? = null,
    val selectedColor: Int? = null,
    val searchQuery: String = "",
    val sortOrder: SortOrder = SortOrder.NEWEST,
)

class BookmarksScreenModel : ScreenModel, KoinComponent {

    private val markerRepo: MarkerRepository by inject()
    private val swordManager: SwordManager by inject()
    private val settings: Settings by inject()

    private val _state = MutableStateFlow(
        BookmarksState(
            sortOrder = SortOrder.entries.firstOrNull {
                it.name == settings.getString("marker_list_sort_order", SortOrder.NEWEST.name)
            } ?: SortOrder.NEWEST,
        ),
    )
    val state: StateFlow<BookmarksState> = _state.asStateFlow()

    private var markersJob: Job? = null

    init {
        loadLabels()
        reloadMarkers()
    }

    private fun loadLabels() {
        screenModelScope.launch {
            markerRepo.getLabels().collect { labels ->
                _state.value = _state.value.copy(labels = labels)
            }
        }
    }

    fun filterByKind(kind: Int) {
        _state.value = _state.value.copy(
            currentKind = kind,
            selectedColor = if (kind == Marker.KIND_HIGHLIGHT) _state.value.selectedColor else null,
        )
        reloadMarkers()
    }

    fun filterByColor(color: Int?) {
        _state.value = _state.value.copy(selectedColor = color)
        reloadMarkers()
    }

    fun filterByLabel(labelId: Long?) {
        _state.value = _state.value.copy(selectedLabelId = labelId)
        reloadMarkers()
    }

    fun setSearchQuery(query: String) {
        _state.value = _state.value.copy(searchQuery = query)
        reloadMarkers()
    }

    fun setSortOrder(order: SortOrder) {
        settings.putString("marker_list_sort_order", order.name)
        _state.value = _state.value.copy(
            sortOrder = order,
            markers = applySorting(_state.value.markers, order),
        )
    }

    private fun reloadMarkers() {
        markersJob?.cancel()
        val s = _state.value
        _state.value = s.copy(isLoading = true)
        markersJob = screenModelScope.launch {
            val sourceFlow = if (s.selectedLabelId != null && s.selectedLabelId > 0) {
                markerRepo.getMarkersForLabel(s.selectedLabelId)
            } else {
                markerRepo.getMarkers(s.currentKind)
            }

            sourceFlow.collect { raw ->
                val kindFiltered = if (s.currentKind != null) raw.filter { it.kind == s.currentKind } else raw
                val colorFiltered = if (s.selectedColor != null) kindFiltered.filter { it.color == s.selectedColor } else kindFiltered

                val labelsMap = mutableMapOf<Long, List<Label>>()
                val snippetsMap = mutableMapOf<Int, String>()
                val defaultBible = swordManager.getBibleModules().keys.firstOrNull()

                for (m in colorFiltered) {
                    labelsMap[m.id] = runCatching { markerRepo.getLabelsForMarker(m.id).first() }.getOrDefault(emptyList())
                    if (defaultBible != null && m.ari !in snippetsMap) {
                        val bDef = SwordBibleReader.bookDefForId(Ari.decodeBook(m.ari))
                        if (bDef != null) {
                            val rawText = swordManager.readVerse(defaultBible, bDef.osisId, Ari.decodeChapter(m.ari), Ari.decodeVerse(m.ari))
                            snippetsMap[m.ari] = OsisTextFilter.stripMarkup(rawText).trim()
                        }
                    }
                }

                val unlabeledFiltered = if (s.selectedLabelId == BookmarksScreen.UNLABELED_FILTER_ID) {
                    colorFiltered.filter { labelsMap[it.id].isNullOrEmpty() }
                } else {
                    colorFiltered
                }

                val q = s.searchQuery.trim().lowercase()
                val searched = if (q.isBlank()) {
                    unlabeledFiltered
                } else {
                    unlabeledFiltered.filter { m ->
                        m.caption.lowercase().contains(q) ||
                            (snippetsMap[m.ari]?.lowercase()?.contains(q) == true) ||
                            Ari.referenceString(m.ari).lowercase().contains(q)
                    }
                }

                _state.value = _state.value.copy(
                    markers = applySorting(searched),
                    markerLabels = labelsMap,
                    verseSnippets = snippetsMap,
                    isLoading = false,
                )
            }
        }
    }

    private fun applySorting(markers: List<Marker>, order: SortOrder? = null): List<Marker> {
        return when (order ?: _state.value.sortOrder) {
            SortOrder.NEWEST -> markers.sortedByDescending { it.createdAt ?: "" }
            SortOrder.MODIFIED -> markers.sortedByDescending { it.updatedAt ?: it.createdAt ?: "" }
            SortOrder.OLDEST -> markers.sortedBy { it.createdAt ?: "" }
            SortOrder.BOOK_ORDER -> markers.sortedBy { it.ari }
            SortOrder.CAPTION_AZ -> markers.sortedBy { it.caption.lowercase() }
            SortOrder.COLOR -> markers.sortedBy { it.color ?: Int.MAX_VALUE }
        }
    }

    fun formatBatchCopy(items: List<Marker>): String {
        return items.joinToString("\n\n") { m ->
            val ref = Ari.referenceString(m.ari)
            val snip = _state.value.verseSnippets[m.ari].orEmpty()
            buildString {
                append(ref)
                if (m.caption.isNotBlank() && m.caption != ref) append(" — ${m.caption}")
                if (snip.isNotBlank()) append("\n$snip")
            }
        }
    }

    fun updateMarker(marker: Marker) {
        screenModelScope.launch { markerRepo.updateMarker(marker) }
    }

    fun deleteMarker(id: Long) {
        screenModelScope.launch { markerRepo.deleteMarker(id) }
    }

    fun deleteMarkers(ids: List<Long>) {
        screenModelScope.launch { markerRepo.deleteMarkers(ids) }
    }

    fun createLabel(title: String) {
        screenModelScope.launch { markerRepo.createLabel(Label(title = title)) }
    }

    fun attachLabel(markerId: Long, labelId: Long) {
        screenModelScope.launch {
            markerRepo.attachLabel(markerId, labelId)
            reloadMarkers()
        }
    }

    fun detachLabel(markerId: Long, labelId: Long) {
        screenModelScope.launch {
            markerRepo.detachLabel(markerId, labelId)
            reloadMarkers()
        }
    }
}
