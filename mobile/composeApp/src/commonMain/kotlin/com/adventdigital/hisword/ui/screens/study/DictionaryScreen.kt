package com.adventdigital.hisword.ui.screens.study

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.adventdigital.hisword.data.sword.SwordManager
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Dedicated SWORD Dictionary & Lexicon browser screen (DW.2).
 * Supports Easton's, Smith's, Nave's, Strong's, and any installed RawLD/RawLD4/ZLD dictionary.
 */
class DictionaryScreen(
    private val initialTerm: String = "",
) : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = rememberScreenModel { DictionaryViewModel() }
        val state by viewModel.state.collectAsState()

        LaunchedEffect(Unit) {
            viewModel.loadDictionaries(initialTerm)
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Dictionaries & Lexicons") },
                    navigationIcon = {
                        TextButton(onClick = { navigator.pop() }) { Text("Back") }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                )
            },
        ) { padding ->
            Column(modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp)) {
                if (state.dictionaries.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            "No SWORD dictionary modules installed.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    return@Column
                }

                // Dictionary selector chips
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 12.dp),
                ) {
                    items(state.dictionaries, key = { it.first }) { (key, name) ->
                        FilterChip(
                            selected = state.selectedModuleKey == key,
                            onClick = { viewModel.selectDictionary(key) },
                            label = { Text(name.take(22)) },
                        )
                    }
                }

                // Search input
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = { viewModel.updateQuery(it) },
                        modifier = Modifier.weight(1f),
                        label = { Text("Look up word or topic") },
                        singleLine = true,
                    )
                    FilledTonalButton(
                        onClick = { viewModel.lookup(state.query) },
                        enabled = state.query.isNotBlank(),
                    ) { Text("Define") }
                }

                Spacer(Modifier.height(12.dp))

                if (state.definition.isNotBlank()) {
                    Card(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(16.dp)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = state.selectedTerm,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f),
                                )
                                // Bishop Dictionary Prev / Next Entry navigation (BS.7)
                                val idx = state.allKeys.indexOfFirst { it.equals(state.selectedTerm, ignoreCase = true) }
                                if (idx >= 0) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        TextButton(
                                            enabled = idx > 0,
                                            onClick = { viewModel.lookup(state.allKeys[idx - 1]) },
                                        ) { Text("◀ Prev") }
                                        TextButton(
                                            enabled = idx < state.allKeys.lastIndex,
                                            onClick = { viewModel.lookup(state.allKeys[idx + 1]) },
                                        ) { Text("Next ▶") }
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            val defParagraphs = remember(state.definition) {
                                state.definition.split(Regex("\\n{2,}"))
                                    .map { it.trim() }
                                    .filter { it.isNotEmpty() }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                defParagraphs.forEach { para ->
                                    Text(
                                        text = para,
                                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 23.sp),
                                    )
                                }
                            }
                        }
                    }
                } else if (state.filteredKeys.isNotEmpty()) {
                    // Ezra-style Alphabetical Collapsible Letter Accordions (A..Z, #)
                    val grouped = remember(state.filteredKeys) {
                        state.filteredKeys.groupBy { k ->
                            val first = k.trim().firstOrNull()?.uppercaseChar()
                            if (first != null && first.isLetter()) first.toString() else "#"
                        }.toList().sortedBy { it.first }
                    }
                    var expandedLetter by remember(state.selectedModuleKey, state.query) {
                        mutableStateOf(if (state.query.isNotBlank()) grouped.firstOrNull()?.first else null)
                    }
                    Text(
                        "Entries (${state.filteredKeys.size} across ${grouped.size} sections)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        grouped.forEach { (letter, terms) ->
                            item(key = "letter_$letter") {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        expandedLetter = if (expandedLetter == letter) null else letter
                                    },
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            "${if (expandedLetter == letter) "▾" else "▸"} $letter",
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text("${terms.size}", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            if (expandedLetter == letter) {
                                items(terms.take(200), key = { "${letter}_$it" }) { term ->
                                    ListItem(
                                        headlineContent = { Text(term) },
                                        modifier = Modifier.clickable { viewModel.lookup(term) },
                                    )
                                    HorizontalDivider()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

data class DictionaryUiState(
    val dictionaries: List<Pair<String, String>> = emptyList(),
    val selectedModuleKey: String = "",
    val allKeys: List<String> = emptyList(),
    val query: String = "",
    val selectedTerm: String = "",
    val definition: String = "",
) {
    val filteredKeys: List<String>
        get() = if (query.isBlank()) {
            allKeys
        } else {
            allKeys.filter { it.contains(query, ignoreCase = true) }
        }
}

class DictionaryViewModel : ScreenModel, KoinComponent {
    private val swordManager: SwordManager by inject()
    private val _state = MutableStateFlow(DictionaryUiState())
    val state: StateFlow<DictionaryUiState> = _state.asStateFlow()

    fun loadDictionaries(initialTerm: String = "") {
        screenModelScope.launch {
            val dicts = withContext(Dispatchers.IO) {
                swordManager.loadModules()
                swordManager.getDictionaryModules()
                    .map { (k, cfg) -> k to cfg.description.ifBlank { cfg.moduleName } }
                    .sortedBy { it.second }
            }
            _state.value = _state.value.copy(dictionaries = dicts)
            if (dicts.isNotEmpty()) {
                selectDictionary(dicts.first().first)
                if (initialTerm.isNotBlank()) {
                    _state.value = _state.value.copy(query = initialTerm)
                    lookup(initialTerm)
                }
            }
        }
    }

    fun selectDictionary(moduleKey: String) {
        _state.value = _state.value.copy(selectedModuleKey = moduleKey, definition = "", selectedTerm = "")
        screenModelScope.launch {
            val keys = withContext(Dispatchers.IO) {
                swordManager.getDictionaryKeys(moduleKey)
            }
            _state.value = _state.value.copy(allKeys = keys)
        }
    }

    fun updateQuery(query: String) {
        _state.value = _state.value.copy(query = query, definition = "")
    }

    fun lookup(term: String) {
        val key = _state.value.selectedModuleKey
        if (key.isBlank() || term.isBlank()) return
        screenModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                swordManager.lookupDictionary(key, term.trim())
            }
            _state.value = _state.value.copy(
                selectedTerm = term.trim(),
                definition = text.ifBlank { "Entry not found for \"$term\"." },
            )
        }
    }
}
