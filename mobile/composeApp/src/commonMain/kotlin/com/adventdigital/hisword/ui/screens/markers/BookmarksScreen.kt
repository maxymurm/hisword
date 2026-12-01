package com.adventdigital.hisword.ui.screens.markers

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.adventdigital.hisword.data.repository.BookmarkFolder
import com.adventdigital.hisword.data.repository.BookmarkFolderRepository
import com.adventdigital.hisword.domain.model.Label
import com.adventdigital.hisword.domain.model.Marker
import com.adventdigital.hisword.domain.repository.MarkerRepository
import com.adventdigital.hisword.ui.screens.bible.BibleReaderScreen
import com.adventdigital.hisword.ui.screens.bible.BibleReaderViewModel
import com.adventdigital.hisword.ui.theme.*
import com.adventdigital.hisword.util.Ari
import org.koin.compose.koinInject
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class BookmarksScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = rememberScreenModel { BookmarksScreenModel() }
        val state by screenModel.state.collectAsState()

        var selectedTab by remember { mutableStateOf(0) }
        var showCreateLabelDialog by remember { mutableStateOf(false) }
        var showCreateFolderDialog by remember { mutableStateOf(false) }
        var showEditMarkerDialog by remember { mutableStateOf<Marker?>(null) }
        var showSortMenu by remember { mutableStateOf(false) }
        val folderRepo: BookmarkFolderRepository = koinInject()
        var folders by remember { mutableStateOf(folderRepo.getAllFolders()) }
        var selectedFolderId by remember { mutableStateOf<Long?>(null) }
        val folderMarkerIds = remember(selectedFolderId, folders) {
            selectedFolderId?.let { folderRepo.getMarkerIdsInFolder(it) }
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Bookmarks & Notes") },
                    navigationIcon = {
                        TextButton(onClick = { navigator.pop() }) {
                            Text("\u2190")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                    actions = {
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
                                        text = {
                                            Text(
                                                when (order) {
                                                    SortOrder.NEWEST -> "Newest First"
                                                    SortOrder.OLDEST -> "Oldest First"
                                                    SortOrder.BOOK_ORDER -> "Book Order"
                                                }
                                            )
                                        },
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
        ) { padding ->
            Column(modifier = Modifier.padding(padding)) {
                // Search bar
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = { screenModel.setSearchQuery(it) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    placeholder = { Text("Search notes...") },
                    singleLine = true,
                )

                // Tabs for Bookmarks, Notes, Highlights
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = {
                            selectedTab = 0
                            screenModel.filterByKind(Marker.KIND_BOOKMARK)
                        },
                        text = { Text("Bookmarks") },
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = {
                            selectedTab = 1
                            screenModel.filterByKind(Marker.KIND_NOTE)
                        },
                        text = { Text("Notes") },
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = {
                            selectedTab = 2
                            screenModel.filterByKind(Marker.KIND_HIGHLIGHT)
                        },
                        text = { Text("Highlights") },
                    )
                }

                // Bookmark Folders row on Bookmarks tab (PS.10)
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
                    val colorNames = mapOf(
                        1 to "Yellow", 2 to "Green", 3 to "Blue", 4 to "Pink",
                        5 to "Purple", 6 to "Orange", 7 to "Red", 8 to "Teal",
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item {
                            FilterChip(
                                selected = state.selectedColor == null,
                                onClick = { screenModel.filterByColor(null) },
                                label = { Text("All Colors") },
                            )
                        }
                        items(HighlightPalette) { (colorIdx, colorValue) ->
                            FilterChip(
                                selected = state.selectedColor == colorIdx,
                                onClick = { screenModel.filterByColor(colorIdx) },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(colorValue),
                                    )
                                },
                                label = { Text(colorNames[colorIdx] ?: "Color $colorIdx") },
                            )
                        }
                    }
                }

                // Label filter chips
                if (state.labels.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item {
                            FilterChip(
                                selected = state.selectedLabelId == null,
                                onClick = { screenModel.filterByLabel(null) },
                                label = { Text("All") },
                            )
                        }
                        items(state.labels) { label ->
                            FilterChip(
                                selected = state.selectedLabelId == label.id,
                                onClick = { screenModel.filterByLabel(label.id) },
                                label = { Text(label.title) },
                            )
                        }
                    }
                }

                if (state.isLoading) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                } else if (state.markers.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = when (selectedTab) {
                                    0 -> "No bookmarks yet"
                                    1 -> "No notes yet"
                                    2 -> "No highlights yet"
                                    else -> "No items yet"
                                },
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Long-press a verse to add one",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    val visibleMarkers = if (folderMarkerIds != null && selectedTab == 0) {
                        state.markers.filter { it.id in folderMarkerIds }
                    } else {
                        state.markers
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(visibleMarkers, key = { it.id }) { marker ->
                            MarkerCard(
                                marker = marker,
                                onNavigate = { navigator.push(BibleReaderScreen(initialAri = it.ari)) },
                                onDelete = { screenModel.deleteMarker(it) },
                                onEdit = { showEditMarkerDialog = it },
                            )
                        }
                    }
                }
            }

            if (showCreateFolderDialog) {
                var folderName by remember { mutableStateOf("") }
                var folderColor by remember { mutableStateOf("#4F46E5") }
                AlertDialog(
                    onDismissRequest = { showCreateFolderDialog = false },
                    title = { Text("New Bookmark Folder") },
                    text = {
                        OutlinedTextField(
                            value = folderName,
                            onValueChange = { folderName = it },
                            label = { Text("Folder Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    },
                    confirmButton = {
                        Button(
                            enabled = folderName.isNotBlank(),
                            onClick = {
                                folderRepo.createFolder(folderName, folderColor, selectedFolderId)
                                folders = folderRepo.getAllFolders()
                                showCreateFolderDialog = false
                            },
                        ) { Text("Create") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showCreateFolderDialog = false }) { Text("Cancel") }
                    },
                )
            }

            // Create Label Dialog
            if (showCreateLabelDialog) {
                CreateLabelDialog(
                    onDismiss = { showCreateLabelDialog = false },
                    onCreate = { title ->
                        screenModel.createLabel(title)
                        showCreateLabelDialog = false
                    },
                )
            }

            // Edit Marker Dialog
            showEditMarkerDialog?.let { marker ->
                EditMarkerDialog(
                    marker = marker,
                    labels = state.labels,
                    onDismiss = { showEditMarkerDialog = null },
                    onSave = { caption ->
                        screenModel.updateMarkerCaption(marker.id, caption)
                        showEditMarkerDialog = null
                    },
                    onAttachLabel = { labelId ->
                        screenModel.attachLabel(marker.id, labelId)
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarkerCard(
    marker: Marker,
    onNavigate: (Marker) -> Unit = {},
    onDelete: (Long) -> Unit = {},
    onEdit: (Marker) -> Unit = {},
) {
    val (book, chapter, verse) = Ari.decode(marker.ari)
    val bookName = BibleReaderViewModel.getBookName(book)
    val kindLabel = when (marker.kind) {
        Marker.KIND_BOOKMARK -> "Bookmark"
        Marker.KIND_NOTE -> "Note"
        Marker.KIND_HIGHLIGHT -> "Highlight"
        else -> "Unknown"
    }

    val highlightColor = highlightColorForIndex(marker.color)

    var showMenu by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth().clickable { onNavigate(marker) },
    ) {
        Row(modifier = Modifier.padding(16.dp)) {
            // Color indicator for highlights
            if (highlightColor != null) {
                Box(
                    modifier = Modifier
                        .size(8.dp, 48.dp)
                        .clip(CircleShape)
                        .background(highlightColor)
                )
                Spacer(modifier = Modifier.width(12.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "$bookName $chapter:$verse",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = kindLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (marker.caption.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = marker.caption,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 3,
                    )
                }
                if (marker.createdAt != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = marker.createdAt.take(10),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Box {
                IconButton(onClick = { showMenu = true }) {
                    Text("...")
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("Edit") },
                        onClick = {
                            showMenu = false
                            onEdit(marker)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete") },
                        onClick = {
                            showMenu = false
                            onDelete(marker.id)
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun CreateLabelDialog(
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit,
) {
    var title by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Label") },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Label Name") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
        },
        confirmButton = {
            Button(
                onClick = { onCreate(title) },
                enabled = title.isNotBlank(),
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun EditMarkerDialog(
    marker: Marker,
    labels: List<Label>,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onAttachLabel: (Long) -> Unit,
) {
    var caption by remember { mutableStateOf(marker.caption) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit ${if (marker.isNote) "Note" else "Marker"}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    label = { Text(if (marker.isNote) "Note text" else "Caption") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = if (marker.isNote) 3 else 1,
                )

                if (labels.isNotEmpty()) {
                    Text("Labels", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(labels) { label ->
                            AssistChip(
                                onClick = { onAttachLabel(label.id) },
                                label = { Text(label.title) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(caption) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

data class BookmarksState(
    val markers: List<Marker> = emptyList(),
    val labels: List<Label> = emptyList(),
    val isLoading: Boolean = false,
    val currentKind: Int? = null,
    val selectedLabelId: Long? = null,
    val selectedColor: Int? = null,
    val searchQuery: String = "",
    val sortOrder: SortOrder = SortOrder.NEWEST,
)

enum class SortOrder { NEWEST, OLDEST, BOOK_ORDER }

class BookmarksScreenModel : ScreenModel, KoinComponent {

    private val markerRepo: MarkerRepository by inject()

    private val _state = MutableStateFlow(BookmarksState())
    val state: StateFlow<BookmarksState> = _state.asStateFlow()

    init {
        loadMarkers(null)
        loadLabels()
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
        loadMarkers(kind)
    }

    fun filterByColor(color: Int?) {
        _state.value = _state.value.copy(selectedColor = color)
        loadMarkers(_state.value.currentKind)
    }

    fun filterByLabel(labelId: Long?) {
        _state.value = _state.value.copy(selectedLabelId = labelId)
        if (labelId != null) {
            screenModelScope.launch {
                markerRepo.getMarkersForLabel(labelId).collect { markers ->
                    val kind = _state.value.currentKind
                    val filtered = if (kind != null) markers.filter { it.kind == kind } else markers
                    _state.value = _state.value.copy(markers = applySorting(filtered), isLoading = false)
                }
            }
        } else {
            loadMarkers(_state.value.currentKind)
        }
    }

    fun setSearchQuery(query: String) {
        _state.value = _state.value.copy(searchQuery = query)
        if (query.isBlank()) {
            loadMarkers(_state.value.currentKind)
        } else {
            screenModelScope.launch {
                markerRepo.searchMarkers(query).collect { markers ->
                    val kind = _state.value.currentKind
                    val filtered = if (kind != null) markers.filter { it.kind == kind } else markers
                    _state.value = _state.value.copy(markers = applySorting(filtered), isLoading = false)
                }
            }
        }
    }

    fun setSortOrder(order: SortOrder) {
        _state.value = _state.value.copy(
            sortOrder = order,
            markers = applySorting(_state.value.markers, order),
        )
    }

    private fun applySorting(markers: List<Marker>, order: SortOrder? = null): List<Marker> {
        return when (order ?: _state.value.sortOrder) {
            SortOrder.NEWEST -> markers.sortedByDescending { it.createdAt ?: "" }
            SortOrder.OLDEST -> markers.sortedBy { it.createdAt ?: "" }
            SortOrder.BOOK_ORDER -> markers.sortedBy { it.ari }
        }
    }

    private fun loadMarkers(kind: Int?) {
        _state.value = _state.value.copy(isLoading = true)
        screenModelScope.launch {
            markerRepo.getMarkers(kind).collect { markers ->
                val color = _state.value.selectedColor
                val filtered = if (color != null) markers.filter { it.color == color } else markers
                _state.value = _state.value.copy(markers = applySorting(filtered), isLoading = false)
            }
        }
    }

    fun deleteMarker(id: Long) {
        screenModelScope.launch {
            markerRepo.deleteMarker(id)
        }
    }

    fun createLabel(title: String) {
        screenModelScope.launch {
            markerRepo.createLabel(Label(title = title))
        }
    }

    fun updateMarkerCaption(id: Long, caption: String) {
        screenModelScope.launch {
            val marker = markerRepo.getMarker(id) ?: return@launch
            markerRepo.updateMarker(marker.copy(caption = caption))
        }
    }

    fun attachLabel(markerId: Long, labelId: Long) {
        screenModelScope.launch {
            markerRepo.attachLabel(markerId, labelId)
        }
    }
}
