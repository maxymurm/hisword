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
import com.adventdigital.hisword.domain.model.Label
import com.adventdigital.hisword.domain.repository.MarkerRepository
import com.adventdigital.hisword.ui.screens.settings.RgbColorPickerDialog
import com.adventdigital.hisword.ui.theme.*
import com.russhwolf.settings.Settings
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

        var editLabel by remember { mutableStateOf<Label?>(null) }
        var showCreate by remember { mutableStateOf(false) }
        var confirmDeleteLabel by remember { mutableStateOf<Label?>(null) }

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
            if (state.labels.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    Text("No labels yet. Tap + to create one.")
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(state.labels, key = { _, l -> l.id }) { index, label ->
                        LabelCard(
                            label = label,
                            markerCount = state.markerCounts[label.id] ?: 0,
                            canMoveUp = index > 0,
                            canMoveDown = index < state.labels.lastIndex,
                            onMoveUp = { vm.moveLabel(index, index - 1) },
                            onMoveDown = { vm.moveLabel(index, index + 1) },
                            onEdit = { editLabel = label },
                            onDelete = { confirmDeleteLabel = label },
                        )
                    }
                }
            }
        }

        if (showCreate) {
            LabelEditDialog(
                title = "Create Label",
                initialTitle = "",
                initialColor = null,
                existingTitles = state.labels.map { it.title.lowercase() }.toSet(),
                onSave = { title, color ->
                    vm.createLabel(title, color)
                    showCreate = false
                },
                onDismiss = { showCreate = false },
            )
        }

        editLabel?.let { label ->
            LabelEditDialog(
                title = "Edit Label",
                initialTitle = label.title,
                initialColor = label.backgroundColor,
                existingTitles = state.labels.filter { it.id != label.id }.map { it.title.lowercase() }.toSet(),
                onSave = { title, color ->
                    vm.updateLabel(label.id, title, color)
                    editLabel = null
                },
                onDismiss = { editLabel = null },
            )
        }

        confirmDeleteLabel?.let { label ->
            val count = state.markerCounts[label.id] ?: 0
            AlertDialog(
                onDismissRequest = { confirmDeleteLabel = null },
                title = { Text("Delete Label?") },
                text = {
                    Text(
                        if (count > 0) {
                            "Delete '${label.title}'? It is currently attached to $count bookmark(s)/marker(s)."
                        } else {
                            "Delete '${label.title}'?"
                        },
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            vm.deleteLabel(label.id)
                            confirmDeleteLabel = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    ) { Text("Delete") }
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
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val bgColor = labelColorFromIndex(label.backgroundColor)

    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onEdit)) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(22.dp).clip(CircleShape).background(bgColor))
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = label.title, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "$markerCount marker${if (markerCount == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onMoveUp, enabled = canMoveUp, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("\u25B2") }
            TextButton(onClick = onMoveDown, enabled = canMoveDown, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("\u25BC") }
            TextButton(onClick = onDelete, contentPadding = PaddingValues(horizontal = 6.dp)) {
                Text("Delete", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun LabelEditDialog(
    title: String,
    initialTitle: String,
    initialColor: Int?,
    existingTitles: Set<String>,
    onSave: (String, Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    var labelTitle by remember { mutableStateOf(initialTitle) }
    var selectedColor by remember { mutableStateOf(initialColor) }
    var showRgbPicker by remember { mutableStateOf(false) }

    val isDuplicate = labelTitle.trim().lowercase() in existingTitles

    val colorOptions = listOf(null to Color.Gray) + HighlightPalette

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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

                Text("Color", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(colorOptions) { (idx, color) ->
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(color)
                                .clickable { selectedColor = idx },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selectedColor == idx) {
                                Box(Modifier.size(12.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onPrimary))
                            }
                        }
                    }
                }
                OutlinedButton(onClick = { showRgbPicker = true }) {
                    Text("Custom RGB Color...")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(labelTitle.trim(), selectedColor) },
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

    fun deleteLabel(id: Long) {
        screenModelScope.launch { markerRepo.deleteLabel(id) }
    }
}
