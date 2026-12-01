package com.adventdigital.hisword.ui.screens.bible

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.adventdigital.hisword.ui.theme.HighlightYellow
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
import com.adventdigital.hisword.data.andbible.AndBibleStore
import com.adventdigital.hisword.data.repository.SwordBibleReader
import com.adventdigital.hisword.data.sword.SwordManager
import com.adventdigital.hisword.util.Ari
import com.adventdigital.hisword.util.PlatformShareManager
import com.russhwolf.settings.Settings
import org.koin.compose.koinInject
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

data class CompareScreenData(val ari: Int, val verseCount: Int = 1)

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
        val settings: Settings = koinInject()
        val shareManager: PlatformShareManager = koinInject()
        val workspaces by AndBibleStore.workspaces.collectAsState()
        val activeWs = workspaces.find { it.id == AndBibleStore.activeWorkspaceId.value } ?: workspaces.firstOrNull()
        val hiddenModules = activeWs?.hiddenCompareModules?.toSet() ?: emptySet()

        val screenModel = rememberScreenModel { CompareScreenModel(data.ari, data.verseCount) }
        val state by screenModel.state.collectAsState()
        val (bookId, chapter, verse) = Ari.decode(data.ari)
        val bookName = BibleReaderViewModel.getBookName(bookId)
        val rangeLabel = if (data.verseCount > 1) "$bookName $chapter:$verse-${verse + data.verseCount - 1}" else "$bookName $chapter:$verse"
        var highlightDiffs by remember { mutableStateOf(true) }

        val visibleComparisons = state.comparisons.filterNot { it.moduleKey in hiddenModules }

        fun toggleHideModule(modKey: String) {
            val ws = activeWs ?: return
            val next = if (modKey in ws.hiddenCompareModules) {
                ws.hiddenCompareModules - modKey
            } else {
                ws.hiddenCompareModules + modKey
            }
            AndBibleStore.updateWorkspace(settings, ws.copy(hiddenCompareModules = next))
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Compare — $rangeLabel") },
                    navigationIcon = {
                        TextButton(onClick = { navigator.pop() }) { Text("Back") }
                    },
                    actions = {
                        if (hiddenModules.isNotEmpty()) {
                            TextButton(onClick = {
                                activeWs?.let { AndBibleStore.updateWorkspace(settings, it.copy(hiddenCompareModules = emptyList())) }
                            }) { Text("Show All (${hiddenModules.size})") }
                        }
                        TextButton(onClick = {
                            val html = buildString {
                                appendLine("<h2>$rangeLabel</h2>")
                                visibleComparisons.forEach { c ->
                                    appendLine("<p><strong>${c.moduleKey}</strong>: ${c.text}</p>")
                                }
                            }
                            shareManager.shareText(html, "Compare $rangeLabel")
                        }) { Text("Share") }
                        TextButton(onClick = { highlightDiffs = !highlightDiffs }) {
                            Text(if (highlightDiffs) "Diff: On" else "Diff: Off")
                        }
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
                visibleComparisons.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(padding),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "No visible SWORD Bible modules contain this verse.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                else -> {
                    val baseWords = remember(visibleComparisons) {
                        visibleComparisons.firstOrNull()?.text
                            ?.lowercase()
                            ?.split(Regex("[^\\p{L}\\p{N}]+"))
                            ?.filter { it.isNotBlank() }
                            ?.toSet()
                            ?: emptySet()
                    }
                    LazyColumn(
                        modifier = Modifier.padding(padding).fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(visibleComparisons, key = { it.moduleKey }) { comparison ->
                            val isBase = comparison.moduleKey == visibleComparisons.firstOrNull()?.moduleKey
                            val renderedText: AnnotatedString = remember(comparison.text, highlightDiffs, isBase, baseWords) {
                                buildAnnotatedString {
                                    if (!highlightDiffs || isBase || baseWords.isEmpty()) {
                                        append(comparison.text)
                                    } else {
                                        val regex = Regex("\\S+|\\s+")
                                        for (m in regex.findAll(comparison.text)) {
                                            val tok = m.value
                                            val norm = tok.lowercase().replace(Regex("[^\\p{L}\\p{N}]"), "")
                                            val start = length
                                            append(tok)
                                            if (norm.isNotBlank() && norm !in baseWords) {
                                                addStyle(SpanStyle(background = HighlightYellow, color = Color.Black), start, length)
                                            }
                                        }
                                    }
                                }
                            }
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        settings.putString("last_module_key", comparison.moduleKey)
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
                                            modifier = Modifier.weight(1f),
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "${comparison.moduleKey.uppercase()} · ${comparison.language.uppercase()}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            TextButton(
                                                onClick = {
                                                    shareManager.shareText(
                                                        "${comparison.text}\n— $rangeLabel (${comparison.moduleKey})",
                                                        "$rangeLabel (${comparison.moduleKey})",
                                                    )
                                                },
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                            ) { Text("Copy", style = MaterialTheme.typography.labelSmall) }
                                            TextButton(
                                                onClick = { toggleHideModule(comparison.moduleKey) },
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                            ) { Text("Hide", style = MaterialTheme.typography.labelSmall) }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    val isRtlLang = comparison.language.lowercase().substringBefore("-") in setOf("ar", "he", "hbo", "fa", "ur", "syr", "yi")
                                    CompositionLocalProvider(
                                        LocalLayoutDirection provides if (isRtlLang) LayoutDirection.Rtl else LayoutDirection.Ltr
                                    ) {
                                        Text(
                                            text = renderedText,
                                            style = MaterialTheme.typography.bodyLarge,
                                            modifier = Modifier.fillMaxWidth(),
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
}

data class CompareState(
    val comparisons: List<OfflineVerseComparison> = emptyList(),
    val isLoading: Boolean = true,
)

class CompareScreenModel(
    private val ari: Int,
    private val verseCount: Int = 1,
) : ScreenModel, KoinComponent {

    private val swordManager: SwordManager by inject()

    private val _state = MutableStateFlow(CompareState())
    val state: StateFlow<CompareState> = _state.asStateFlow()

    init {
        loadComparisons()
    }

    private fun loadComparisons() {
        screenModelScope.launch {
            val results = withContext(Dispatchers.IO) {
                val (bookId, chapter, verseStart) = Ari.decode(ari)
                val count = verseCount.coerceAtLeast(1)
                val bookDef = SwordBibleReader.bookDefForId(bookId) ?: return@withContext emptyList()
                swordManager.loadModules()
                swordManager.getBibleModules().mapNotNull { (key, config) ->
                    val parts = (0 until count).mapNotNull { offset ->
                        val vNum = verseStart + offset
                        val t = swordManager.readVerse(key, bookDef.osisId, chapter, vNum, stripMarkup = true).trim()
                        if (t.isBlank()) null else if (count > 1) "$vNum $t" else t
                    }
                    val combined = parts.joinToString(" ")
                    if (combined.isBlank()) {
                        null
                    } else {
                        OfflineVerseComparison(
                            moduleKey = key,
                            moduleName = config.description.ifBlank { config.moduleName },
                            language = config.language,
                            text = combined,
                        )
                    }
                }.sortedBy { it.moduleName }
            }
            _state.value = CompareState(comparisons = results, isLoading = false)
        }
    }
}
