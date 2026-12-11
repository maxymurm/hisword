package com.adventdigital.hisword.ui.screens.search

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.russhwolf.settings.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.adventdigital.hisword.data.repository.SwordBibleReader
import com.adventdigital.hisword.data.sword.SwordManager
import com.adventdigital.hisword.data.sword.SwordVersification
import com.adventdigital.hisword.domain.model.SearchResult
import com.adventdigital.hisword.domain.model.Verse
import com.adventdigital.hisword.domain.repository.BibleReaderFactory
import com.adventdigital.hisword.domain.repository.BibleVersionRepository
import com.adventdigital.hisword.domain.repository.ModuleInfo
import com.adventdigital.hisword.domain.usecase.SearchEngine
import com.adventdigital.hisword.domain.usecase.SearchUseCase
import com.adventdigital.hisword.ui.layout.LocalAdaptiveLayout
import com.adventdigital.hisword.ui.screens.bible.BibleReaderScreen
import com.adventdigital.hisword.ui.theme.HighlightYellow
import com.adventdigital.hisword.ui.theme.ReaderPreferencesStore
import com.adventdigital.hisword.util.Ari
import com.adventdigital.hisword.util.PassageReferenceParser
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

enum class SearchScope(val label: String) {
    ALL("All"),
    OT("Old Testament"),
    NT("New Testament"),
    CURRENT_BOOK("Current Book"),
    CUSTOM("Select Books…"),
    COMMENTARY("Commentaries"),
}

private data class BiblicalCategory(
    val label: String,
    val bookIds: Set<Int>,
)

private val BIBLICAL_CATEGORIES = listOf(
    BiblicalCategory("All 66 Books", (1..66).toSet()),
    BiblicalCategory("Old Testament", (1..39).toSet()),
    BiblicalCategory("New Testament", (40..66).toSet()),
    BiblicalCategory("Pentateuch", (1..5).toSet()),
    BiblicalCategory("Historical", (6..17).toSet()),
    BiblicalCategory("Wisdom & Poetry", (18..22).toSet()),
    BiblicalCategory("Major Prophets", (23..27).toSet()),
    BiblicalCategory("Minor Prophets", (28..39).toSet()),
    BiblicalCategory("Gospels", (40..43).toSet()),
    BiblicalCategory("Acts", setOf(44)),
    BiblicalCategory("Pauline Epistles", (45..57).toSet()),
    BiblicalCategory("General Epistles", (58..65).toSet()),
    BiblicalCategory("Apocalypse", setOf(66)),
)

/**
 * Upgraded Offline SWORD Search Screen (PS.6 + AB.11):
 * - Boolean AND / OR / NOT / -exclude, exact phrases "...", wildcards *, Levenshtein fuzzy & Whole-Word toggles
 * - 300ms debounced search
 * - Scopes: All, OT, NT, Current Book, Custom 66-Book/12-Category Filter, Commentaries, plus Strong's #
 * - Live prefix-matching history suggestions, Reference-Jump Fallback, and Multi-Select Copy ActionMode
 */
