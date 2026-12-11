package com.adventdigital.hisword.ui.screens.bible

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.ViewColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adventdigital.hisword.util.TtsState
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.adventdigital.hisword.data.sword.osis.OsisTextFilter
import com.adventdigital.hisword.domain.model.Verse
import com.adventdigital.hisword.ui.layout.LocalAdaptiveLayout
import com.adventdigital.hisword.ui.layout.ReadableWidth
import com.adventdigital.hisword.ui.screens.goto.GotoScreen
import com.adventdigital.hisword.ui.screens.settings.ReaderThemeScreen
import com.adventdigital.hisword.ui.screens.study.WordStudyScreen
import com.adventdigital.hisword.ui.screens.versions.VersionsScreen
import com.adventdigital.hisword.ui.theme.*
import com.adventdigital.hisword.util.Ari
import com.adventdigital.hisword.util.BibleTtsPlayer
import com.adventdigital.hisword.util.KeepScreenOn
import com.adventdigital.hisword.util.PlatformShareManager
import com.adventdigital.hisword.util.VerseImageCardRenderer
import org.koin.compose.koinInject

/**
 * Main Bible reader screen for SWORD modules.
 * Features: chapter navigation, multi-verse selection, bookmark/highlight/note indicators,
 * 8-color & multi-highlight support, inline OSIS footnotes/cross-references/Strong's/red-letter,
 * pericope headers, text appearance settings, commentary & dictionary panel, split & compare.
 */
