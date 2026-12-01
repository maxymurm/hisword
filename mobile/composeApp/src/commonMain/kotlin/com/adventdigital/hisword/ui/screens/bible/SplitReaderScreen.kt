package com.adventdigital.hisword.ui.screens.bible

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import com.adventdigital.hisword.data.repository.SwordBibleReader
import com.adventdigital.hisword.data.sword.SwordManager
import com.adventdigital.hisword.domain.model.Verse
import com.adventdigital.hisword.domain.repository.BibleReaderFactory
import com.adventdigital.hisword.domain.repository.BibleVersionRepository
import com.adventdigital.hisword.domain.repository.ModuleInfo
import com.adventdigital.hisword.ui.screens.goto.GotoScreen
import com.adventdigital.hisword.util.Ari
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Multi-pane Split & Interleaved Parallel Reader (PR.1 + PS.8):
 * - 2-pane or 3-pane side-by-side Bible + Bible / Bible + Commentary
 * - Interleaved verse-by-verse mode optimized for narrow phone screens
 * - Bidirectional synchronized scrolling across all active panes
 */
class SplitReaderScreen(
    private val bookId: Int = 1,
    private val chapter: Int = 1,
    private val initialPaneCount: Int = 2,
    private val initialInterleaved: Boolean = false,
) : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = rememberScreenModel { SplitReaderViewModel() }
        val state by viewModel.state.collectAsState()

        val leftListState = rememberLazyListState()
        val rightListState = rememberLazyListState()
        val thirdListState = rememberLazyListState()

        LaunchedEffect(Unit) {
            viewModel.init(bookId, chapter, initialPaneCount.coerceIn(2, 3), initialInterleaved)
        }

        // Bidirectional synchronized scrolling between panes
        LaunchedEffect(state.syncScroll, state.paneCount, state.interleaved) {
            if (!state.syncScroll || state.interleaved) return@LaunchedEffect
            launch {
                snapshotFlow { leftListState.firstVisibleItemIndex to leftListState.firstVisibleItemScrollOffset }
                    .distinctUntilChanged()
                    .collect { (idx, off) ->
                        if (leftListState.isScrollInProgress) {
                            if (!rightListState.isScrollInProgress) rightListState.scrollToItem(idx, off)
                            if (state.paneCount >= 3 && !thirdListState.isScrollInProgress) thirdListState.scrollToItem(idx, off)
                        }
                    }
            }
            launch {
                snapshotFlow { rightListState.firstVisibleItemIndex to rightListState.firstVisibleItemScrollOffset }
                    .distinctUntilChanged()
                    .collect { (idx, off) ->
                        if (rightListState.isScrollInProgress) {
                            if (!leftListState.isScrollInProgress) leftListState.scrollToItem(idx, off)
                            if (state.paneCount >= 3 && !thirdListState.isScrollInProgress) thirdListState.scrollToItem(idx, off)
                        }
                    }
            }
            if (state.paneCount >= 3) {
                launch {
                    snapshotFlow { thirdListState.firstVisibleItemIndex to thirdListState.firstVisibleItemScrollOffset }
                        .distinctUntilChanged()
                        .collect { (idx, off) ->
                            if (thirdListState.isScrollInProgress) {
                                if (!leftListState.isScrollInProgress) leftListState.scrollToItem(idx, off)
                                if (!rightListState.isScrollInProgress) rightListState.scrollToItem(idx, off)
                            }
                        }
                }
            }
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        TextButton(
                            onClick = {
                                navigator.push(
                                    GotoScreen { newBookId, newChapter ->
                                        viewModel.navigateTo(newBookId, newChapter)
                                    },
                                )
                            },
                        ) {
                            Text(
                                "${BibleReaderViewModel.getBookName(state.bookId)} ${state.chapter}",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    },
                    navigationIcon = {
                        TextButton(onClick = { navigator.pop() }) { Text("Back") }
                    },
                    actions = {
                        TextButton(onClick = { viewModel.toggleInterleaved() }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                            Text(if (state.interleaved) "Split" else "Interleave")
                        }
                        if (!state.interleaved) {
                            TextButton(onClick = { viewModel.toggleThirdPane() }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                                Text(if (state.paneCount == 3) "2-Pane" else "3-Pane")
                            }
                            TextButton(onClick = { viewModel.toggleSyncScroll() }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                                Text(if (state.syncScroll) "Sync" else "Free")
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                )
            },
            bottomBar = {
                BottomAppBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = { viewModel.previousChapter() },
                            enabled = state.chapter > 1 || state.bookId > 1,
                        ) { Text("\u25C0 Prev") }
                        Text(
                            "${state.chapter} / ${BibleReaderViewModel.getBookChapterCount(state.bookId)}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        TextButton(
                            onClick = { viewModel.nextChapter() },
                            enabled = state.chapter < BibleReaderViewModel.getBookChapterCount(state.bookId) || state.bookId < 66,
                        ) { Text("Next \u25B6") }
                    }
                }
            },
        ) { padding ->
            if (state.interleaved) {
                InterleavedParallelView(
                    modifier = Modifier.padding(padding).fillMaxSize(),
                    state = state,
                )
            } else {
                Row(modifier = Modifier.padding(padding).fillMaxSize()) {
                    SplitPane(
                        modifier = Modifier.weight(1f),
                        listState = leftListState,
                        verses = state.leftVerses,
                        moduleName = state.leftModuleName,
                        modules = state.modules,
                        onModuleSelect = { viewModel.selectLeftModule(it) },
                    )
                    VerticalDivider()
                    SplitPane(
                        modifier = Modifier.weight(1f),
                        listState = rightListState,
                        verses = state.rightVerses,
                        moduleName = state.rightModuleName,
                        modules = state.modules + state.commentaryModules,
                        onModuleSelect = { viewModel.selectRightModule(it) },
                    )
                    if (state.paneCount >= 3) {
                        VerticalDivider()
                        SplitPane(
                            modifier = Modifier.weight(1f),
                            listState = thirdListState,
                            verses = state.thirdVerses,
                            moduleName = state.thirdModuleName,
                            modules = state.modules + state.commentaryModules,
                            onModuleSelect = { viewModel.selectThirdModule(it) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InterleavedParallelView(
    modifier: Modifier,
    state: SplitState,
) {
    val rightByVerse = remember(state.rightVerses) { state.rightVerses.associateBy { it.verse } }
    val thirdByVerse = remember(state.thirdVerses) { state.thirdVerses.associateBy { it.verse } }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(state.leftVerses, key = { it.ari }) { left ->
            val right = rightByVerse[left.verse]
            val third = if (state.paneCount >= 3) thirdByVerse[left.verse] else null
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "${state.leftModuleKey.uppercase()} · v.${left.verse}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(left.textWithoutFormatting ?: left.text, style = MaterialTheme.typography.bodyMedium)

                    if (right != null) {
                        HorizontalDivider()
                        Text(
                            state.rightModuleKey.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        Text(right.textWithoutFormatting ?: right.text, style = MaterialTheme.typography.bodyMedium)
                    }

                    if (third != null) {
                        HorizontalDivider()
                        Text(
                            state.thirdModuleKey.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                        Text(third.textWithoutFormatting ?: third.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun SplitPane(
    modifier: Modifier,
    listState: LazyListState,
    verses: List<Verse>,
    moduleName: String,
    modules: List<ModuleInfo>,
    onModuleSelect: (ModuleInfo) -> Unit,
) {
    var showPicker by remember { mutableStateOf(false) }

    Column(modifier = modifier) {
        AssistChip(
            onClick = { showPicker = !showPicker },
            label = { Text(moduleName.ifEmpty { "Select" }.take(14)) },
            modifier = Modifier.padding(6.dp),
        )

        if (showPicker) {
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp)) {
                items(modules, key = { "${it.engine}_${it.key}" }) { mod ->
                    ListItem(
                        headlineContent = { Text(mod.name) },
                        supportingContent = if (mod.engine == "commentary") {
                            { Text("Commentary", style = MaterialTheme.typography.labelSmall) }
                        } else null,
                        modifier = Modifier.fillMaxWidth().clickable {
                            onModuleSelect(mod)
                            showPicker = false
                        },
                    )
                }
            }
            HorizontalDivider()
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        ) {
            items(verses, key = { it.ari }) { verse ->
                val text = verse.textWithoutFormatting ?: verse.text
                Row(modifier = Modifier.padding(vertical = 3.dp)) {
                    Text(
                        text = if (verse.verse == 0) "Intro " else "${verse.verse} ",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(text, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

data class SplitState(
    val bookId: Int = 1,
    val chapter: Int = 1,
    val syncScroll: Boolean = true,
    val paneCount: Int = 2,
    val interleaved: Boolean = false,
    val leftModuleKey: String = "",
    val leftModuleName: String = "",
    val leftEngine: String = "sword",
    val leftVerses: List<Verse> = emptyList(),
    val rightModuleKey: String = "",
    val rightModuleName: String = "",
    val rightEngine: String = "sword",
    val rightVerses: List<Verse> = emptyList(),
    val thirdModuleKey: String = "",
    val thirdModuleName: String = "",
    val thirdEngine: String = "sword",
    val thirdVerses: List<Verse> = emptyList(),
    val modules: List<ModuleInfo> = emptyList(),
    val commentaryModules: List<ModuleInfo> = emptyList(),
)

class SplitReaderViewModel : ScreenModel, KoinComponent {
    private val readerFactory: BibleReaderFactory by inject()
    private val versionRepo: BibleVersionRepository by inject()
    private val swordManager: SwordManager by inject()

    private val _state = MutableStateFlow(SplitState())
    val state: StateFlow<SplitState> = _state.asStateFlow()

    fun init(bookId: Int, chapter: Int, paneCount: Int = 2, interleaved: Boolean = false) {
        _state.value = _state.value.copy(bookId = bookId, chapter = chapter, paneCount = paneCount, interleaved = interleaved)
        screenModelScope.launch {
            versionRepo.refreshModules()
            val coms = swordManager.getCommentaryModules().map { (key, cfg) ->
                ModuleInfo(
                    key = key,
                    name = cfg.description.ifBlank { cfg.moduleName },
                    description = cfg.about,
                    language = cfg.language,
                    engine = "commentary",
                    hasOT = true,
                    hasNT = true,
                )
            }
            _state.value = _state.value.copy(commentaryModules = coms)
            versionRepo.getInstalledModules().collect { modules ->
                _state.value = _state.value.copy(modules = modules)
                if (_state.value.leftModuleKey.isEmpty() && modules.isNotEmpty()) {
                    selectLeftModule(modules[0])
                }
                if (_state.value.rightModuleKey.isEmpty()) {
                    when {
                        modules.size >= 2 -> selectRightModule(modules[1])
                        coms.isNotEmpty() -> selectRightModule(coms[0])
                        modules.isNotEmpty() -> selectRightModule(modules[0])
                    }
                }
                if (_state.value.thirdModuleKey.isEmpty()) {
                    when {
                        coms.isNotEmpty() -> selectThirdModule(coms[0])
                        modules.size >= 3 -> selectThirdModule(modules[2])
                        modules.isNotEmpty() -> selectThirdModule(modules[0])
                    }
                }
            }
        }
    }

    fun toggleSyncScroll() {
        _state.value = _state.value.copy(syncScroll = !_state.value.syncScroll)
    }

    fun toggleInterleaved() {
        _state.value = _state.value.copy(interleaved = !_state.value.interleaved)
    }

    fun toggleThirdPane() {
        val next = if (_state.value.paneCount == 3) 2 else 3
        _state.value = _state.value.copy(paneCount = next)
        if (next == 3 && _state.value.thirdModuleKey.isNotEmpty()) {
            loadPane("third", _state.value.thirdModuleKey, _state.value.thirdEngine)
        }
    }

    fun navigateTo(bookId: Int, chapter: Int) {
        _state.value = _state.value.copy(bookId = bookId, chapter = chapter)
        reloadAllPanes()
    }

    fun nextChapter() {
        val s = _state.value
        val maxCh = BibleReaderViewModel.getBookChapterCount(s.bookId)
        if (s.chapter < maxCh) {
            navigateTo(s.bookId, s.chapter + 1)
        } else if (s.bookId < 66) {
            navigateTo(s.bookId + 1, 1)
        }
    }

    fun previousChapter() {
        val s = _state.value
        if (s.chapter > 1) {
            navigateTo(s.bookId, s.chapter - 1)
        } else if (s.bookId > 1) {
            val prevBook = s.bookId - 1
            navigateTo(prevBook, BibleReaderViewModel.getBookChapterCount(prevBook))
        }
    }

    fun selectLeftModule(module: ModuleInfo) {
        _state.value = _state.value.copy(leftModuleKey = module.key, leftModuleName = module.name, leftEngine = module.engine)
        loadPane("left", module.key, module.engine)
    }

    fun selectRightModule(module: ModuleInfo) {
        _state.value = _state.value.copy(rightModuleKey = module.key, rightModuleName = module.name, rightEngine = module.engine)
        loadPane("right", module.key, module.engine)
    }

    fun selectThirdModule(module: ModuleInfo) {
        _state.value = _state.value.copy(thirdModuleKey = module.key, thirdModuleName = module.name, thirdEngine = module.engine)
        loadPane("third", module.key, module.engine)
    }

    private fun reloadAllPanes() {
        val s = _state.value
        if (s.leftModuleKey.isNotEmpty()) loadPane("left", s.leftModuleKey, s.leftEngine)
        if (s.rightModuleKey.isNotEmpty()) loadPane("right", s.rightModuleKey, s.rightEngine)
        if (s.paneCount >= 3 && s.thirdModuleKey.isNotEmpty()) loadPane("third", s.thirdModuleKey, s.thirdEngine)
    }

    private fun loadPane(side: String, moduleKey: String, engine: String) {
        screenModelScope.launch {
            val s = _state.value
            val verses = if (engine == "commentary") {
                val def = SwordBibleReader.bookDefForId(s.bookId)
                if (def != null) {
                    swordManager.readCommentaryChapter(moduleKey, def.osisId, s.chapter).map { (v, text) ->
                        Verse(
                            bibleVersionId = 0L,
                            ari = Ari.encode(s.bookId, s.chapter, v),
                            bookId = s.bookId,
                            chapter = s.chapter,
                            verse = v,
                            text = text,
                            textWithoutFormatting = text,
                        )
                    }
                } else emptyList()
            } else {
                readerFactory.readerFor(engine).readChapter(moduleKey, s.bookId, s.chapter)
            }
            _state.value = when (side) {
                "left" -> _state.value.copy(leftVerses = verses)
                "right" -> _state.value.copy(rightVerses = verses)
                else -> _state.value.copy(thirdVerses = verses)
            }
        }
    }
}