class EngineSearchScreen(
    private val currentBookId: Int = 1,
    private val initialQuery: String = "",
) : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = rememberScreenModel { EngineSearchViewModel(currentBookId) }
        val state by viewModel.state.collectAsState()
        val readerPrefs by ReaderPreferencesStore.prefs.collectAsState()
        val clipboardManager = LocalClipboardManager.current

        var showTips by remember { mutableStateOf(false) }
        var showBookFilterDialog by remember { mutableStateOf(false) }
        var selectedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
        var statusBanner by remember { mutableStateOf<String?>(null) }

        val inSelectionMode = selectedKeys.isNotEmpty()
        val parsedReference = remember(state.query, currentBookId) {
            PassageReferenceParser.parse(state.query, currentBookId)
        }
        val liveSuggestions = remember(state.query, state.recentSearches) {
            val q = state.query.trim()
            if (q.isBlank()) state.recentSearches
            else state.recentSearches.filter {
                it.contains(q, ignoreCase = true) && !it.equals(q, ignoreCase = true)
            }
        }

        LaunchedEffect(Unit) {
            viewModel.loadModules()
            if (initialQuery.isNotBlank()) viewModel.updateQuery(initialQuery)
        }

        Scaffold(
            topBar = {
                if (inSelectionMode) {
                    TopAppBar(
                        title = { Text("${selectedKeys.size} selected") },
                        navigationIcon = {
                            TextButton(onClick = { selectedKeys = emptySet() }) { Text("Done") }
                        },
                        actions = {
                            TextButton(onClick = {
                                selectedKeys = state.filteredResults.map { "${it.moduleKey}:${it.result.verse.ari}" }.toSet()
                            }) { Text("All") }
                            TextButton(onClick = {
                                val copied = state.filteredResults
                                    .filter { "${it.moduleKey}:${it.result.verse.ari}" in selectedKeys }
                                    .joinToString("\n\n") { item ->
                                        val ch = Ari.decodeChapter(item.result.verse.ari)
                                        val vs = Ari.decodeVerse(item.result.verse.ari)
                                        val txt = item.result.verse.textWithoutFormatting ?: item.result.verse.text
                                        "${item.result.bookName} $ch:$vs (${item.moduleKey.uppercase()})\n$txt"
                                    }
                                clipboardManager.setText(AnnotatedString(copied))
                                statusBanner = "Copied ${selectedKeys.size} result(s) to clipboard"
                                selectedKeys = emptySet()
                            }) { Text("Copy") }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        ),
                    )
                } else {
                    TopAppBar(
                        title = {
                            Text(
                                "Search Scripture",
                                style = MaterialTheme.typography.titleLarge,
                            )
                        },
                        navigationIcon = {
                            IconButton(onClick = { navigator.pop() }) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                            }
                        },
                        actions = {
                            TextButton(onClick = { showBookFilterDialog = true }) {
                                Text(
                                    if (state.scope == SearchScope.CUSTOM) "Books (${state.customBookIds.size})"
                                    else "Books",
                                )
                            }
                            TextButton(onClick = { showTips = true }) { Text("Tips") }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                        ),
                    )
                }
            },
        ) { padding ->
            val layout = LocalAdaptiveLayout.current
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .padding(horizontal = layout.columnSideInsetDp.dp),
            ) {
                if (statusBanner != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(statusBanner!!, style = MaterialTheme.typography.labelMedium)
                            TextButton(onClick = { statusBanner = null }) { Text("OK") }
                        }
                    }
                }

                OutlinedTextField(
                    value = state.query,
                    onValueChange = { viewModel.updateQuery(it) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    shape = CircleShape,
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    placeholder = { Text("Search text, \"phrase\", grace AND truth, or G26...") },
                    singleLine = true,
                    trailingIcon = {
                        if (state.query.isNotEmpty()) {
                            IconButton(onClick = { viewModel.updateQuery("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear")
                            }
                        }
                    },
                )

                // Scope, Whole-Word, Fuzzy & Module filter chips
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(SearchScope.entries) { scope ->
                        FilterChip(
                            selected = state.scope == scope,
                            onClick = {
                                if (scope == SearchScope.CUSTOM) {
                                    showBookFilterDialog = true
                                } else {
                                    viewModel.setScope(scope)
                                }
                            },
                            label = {
                                Text(
                                    if (scope == SearchScope.CUSTOM && state.scope == SearchScope.CUSTOM)
                                        "Books (${state.customBookIds.size})"
                                    else scope.label,
                                )
                            },
                        )
                    }
                    item {
                        FilterChip(
                            selected = state.wholeWordOnly,
                            onClick = { viewModel.toggleWholeWord() },
                            label = { Text("Whole Word") },
                        )
                    }
                    item {
                        FilterChip(
                            selected = state.fuzzyEnabled,
                            onClick = { viewModel.toggleFuzzy() },
                            label = { Text("Fuzzy") },
                        )
                    }
                    if (state.modules.size > 1) {
                        item {
                            FilterChip(
                                selected = state.selectedModuleKey == null,
                                onClick = { viewModel.setModuleFilter(null) },
                                label = { Text("All Versions") },
                            )
                        }
                        items(state.modules, key = { it.key }) { mod ->
                            FilterChip(
                                selected = state.selectedModuleKey == mod.key,
                                onClick = { viewModel.setModuleFilter(mod.key) },
                                label = { Text(mod.key.uppercase()) },
                            )
                        }
                    }
                }

                // Live prefix-matching history suggestions (both blank and while typing)
                if (liveSuggestions.isNotEmpty()) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                if (state.query.isBlank()) "Recent Searches" else "History Suggestions",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TextButton(
                                onClick = { viewModel.clearRecentSearches() },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            ) { Text("Clear") }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(liveSuggestions) { suggestion ->
                                AssistChip(
                                    onClick = { viewModel.updateQuery(suggestion) },
                                    label = { Text(suggestion) },
                                )
                            }
                        }
                    }
                }

                // Quick Reference Jump Card when query parses as a Bible passage reference
                if (parsedReference != null) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clickable {
                                navigator.push(BibleReaderScreen(initialAri = parsedReference.startAri))
                            },
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        ),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    "Jump directly to passage",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                                Text(
                                    parsedReference.displayText,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text("Open \u2192", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                when {
                    state.isSearching -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    state.filteredResults.isNotEmpty() -> {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "${state.filteredResults.size} results",
                                style = MaterialTheme.typography.labelMedium,
                            )
                            Text(
                                "Long-press a verse to multi-select & copy",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(state.filteredResults) { item ->
                                val itemKey = "${item.moduleKey}:${item.result.verse.ari}"
                                val isSelected = itemKey in selectedKeys
                                EngineSearchResultCard(
                                    bookName = item.result.bookName,
                                    chapter = Ari.decodeChapter(item.result.verse.ari),
                                    verse = Ari.decodeVerse(item.result.verse.ari),
                                    text = item.result.verse.textWithoutFormatting ?: item.result.verse.text,
                                    highlightTerms = state.highlightTerms,
                                    moduleKey = item.moduleKey,
                                    isSelected = isSelected,
                                    onClick = {
                                        if (inSelectionMode) {
                                            selectedKeys = if (isSelected) selectedKeys - itemKey else selectedKeys + itemKey
                                        } else {
                                            navigator.push(BibleReaderScreen(initialAri = item.result.verse.ari))
                                        }
                                    },
                                    onLongClick = {
                                        selectedKeys = if (isSelected) selectedKeys - itemKey else selectedKeys + itemKey
                                    },
                                )
                            }
                        }
                    }
                    state.query.length >= 2 && !state.isSearching -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text("No results found for \"${state.query}\"")
                                if (parsedReference != null) {
                                    FilledTonalButton(onClick = {
                                        navigator.push(BibleReaderScreen(initialAri = parsedReference.startAri))
                                    }) {
                                        Text("Jump to ${parsedReference.displayText}")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showBookFilterDialog) {
            BookFilterDialog(
                initialSelectedBookIds = state.customBookIds,
                alphabeticSort = readerPrefs.alphabeticBookSort,
                onDismiss = { showBookFilterDialog = false },
                onApply = { chosen ->
                    viewModel.setCustomBooks(chosen)
                    showBookFilterDialog = false
                },
            )
        }

        if (showTips) {
            AlertDialog(
                onDismissRequest = { showTips = false },
                title = { Text("Search Syntax Tips") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("• Exact phrase: \"living water\"")
                        Text("• Boolean AND: grace AND truth")
                        Text("• Boolean OR: shepherd OR flock")
                        Text("• Exclude term: love -world (or NOT world)")
                        Text("• Wildcard prefix/suffix: shep* or *faith*")
                        Text("• Whole Word toggle: matches 'king' without 'kingdom'")
                        Text("• Strong's number: G26 (Greek) or H1254 (Hebrew)")
                        Text("• Reference jump: type Jn 3:16 or Ps 23 to jump directly")
                        Text("• Multi-select: long-press results to copy multiple verses")
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showTips = false }) { Text("Got it") }
                },
            )
        }
    }
}