class BibleReaderScreen(
    private val initialAri: Int = 0,
) : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = rememberScreenModel { BibleReaderViewModel() }
        val state by viewModel.state.collectAsState()
        val ttsPlayer: BibleTtsPlayer = koinInject()
        val cardRenderer: VerseImageCardRenderer = koinInject()
        val shareManager: PlatformShareManager = koinInject()
        val clipboardManager = LocalClipboardManager.current
        val isSpeaking by ttsPlayer.isSpeaking.collectAsState()
        val ttsState by ttsPlayer.ttsState.collectAsState()
        val ttsVerse by ttsPlayer.currentVerseNumber.collectAsState()
        val ttsRate by ttsPlayer.speechRate.collectAsState()
        var showAppearance by remember { mutableStateOf(false) }
        var showCommentary by remember { mutableStateOf(false) }
        var isFullscreen by remember { mutableStateOf(false) }
        var noteEditorAri by remember { mutableStateOf<Int?>(null) }
        var partialHighlightVerse by remember { mutableStateOf<Verse?>(null) }
        var shareCardData by remember { mutableStateOf<Pair<String, String>?>(null) }
        var activeStrongs by remember { mutableStateOf<String?>(null) }
        var activeMorph by remember { mutableStateOf<String?>(null) }
        var activeVerseNotes by remember { mutableStateOf<ReaderItem.VerseItemData?>(null) }
        var showCopyFormatDialog by remember { mutableStateOf(false) }
        var showQuickVersionDialog by remember { mutableStateOf(false) }
        var showPinPickerDialog by remember { mutableStateOf(false) }
        var showBookmarkDialog by remember { mutableStateOf(false) }
        var showTopicDialog by remember { mutableStateOf(false) }
        var showHistoryStackDialog by remember { mutableStateOf(false) }
        var showAutoDictDialog by remember { mutableStateOf(false) }
        var previewRef by remember { mutableStateOf<com.adventdigital.hisword.util.ParsedPassageRef?>(null) }

        KeepScreenOn(enabled = state.prefs.keepScreenOn)

        DisposableEffect(Unit) {
            com.adventdigital.hisword.util.HardwareNavBus.isReaderActive = true
            onDispose {
                com.adventdigital.hisword.util.HardwareNavBus.isReaderActive = false
                ttsPlayer.stop()
            }
        }

        LaunchedEffect(Unit) {
            com.adventdigital.hisword.util.HardwareNavBus.events.collect { dir ->
                when (dir) {
                    com.adventdigital.hisword.util.HardwareNavDirection.PREVIOUS -> viewModel.previousChapter()
                    com.adventdigital.hisword.util.HardwareNavDirection.NEXT -> viewModel.nextChapter()
                    com.adventdigital.hisword.util.HardwareNavDirection.OPEN_SEARCH ->
                        navigator.push(com.adventdigital.hisword.ui.screens.search.EngineSearchScreen(currentBookId = state.bookId))
                    com.adventdigital.hisword.util.HardwareNavDirection.OPEN_GOTO ->
                        navigator.push(GotoScreen(onNavigate = { b, c -> viewModel.navigateTo(b, c) }))
                    com.adventdigital.hisword.util.HardwareNavDirection.OPEN_WORKSPACES ->
                        navigator.push(com.adventdigital.hisword.ui.screens.study.WorkspaceScreen())
                    com.adventdigital.hisword.util.HardwareNavDirection.TOGGLE_SPEAK -> {
                        if (ttsPlayer.isSpeaking.value) ttsPlayer.pause() else ttsPlayer.resume()
                    }
                }
            }
        }

        LaunchedEffect(initialAri) {
            if (initialAri != 0) {
                viewModel.navigateToAri(initialAri)
            }
        }

        Scaffold(
            topBar = {
                if (!isFullscreen) {
                    ReaderTopBar(
                        bookName = state.bookName,
                        chapter = state.chapter,
                        moduleName = state.moduleKey.ifBlank { state.moduleName },
                        bgColor = state.prefs.effectiveBgColor,
                        textColor = state.prefs.effectiveTextColor,
                        showStrongs = state.showStrongs,
                        onBack = { navigator.pop() },
                        onBookPicker = {
                            navigator.push(
                                GotoScreen(
                                    currentBookId = state.bookId,
                                    currentChapter = state.chapter,
                                    onNavigate = { bookId, chapter ->
                                        viewModel.navigateTo(bookId, chapter)
                                    },
                                    onNavigateWithVerse = { bookId, chapter, verse ->
                                        viewModel.navigateTo(bookId, chapter, verse)
                                    },
                                ),
                            )
                        },
                        onVersionPicker = { showQuickVersionDialog = true },
                        onSearch = {
                            navigator.push(
                                com.adventdigital.hisword.ui.screens.search.EngineSearchScreen(currentBookId = state.bookId),
                            )
                        },
                        isNightMode = state.prefs.isNightQuickMode,
                        onToggleNightMode = { viewModel.toggleQuickNightMode() },
                        onSplit = {
                            navigator.push(
                                SplitReaderScreen(bookId = state.bookId, chapter = state.chapter),
                            )
                        },
                        onToggleStrongs = { viewModel.toggleShowStrongs() },
                        isSpeaking = isSpeaking,
                        onToggleTts = {
                            val pairs = state.items
                                .filterIsInstance<ReaderItem.VerseItemData>()
                                .map { it.verse.verse to (it.verse.textWithoutFormatting ?: OsisTextFilter.stripMarkup(it.verse.text)) }
                            if (pairs.isNotEmpty()) {
                                navigator.push(
                                    TtsPlayerScreen(
                                        title = "${state.bookName} ${state.chapter}",
                                        verses = pairs,
                                    ),
                                )
                            }
                        },
                        onAppearance = { showAppearance = !showAppearance },
                        onCommentary = { showCommentary = !showCommentary },
                        onFullscreen = { isFullscreen = true },
                    )
                }
            },
            bottomBar = {
                if (state.showVerseActions) {
                    val primaryAri = state.selectedAris.firstOrNull() ?: 0
                    VerseActionsBar(
                        selectedCount = state.selectedAris.size,
                        onBookmark = { showBookmarkDialog = true },
                        onTopic = { showTopicDialog = true },
                        onHighlight = { viewModel.highlightSelected(it) },
                        onRemoveHighlight = { viewModel.removeHighlightsForSelected() },
                        onSelectRange = {
                            val sorted = state.selectedAris.sorted()
                            if (sorted.size >= 2) {
                                viewModel.selectRange(sorted.first(), sorted.last())
                            }
                        },
                        onHighlightWords = {
                            val selectedVerse = state.items
                                .filterIsInstance<ReaderItem.VerseItemData>()
                                .firstOrNull { it.verse.ari == primaryAri }
                                ?.verse
                            if (selectedVerse != null) {
                                partialHighlightVerse = selectedVerse
                            }
                        },
                        onOpenNoteEditor = {
                            if (primaryAri != 0) noteEditorAri = primaryAri
                        },
                        onCopy = { showCopyFormatDialog = true },
                        onShareText = {
                            val text = viewModel.formatSelectedVerses(CopyVerseFormat.WITH_TRANSLATION)
                            if (text.isNotBlank()) {
                                shareManager.shareText(text, "${state.bookName} ${state.chapter}")
                            }
                            viewModel.clearSelection()
                        },
                        onPin = { showPinPickerDialog = true },
                        onDictionary = { showAutoDictDialog = true },
                        onViewCommentary = {
                            viewModel.clearSelection()
                            showCommentary = true
                        },
                        onCompare = {
                            if (primaryAri != 0) {
                                val sortedAris = state.selectedAris.sorted()
                                val firstAri = sortedAris.first()
                                val count = sortedAris.size.coerceAtLeast(1)
                                viewModel.clearSelection()
                                navigator.push(CompareScreen(CompareScreenData(firstAri, count)))
                            }
                        },
                        onCrossRefs = {
                            if (primaryAri != 0) {
                                viewModel.clearSelection()
                                navigator.push(CrossReferenceScreen(ari = primaryAri))
                            }
                        },
                        onShareCard = {
                            val selectedVerse = state.items
                                .filterIsInstance<ReaderItem.VerseItemData>()
                                .firstOrNull { it.verse.ari == primaryAri }
                                ?.verse
                            if (selectedVerse != null) {
                                val plain = selectedVerse.textWithoutFormatting ?: OsisTextFilter.stripMarkup(selectedVerse.text)
                                val ref = "${state.bookName} ${state.chapter}:${selectedVerse.verse} (${state.moduleName})"
                                shareCardData = plain to ref
                                viewModel.clearSelection()
                            }
                        },
                        onCancel = { viewModel.clearSelection() },
                    )
                } else if (!isFullscreen && !LocalAdaptiveLayout.current.isTabletopMode) {
                    val layout = LocalAdaptiveLayout.current
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(state.prefs.effectiveBgColor),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (ttsState != TtsState.IDLE) {
                            Surface(
                                modifier = Modifier
                                    .widthIn(max = if (layout.usesVerticalTabBar) ReadableWidth.Pill else Dp.Unspecified)
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shadowElevation = 3.dp,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Headphones,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = "${state.bookName} ${state.chapter}:${ttsVerse ?: 1} · ${ttsRate}x",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { ttsPlayer.skipPrevious() }, modifier = Modifier.size(34.dp)) {
                                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous verse", modifier = Modifier.size(20.dp))
                                        }
                                        IconButton(
                                            onClick = { if (ttsState == TtsState.PLAYING) ttsPlayer.pause() else ttsPlayer.resume() },
                                            modifier = Modifier.size(34.dp),
                                        ) {
                                            Icon(
                                                if (ttsState == TtsState.PLAYING) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                contentDescription = if (ttsState == TtsState.PLAYING) "Pause TTS" else "Resume TTS",
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                        IconButton(onClick = { ttsPlayer.skipNext() }, modifier = Modifier.size(34.dp)) {
                                            Icon(Icons.Rounded.SkipNext, contentDescription = "Next verse", modifier = Modifier.size(20.dp))
                                        }
                                        IconButton(onClick = { ttsPlayer.stop() }, modifier = Modifier.size(34.dp)) {
                                            Icon(Icons.Rounded.Stop, contentDescription = "Stop TTS", modifier = Modifier.size(20.dp))
                                        }
                                    }
                                }
                            }
                        }
                        ChapterNavBar(
                            bookId = state.bookId,
                            chapter = state.chapter,
                            totalChapters = state.totalChapters,
                            bgColor = state.prefs.effectiveBgColor,
                            canGoBack = state.canGoBack,
                            canGoForward = state.canGoForward,
                            onHistoryBack = { viewModel.goBackInHistory() },
                            onHistoryForward = { viewModel.goForwardInHistory() },
                            onShowHistoryStack = { showHistoryStackDialog = true },
                            onPrevious = { viewModel.previousChapter() },
                            onNext = { viewModel.nextChapter() },
                        )
                    }
                }
            },
        ) { padding ->
            val dragThreshold = 110f
            var cumulativeDrag by remember { mutableStateOf(0f) }

            Box(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .background(state.prefs.effectiveBgColor)
                    .pointerInput(state.bookId, state.chapter) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (cumulativeDrag > dragThreshold) {
                                    viewModel.previousChapter()
                                } else if (cumulativeDrag < -dragThreshold) {
                                    viewModel.nextChapter()
                                }
                                cumulativeDrag = 0f
                            },
                            onDragCancel = { cumulativeDrag = 0f },
                            onHorizontalDrag = { _, dragAmount ->
                                cumulativeDrag += dragAmount
                            },
                        )
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, _, zoom, _ ->
                            if (zoom > 1.08f) {
                                viewModel.setFontSize(state.fontSize + 1)
                            } else if (zoom < 0.92f) {
                                viewModel.setFontSize(state.fontSize - 1)
                            }
                        }
                    },
            ) {
                if (state.isLoading) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    val layout = LocalAdaptiveLayout.current
                    val direction = if (state.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                    if (layout.isTabletopMode) {
                        // Android Foldable Tabletop Mode: Scripture in upper half above hinge, hands-free study deck below
                        val topHeight = layout.horizontalHingeTopPaneHeightDp
                        val topWeight = if (topHeight != null && layout.windowHeightDp > 0f) {
                            (topHeight / layout.windowHeightDp).coerceIn(0.35f, 0.68f)
                        } else {
                            0.52f
                        }
                        Column(modifier = Modifier.fillMaxSize()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(topWeight),
                            ) {
                                CompositionLocalProvider(LocalLayoutDirection provides direction) {
                                    ChapterContent(
                                        bookName = state.bookName,
                                        chapter = state.chapter,
                                        moduleKey = state.moduleKey.ifBlank { "KJV" },
                                        items = state.items,
                                        prefs = state.prefs,
                                        isInSelectionMode = state.selectedAris.isNotEmpty(),
                                        scrollTargetVerse = ttsVerse ?: state.scrollTargetVerse,
                                        ttsActiveVerse = ttsVerse,
                                        onVerseClick = { ari -> viewModel.toggleVerseSelection(ari) },
                                        onVerseLongClick = { viewModel.toggleVerseSelection(it) },
                                        onBadgeClick = { item ->
                                            when {
                                                item.hasNote -> noteEditorAri = item.verse.ari
                                                item.pinPresets.isNotEmpty() -> showPinPickerDialog = true
                                                item.hasBookmark -> {
                                                    viewModel.toggleVerseSelection(item.verse.ari)
                                                    showBookmarkDialog = true
                                                }
                                            }
                                        },
                                        onStrongsClick = { activeStrongs = it },
                                        onMorphClick = { activeMorph = it },
                                        onNotesClick = { activeVerseNotes = it },
                                    )
                                }
                            }
                            // Horizontal fold crease clearance
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(layout.horizontalHingeGapDp.dp)
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                            // Lower half: Tabletop Hands-Free Study & Audio Control Deck
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f - topWeight)
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    modifier = Modifier
                                        .widthIn(max = ReadableWidth.Pill)
                                        .fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text(
                                        text = "TABLETOP STUDY DECK · ${state.bookName.uppercase()} ${state.chapter}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        FilledTonalButton(
                                            onClick = { viewModel.previousChapter() },
                                            enabled = state.chapter > 1 || state.bookId > 1,
                                        ) {
                                            Text("‹ Prev")
                                        }
                                        Button(
                                            onClick = {
                                                if (ttsState == TtsState.PLAYING) {
                                                    ttsPlayer.pause()
                                                } else if (ttsState == TtsState.PAUSED) {
                                                    ttsPlayer.resume()
                                                } else {
                                                    val speakVerses = state.items
                                                        .filterIsInstance<ReaderItem.VerseItemData>()
                                                        .map {
                                                            it.verse.verse to (
                                                                it.verse.textWithoutFormatting
                                                                    ?: OsisTextFilter.stripMarkup(it.verse.text)
                                                                )
                                                        }
                                                    if (speakVerses.isNotEmpty()) {
                                                        ttsPlayer.speakChapter(speakVerses, startVerse = 1, speechRate = ttsRate)
                                                    }
                                                }
                                            },
                                        ) {
                                            Icon(
                                                if (ttsState == TtsState.PLAYING) Icons.Rounded.Pause else Icons.Rounded.Headphones,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (ttsState == TtsState.PLAYING) "Pause Audio" else "Listen")
                                        }
                                        FilledTonalButton(
                                            onClick = { viewModel.nextChapter() },
                                        ) {
                                            Text("Next ›")
                                        }
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        OutlinedButton(onClick = { showAppearance = true }) {
                                            Text("Aa Typography")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                navigator.push(SplitReaderScreen(bookId = state.bookId, chapter = state.chapter))
                                            },
                                        ) {
                                            Text("Parallel Split")
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        CompositionLocalProvider(LocalLayoutDirection provides direction) {
                            ChapterContent(
                                bookName = state.bookName,
                                chapter = state.chapter,
                                moduleKey = state.moduleKey.ifBlank { "KJV" },
                                items = state.items,
                                prefs = state.prefs,
                                isInSelectionMode = state.selectedAris.isNotEmpty(),
                                scrollTargetVerse = ttsVerse ?: state.scrollTargetVerse,
                                ttsActiveVerse = ttsVerse,
                                onVerseClick = { ari ->
                                    viewModel.toggleVerseSelection(ari)
                                },
                                onVerseLongClick = { viewModel.toggleVerseSelection(it) },
                                onBadgeClick = { item ->
                                    when {
                                        item.hasNote -> noteEditorAri = item.verse.ari
                                        item.pinPresets.isNotEmpty() -> showPinPickerDialog = true
                                        item.hasBookmark -> {
                                            viewModel.toggleVerseSelection(item.verse.ari)
                                            showBookmarkDialog = true
                                        }
                                    }
                                },
                                onStrongsClick = { activeStrongs = it },
                                onMorphClick = { activeMorph = it },
                                onNotesClick = { activeVerseNotes = it },
                            )
                        }
                    }
                }

                if (isFullscreen) {
                    FilledTonalButton(
                        onClick = { isFullscreen = false },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(16.dp),
                    ) {
                        Text("Exit Fullscreen")
                    }
                }

                // Text appearance & SWORD Quick-Toggle panel
                if (showAppearance) {
                    TextAppearancePanel(
                        prefs = state.prefs,
                        onFontSizeChange = { viewModel.setFontSize(it) },
                        onLineSpacingChange = { viewModel.setLineSpacing(it) },
                        onUpdatePrefs = { viewModel.updatePreferences(it) },
                        onOpenThemeStudio = {
                            showAppearance = false
                            navigator.push(ReaderThemeScreen(moduleKey = state.moduleKey.ifBlank { null }))
                        },
                        onDismiss = { showAppearance = false },
                    )
                }

                // Commentary & Dictionary panel
                if (showCommentary) {
                    Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                        CommentaryPanel(
                            viewModel = viewModel,
                            bookId = state.bookId,
                            chapter = state.chapter,
                            onDismiss = { showCommentary = false },
                        )
                    }
                }
            }
        }

        // Markdown Note Editor bottom sheet
        noteEditorAri?.let { ari ->
            NoteEditorSheet(
                ari = ari,
                initialText = viewModel.getNoteText(ari),
                onSave = { text ->
                    viewModel.noteSelected(text)
                    noteEditorAri = null
                },
                onDismiss = { noteEditorAri = null },
            )
        }

        // Partial Word-Range Highlight Dialog (AN.1 + AN.2)
        partialHighlightVerse?.let { targetVerse ->
            PartialHighlightDialog(
                verse = targetVerse,
                onApply = { startOffset, endOffset, colorIdx ->
                    viewModel.highlightRange(targetVerse.ari, startOffset, endOffset, colorIdx)
                    partialHighlightVerse = null
                },
                onDismiss = { partialHighlightVerse = null },
            )
        }

        // Verse Image Card Generator Dialog (EX.4)
        shareCardData?.let { (verseText, ref) ->
            VerseImageCardDialog(
                verseText = verseText,
                reference = ref,
                renderer = cardRenderer,
                onDismiss = { shareCardData = null },
            )
        }

        // Inline Strong's quick-lookup dialog
        activeStrongs?.let { strongsNum ->
            val definition = remember(strongsNum) { viewModel.lookupStrongsAuto(strongsNum) }
            AlertDialog(
                onDismissRequest = { activeStrongs = null },
                title = { Text("Strong's $strongsNum") },
                text = {
                    Text(
                        text = definition.ifBlank { "No Strong's dictionary module installed for $strongsNum." },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            activeStrongs = null
                            navigator.push(WordStudyScreen(initialStrongsNumber = strongsNum))
                        },
                    ) { Text("Word Study") }
                },
                dismissButton = {
                    TextButton(onClick = { activeStrongs = null }) { Text("Close") }
                },
            )
        }

        // Inline Morphology Parse & Legend Dialog (PS.5)
        activeMorph?.let { code ->
            MorphologyLegendDialog(
                morphCode = code,
                onDismiss = { activeMorph = null },
            )
        }

        // Inline Topics / Labels Dialog (create or attach topical tags to selected verse(s))
        if (showTopicDialog) {
            var newTopic by remember { mutableStateOf("") }
            val starterTopics = listOf("Grace", "Faith", "Promise", "Prayer", "Salvation")
            AlertDialog(
                onDismissRequest = { showTopicDialog = false },
                title = {
                    Text(
                        "Topics & Labels",
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Serif),
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Tag ${state.selectedAris.size} selected verse(s) with an existing or new topic:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = newTopic,
                                onValueChange = { newTopic = it },
                                modifier = Modifier.weight(1f),
                                shape = CircleShape,
                                placeholder = { Text("New topic (e.g. Grace)...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                singleLine = true,
                            )
                            Button(
                                enabled = newTopic.isNotBlank(),
                                shape = CircleShape,
                                onClick = {
                                    viewModel.createAndAttachLabelToSelected(newTopic)
                                    showTopicDialog = false
                                },
                            ) { Text("Tag") }
                        }
                        if (state.labels.isNotEmpty()) {
                            Text("Your Topics", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(state.labels, key = { it.id }) { lbl ->
                                    AssistChip(
                                        onClick = {
                                            viewModel.attachLabelToSelected(lbl.id)
                                            showTopicDialog = false
                                        },
                                        shape = CircleShape,
                                        label = { Text("#${lbl.title}") },
                                    )
                                }
                            }
                        }
                        Text("Quick Topics", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(starterTopics) { topic ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        viewModel.createAndAttachLabelToSelected(topic)
                                        showTopicDialog = false
                                    },
                                    shape = CircleShape,
                                    label = { Text("+ $topic") },
                                )
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { showTopicDialog = false }) { Text("Close") }
                },
            )
        }

        // Copy Format Picker Dialog (Plain / With Reference / With Translation)
        if (showCopyFormatDialog) {
            AlertDialog(
                onDismissRequest = { showCopyFormatDialog = false },
                title = { Text("Copy Verse Format") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CopyVerseFormat.entries.forEach { fmt ->
                            FilledTonalButton(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    val formatted = viewModel.formatSelectedVerses(fmt)
                                    clipboardManager.setText(AnnotatedString(formatted))
                                    showCopyFormatDialog = false
                                    viewModel.clearSelection()
                                },
                            ) {
                                Text(fmt.label)
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { showCopyFormatDialog = false }) { Text("Cancel") }
                },
            )
        }

        // Inline Footnotes & Cross-References dialog
        activeVerseNotes?.let { item ->
            AlertDialog(
                onDismissRequest = { activeVerseNotes = null },
                title = { Text("${state.bookName} ${state.chapter}:${item.verse.verse} — Notes & Refs") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (item.footnotes.isNotEmpty()) {
                            Text("Footnotes", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            item.footnotes.forEach { fn ->
                                Text("• ${fn.text}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        if (item.crossRefs.isNotEmpty()) {
                            Text("Cross-References (tap to preview)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary)
                            item.crossRefs.forEach { xr ->
                                val parsed = com.adventdigital.hisword.util.PassageReferenceParser.parse(xr.text, state.bookId)
                                Text(
                                    text = "• ${xr.text}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (parsed != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    modifier = if (parsed != null) {
                                        Modifier.clickable {
                                            activeVerseNotes = null
                                            previewRef = parsed
                                        }.padding(vertical = 2.dp)
                                    } else Modifier,
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val ari = item.verse.ari
                            activeVerseNotes = null
                            navigator.push(CrossReferenceScreen(ari = ari))
                        },
                    ) { Text("All Cross-Refs") }
                },
                dismissButton = {
                    TextButton(onClick = { activeVerseNotes = null }) { Text("Close") }
                },
            )
        }

        // Inline Cross-Reference Verse Preview Dialog (AB.4)
        previewRef?.let { ref ->
            val previewText = remember(ref) { viewModel.previewVerseReference(ref) }
            AlertDialog(
                onDismissRequest = { previewRef = null },
                title = { Text(ref.displayText) },
                text = {
                    Text(
                        previewText.ifBlank { "Verse text unavailable in current module." },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                confirmButton = {
                    Button(onClick = {
                        viewModel.navigateTo(ref.bookId, ref.chapter, ref.verseStart)
                        previewRef = null
                    }) { Text("Go to Passage") }
                },
                dismissButton = {
                    TextButton(onClick = { previewRef = null }) { Text("Close") }
                },
            )
        }

        // Inline Quick Version Switcher Dialog (AB.4)
        if (showQuickVersionDialog) {
            AlertDialog(
                onDismissRequest = { showQuickVersionDialog = false },
                title = { Text("Switch Bible Version") },
                text = {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(state.modules, key = { it.key }) { mod ->
                            val isCurrent = mod.key == state.moduleKey
                            ListItem(
                                headlineContent = {
                                    Text(
                                        mod.name,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    )
                                },
                                supportingContent = { Text("${mod.key} · ${mod.language}") },
                                modifier = Modifier.clickable {
                                    viewModel.selectModule(mod)
                                    showQuickVersionDialog = false
                                },
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        showQuickVersionDialog = false
                        navigator.push(VersionsScreen(onModuleSelected = { viewModel.selectModule(it) }))
                    }) { Text("Manage Versions") }
                },
                dismissButton = {
                    TextButton(onClick = { showQuickVersionDialog = false }) { Text("Close") }
                },
            )
        }

        // Bookmark Creation Dialog with Custom Caption & Label Picker (AB.7)
        if (showBookmarkDialog) {
            val sorted = state.selectedAris.sorted()
            val defaultCaption = if (sorted.size > 1) {
                "${state.bookName} ${state.chapter}:${Ari.decodeVerse(sorted.first())}-${Ari.decodeVerse(sorted.last())}"
            } else {
                val v = sorted.firstOrNull()?.let { Ari.decodeVerse(it) } ?: 1
                "${state.bookName} ${state.chapter}:$v"
            }
            var captionText by remember { mutableStateOf(defaultCaption) }
            var pickedLabelId by remember { mutableStateOf<Long?>(null) }
            AlertDialog(
                onDismissRequest = { showBookmarkDialog = false },
                title = { Text("Add Bookmark (${sorted.size} verse${if (sorted.size > 1) "s" else ""})") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = captionText,
                            onValueChange = { captionText = it },
                            label = { Text("Caption") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (state.labels.isNotEmpty()) {
                            Text("Attach Label (optional)", style = MaterialTheme.typography.labelMedium)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                state.labels.forEach { lbl ->
                                    FilterChip(
                                        selected = pickedLabelId == lbl.id,
                                        onClick = { pickedLabelId = if (pickedLabelId == lbl.id) null else lbl.id },
                                        label = { Text(lbl.title) },
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        viewModel.bookmarkSelected(captionText, pickedLabelId)
                        showBookmarkDialog = false
                    }) { Text("Save") }
                },
                dismissButton = {
                    TextButton(onClick = { showBookmarkDialog = false }) { Text("Cancel") }
                },
            )
        }

        // 5-Slot Progress Mark / Pin Picker Dialog (AB.4 + AB.7)
        if (showPinPickerDialog) {
            val pinSlots = listOf(
                1 to ("Pin 1 (Blue)" to Color(0xFF1E88E5)),
                2 to ("Pin 2 (Green)" to Color(0xFF43A047)),
                3 to ("Pin 3 (Amber)" to Color(0xFFFB8C00)),
                4 to ("Pin 4 (Purple)" to Color(0xFF8E24AA)),
                5 to ("Pin 5 (Crimson)" to Color(0xFFE53935)),
            )
            AlertDialog(
                onDismissRequest = { showPinPickerDialog = false },
                title = { Text("Move Reading Pin Here") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        pinSlots.forEach { (slot, info) ->
                            val (label, tint) = info
                            ListItem(
                                leadingContent = {
                                    Box(Modifier.size(16.dp).clip(CircleShape).background(tint))
                                },
                                headlineContent = { Text(label) },
                                modifier = Modifier.clickable {
                                    viewModel.pinSelectedVerse(slot)
                                    showPinPickerDialog = false
                                },
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showPinPickerDialog = false }) { Text("Cancel") }
                },
            )
        }

        // Back/Forward Navigation History Stack Popup (AB.4)
        if (showHistoryStackDialog) {
            val stack = viewModel.getHistoryStack()
            AlertDialog(
                onDismissRequest = { showHistoryStackDialog = false },
                title = { Text("Navigation History (${stack.size})") },
                text = {
                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                        items(stack.indices.reversed().toList()) { idx ->
                            val (bId, ch) = stack[idx]
                            ListItem(
                                headlineContent = { Text("${BibleReaderViewModel.getBookName(bId)} $ch") },
                                modifier = Modifier.clickable {
                                    viewModel.jumpToStackIndex(idx)
                                    showHistoryStackDialog = false
                                },
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showHistoryStackDialog = false }) { Text("Close") }
                },
            )
        }

        // Auto-Dictionary Word Lookup Dialog for Selected Verses (AB.4)
        if (showAutoDictDialog) {
            val matches = remember(state.selectedAris) { viewModel.lookupDictionaryWordsForSelected() }
            AlertDialog(
                onDismissRequest = { showAutoDictDialog = false },
                title = { Text("Dictionary Matches (${matches.size})") },
                text = {
                    if (matches.isEmpty()) {
                        Text("No dictionary entries matched the selected verse words in installed SWORD dictionaries.")
                    } else {
                        LazyColumn(modifier = Modifier.heightIn(max = 340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(matches) { (word, def) ->
                                Column {
                                    Text(word, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    Text(def.take(300), style = MaterialTheme.typography.bodySmall)
                                }
                                HorizontalDivider()
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showAutoDictDialog = false }) { Text("Close") }
                },
            )
        }
    }
}

// ── Top Bar ──────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReaderTopBar(
    bookName: String,
    chapter: Int,
    moduleName: String,
    bgColor: Color = MaterialTheme.colorScheme.background,
    textColor: Color = MaterialTheme.colorScheme.onBackground,
    showStrongs: Boolean,
    onBack: () -> Unit,
    onBookPicker: () -> Unit,
    onVersionPicker: () -> Unit,
    onSearch: () -> Unit = {},
    isNightMode: Boolean = false,
    onToggleNightMode: () -> Unit = {},
    onSplit: () -> Unit,
    onToggleStrongs: () -> Unit,
    isSpeaking: Boolean = false,
    onToggleTts: () -> Unit = {},
    onAppearance: () -> Unit,
    onCommentary: () -> Unit,
    onFullscreen: () -> Unit = {},
) {
    var showOverflowMenu by remember { mutableStateOf(false) }

    Column {
        TopAppBar(
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = textColor,
                    )
                }
            },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        onClick = onBookPicker,
                        shape = CircleShape,
                        color = textColor.copy(alpha = 0.07f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "$bookName $chapter",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = FontFamily.Serif,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = textColor,
                                maxLines = 1,
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Select chapter",
                                tint = textColor.copy(alpha = 0.7f),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    if (moduleName.isNotEmpty()) {
                        Surface(
                            onClick = onVersionPicker,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        ) {
                            Text(
                                text = moduleName.uppercase().take(6),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp,
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            },
            actions = {
                IconButton(onClick = onToggleTts) {
                    Icon(
                        imageVector = Icons.Rounded.Headphones,
                        contentDescription = if (isSpeaking) "Audio playing" else "Listen (TTS)",
                        tint = if (isSpeaking) MaterialTheme.colorScheme.primary else textColor.copy(alpha = 0.8f),
                    )
                }
                IconButton(onClick = onAppearance) {
                    Text(
                        "Aa",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = textColor,
                    )
                }
                Box {
                    IconButton(onClick = { showOverflowMenu = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "More tools",
                            tint = textColor,
                        )
                    }
                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false },
                    ) {
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            text = { Text("Search Scripture") },
                            onClick = { showOverflowMenu = false; onSearch() },
                        )
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    if (isNightMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            text = { Text(if (isNightMode) "Day Paper Mode" else "Midnight Mode") },
                            onClick = { showOverflowMenu = false; onToggleNightMode() },
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.ViewColumn, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            text = { Text("Split-Screen Reader") },
                            onClick = { showOverflowMenu = false; onSplit() },
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.Tag, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            text = { Text(if (showStrongs) "Hide Strong's Numbers" else "Show Strong's Numbers") },
                            onClick = { showOverflowMenu = false; onToggleStrongs() },
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            text = { Text("Commentary & Dictionary") },
                            onClick = { showOverflowMenu = false; onCommentary() },
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.Fullscreen, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            text = { Text("Immersive Fullscreen") },
                            onClick = { showOverflowMenu = false; onFullscreen() },
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = bgColor,
                titleContentColor = textColor,
            ),
        )
        HorizontalDivider(thickness = 0.5.dp, color = textColor.copy(alpha = 0.1f))
    }
}

// ── Chapter Content (LazyColumn with pericopes + verses or paragraph flow) ─

@Composable
private fun ChapterContent(
    bookName: String = "",
    chapter: Int = 1,
    moduleKey: String = "KJV",
    items: List<ReaderItem>,
    prefs: ReaderPreferences,
    isInSelectionMode: Boolean = false,
    scrollTargetVerse: Int = 0,
    ttsActiveVerse: Int? = null,
    onVerseClick: (Int) -> Unit = {},
    onVerseLongClick: (Int) -> Unit,
    onBadgeClick: (ReaderItem.VerseItemData) -> Unit = {},
    onStrongsClick: (String) -> Unit,
    onMorphClick: (String) -> Unit,
    onNotesClick: (ReaderItem.VerseItemData) -> Unit,
) {
    val layout = LocalAdaptiveLayout.current
    val listState = rememberLazyListState()
    var highlightedPulseVerse by remember { mutableStateOf(0) }

    // ReaderResizeAnchor (§3c): remember the top visible verse ARI + pixel offset before any
    // window resize (rotation, Split View, iPhone Duo or Android Foldable fold/unfold) and restore it
    // across multi-pass LazyColumn re-measurement so the reading place never jumps pages.
    var anchoredVerseAri by remember(bookName, chapter) { mutableStateOf(0) }
    var anchoredOffsetPx by remember(bookName, chapter) { mutableStateOf(0) }
    val hasHeaderItem = bookName.isNotBlank() && !prefs.paragraphMode

    LaunchedEffect(listState, items) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { (idx, off) ->
                val itemIdx = if (hasHeaderItem) idx - 1 else idx
                val verseItem = items.getOrNull(itemIdx) as? ReaderItem.VerseItemData
                if (verseItem != null) {
                    anchoredVerseAri = verseItem.verse.ari
                    anchoredOffsetPx = off
                }
            }
    }

    val resizeKey = remember(layout.windowWidthDp, layout.windowHeightDp) {
        "${layout.windowWidthDp.toInt()}x${layout.windowHeightDp.toInt()}"
    }
    var lastResizeKey by remember { mutableStateOf(resizeKey) }
    LaunchedEffect(resizeKey) {
        if (resizeKey != lastResizeKey) {
            lastResizeKey = resizeKey
            val targetAri = anchoredVerseAri
            val targetOffset = anchoredOffsetPx
            if (targetAri != 0 && !prefs.paragraphMode) {
                val itemIdx = items.indexOfFirst { it is ReaderItem.VerseItemData && it.verse.ari == targetAri }
                if (itemIdx >= 0) {
                    val listIdx = if (hasHeaderItem) itemIdx + 1 else itemIdx
                    // Multi-pass restore matching ReaderResizeAnchor (lazy rows measure over several passes)
                    repeat(6) {
                        listState.scrollToItem(listIdx, targetOffset.coerceAtLeast(0))
                        kotlinx.coroutines.delay(45L)
                    }
                }
            }
        }
    }

    LaunchedEffect(items, scrollTargetVerse) {
        if (scrollTargetVerse > 0) {
            val targetIdx = items.indexOfFirst { it is ReaderItem.VerseItemData && it.verse.verse == scrollTargetVerse }
            if (targetIdx >= 0) {
                val listIdx = if (hasHeaderItem) targetIdx + 1 else targetIdx
                listState.scrollToItem(listIdx)
                highlightedPulseVerse = scrollTargetVerse
                kotlinx.coroutines.delay(1600L)
                highlightedPulseVerse = 0
            }
        }
    }

    val bottomClearance = (layout.readerTabBarClearanceDp / 3f).dp

    if (prefs.paragraphMode) {
        val verses = items.filterIsInstance<ReaderItem.VerseItemData>()
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                state = listState,
                modifier = Modifier.widthIn(max = ReadableWidth.Text).fillMaxSize(),
                contentPadding = PaddingValues(
                    start = prefs.marginDp.dp,
                    end = prefs.marginDp.dp,
                    top = 12.dp,
                    bottom = bottomClearance,
                ),
            ) {
                item(key = "paragraph_flow") {
                    val combined = buildAnnotatedString {
                        verses.forEach { data ->
                            append(
                                formatVerseText(
                                    verse = data.verse,
                                    highlights = data.highlights,
                                    prefs = prefs,
                                    onStrongsClick = onStrongsClick,
                                    onMorphClick = onMorphClick,
                                ),
                            )
                            append(" ")
                        }
                    }
                    Text(
                        text = combined,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = prefs.fontSize.sp,
                            lineHeight = (prefs.fontSize * prefs.lineSpacing).sp,
                            fontFamily = prefs.fontOption.toComposeFontFamily(),
                            textAlign = prefs.textAlign.toCompose(),
                            color = prefs.effectiveTextColor,
                        ),
                    )
                }
            }
        }
        return
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
        state = listState,
        modifier = Modifier.widthIn(max = ReadableWidth.Text).fillMaxSize(),
        contentPadding = PaddingValues(
            start = prefs.marginDp.dp,
            end = prefs.marginDp.dp,
            top = 12.dp,
            bottom = bottomClearance,
        ),
    ) {
        if (bookName.isNotBlank()) {
            item(key = "editorial_chapter_header") {
                val bannerSerif = sanctuarySerifFont()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp, bottom = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = bookName.uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            letterSpacing = 3.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = prefs.effectiveVerseNumColor,
                    )
                    Text(
                        text = chapter.toString(),
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFamily = bannerSerif,
                            fontSize = 54.sp,
                            lineHeight = 60.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = prefs.effectiveTextColor,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(32.dp)
                                .height(1.5.dp)
                                .clip(CircleShape)
                                .background(AntiqueGold.copy(alpha = 0.6f)),
                        )
                        Text(
                            text = moduleKey.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 1.8.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = prefs.effectiveTextColor.copy(alpha = 0.6f),
                        )
                        Box(
                            modifier = Modifier
                                .width(32.dp)
                                .height(1.5.dp)
                                .clip(CircleShape)
                                .background(AntiqueGold.copy(alpha = 0.6f)),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Tap any verse to highlight, bookmark, add notes & topics",
                        style = MaterialTheme.typography.labelSmall,
                        color = prefs.effectiveTextColor.copy(alpha = 0.48f),
                    )
                }
            }
        }
        items(items, key = { item ->
            when (item) {
                is ReaderItem.PericopeItem -> "pericope_${item.title.hashCode()}"
                is ReaderItem.VerseItemData -> "verse_${item.verse.ari}"
            }
        }) { item ->
            when (item) {
                is ReaderItem.PericopeItem -> PericopeHeader(title = item.title, isCanonical = item.isCanonical)
                is ReaderItem.VerseItemData -> EnhancedVerseItem(
                    data = item,
                    prefs = prefs,
                    isPulsed = highlightedPulseVerse == item.verse.verse || ttsActiveVerse == item.verse.verse,
                    onClick = { onVerseClick(item.verse.ari) },
                    onLongClick = { onVerseLongClick(item.verse.ari) },
                    onBadgeClick = { onBadgeClick(item) },
                    onStrongsClick = onStrongsClick,
                    onMorphClick = onMorphClick,
                    onNotesClick = { onNotesClick(item) },
                )
            }
        }
        item(key = "chapter_bottom_spacer") {
            Spacer(Modifier.height(24.dp))
        }
    }
    }
}

// ── Pericope Header (#79) ────────────────────────────────

@Composable
fun PericopeHeader(title: String, isCanonical: Boolean = false) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(
            fontWeight = if (isCanonical) FontWeight.Medium else FontWeight.Bold,
            fontStyle = if (isCanonical) FontStyle.Italic else FontStyle.Normal,
            color = MaterialTheme.colorScheme.primary,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp, bottom = 4.dp),
    )
}

