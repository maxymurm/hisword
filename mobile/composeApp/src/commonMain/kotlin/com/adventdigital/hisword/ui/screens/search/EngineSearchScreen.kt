package com.adventdigital.hisword.ui.screens.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.adventdigital.hisword.ui.screens.bible.BibleReaderScreen
import com.adventdigital.hisword.ui.theme.HighlightYellow
import com.adventdigital.hisword.util.Ari
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

enum class SearchScope(val label: String) {
    ALL("All"),
    OT("Old Testament"),
    NT("New Testament"),
    CURRENT_BOOK("Current Book"),
    COMMENTARY("Commentaries"),
}

/**
 * Upgraded Offline SWORD Search Screen (PS.6):
 * - Boolean AND / OR / NOT / -exclude, exact phrases "...", wildcards *, Levenshtein fuzzy toggle
 * - 300ms debounced search
 * - Scopes: All, OT, NT, Current Book, Commentaries, plus Strong's # (H1254 / G26)
 * - Inline highlighted match terms, persisted recent searches, and Search Tips dialog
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
        var showTips by remember { mutableStateOf(false) }

        LaunchedEffect(Unit) {
            viewModel.loadModules()
            if (initialQuery.isNotBlank()) viewModel.updateQuery(initialQuery)
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Search Scripture") },
                    navigationIcon = {
                        TextButton(onClick = { navigator.pop() }) { Text("Back") }
                    },
                    actions = {
                        TextButton(onClick = { showTips = true }) { Text("Tips") }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                )
            },
        ) { padding ->
            Column(modifier = Modifier.padding(padding).fillMaxSize()) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = { viewModel.updateQuery(it) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    placeholder = { Text("Search text, \"phrase\", grace AND truth, shep*, or G26...") },
                    singleLine = true,
                    trailingIcon = {
                        if (state.query.isNotEmpty()) {
                            TextButton(onClick = { viewModel.updateQuery("") }) { Text("Clear") }
                        }
                    },
                )

                // Scope, Fuzzy & Module filter chips
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(SearchScope.entries) { scope ->
                        FilterChip(
                            selected = state.scope == scope,
                            onClick = { viewModel.setScope(scope) },
                            label = { Text(scope.label) },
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

                // Recent searches (when query is blank)
                if (state.query.isBlank() && state.recentSearches.isNotEmpty()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Recent Searches", style = MaterialTheme.typography.labelLarge)
                            TextButton(onClick = { viewModel.clearRecentSearches() }) { Text("Clear") }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.recentSearches) { recent ->
                                AssistChip(
                                    onClick = { viewModel.updateQuery(recent) },
                                    label = { Text(recent) },
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                when {
                    state.isSearching -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    state.filteredResults.isNotEmpty() -> {
                        Text(
                            "${state.filteredResults.size} results",
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelMedium,
                        )
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(state.filteredResults) { item ->
                                EngineSearchResultCard(
                                    bookName = item.result.bookName,
                                    chapter = Ari.decodeChapter(item.result.verse.ari),
                                    verse = Ari.decodeVerse(item.result.verse.ari),
                                    text = item.result.verse.textWithoutFormatting ?: item.result.verse.text,
                                    highlightTerms = state.highlightTerms,
                                    moduleKey = item.moduleKey,
                                    onClick = {
                                        navigator.push(BibleReaderScreen(initialAri = item.result.verse.ari))
                                    },
                                )
                            }
                        }
                    }
                    state.query.length >= 2 && !state.isSearching -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No results found")
                        }
                    }
                }
            }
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
                        Text("• Strong's number: G26 (Greek) or H1254 (Hebrew)")
                        Text("• Fuzzy mode: tolerates spelling typos")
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
private fun EngineSearchResultCard(
    bookName: String,
    chapter: Int,
    verse: Int,
    text: String,
    highlightTerms: List<String>,
    moduleKey: String,
    onClick: () -> Unit,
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

    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "$bookName $chapter:$verse",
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
    val fuzzyEnabled: Boolean = false,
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

    fun toggleFuzzy() {
        _state.value = _state.value.copy(fuzzyEnabled = !_state.value.fuzzyEnabled)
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
        val updated = (listOf(query) + _state.value.recentSearches.filter { !it.equals(query, ignoreCase = true) }).take(10)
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

            // Commentary search mode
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
                                if (SearchEngine.matches(text, parsed, fuzzy)) {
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
                    query.contains('*') || query.contains('"') || fuzzy
                if (!isComplex) {
                    searchUseCase.search(targetMods.map { it.key to it.engine }, query, maxPerModule = 100)
                } else {
                    val primaryTerm = parsed.highlightTerms.firstOrNull { !it.contains(' ') } ?: query
                    val seedResults = if (!fuzzy && !query.contains(" OR ", true) && primaryTerm.length >= 3) {
                        searchUseCase.search(targetMods.map { it.key to it.engine }, primaryTerm, maxPerModule = 400)
                    } else {
                        // Scan installed Bible chapters directly for OR / fuzzy queries
                        val scanned = mutableListOf<SearchUseCase.EngineSearchResult>()
                        val mod = targetMods.firstOrNull()
                        if (mod != null) {
                            val reader = readerFactory.readerFor(mod.engine)
                            val bookRange = when (scope) {
                                SearchScope.OT -> 1..39
                                SearchScope.NT -> 40..66
                                SearchScope.CURRENT_BOOK -> currentBookId..currentBookId
                                else -> 1..66
                            }
                            for (bId in bookRange) {
                                if (scanned.size >= 150) break
                                val def = SwordBibleReader.bookDefForId(bId) ?: continue
                                for (ch in 1..def.chapterCount) {
                                    if (scanned.size >= 150) break
                                    val verses = reader.readChapter(mod.key, bId, ch)
                                    for (v in verses) {
                                        val plain = v.textWithoutFormatting ?: v.text
                                        if (SearchEngine.matches(plain, parsed, fuzzy)) {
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
                        SearchEngine.matches(plain, parsed, fuzzy)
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