@Composable
private fun BookFilterDialog(
    initialSelectedBookIds: Set<Int>,
    alphabeticSort: Boolean,
    onDismiss: () -> Unit,
    onApply: (Set<Int>) -> Unit,
) {
    var selected by remember {
        mutableStateOf(if (initialSelectedBookIds.isEmpty()) (1..66).toSet() else initialSelectedBookIds)
    }
    val orderedBooks = remember(alphabeticSort) {
        val indexed = SwordVersification.allBooks.mapIndexed { idx, def -> (idx + 1) to def.name }
        if (alphabeticSort) indexed.sortedBy { it.second } else indexed
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Filter Search Books (${selected.size}/66)") },
        text = {
            Column(modifier = Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(BIBLICAL_CATEGORIES) { cat ->
                        val active = selected == cat.bookIds
                        FilterChip(
                            selected = active,
                            onClick = { selected = cat.bookIds },
                            label = { Text(cat.label) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { selected = (1..66).toSet() }) { Text("Select All") }
                    TextButton(onClick = { selected = emptySet() }) { Text("Clear") }
                }
                HorizontalDivider()
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(orderedBooks, key = { it.first }) { (bookId, name) ->
                        val checked = bookId in selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selected = if (checked) selected - bookId else selected + bookId
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { c ->
                                    selected = if (c) selected + bookId else selected - bookId
                                },
                            )
                            Text(name, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selected.isNotEmpty(),
                onClick = { onApply(selected) },
            ) { Text("Apply (${selected.size})") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EngineSearchResultCard(
    bookName: String,
    chapter: Int,
    verse: Int,
    text: String,
    highlightTerms: List<String>,
    moduleKey: String,
    isSelected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
) {
    val highlighted = remember(text, highlightTerms) {
        val ranges = SearchEngine.findHighlightRanges(text, highlightTerms)
        buildAnnotatedString {
            append(text)
            ranges.forEach { range ->
                val s = range.first.coerceIn(0, text.length)
                val e = (range.last + 1).coerceIn(s, text.length)
                if (e > s) {
                    addStyle(SpanStyle(background = HighlightYellow, color = Color.Black, fontWeight = FontWeight.SemiBold), s, e)
                }
            }
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${if (isSelected) "✓ " else ""}$bookName $chapter:$verse",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                ) {
                    Text(
                        moduleKey.uppercase(),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(highlighted, style = MaterialTheme.typography.bodyMedium, maxLines = 4)
        }
    }
}

data class EngineSearchState(
    val query: String = "",
    val scope: SearchScope = SearchScope.ALL,
    val currentBookId: Int = 1,
    val customBookIds: Set<Int> = (1..66).toSet(),
    val fuzzyEnabled: Boolean = false,
    val wholeWordOnly: Boolean = false,
    val selectedModuleKey: String? = null,
    val results: List<SearchUseCase.EngineSearchResult> = emptyList(),
    val highlightTerms: List<String> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val isSearching: Boolean = false,
    val modules: List<ModuleInfo> = emptyList(),
) {
    val filteredResults: List<SearchUseCase.EngineSearchResult>
        get() = results.filter { item ->
            val bookId = Ari.decodeBook(item.result.verse.ari)
            val matchesScope = when (scope) {
                SearchScope.ALL, SearchScope.COMMENTARY -> true
                SearchScope.OT -> bookId in 1..39
                SearchScope.NT -> bookId in 40..66
                SearchScope.CURRENT_BOOK -> bookId == currentBookId
                SearchScope.CUSTOM -> customBookIds.isEmpty() || bookId in customBookIds
            }
            val matchesMod = scope == SearchScope.COMMENTARY || selectedModuleKey == null || item.moduleKey == selectedModuleKey
            matchesScope && matchesMod
        }
}

class EngineSearchViewModel(private val currentBookId: Int = 1) : ScreenModel, KoinComponent {
    private val readerFactory: BibleReaderFactory by inject()
    private val versionRepo: BibleVersionRepository by inject()
    private val swordManager: SwordManager by inject()
    private val settings: Settings by inject()

    private val searchUseCase = SearchUseCase(readerFactory)
    private val _state = MutableStateFlow(EngineSearchState(currentBookId = currentBookId, recentSearches = loadRecent()))
    val state: StateFlow<EngineSearchState> = _state.asStateFlow()
    private var debounceJob: Job? = null

    fun loadModules() {
        screenModelScope.launch {
            versionRepo.refreshModules()
            versionRepo.getInstalledModules().collect { modules ->
                _state.value = _state.value.copy(modules = modules)
            }
        }
    }

    fun setScope(scope: SearchScope) {
        _state.value = _state.value.copy(scope = scope)
        if (_state.value.query.trim().length >= 2) scheduleSearch(_state.value.query.trim())
    }

    fun setCustomBooks(bookIds: Set<Int>) {
        _state.value = _state.value.copy(
            scope = SearchScope.CUSTOM,
            customBookIds = bookIds,
        )
        if (_state.value.query.trim().length >= 2) scheduleSearch(_state.value.query.trim())
    }

    fun toggleFuzzy() {
        _state.value = _state.value.copy(fuzzyEnabled = !_state.value.fuzzyEnabled)
        if (_state.value.query.trim().length >= 2) scheduleSearch(_state.value.query.trim())
    }

    fun toggleWholeWord() {
        _state.value = _state.value.copy(wholeWordOnly = !_state.value.wholeWordOnly)
        if (_state.value.query.trim().length >= 2) scheduleSearch(_state.value.query.trim())
    }

    fun setModuleFilter(moduleKey: String?) {
        _state.value = _state.value.copy(selectedModuleKey = moduleKey)
    }

    fun updateQuery(query: String) {
        _state.value = _state.value.copy(query = query)
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            debounceJob?.cancel()
            _state.value = _state.value.copy(results = emptyList(), isSearching = false)
            return
        }
        if (trimmed.length >= 2 && (STRONGS_REGEX.matches(trimmed) || trimmed.length >= 3)) {
            scheduleSearch(trimmed)
        }
    }

    fun clearRecentSearches() {
        settings.remove(KEY_RECENT_SEARCHES)
        _state.value = _state.value.copy(recentSearches = emptyList())
    }

    private fun scheduleSearch(query: String) {
        debounceJob?.cancel()
        debounceJob = screenModelScope.launch {
            delay(300)
            search(query)
        }
    }

    private fun saveRecent(query: String) {
        val updated = (listOf(query) + _state.value.recentSearches.filter { !it.equals(query, ignoreCase = true) }).take(20)
        settings.putString(KEY_RECENT_SEARCHES, updated.joinToString("\n"))
        _state.value = _state.value.copy(recentSearches = updated)
    }

    private fun loadRecent(): List<String> {
        return settings.getStringOrNull(KEY_RECENT_SEARCHES)
            ?.split("\n")
            ?.filter { it.isNotBlank() }
            ?: emptyList()
    }

    private suspend fun search(query: String) {
        val parsed = SearchEngine.parse(query)
        _state.value = _state.value.copy(
            isSearching = true,
            highlightTerms = parsed.highlightTerms.ifEmpty { listOf(query) },
        )
        saveRecent(query)

        val results = withContext(Dispatchers.IO) {
            val scope = _state.value.scope
            val fuzzy = _state.value.fuzzyEnabled
            val wholeWord = _state.value.wholeWordOnly
            val customIds = _state.value.customBookIds

            if (scope == SearchScope.COMMENTARY) {
                val commMods = swordManager.getCommentaryModules().keys.toList()
                val hits = mutableListOf<SearchUseCase.EngineSearchResult>()
                for (comKey in commMods) {
                    for ((bookIdx, bookDef) in SwordVersification.allBooks.withIndex()) {
                        if (hits.size >= 100) break
                        for (ch in 1..bookDef.chapterCount) {
                            if (hits.size >= 100) break
                            val entries = swordManager.readCommentaryChapter(comKey, bookDef.osisId, ch)
                            for ((vNum, text) in entries) {
                                if (SearchEngine.matches(text, parsed, fuzzy = fuzzy, wholeWord = wholeWord)) {
                                    val bookId = bookIdx + 1
                                    val ari = Ari.encode(bookId, ch, vNum)
                                    hits += SearchUseCase.EngineSearchResult(
                                        result = SearchResult(
                                            verse = Verse(
                                                bibleVersionId = 0L,
                                                ari = ari,
                                                bookId = bookId,
                                                chapter = ch,
                                                verse = vNum,
                                                text = text,
                                                textWithoutFormatting = text,
                                            ),
                                            bookName = bookDef.name,
                                        ),
                                        engine = "sword",
                                        moduleKey = comKey,
                                    )
                                    if (hits.size >= 100) break
                                }
                            }
                        }
                    }
                }
                return@withContext hits
            }

            val targetMods = _state.value.selectedModuleKey?.let { key ->
                _state.value.modules.filter { it.key == key }
            } ?: _state.value.modules

            if (STRONGS_REGEX.matches(query)) {
                val strongs = query.uppercase()
                targetMods.flatMap { mod ->
                    swordManager.searchStrongsOccurrences(mod.key, strongs).take(100).mapNotNull { occ ->
                        val bookId = SwordBibleReader.bookIdForOsis(occ.bookOsisId) ?: return@mapNotNull null
                        val ari = Ari.encode(bookId, occ.chapter, occ.verse)
                        SearchUseCase.EngineSearchResult(
                            result = SearchResult(
                                verse = Verse(
                                    bibleVersionId = 0L,
                                    ari = ari,
                                    bookId = bookId,
                                    chapter = occ.chapter,
                                    verse = occ.verse,
                                    text = occ.text,
                                    textWithoutFormatting = occ.text,
                                ),
                                bookName = occ.bookName,
                            ),
                            engine = "sword",
                            moduleKey = mod.key,
                        )
                    }
                }
            } else {
                val isComplex = query.contains(" OR ", true) || query.contains(" AND ", true) ||
                    query.contains(" NOT ", true) || query.contains('-') ||
                    query.contains('*') || query.contains('"') || fuzzy || wholeWord
                if (!isComplex) {
                    searchUseCase.search(targetMods.map { it.key to it.engine }, query, maxPerModule = 100)
                } else {
                    val primaryTerm = parsed.highlightTerms.firstOrNull { !it.contains(' ') } ?: query
                    val seedResults = if (!fuzzy && !query.contains(" OR ", true) && primaryTerm.length >= 3) {
                        searchUseCase.search(targetMods.map { it.key to it.engine }, primaryTerm, maxPerModule = 400)
                    } else {
                        val scanned = mutableListOf<SearchUseCase.EngineSearchResult>()
                        val mod = targetMods.firstOrNull()
                        if (mod != null) {
                            val reader = readerFactory.readerFor(mod.engine)
                            val bookIds = when (scope) {
                                SearchScope.OT -> (1..39).toList()
                                SearchScope.NT -> (40..66).toList()
                                SearchScope.CURRENT_BOOK -> listOf(currentBookId)
                                SearchScope.CUSTOM -> customIds.sorted()
                                else -> (1..66).toList()
                            }
                            for (bId in bookIds) {
                                if (scanned.size >= 150) break
                                val def = SwordBibleReader.bookDefForId(bId) ?: continue
                                for (ch in 1..def.chapterCount) {
                                    if (scanned.size >= 150) break
                                    val verses = reader.readChapter(mod.key, bId, ch)
                                    for (v in verses) {
                                        val plain = v.textWithoutFormatting ?: v.text
                                        if (SearchEngine.matches(plain, parsed, fuzzy = fuzzy, wholeWord = wholeWord)) {
                                            scanned += SearchUseCase.EngineSearchResult(
                                                result = SearchResult(v, def.name),
                                                engine = mod.engine,
                                                moduleKey = mod.key,
                                            )
                                            if (scanned.size >= 150) break
                                        }
                                    }
                                }
                            }
                        }
                        scanned
                    }
                    seedResults.filter { item ->
                        val plain = item.result.verse.textWithoutFormatting ?: item.result.verse.text
                        SearchEngine.matches(plain, parsed, fuzzy = fuzzy, wholeWord = wholeWord)
                    }.take(150)
                }
            }
        }
        _state.value = _state.value.copy(results = results, isSearching = false)
    }

    companion object {
        private val STRONGS_REGEX = Regex("^[HGhg]\\d{1,5}$")
        private const val KEY_RECENT_SEARCHES = "search_recent_queries"
    }
}
