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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
import com.adventdigital.hisword.data.repository.SwordBibleReader
import com.adventdigital.hisword.data.sword.SwordManager
import com.adventdigital.hisword.domain.model.SearchResult
import com.adventdigital.hisword.domain.model.Verse
import com.adventdigital.hisword.domain.repository.BibleReaderFactory
import com.adventdigital.hisword.domain.repository.BibleVersionRepository
import com.adventdigital.hisword.domain.repository.ModuleInfo
import com.adventdigital.hisword.domain.usecase.SearchUseCase
import com.adventdigital.hisword.ui.screens.bible.BibleReaderScreen
import com.adventdigital.hisword.util.Ari
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

enum class SearchScope(val label: String) {
    ALL("All"),
    OT("Old Testament"),
    NT("New Testament"),
}

/**
 * Offline SWORD search screen (SR.1 / SR.2):
 * - Searches across installed SWORD modules in parallel
 * - Supports Testament scope filters (All / OT / NT), Module filter, and Strong's queries (H1254 / G26)
 * - Tap any result card to jump straight to that verse in BibleReaderScreen
 */
class EngineSearchScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = rememberScreenModel { EngineSearchViewModel() }
        val state by viewModel.state.collectAsState()

        LaunchedEffect(Unit) { viewModel.loadModules() }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Search Bible") },
                    navigationIcon = {
                        TextButton(onClick = { navigator.pop() }) { Text("Back") }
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
                    placeholder = { Text("Search text or Strong's # (e.g. G26)...") },
                    singleLine = true,
                )

                // Scope filter chips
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
    }
}

@Composable
private fun EngineSearchResultCard(
    bookName: String,
    chapter: Int,
    verse: Int,
    text: String,
    moduleKey: String,
    onClick: () -> Unit,
) {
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
            Text(text, style = MaterialTheme.typography.bodyMedium, maxLines = 3)
        }
    }
}

data class EngineSearchState(
    val query: String = "",
    val scope: SearchScope = SearchScope.ALL,
    val selectedModuleKey: String? = null,
    val results: List<SearchUseCase.EngineSearchResult> = emptyList(),
    val isSearching: Boolean = false,
    val modules: List<ModuleInfo> = emptyList(),
) {
    val filteredResults: List<SearchUseCase.EngineSearchResult>
        get() = results.filter { item ->
            val bookId = Ari.decodeBook(item.result.verse.ari)
            val matchesScope = when (scope) {
                SearchScope.ALL -> true
                SearchScope.OT -> bookId in 1..39
                SearchScope.NT -> bookId in 40..66
            }
            val matchesMod = selectedModuleKey == null || item.moduleKey == selectedModuleKey
            matchesScope && matchesMod
        }
}

class EngineSearchViewModel : ScreenModel, KoinComponent {
    private val readerFactory: BibleReaderFactory by inject()
    private val versionRepo: BibleVersionRepository by inject()
    private val swordManager: SwordManager by inject()

    private val searchUseCase = SearchUseCase(readerFactory)
    private val _state = MutableStateFlow(EngineSearchState())
    val state: StateFlow<EngineSearchState> = _state.asStateFlow()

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
    }

    fun setModuleFilter(moduleKey: String?) {
        _state.value = _state.value.copy(selectedModuleKey = moduleKey)
    }

    fun updateQuery(query: String) {
        _state.value = _state.value.copy(query = query)
        val trimmed = query.trim()
        if (trimmed.length >= 2 && (STRONGS_REGEX.matches(trimmed) || trimmed.length >= 3)) {
            search(trimmed)
        }
    }

    private fun search(query: String) {
        _state.value = _state.value.copy(isSearching = true)
        screenModelScope.launch {
            val results = withContext(Dispatchers.IO) {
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
                                        bibleVersionId = 0,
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
                    val moduleArgs = targetMods.map { it.key to it.engine }
                    searchUseCase.search(moduleArgs, query, maxPerModule = 100)
                }
            }
            _state.value = _state.value.copy(results = results, isSearching = false)
        }
    }

    companion object {
        private val STRONGS_REGEX = Regex("^[HGhg]\\d{1,5}$")
    }
}
