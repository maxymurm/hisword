package com.adventdigital.hisword.ui.screens.markers

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.adventdigital.hisword.data.andbible.AndBibleStore
import com.adventdigital.hisword.data.andbible.BOOKMARK_CUSTOM_ICONS
import com.adventdigital.hisword.data.andbible.LabelStyleConfig
import com.adventdigital.hisword.domain.model.Label
import com.adventdigital.hisword.domain.repository.MarkerRepository
import com.adventdigital.hisword.ui.screens.settings.RgbColorPickerDialog
import com.adventdigital.hisword.ui.screens.study.StudyPadScreen
import com.adventdigital.hisword.ui.theme.*
import com.russhwolf.settings.Settings
import org.koin.compose.koinInject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Full Label Management Screen (AB.7 — AndroidBible Parity):
 * - Custom ordering (Move Up/Down persisted) + Sort A–Z action
 * - Marker count badge per label + Delete confirmation showing affected marker count
 * - Duplicate-name validation + 8 preset colors + full RGB color picker
 */
class LabelManagerScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val vm = rememberScreenModel { LabelManagerViewModel() }
        val state by vm.state.collectAsState()
        val settings: Settings = koinInject()
        val labelStyles by AndBibleStore.labelStyles.collectAsState()

        var searchQuery by remember { mutableStateOf("") }
        var searchMode by remember { mutableStateOf("CONTAINS") } // START | CONTAINS | CONTENT
        var onlyFavourites by remember { mutableStateOf(false) }
        var editLabel by remember { mutableStateOf<Label?>(null) }
        var showCreate by remember { mutableStateOf(false) }
        var confirmDeleteLabel by remember { mutableStateOf<Label?>(null) }

        val visibleLabels = remember(state.labels, labelStyles, searchQuery, searchMode, onlyFavourites) {
            val q = searchQuery.trim().lowercase()
            val contentHitLabelIds = if (searchMode == "CONTENT" && q.isNotEmpty()) {
                AndBibleStore.searchStudyPadEntries(q).map { it.labelId }.toSet()
            } else emptySet()

            state.labels.filter { lbl ->
                val style = labelStyles[lbl.id]
                val favOk = !onlyFavourites || (style?.favourite == true)
                val qOk = when {
                    q.isEmpty() -> true
                    searchMode == "START" -> lbl.title.lowercase().startsWith(q)
                    searchMode == "CONTENT" -> lbl.id in contentHitLabelIds || lbl.title.lowercase().contains(q)
                    else -> lbl.title.lowercase().contains(q)
                }
                favOk && qOk
            }.sortedByDescending { labelStyles[it.id]?.favourite == true }
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        TextButton(onClick = { navigator.pop() }) { Text("Back") }
                    },
                    title = { Text("Labels (${state.labels.size})") },
                    actions = {
                        TextButton(onClick = { vm.sortAlphabetically() }) { Text("A–Z") }
                        IconButton(onClick = { showCreate = true }) {
                            Text("+", style = MaterialTheme.typography.titleLarge)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                )
            },
        ) { padding ->
            Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search labels or StudyPad content...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    item {
                        FilterChip(
                            selected = onlyFavourites,
                            onClick = { onlyFavourites = !onlyFavourites },
                            label = { Text("\u2B50 Favourites") },
                        )
                    }
                    items(listOf("START" to "Starts With", "CONTAINS" to "Contains", "CONTENT" to "StudyPad Content")) { (id, lbl) ->
                        FilterChip(
                            selected = searchMode == id,
                            onClick = { searchMode = id },
                            label = { Text(lbl) },
                        )
                    }
                }

                if (visibleLabels.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No matching labels. Tap + to create one.")
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(visibleLabels, key = { _, l -> l.id }) { index, label ->
                            val style = labelStyles[label.id] ?: LabelStyleConfig(label.id)
                            val iconGlyph = BOOKMARK_CUSTOM_ICONS.find { it.id == style.customIcon }?.glyph
                            LabelCard(
                                label = label,
                                markerCount = state.markerCounts[label.id] ?: 0,
                                iconGlyph = iconGlyph,
                                isFavourite = style.favourite,
                                canMoveUp = index > 0,
                                canMoveDown = index < visibleLabels.lastIndex,
                                onMoveUp = { vm.moveLabel(index, index - 1) },
                                onMoveDown = { vm.moveLabel(index, index + 1) },
                                onOpenStudyPad = { navigator.push(StudyPadScreen(initialLabelId = label.id)) },
                                onEdit = { editLabel = label },
                                onDelete = { confirmDeleteLabel = label },
                            )
                        }
                    }
                }
            }
        }

        if (showCreate) {
            LabelEditDialog(
                title = "Create Label",
                initialTitle = searchQuery.trim(),
                initialColor = null,
                initialStyle = LabelStyleConfig(0L),
                existingTitles = state.labels.map { it.title.lowercase() }.toSet(),
                onSave = { title, color, _ ->
                    vm.createLabel(title, color)
                    showCreate = false
                },
                onDismiss = { showCreate = false },
            )
        }

        editLabel?.let { label ->
            val currentStyle = labelStyles[label.id] ?: LabelStyleConfig(label.id)
            LabelEditDialog(
                title = "Edit Label & Style",
                initialTitle = label.title,
                initialColor = label.backgroundColor,
                initialStyle = currentStyle,
                existingTitles = state.labels.filter { it.id != label.id }.map { it.title.lowercase() }.toSet(),
                onSave = { title, color, style ->
                    vm.updateLabel(label.id, title, color)
                    AndBibleStore.upsertLabelStyle(settings, style.copy(labelId = label.id))
                    editLabel = null
                },
                onDismiss = { editLabel = null },
            )
        }

        confirmDeleteLabel?.let { label ->
            val count = state.markerCounts[label.id] ?: 0
            AlertDialog(
                onDismissRequest = { confirmDeleteLabel = null },
                title = { Text("Delete Label '${label.title}'?") },
                text = {
                    Text(
                        if (count > 0) {
                            "'${label.title}' is attached to $count bookmark(s)/marker(s). Delete only the label or also delete orphaned bookmarks?"
                        } else {
                            "Delete '${label.title}'?"
                        },
                    )
                },
                confirmButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (count > 0) {
                            OutlinedButton(
                                onClick = {
                                    vm.deleteLabel(label.id, deleteOrphaned = true)
                                    confirmDeleteLabel = null
                                },
                            ) { Text("Label + Orphans", color = MaterialTheme.colorScheme.error) }
                        }
                        Button(
                            onClick = {
                                vm.deleteLabel(label.id, deleteOrphaned = false)
                                confirmDeleteLabel = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        ) { Text("Label Only") }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { confirmDeleteLabel = null }) { Text("Cancel") }
                },
            )
        }
    }
}

