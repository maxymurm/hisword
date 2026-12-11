package com.adventdigital.hisword.ui.screens.bible

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.adventdigital.hisword.data.repository.SwordBibleReader
import com.adventdigital.hisword.data.sword.SwordManager
import com.adventdigital.hisword.data.sword.osis.OsisTextFilter
import com.adventdigital.hisword.domain.model.Verse
import com.adventdigital.hisword.domain.repository.BibleReaderFactory
import com.adventdigital.hisword.domain.repository.BibleVersionRepository
import com.adventdigital.hisword.domain.repository.ModuleInfo
import com.adventdigital.hisword.ui.layout.LocalAdaptiveLayout
import com.adventdigital.hisword.ui.screens.goto.GotoScreen
import com.adventdigital.hisword.ui.theme.ReaderPreferences
import com.adventdigital.hisword.ui.theme.ReaderPreferencesStore
import com.adventdigital.hisword.util.Ari
import com.adventdigital.hisword.util.PlatformShareManager
import com.russhwolf.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Pro Split & Interleaved Parallel Reader (PR.1 + PS.8 + AB.6):
 * - Draggable split resize handle with persisted proportion (`lastSplitProp`)
 * - Vertical (Top/Bottom) vs Horizontal (Left/Right) orientation toggle + 1-tap Swap Panes
 * - 2-pane or 3-pane side-by-side Bible + Bible / Bible + Commentary + Interleaved phone mode
 * - Full `ReaderPreferences` styling, synchronized scrolling, multi-verse selection,
 *   and Split Copy/Share (Primary / Secondary / Both).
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
        val prefs by ReaderPreferencesStore.prefs.collectAsState()
        val layout = LocalAdaptiveLayout.current
        val shareManager: PlatformShareManager = koinInject()
        val clipboardManager = LocalClipboardManager.current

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
                                    GotoScreen(
                                        currentBookId = state.bookId,
                                        currentChapter = state.chapter,
                                        onNavigate = { newBookId, newChapter ->
                                            viewModel.navigateTo(newBookId, newChapter)
                                        },
                                    ),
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
                        TextButton(onClick = { viewModel.swapPanes() }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                            Text("\u21C4")
                        }
                        if (!state.interleaved && state.paneCount == 2) {
                            TextButton(onClick = { viewModel.toggleVerticalOrientation() }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                                Text(if (state.verticalSplit) "L|R" else "T/B")
                            }
                        }
                        TextButton(onClick = { viewModel.toggleInterleaved() }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                            Text(if (state.interleaved) "Split" else "Int")
                        }
                        if (!state.interleaved) {
                            TextButton(onClick = { viewModel.toggleThirdPane() }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                                Text(if (state.paneCount == 3) "2P" else "3P")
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
                if (state.selectedVerses.isNotEmpty()) {
                    Surface(tonalElevation = 6.dp) {
                        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "${state.selectedVerses.size} verse(s) selected",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                TextButton(onClick = { viewModel.clearSelection() }) { Text("Clear") }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilledTonalButton(
                                    onClick = {
                                        val txt = viewModel.formatSelected(includePrimary = true, includeSecondary = false)
                                        clipboardManager.setText(AnnotatedString(txt))
                                        viewModel.clearSelection()
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                ) { Text("Copy 1st") }
                                FilledTonalButton(
                                    onClick = {
                                        val txt = viewModel.formatSelected(includePrimary = false, includeSecondary = true)
                                        clipboardManager.setText(AnnotatedString(txt))
                                        viewModel.clearSelection()
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                ) { Text("Copy 2nd") }
                                Button(
                                    onClick = {
                                        val txt = viewModel.formatSelected(includePrimary = true, includeSecondary = true)
                                        clipboardManager.setText(AnnotatedString(txt))
                                        viewModel.clearSelection()
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                ) { Text("Copy Both") }
                                OutlinedButton(
                                    onClick = {
                                        val txt = viewModel.formatSelected(includePrimary = true, includeSecondary = true)
                                        shareManager.shareText(txt, "${BibleReaderViewModel.getBookName(state.bookId)} ${state.chapter}")
                                        viewModel.clearSelection()
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                ) { Text("Share") }
                            }
                        }
                    }
                } else {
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
                }
            },
        ) { padding ->
            if (state.interleaved) {
                InterleavedParallelView(
                    modifier = Modifier.padding(padding).fillMaxSize().background(prefs.effectiveBgColor),
                    state = state,
                    prefs = prefs,
                    onToggleVerse = { viewModel.toggleVerseSelection(it) },
                )
            } else if (!state.interleaved && state.paneCount == 2 && layout.hasSeparatingHorizontalHinge) {
                // Android Foldable Tabletop Mode: align Top/Bottom split directly around the physical horizontal hinge
                val topHeight = layout.horizontalHingeTopPaneHeightDp
                val topWeight = if (topHeight != null && layout.windowHeightDp > 0f) {
                    (topHeight / layout.windowHeightDp).coerceIn(0.3f, 0.7f)
                } else {
                    0.5f
                }
                Column(modifier = Modifier.padding(padding).fillMaxSize().background(prefs.effectiveBgColor)) {
                    SplitPane(
                        modifier = Modifier.fillMaxWidth().weight(topWeight),
                        listState = leftListState,
                        verses = state.leftVerses,
                        selectedVerses = state.selectedVerses,
                        prefs = prefs,
                        moduleName = state.leftModuleName,
                        modules = state.modules,
                        onModuleSelect = { viewModel.selectLeftModule(it) },
                        onToggleVerse = { viewModel.toggleVerseSelection(it) },
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(layout.horizontalHingeGapDp.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    SplitPane(
                        modifier = Modifier.fillMaxWidth().weight(1f - topWeight),
                        listState = rightListState,
                        verses = state.rightVerses,
                        selectedVerses = state.selectedVerses,
                        prefs = prefs,
                        moduleName = state.rightModuleName,
                        modules = state.modules + state.commentaryModules,
                        onModuleSelect = { viewModel.selectRightModule(it) },
                        onToggleVerse = { viewModel.toggleVerseSelection(it) },
                    )
                }
            } else if (!state.interleaved && state.paneCount == 2 && layout.hasSeparatingVerticalHinge) {
                // Android Foldable Book Mode: align Left/Right split directly around the physical vertical hinge
                val leftWidthDp = layout.verticalHingeLeadingPaneWidthDp
                Row(modifier = Modifier.padding(padding).fillMaxSize().background(prefs.effectiveBgColor)) {
                    SplitPane(
                        modifier = if (leftWidthDp != null) {
                            Modifier.width(leftWidthDp.dp).fillMaxHeight()
                        } else {
                            Modifier.weight(0.5f)
                        },
                        listState = leftListState,
                        verses = state.leftVerses,
                        selectedVerses = state.selectedVerses,
                        prefs = prefs,
                        moduleName = state.leftModuleName,
                        modules = state.modules,
                        onModuleSelect = { viewModel.selectLeftModule(it) },
                        onToggleVerse = { viewModel.toggleVerseSelection(it) },
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(layout.verticalHingeGapDp.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(1.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant),
                        )
                    }
                    SplitPane(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        listState = rightListState,
                        verses = state.rightVerses,
                        selectedVerses = state.selectedVerses,
                        prefs = prefs,
                        moduleName = state.rightModuleName,
                        modules = state.modules + state.commentaryModules,
                        onModuleSelect = { viewModel.selectRightModule(it) },
                        onToggleVerse = { viewModel.toggleVerseSelection(it) },
                    )
                }
            } else if (state.verticalSplit && state.paneCount == 2) {
                BoxWithConstraints(modifier = Modifier.padding(padding).fillMaxSize().background(prefs.effectiveBgColor)) {
                    val totalPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                    Column(modifier = Modifier.fillMaxSize()) {
                        SplitPane(
                            modifier = Modifier.fillMaxWidth().weight(state.splitRatio),
                            listState = leftListState,
                            verses = state.leftVerses,
                            selectedVerses = state.selectedVerses,
                            prefs = prefs,
                            moduleName = state.leftModuleName,
                            modules = state.modules,
                            onModuleSelect = { viewModel.selectLeftModule(it) },
                            onToggleVerse = { viewModel.toggleVerseSelection(it) },
                        )
                        // Draggable horizontal split handle
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(16.dp)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .pointerInput(totalPx) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        viewModel.adjustSplitRatio(dragAmount.y / totalPx)
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier
                                    .width(42.dp)
                                    .height(4.dp)
                                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp)),
                            )
                        }
                        SplitPane(
                            modifier = Modifier.fillMaxWidth().weight(1f - state.splitRatio),
                            listState = rightListState,
                            verses = state.rightVerses,
                            selectedVerses = state.selectedVerses,
                            prefs = prefs,
                            moduleName = state.rightModuleName,
                            modules = state.modules + state.commentaryModules,
                            onModuleSelect = { viewModel.selectRightModule(it) },
                            onToggleVerse = { viewModel.toggleVerseSelection(it) },
                        )
                    }
                }
            } else {
                BoxWithConstraints(modifier = Modifier.padding(padding).fillMaxSize().background(prefs.effectiveBgColor)) {
                    val totalPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                    Row(modifier = Modifier.fillMaxSize()) {
                        SplitPane(
                            modifier = Modifier.weight(if (state.paneCount == 2) state.splitRatio else 1f),
                            listState = leftListState,
                            verses = state.leftVerses,
                            selectedVerses = state.selectedVerses,
                            prefs = prefs,
                            moduleName = state.leftModuleName,
                            modules = state.modules,
                            onModuleSelect = { viewModel.selectLeftModule(it) },
                            onToggleVerse = { viewModel.toggleVerseSelection(it) },
                        )
                        if (state.paneCount == 2) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(14.dp)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .pointerInput(totalPx) {
                                        detectDragGestures { change, dragAmount ->
                                            change.consume()
                                            viewModel.adjustSplitRatio(dragAmount.x / totalPx)
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    Modifier
                                        .width(4.dp)
                                        .height(42.dp)
                                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp)),
                                )
                            }
                        } else {
                            VerticalDivider()
                        }
                        SplitPane(
                            modifier = Modifier.weight(if (state.paneCount == 2) (1f - state.splitRatio) else 1f),
                            listState = rightListState,
                            verses = state.rightVerses,
                            selectedVerses = state.selectedVerses,
                            prefs = prefs,
                            moduleName = state.rightModuleName,
                            modules = state.modules + state.commentaryModules,
                            onModuleSelect = { viewModel.selectRightModule(it) },
                            onToggleVerse = { viewModel.toggleVerseSelection(it) },
                        )
                        if (state.paneCount >= 3) {
                            VerticalDivider()
                            SplitPane(
                                modifier = Modifier.weight(1f),
                                listState = thirdListState,
                                verses = state.thirdVerses,
                                selectedVerses = state.selectedVerses,
                                prefs = prefs,
                                moduleName = state.thirdModuleName,
                                modules = state.modules + state.commentaryModules,
                                onModuleSelect = { viewModel.selectThirdModule(it) },
                                onToggleVerse = { viewModel.toggleVerseSelection(it) },
                            )
                        }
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
    prefs: ReaderPreferences,
    onToggleVerse: (Int) -> Unit,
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
            val isSelected = left.verse in state.selectedVerses
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onToggleVerse(left.verse) },
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) prefs.effectiveSelectedVerseBgColor else MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "${state.leftModuleKey.uppercase()} · v.${left.verse}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = prefs.effectiveVerseNumColor,
                    )
                    Text(
                        left.textWithoutFormatting ?: OsisTextFilter.stripMarkup(left.text),
                        fontSize = prefs.fontSize.sp,
                        lineHeight = (prefs.fontSize * prefs.lineSpacing).sp,
                        fontFamily = prefs.fontOption.toFontFamily(),
                        fontWeight = if (prefs.boldText) FontWeight.Bold else FontWeight.Normal,
                        color = prefs.effectiveTextColor,
                    )

                    if (right != null) {
                        HorizontalDivider()
                        Text(
                            state.rightModuleKey.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        Text(
                            right.textWithoutFormatting ?: OsisTextFilter.stripMarkup(right.text),
                            fontSize = prefs.fontSize.sp,
                            lineHeight = (prefs.fontSize * prefs.lineSpacing).sp,
                            fontFamily = prefs.fontOption.toFontFamily(),
                            color = prefs.effectiveTextColor,
                        )
                    }

                    if (third != null) {
                        HorizontalDivider()
                        Text(
                            state.thirdModuleKey.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                        Text(
                            third.textWithoutFormatting ?: OsisTextFilter.stripMarkup(third.text),
                            fontSize = prefs.fontSize.sp,
                            lineHeight = (prefs.fontSize * prefs.lineSpacing).sp,
                            fontFamily = prefs.fontOption.toFontFamily(),
                            color = prefs.effectiveTextColor,
                        )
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
    selectedVerses: Set<Int>,
    prefs: ReaderPreferences,
    moduleName: String,
    modules: List<ModuleInfo>,
    onModuleSelect: (ModuleInfo) -> Unit,
    onToggleVerse: (Int) -> Unit,
) {
    var showPicker by remember { mutableStateOf(false) }

    Column(modifier = modifier) {
        AssistChip(
            onClick = { showPicker = !showPicker },
            label = { Text(moduleName.ifEmpty { "Select" }.take(16)) },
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
                val isSelected = verse.verse in selectedVerses
                val text = verse.textWithoutFormatting ?: OsisTextFilter.stripMarkup(verse.text)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (isSelected) prefs.effectiveSelectedVerseBgColor else Color.Transparent,
                            RoundedCornerShape(4.dp),
                        )
                        .clickable { onToggleVerse(verse.verse) }
                        .padding(vertical = 3.dp, horizontal = 4.dp),
                ) {
                    if (prefs.showVerseNumbers) {
                        Text(
                            text = if (verse.verse == 0) "Intro " else "${verse.verse} ",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = prefs.effectiveVerseNumColor,
                        )
                    }
                    Text(
                        text = text,
                        fontSize = (prefs.fontSize - 1).coerceAtLeast(11).sp,
                        lineHeight = ((prefs.fontSize - 1).coerceAtLeast(11) * prefs.lineSpacing).sp,
                        fontFamily = prefs.fontOption.toFontFamily(),
                        fontWeight = if (prefs.boldText) FontWeight.Bold else FontWeight.Normal,
                        color = prefs.effectiveTextColor,
                    )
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
    val verticalSplit: Boolean = false,
    val splitRatio: Float = 0.5f,
    val selectedVerses: Set<Int> = emptySet(),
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
    private val settings: Settings by inject()

    private val _state = MutableStateFlow(SplitState())
    val state: StateFlow<SplitState> = _state.asStateFlow()

    fun init(bookId: Int, chapter: Int, paneCount: Int = 2, interleaved: Boolean = false) {
        val savedRatio = settings.getFloat("split_reader_ratio", 0.5f).coerceIn(0.25f, 0.75f)
        val savedVertical = settings.getBoolean("split_reader_vertical", false)
        _state.value = _state.value.copy(
            bookId = bookId,
            chapter = chapter,
            paneCount = paneCount,
            interleaved = interleaved,
            splitRatio = savedRatio,
            verticalSplit = savedVertical,
        )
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

    fun adjustSplitRatio(delta: Float) {
        val next = (_state.value.splitRatio + delta).coerceIn(0.25f, 0.75f)
        settings.putFloat("split_reader_ratio", next)
        _state.value = _state.value.copy(splitRatio = next)
    }

    fun toggleVerticalOrientation() {
        val next = !_state.value.verticalSplit
        settings.putBoolean("split_reader_vertical", next)
        _state.value = _state.value.copy(verticalSplit = next)
    }

    fun swapPanes() {
        val s = _state.value
        _state.value = s.copy(
            leftModuleKey = s.rightModuleKey,
            leftModuleName = s.rightModuleName,
            leftEngine = s.rightEngine,
            leftVerses = s.rightVerses,
            rightModuleKey = s.leftModuleKey,
            rightModuleName = s.leftModuleName,
            rightEngine = s.leftEngine,
            rightVerses = s.leftVerses,
        )
    }

    fun toggleVerseSelection(verseNum: Int) {
        val cur = _state.value.selectedVerses.toMutableSet()
        if (verseNum in cur) cur.remove(verseNum) else cur.add(verseNum)
        _state.value = _state.value.copy(selectedVerses = cur)
    }

    fun clearSelection() {
        _state.value = _state.value.copy(selectedVerses = emptySet())
    }

    fun formatSelected(includePrimary: Boolean, includeSecondary: Boolean): String {
        val s = _state.value
        val nums = s.selectedVerses.sorted()
        if (nums.isEmpty()) return ""
        val leftMap = s.leftVerses.associateBy { it.verse }
        val rightMap = s.rightVerses.associateBy { it.verse }
        val bookName = BibleReaderViewModel.getBookName(s.bookId)
        val rangeLabel = if (nums.size == 1) "${nums.first()}" else "${nums.first()}-${nums.last()}"
        val blocks = mutableListOf<String>()

        if (includePrimary) {
            val txt = nums.mapNotNull { v ->
                leftMap[v]?.let { "${if (nums.size > 1) "$v " else ""}${it.textWithoutFormatting ?: OsisTextFilter.stripMarkup(it.text)}" }
            }.joinToString("\n")
            if (txt.isNotBlank()) blocks.add("$txt\n\u2014 $bookName ${s.chapter}:$rangeLabel (${s.leftModuleName})")
        }
        if (includeSecondary) {
            val txt = nums.mapNotNull { v ->
                rightMap[v]?.let { "${if (nums.size > 1) "$v " else ""}${it.textWithoutFormatting ?: OsisTextFilter.stripMarkup(it.text)}" }
            }.joinToString("\n")
            if (txt.isNotBlank()) blocks.add("$txt\n\u2014 $bookName ${s.chapter}:$rangeLabel (${s.rightModuleName})")
        }
        return blocks.joinToString("\n\n")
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
        _state.value = _state.value.copy(bookId = bookId, chapter = chapter, selectedVerses = emptySet())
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