// ── Enhanced Verse Item (#78) ────────────────────────────

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EnhancedVerseItem(
    data: ReaderItem.VerseItemData,
    prefs: ReaderPreferences = ReaderPreferences(),
    isPulsed: Boolean = false,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit,
    onBadgeClick: () -> Unit = {},
    onStrongsClick: (String) -> Unit = {},
    onMorphClick: (String) -> Unit = {},
    onNotesClick: () -> Unit = {},
) {
    val verse = data.verse
    val fullVerseHighlight = data.highlights.lastOrNull { it.startOffset == null && it.endOffset == null }
        ?: data.highlights.takeIf { it.isNotEmpty() }?.lastOrNull()?.takeIf { it.startOffset == null }
    val bgColor = when {
        data.isSelected -> prefs.effectiveSelectedVerseBgColor
        isPulsed -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        fullVerseHighlight != null -> highlightColorForIndex(fullVerseHighlight.color) ?: Color.Transparent
        data.highlightColor != null && data.highlights.isEmpty() -> highlightColorForIndex(data.highlightColor) ?: Color.Transparent
        else -> Color.Transparent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor, RoundedCornerShape(12.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 6.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        if (data.hasBookmark || data.hasNote || data.pinPresets.isNotEmpty() || data.highlights.size > 1) {
            Column(
                modifier = Modifier
                    .padding(end = 5.dp, top = 3.dp)
                    .clickable(onClick = onBadgeClick),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (data.hasBookmark) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                }
                if (data.hasNote) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.tertiary))
                }
                data.pinPresets.take(2).forEach { preset ->
                    val pinColor = when (preset) {
                        1 -> Color(0xFF1E88E5)
                        2 -> Color(0xFF43A047)
                        3 -> Color(0xFFFB8C00)
                        4 -> Color(0xFF8E24AA)
                        else -> Color(0xFFE53935)
                    }
                    Box(Modifier.size(8.dp).clip(CircleShape).background(pinColor))
                }
                if (data.highlights.size > 1) {
                    data.highlights.mapNotNull { highlightColorForIndex(it.color) }.distinct().take(3).forEach { hlColor ->
                        Box(Modifier.size(6.dp).clip(CircleShape).background(hlColor))
                    }
                }
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = formatVerseText(
                    verse = verse,
                    highlights = data.highlights,
                    prefs = prefs,
                    onStrongsClick = onStrongsClick,
                    onMorphClick = onMorphClick,
                ),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = prefs.fontSize.sp,
                    lineHeight = (prefs.fontSize * prefs.lineSpacing).sp,
                    fontFamily = prefs.fontOption.toComposeFontFamily(),
                    fontWeight = if (prefs.boldText) FontWeight.Bold else FontWeight.Normal,
                    textAlign = prefs.textAlign.toCompose(),
                    color = prefs.effectiveTextColor,
                ),
            )

            if (data.hasBookmark || data.hasNote) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    if (data.hasBookmark) {
                        Surface(
                            shape = CircleShape,
                            color = prefs.effectiveVerseNumColor.copy(alpha = 0.14f),
                            modifier = Modifier.clickable(onClick = onBadgeClick),
                        ) {
                            Text(
                                text = "Bookmarked",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                fontWeight = FontWeight.SemiBold,
                                color = prefs.effectiveVerseNumColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (data.hasNote) {
                        Surface(
                            shape = CircleShape,
                            color = AntiqueGold.copy(alpha = 0.16f),
                            modifier = Modifier.clickable(onClick = onBadgeClick),
                        ) {
                            Text(
                                text = "Study Note",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                fontWeight = FontWeight.SemiBold,
                                color = AntiqueGold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }

            if ((prefs.showFootnotes && data.footnotes.isNotEmpty()) || (prefs.showCrossRefs && data.crossRefs.isNotEmpty())) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 2.dp),
                ) {
                    if (prefs.showFootnotes && data.footnotes.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                            modifier = Modifier.clickable(onClick = onNotesClick),
                        ) {
                            Text(
                                text = "fn (${data.footnotes.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                    if (prefs.showCrossRefs && data.crossRefs.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                            modifier = Modifier.clickable(onClick = onNotesClick),
                        ) {
                            Text(
                                text = "xr (${data.crossRefs.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

// ── Formatted Verse Text (Rich OSIS + Partial Highlights + Strong's + Morph + Glosses) ──

@Composable
fun formatVerseText(
    verse: Verse,
    highlights: List<com.adventdigital.hisword.domain.model.Marker> = emptyList(),
    prefs: ReaderPreferences = ReaderPreferences(),
    onStrongsClick: (String) -> Unit = {},
    onMorphClick: (String) -> Unit = {},
): AnnotatedString {
    val verseNumColor = prefs.effectiveVerseNumColor
    val strongsColor = MaterialTheme.colorScheme.tertiary
    val morphColor = MaterialTheme.colorScheme.secondary
    val redColor = prefs.effectiveRedLetterColor
    val displayOptions = remember(prefs) {
        OsisTextFilter.DisplayOptions(
            showRedLetter = prefs.showRedLetter,
            showStrongs = prefs.showStrongs,
            showMorph = prefs.showMorph,
            showFootnotes = prefs.showFootnotes,
            showCrossRefs = prefs.showCrossRefs,
            showHeadings = prefs.showHeadings,
            showGlosses = prefs.showGlosses,
            stripHebrewVowelPoints = prefs.stripHebrewVowelPoints,
            stripHebrewCantillation = prefs.stripHebrewCantillation,
            stripGreekAccents = prefs.stripGreekAccents,
        )
    }
    val segments = remember(verse.text) { OsisTextFilter.parseRichSegments(verse.text) }
    val partialHighlights = remember(highlights) {
        highlights.filter { it.startOffset != null && it.endOffset != null && it.startOffset < it.endOffset }
    }

    return buildAnnotatedString {
        if (prefs.showVerseNumbers) {
            withStyle(
                SpanStyle(
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = verseNumColor,
                ),
            ) {
                append("${verse.verse} ")
            }
        }
        val bodyStart = length

        if (segments.isEmpty()) {
            val raw = verse.textWithoutFormatting ?: verse.text
            append(OsisTextFilter.applyDiacriticOptions(raw, displayOptions))
        } else {
            for (seg in segments) {
                val style = SpanStyle(
                    color = if (seg.isRedLetter && prefs.showRedLetter) redColor else Color.Unspecified,
                    fontStyle = if (seg.isItalic) FontStyle.Italic else FontStyle.Normal,
                    fontWeight = if (seg.isDivineName) FontWeight.SemiBold else FontWeight.Normal,
                    letterSpacing = if (seg.isDivineName) 0.5.sp else 0.sp,
                )
                val filteredText = OsisTextFilter.applyDiacriticOptions(seg.text, displayOptions)
                val rendered = if (seg.isDivineName) filteredText.uppercase() else filteredText
                withStyle(style) {
                    append(rendered)
                }
                if (prefs.showStrongs && seg.strongs.isNotEmpty()) {
                    val primaryStrongs = seg.strongs.first()
                    withLink(
                        LinkAnnotation.Clickable(
                            tag = "strongs_badge",
                            styles = TextLinkStyles(
                                style = SpanStyle(
                                    fontSize = 10.sp,
                                    color = strongsColor,
                                    fontWeight = FontWeight.Medium,
                                ),
                            ),
                            linkInteractionListener = { onStrongsClick(primaryStrongs) },
                        ),
                    ) {
                        append("[$primaryStrongs] ")
                    }
                }

                if (prefs.showMorph && !seg.morph.isNullOrBlank()) {
                    val morphCode = seg.morph
                    val shortCode = morphCode.substringAfter(':')
                    withLink(
                        LinkAnnotation.Clickable(
                            tag = "morph_badge",
                            styles = TextLinkStyles(
                                style = SpanStyle(
                                    fontSize = 10.sp,
                                    color = morphColor,
                                    fontWeight = FontWeight.Medium,
                                ),
                            ),
                            linkInteractionListener = { onMorphClick(morphCode) },
                        ),
                    ) {
                        append("($shortCode) ")
                    }
                }

                if (prefs.showGlosses && !seg.gloss.isNullOrBlank()) {
                    withStyle(SpanStyle(fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontStyle = FontStyle.Italic)) {
                        append("‹${seg.gloss}› ")
                    }
                }
            }
        }

        val bodyEnd = length
        for (hl in partialHighlights) {
            val hlColor = highlightColorForIndex(hl.color) ?: continue
            val s = (bodyStart + (hl.startOffset ?: 0)).coerceIn(bodyStart, bodyEnd)
            val e = (bodyStart + (hl.endOffset ?: 0)).coerceIn(s, bodyEnd)
            if (e > s) {
                addStyle(SpanStyle(background = hlColor), s, e)
            }
        }
    }
}

// ── Chapter Navigation Bar (with Back/Forward Reading History) ───

@Composable
private fun ChapterNavBar(
    bookId: Int = 1,
    chapter: Int,
    totalChapters: Int,
    bgColor: Color = MaterialTheme.colorScheme.background,
    canGoBack: Boolean = false,
    canGoForward: Boolean = false,
    onHistoryBack: () -> Unit = {},
    onHistoryForward: () -> Unit = {},
    onShowHistoryStack: () -> Unit = {},
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = ReadableWidth.Pill)
                .fillMaxWidth(),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 4.dp,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onHistoryBack, enabled = canGoBack, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "History back", modifier = Modifier.size(18.dp))
                    }
                    TextButton(
                        onClick = onPrevious,
                        enabled = chapter > 1 || bookId > 1,
                        contentPadding = PaddingValues(horizontal = 8.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Prev", style = MaterialTheme.typography.labelLarge)
                    }
                }
                Surface(
                    onClick = onShowHistoryStack,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                ) {
                    Text(
                        text = "$chapter / $totalChapters",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = onNext,
                        enabled = chapter < totalChapters || bookId < 66,
                        contentPadding = PaddingValues(horizontal = 8.dp),
                    ) {
                        Text("Next", style = MaterialTheme.typography.labelLarge)
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onHistoryForward, enabled = canGoForward, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "History forward", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

// ── Verse Actions Bar (multi-select, 8-color highlights, Copy/Share/Pin/Commentary) ──

@Composable
private fun VerseActionsBar(
    selectedCount: Int,
    onBookmark: () -> Unit,
    onTopic: () -> Unit = {},
    onHighlight: (Int) -> Unit,
    onRemoveHighlight: () -> Unit,
    onSelectRange: () -> Unit = {},
    onHighlightWords: () -> Unit,
    onOpenNoteEditor: () -> Unit,
    onCopy: () -> Unit,
    onShareText: () -> Unit,
    onPin: () -> Unit,
    onDictionary: () -> Unit = {},
    onViewCommentary: () -> Unit,
    onCompare: () -> Unit,
    onCrossRefs: () -> Unit,
    onShareCard: () -> Unit,
    onCancel: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shadowElevation = 14.dp,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)),
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "$selectedCount selected",
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Serif),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    HighlightPalette.forEach { (idx, color) ->
                        Surface(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .clickable { onHighlight(idx) },
                            shape = CircleShape,
                            color = color,
                            border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.14f)),
                        ) {}
                    }
                    TextButton(onClick = onRemoveHighlight, contentPadding = PaddingValues(horizontal = 6.dp)) {
                        Text("Clear", style = MaterialTheme.typography.labelSmall)
                    }
                }
                TextButton(onClick = onCancel, contentPadding = PaddingValues(horizontal = 6.dp)) {
                    Text("Done", fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (selectedCount == 1) {
                    FilledTonalButton(onClick = onHighlightWords, shape = CircleShape) { Text("Highlight Words") }
                }
                FilledTonalButton(onClick = onTopic, shape = CircleShape) { Text("Topic") }
                FilledTonalButton(onClick = onBookmark, shape = CircleShape) { Text("Bookmark") }
                FilledTonalButton(onClick = onOpenNoteEditor, shape = CircleShape) { Text("Note") }
                if (selectedCount >= 2) {
                    OutlinedButton(onClick = onSelectRange, shape = CircleShape) { Text("Fill Range") }
                }
                OutlinedButton(onClick = onCopy, shape = CircleShape) { Text("Copy") }
                OutlinedButton(onClick = onShareText, shape = CircleShape) { Text("Share") }
                OutlinedButton(onClick = onPin, shape = CircleShape) { Text("Pin") }
                OutlinedButton(onClick = onDictionary, shape = CircleShape) { Text("Dict") }
                OutlinedButton(onClick = onViewCommentary, shape = CircleShape) { Text("Commentary") }
                OutlinedButton(onClick = onCompare, shape = CircleShape) { Text("Compare") }
                OutlinedButton(onClick = onCrossRefs, shape = CircleShape) { Text("Cross-Refs") }
                if (selectedCount == 1) {
                    OutlinedButton(onClick = onShareCard, shape = CircleShape) { Text("Card") }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PartialHighlightDialog(
    verse: Verse,
    onApply: (startOffset: Int, endOffset: Int, colorIndex: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val plain = remember(verse.text) { verse.textWithoutFormatting ?: OsisTextFilter.stripMarkup(verse.text) }
    val wordSpans = remember(plain) {
        Regex("""\S+""").findAll(plain).map { it.value to it.range }.toList()
    }
    var startWordIdx by remember { mutableStateOf<Int?>(null) }
    var endWordIdx by remember { mutableStateOf<Int?>(null) }
    var selectedColor by remember { mutableStateOf(1) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Highlight Words (v.${verse.verse})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Tap the first and last word to highlight:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    wordSpans.forEachIndexed { idx, (word, _) ->
                        val isInRange = startWordIdx != null && endWordIdx != null &&
                            idx in minOf(startWordIdx!!, endWordIdx!!)..maxOf(startWordIdx!!, endWordIdx!!)
                        val isEndpoint = idx == startWordIdx || idx == endWordIdx
                        val chipBg = when {
                            isInRange || isEndpoint -> highlightColorForIndex(selectedColor) ?: HighlightYellow
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = chipBg,
                            modifier = Modifier.clickable {
                                if (startWordIdx == null || endWordIdx != null) {
                                    startWordIdx = idx
                                    endWordIdx = null
                                } else {
                                    endWordIdx = idx
                                }
                            },
                        ) {
                            Text(
                                text = word,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HighlightPalette.forEach { (idx, color) ->
                        Box(
                            Modifier
                                .size(if (selectedColor == idx) 30.dp else 24.dp)
                                .clip(CircleShape)
                                .background(color)
                                .clickable { selectedColor = idx },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = startWordIdx != null,
                onClick = {
                    val sIdx = startWordIdx ?: return@TextButton
                    val eIdx = endWordIdx ?: sIdx
                    val low = minOf(sIdx, eIdx)
                    val high = maxOf(sIdx, eIdx)
                    val startOffset = wordSpans[low].second.first
                    val endOffset = wordSpans[high].second.last + 1
                    onApply(startOffset, endOffset, selectedColor)
                },
            ) { Text("Highlight") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

// ── Text Appearance & SWORD Quick-Toggle Panel ──────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TextAppearancePanel(
    prefs: ReaderPreferences,
    onFontSizeChange: (Int) -> Unit,
    onLineSpacingChange: (Float) -> Unit,
    onUpdatePrefs: ((ReaderPreferences) -> ReaderPreferences) -> Unit,
    onOpenThemeStudio: () -> Unit,
    onDismiss: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
        shadowElevation = 12.dp,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Display & Reading Paper",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = sanctuarySerifFont()),
                )
                Row {
                    TextButton(onClick = onOpenThemeStudio) { Text("Theme Studio \u2192") }
                    TextButton(onClick = onDismiss) { Text("Done", fontWeight = FontWeight.Bold) }
                }
            }

            // 1-Tap 6 Reading Paper Swatches (Ivory, Sepia, Sage, Midnight, Slate, AMOLED)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ReaderThemePreset.entries) { preset ->
                    val isSelected = !prefs.useCustomColors && !prefs.isNightQuickMode && prefs.preset == preset
                    Surface(
                        onClick = {
                            onUpdatePrefs {
                                it.copy(
                                    preset = preset,
                                    useCustomColors = false,
                                    isNightQuickMode = false,
                                )
                            }
                        },
                        shape = CircleShape,
                        color = Color(preset.bgArgb),
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else Color(preset.textArgb).copy(alpha = 0.22f),
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(Color(preset.verseNumberArgb)),
                            )
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = Color(preset.textArgb),
                            )
                        }
                    }
                }
            }

            // Font Family Quick Pills (Charis SIL, Gentium Plus, System Sans, Mono)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ReaderFontOption.entries) { fontOpt ->
                    FilterChip(
                        selected = prefs.fontOption == fontOpt,
                        onClick = { onUpdatePrefs { it.copy(fontOption = fontOpt) } },
                        shape = CircleShape,
                        label = { Text(fontOpt.label, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }

            // Font size
            Text("Font Size: ${prefs.fontSize}sp", style = MaterialTheme.typography.labelMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { onFontSizeChange(prefs.fontSize - 1) }) { Text("A-") }
                Slider(
                    value = prefs.fontSize.toFloat(),
                    onValueChange = { onFontSizeChange(it.toInt()) },
                    valueRange = 10f..32f,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { onFontSizeChange(prefs.fontSize + 1) }) { Text("A+") }
            }

            // Line spacing
            Text("Line Spacing: ${((prefs.lineSpacing * 10).toInt() / 10.0)}", style = MaterialTheme.typography.labelMedium)
            Slider(
                value = prefs.lineSpacing,
                onValueChange = onLineSpacingChange,
                valueRange = 1.0f..3.0f,
                modifier = Modifier.fillMaxWidth(),
            )

            // Quick-Toggle Bar
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FilterChip(
                    selected = prefs.paragraphMode,
                    onClick = { onUpdatePrefs { it.copy(paragraphMode = !it.paragraphMode) } },
                    label = { Text("Paragraph") },
                )
                FilterChip(
                    selected = prefs.showRedLetter,
                    onClick = { onUpdatePrefs { it.copy(showRedLetter = !it.showRedLetter) } },
                    label = { Text("Red Letter") },
                )
                FilterChip(
                    selected = prefs.showStrongs,
                    onClick = { onUpdatePrefs { it.copy(showStrongs = !it.showStrongs) } },
                    label = { Text("Strong's") },
                )
                FilterChip(
                    selected = prefs.showMorph,
                    onClick = { onUpdatePrefs { it.copy(showMorph = !it.showMorph) } },
                    label = { Text("Morph") },
                )
                FilterChip(
                    selected = prefs.showFootnotes,
                    onClick = { onUpdatePrefs { it.copy(showFootnotes = !it.showFootnotes) } },
                    label = { Text("Footnotes") },
                )
                FilterChip(
                    selected = prefs.showCrossRefs,
                    onClick = { onUpdatePrefs { it.copy(showCrossRefs = !it.showCrossRefs) } },
                    label = { Text("Cross-Refs") },
                )
                FilterChip(
                    selected = prefs.showHeadings,
                    onClick = { onUpdatePrefs { it.copy(showHeadings = !it.showHeadings) } },
                    label = { Text("Headings") },
                )
                FilterChip(
                    selected = prefs.keepScreenOn,
                    onClick = { onUpdatePrefs { it.copy(keepScreenOn = !it.keepScreenOn) } },
                    label = { Text("Keep Awake") },
                )
            }
        }
    }
}

// ── Commentary + Dictionary Panel (DW.3) ─────────────────

@Composable
fun CommentaryPanel(
    viewModel: BibleReaderViewModel,
    bookId: Int,
    chapter: Int,
    onDismiss: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val commentaryModules = state.commentaryModules
    val dictionaryModules = state.dictionaryModules

    var selectedComKey by remember(commentaryModules) {
        mutableStateOf(commentaryModules.firstOrNull()?.first ?: "")
    }
    var selectedDictKey by remember(dictionaryModules) {
        mutableStateOf(dictionaryModules.firstOrNull()?.first ?: "")
    }
    var commentaryEntries by remember { mutableStateOf<List<Pair<Int, String>>>(emptyList()) }
    var lookupTerm by remember { mutableStateOf("") }
    var lookupResult by remember { mutableStateOf("") }

    LaunchedEffect(selectedComKey, bookId, chapter) {
        commentaryEntries = if (selectedComKey.isNotBlank()) {
            viewModel.readCommentaryChapter(selectedComKey, bookId, chapter)
        } else {
            emptyList()
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.48f),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        shadowElevation = 12.dp,
        tonalElevation = 2.dp,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            // Drag handle pill
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)),
            )
            Spacer(Modifier.height(10.dp))

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        "Commentary & Lexicon",
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Serif),
                    )
                    Text(
                        "${state.bookName} $chapter",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FilledTonalIconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close commentary", modifier = Modifier.size(18.dp))
                }
            }

            if (commentaryModules.isEmpty()) {
                Text(
                    "No SWORD commentary modules installed",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(vertical = 8.dp),
                ) {
                    items(commentaryModules, key = { it.first }) { (key, name) ->
                        FilterChip(
                            selected = key == selectedComKey,
                            onClick = { selectedComKey = key },
                            shape = CircleShape,
                            label = {
                                Text(
                                    text = name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 280.dp),
                                )
                            },
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (commentaryEntries.isEmpty()) {
                        item {
                            Text(
                                "No commentary entries for ${state.bookName} $chapter.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        items(commentaryEntries) { (verseNum, text) ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = if (verseNum == 0) "Chapter Introduction" else "Verse $verseNum",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = text,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = FontFamily.Serif,
                                            lineHeight = 22.sp,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Dictionary lookup (uses actual SWORD dictionary modules)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = lookupTerm,
                    onValueChange = { lookupTerm = it },
                    modifier = Modifier.weight(1f),
                    shape = CircleShape,
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    placeholder = {
                        Text(
                            "Strong's G26 / H430...",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    singleLine = true,
                )
                FilledTonalButton(
                    onClick = {
                        if (lookupTerm.isNotBlank()) {
                            lookupResult = if (selectedDictKey.isNotBlank()) {
                                viewModel.lookupDictionary(selectedDictKey, lookupTerm)
                            } else {
                                viewModel.lookupStrongsAuto(lookupTerm)
                            }
                        }
                    },
                    shape = CircleShape,
                ) { Text("Lookup") }
            }

            if (lookupResult.isNotBlank()) {
                Text(
                    text = lookupResult.take(500),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}