@Composable
private fun LabelCard(
    label: Label,
    markerCount: Int,
    iconGlyph: String? = null,
    isFavourite: Boolean = false,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onOpenStudyPad: () -> Unit = {},
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val bgColor = labelColorFromIndex(label.backgroundColor)

    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onEdit)) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(26.dp).clip(CircleShape).background(bgColor), contentAlignment = Alignment.Center) {
                if (iconGlyph != null) Text(iconGlyph)
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = (if (isFavourite) "\u2B50 " else "") + label.title,
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = "$markerCount marker${if (markerCount == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onOpenStudyPad, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("Pad") }
            TextButton(onClick = onMoveUp, enabled = canMoveUp, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("\u25B2") }
            TextButton(onClick = onMoveDown, enabled = canMoveDown, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("\u25BC") }
            TextButton(onClick = onDelete, contentPadding = PaddingValues(horizontal = 4.dp)) {
                Text("Del", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun LabelEditDialog(
    title: String,
    initialTitle: String,
    initialColor: Int?,
    initialStyle: LabelStyleConfig = LabelStyleConfig(0L),
    existingTitles: Set<String>,
    onSave: (String, Int?, LabelStyleConfig) -> Unit,
    onDismiss: () -> Unit,
) {
    var labelTitle by remember { mutableStateOf(initialTitle) }
    var selectedColor by remember { mutableStateOf(initialColor) }
    var style by remember { mutableStateOf(initialStyle) }
    var showRgbPicker by remember { mutableStateOf(false) }

    val isDuplicate = labelTitle.trim().lowercase() in existingTitles
    val colorOptions = listOf(null to Color.Gray) + HighlightPalette

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    OutlinedTextField(
                        value = labelTitle,
                        onValueChange = { labelTitle = it },
                        label = { Text("Label Name") },
                        isError = isDuplicate,
                        supportingText = if (isDuplicate) {
                            { Text("A label with this name already exists") }
                        } else null,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("\u2B50 Favourite Label", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = style.favourite, onCheckedChange = { style = style.copy(favourite = it) })
                    }
                }

                item {
                    Text("Color", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(colorOptions) { (idx, color) ->
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .clickable { selectedColor = idx },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selectedColor == idx) {
                                    Box(Modifier.size(11.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onPrimary))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(onClick = { showRgbPicker = true }) {
                        Text("Custom RGB Color...")
                    }
                }

                item {
                    Text("Custom Icon (31 AndBible Icons)", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = style.customIcon == null,
                                onClick = { style = style.copy(customIcon = null) },
                                label = { Text("None") },
                            )
                        }
                        items(BOOKMARK_CUSTOM_ICONS, key = { it.id }) { ic ->
                            FilterChip(
                                selected = style.customIcon == ic.id,
                                onClick = { style = style.copy(customIcon = ic.id) },
                                label = { Text("${ic.glyph} ${ic.label}") },
                            )
                        }
                    }
                }

                item {
                    Text("Visual Display Style (Partial vs Whole Verse)", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = style.underlineStyle,
                                onClick = { style = style.copy(underlineStyle = !style.underlineStyle) },
                                label = { Text("Underline") },
                            )
                        }
                        item {
                            FilterChip(
                                selected = style.underlineStyleWholeVerse,
                                onClick = { style = style.copy(underlineStyleWholeVerse = !style.underlineStyleWholeVerse) },
                                label = { Text("Underline Verse") },
                            )
                        }
                        item {
                            FilterChip(
                                selected = style.markerStyle,
                                onClick = { style = style.copy(markerStyle = !style.markerStyle) },
                                label = { Text("Marker Icon") },
                            )
                        }
                        item {
                            FilterChip(
                                selected = style.markerStyleWholeVerse,
                                onClick = { style = style.copy(markerStyleWholeVerse = !style.markerStyleWholeVerse) },
                                label = { Text("Marker Verse") },
                            )
                        }
                        item {
                            FilterChip(
                                selected = style.hideStyle,
                                onClick = { style = style.copy(hideStyle = !style.hideStyle) },
                                label = { Text("Hide Partial") },
                            )
                        }
                        item {
                            FilterChip(
                                selected = style.hideStyleWholeVerse,
                                onClick = { style = style.copy(hideStyleWholeVerse = !style.hideStyleWholeVerse) },
                                label = { Text("Hide Verse") },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(labelTitle.trim(), selectedColor, style) },
                enabled = labelTitle.isNotBlank() && !isDuplicate,
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )

    if (showRgbPicker) {
        val seedArgb = if (selectedColor != null && selectedColor!! !in 1..8) {
            (selectedColor!!.toLong() and 0xFFFFFFFFL)
        } else {
            0xFF6366F1L
        }
        RgbColorPickerDialog(
            title = "Custom Label Color",
            initialArgb = seedArgb,
            onApply = { argb ->
                selectedColor = argb.toInt()
                showRgbPicker = false
            },
            onDismiss = { showRgbPicker = false },
        )
    }
}

fun labelColorFromIndex(index: Int?): Color = when {
    index == null -> Color.Gray
    index in 1..8 -> highlightColorForIndex(index) ?: Color.Gray
    else -> Color((index.toLong() and 0xFFFFFFFFL) or 0xFF000000L)
}

data class LabelManagerState(
    val labels: List<Label> = emptyList(),
    val markerCounts: Map<Long, Int> = emptyMap(),
)

class LabelManagerViewModel : ScreenModel, KoinComponent {
    private val markerRepo: MarkerRepository by inject()
    private val settings: Settings by inject()
    private val _state = MutableStateFlow(LabelManagerState())
    val state: StateFlow<LabelManagerState> = _state.asStateFlow()

    init {
        screenModelScope.launch {
            markerRepo.getLabels().collect { labels ->
                val ordered = applySavedOrder(labels)
                val counts = mutableMapOf<Long, Int>()
                for (l in ordered) {
                    counts[l.id] = runCatching { markerRepo.getMarkersForLabel(l.id).first().size }.getOrDefault(0)
                }
                _state.value = LabelManagerState(labels = ordered, markerCounts = counts)
            }
        }
    }

    private fun applySavedOrder(labels: List<Label>): List<Label> {
        val raw = settings.getString("label_order_ids", "")
        if (raw.isBlank()) return labels
        val orderMap = raw.split(",").mapNotNull { it.toLongOrNull() }.withIndex().associate { it.value to it.index }
        return labels.sortedBy { orderMap[it.id] ?: Int.MAX_VALUE }
    }

    private fun persistOrder(labels: List<Label>) {
        settings.putString("label_order_ids", labels.joinToString(",") { it.id.toString() })
    }

    fun moveLabel(fromIndex: Int, toIndex: Int) {
        val list = _state.value.labels.toMutableList()
        if (fromIndex !in list.indices || toIndex !in list.indices) return
        val item = list.removeAt(fromIndex)
        list.add(toIndex, item)
        persistOrder(list)
        _state.value = _state.value.copy(labels = list)
    }

    fun sortAlphabetically() {
        val sorted = _state.value.labels.sortedBy { it.title.lowercase() }
        persistOrder(sorted)
        _state.value = _state.value.copy(labels = sorted)
    }

    fun createLabel(title: String, color: Int?) {
        screenModelScope.launch { markerRepo.createLabel(Label(title = title, backgroundColor = color)) }
    }

    fun updateLabel(id: Long, title: String, color: Int?) {
        screenModelScope.launch { markerRepo.updateLabel(Label(id = id, title = title, backgroundColor = color)) }
    }

    fun deleteLabel(id: Long, deleteOrphaned: Boolean = false) {
        screenModelScope.launch {
            if (deleteOrphaned) {
                val attached = runCatching { markerRepo.getMarkersForLabel(id).first() }.getOrDefault(emptyList())
                val orphanIds = attached.filter { m ->
                    val otherLabels = runCatching { markerRepo.getLabelsForMarker(m.id).first() }.getOrDefault(emptyList())
                    otherLabels.none { it.id != id }
                }.map { it.id }
                if (orphanIds.isNotEmpty()) markerRepo.deleteMarkers(orphanIds)
            }
            markerRepo.deleteLabel(id)
        }
    }
}
