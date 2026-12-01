package com.adventdigital.hisword.ui.screens.bible

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.adventdigital.hisword.util.Ari
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

data class CompareScreenData(val ari: Int)

data class OfflineVerseComparison(
    val moduleKey: String,
    val moduleName: String,
    val language: String,
    val text: String,
)

/**
 * Offline-first Verse Comparison screen (PR.2):
 * Reads the target ARI directly across all locally installed SWORD Bible modules.
 */
class CompareScreen(private val data: CompareScreenData) : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = rememberScreenModel { CompareScreenModel(data.ari) }
        val state by screenModel.state.collectAsState()
        val (bookId, chapter, verse) = Ari.decode(data.ari)
        val bookName = BibleReaderViewModel.getBookName(bookId)

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Compare — $bookName $chapter:$verse") },
                    navigationIcon = {
                        TextButton(onClick = { navigator.pop() }) { Text("Back") }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                )
            },
        ) { padding ->
            when {
                state.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(padding),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
                state.comparisons.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(padding),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "No installed SWORD Bible modules contain this verse.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.padding(padding).fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(state.comparisons, key = { it.moduleKey }) { comparison ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        navigator.push(BibleReaderScreen(initialAri = data.ari))
                                    },
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = comparison.moduleName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            text = "${comparison.moduleKey.uppercase()} · ${comparison.language.uppercase()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = comparison.text,
                                        style = MaterialTheme.typography.bodyLarge,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

data class CompareState(
    val comparisons: List<OfflineVerseComparison> = emptyList(),
    val isLoading: Boolean = true,
)

class CompareScreenModel(private val ari: Int) : ScreenModel, KoinComponent {

    private val swordManager: SwordManager by inject()

    private val _state = MutableStateFlow(CompareState())
    val state: StateFlow<CompareState> = _state.asStateFlow()

    init {
        loadComparisons()
    }

    private fun loadComparisons() {
        screenModelScope.launch {
            val results = withContext(Dispatchers.IO) {
                val (bookId, chapter, verse) = Ari.decode(ari)
                val bookDef = SwordBibleReader.bookDefForId(bookId) ?: return@withContext emptyList()
                swordManager.loadModules()
                swordManager.getBibleModules().mapNotNull { (key, config) ->
                    val text = swordManager.readVerse(key, bookDef.osisId, chapter, verse, stripMarkup = true)
                    if (text.isBlank()) {
                        null
                    } else {
                        OfflineVerseComparison(
                            moduleKey = key,
                            moduleName = config.description.ifBlank { config.moduleName },
                            language = config.language,
                            text = text,
                        )
                    }
                }.sortedBy { it.moduleName }
            }
            _state.value = CompareState(comparisons = results, isLoading = false)
        }
    }
}
