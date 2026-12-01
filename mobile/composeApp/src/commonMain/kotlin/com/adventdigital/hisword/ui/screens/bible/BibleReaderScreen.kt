package com.adventdigital.hisword.ui.screens.bible

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.adventdigital.hisword.data.sword.osis.OsisTextFilter
import com.adventdigital.hisword.domain.model.Verse
import com.adventdigital.hisword.ui.screens.goto.GotoScreen
import com.adventdigital.hisword.ui.screens.study.WordStudyScreen
import com.adventdigital.hisword.ui.screens.versions.VersionsScreen
import com.adventdigital.hisword.ui.theme.*
import com.adventdigital.hisword.util.Ari
import com.adventdigital.hisword.util.BibleTtsPlayer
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
        val isSpeaking by ttsPlayer.isSpeaking.collectAsState()
        var showAppearance by remember { mutableStateOf(false) }
        var showCommentary by remember { mutableStateOf(false) }
        var noteEditorAri by remember { mutableStateOf<Int?>(null) }
        var partialHighlightVerse by remember { mutableStateOf<Verse?>(null) }
        var shareCardData by remember { mutableStateOf<Pair<String, String>?>(null) }
        var activeStrongs by remember { mutableStateOf<String?>(null) }
        var activeVerseNotes by remember { mutableStateOf<ReaderItem.VerseItemData?>(null) }

        DisposableEffect(Unit) {
            onDispose { ttsPlayer.stop() }
        }

        LaunchedEffect(initialAri) {
            if (initialAri != 0) {
                viewModel.navigateToAri(initialAri)
            }
        }

        Scaffold(
            topBar = {
                ReaderTopBar(
                    bookName = state.bookName,
                    chapter = state.chapter,
                    moduleName = state.moduleName,
                    showStrongs = state.showStrongs,
                    onBack = { navigator.pop() },
                    onBookPicker = {
                        navigator.push(
                            GotoScreen(
                                onNavigate = { bookId, chapter ->
                                    viewModel.navigateTo(bookId, chapter)
                                },
                            ),
                        )
                    },
                    onVersionPicker = {
                        navigator.push(
                            VersionsScreen(
                                onModuleSelected = { module ->
                                    viewModel.selectModule(module)
                                },
                            ),
                        )
                    },
                    onSplit = {
                        navigator.push(
                            SplitReaderScreen(bookId = state.bookId, chapter = state.chapter),
                        )
                    },
                    onToggleStrongs = { viewModel.toggleShowStrongs() },
                    isSpeaking = isSpeaking,
                    onToggleTts = {
                        if (isSpeaking) {
                            ttsPlayer.stop()
                        } else {
                            val pairs = state.items
                                .filterIsInstance<ReaderItem.VerseItemData>()
                                .map { it.verse.verse to (it.verse.textWithoutFormatting ?: OsisTextFilter.stripMarkup(it.verse.text)) }
                            ttsPlayer.speakChapter(pairs)
                        }
                    },
                    onAppearance = { showAppearance = !showAppearance },
                    onCommentary = { showCommentary = !showCommentary },
                )
            },
            bottomBar = {
                if (state.showVerseActions) {
                    val primaryAri = state.selectedAris.firstOrNull() ?: 0
                    VerseActionsBar(
                        selectedCount = state.selectedAris.size,
                        onBookmark = { viewModel.bookmarkSelected() },
                        onHighlight = { viewModel.highlightSelected(it) },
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
                        onCompare = {
                            if (primaryAri != 0) {
                                viewModel.clearSelection()
                                navigator.push(CompareScreen(CompareScreenData(primaryAri)))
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
                } else {
                    ChapterNavBar(
                        chapter = state.chapter,
                        totalChapters = state.totalChapters,
                        onPrevious = { viewModel.previousChapter() },
                        onNext = { viewModel.nextChapter() },
                    )
                }
            },
        ) { padding ->
            Box(modifier = Modifier.padding(padding)) {
                if (state.isLoading) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    ChapterContent(
                        items = state.items,
                        fontSize = state.fontSize,
                        lineSpacing = state.lineSpacing,
                        showStrongs = state.showStrongs,
                        onVerseLongClick = { viewModel.toggleVerseSelection(it) },
                        onStrongsClick = { activeStrongs = it },
                        onNotesClick = { activeVerseNotes = it },
                    )
                }

                // Text appearance panel
                if (showAppearance) {
                    TextAppearancePanel(
                        fontSize = state.fontSize,
                        lineSpacing = state.lineSpacing,
                        onFontSizeChange = { viewModel.setFontSize(it) },
                        onLineSpacingChange = { viewModel.setLineSpacing(it) },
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
                            Text("Cross-References", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary)
                            item.crossRefs.forEach { xr ->
                                Text("• ${xr.text}", style = MaterialTheme.typography.bodySmall)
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
    }
}

// ── Top Bar ──────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReaderTopBar(
    bookName: String,
    chapter: Int,
    moduleName: String,
    showStrongs: Boolean,
    onBack: () -> Unit,
    onBookPicker: () -> Unit,
    onVersionPicker: () -> Unit,
    onSplit: () -> Unit,
    onToggleStrongs: () -> Unit,
    isSpeaking: Boolean = false,
    onToggleTts: () -> Unit = {},
    onAppearance: () -> Unit,
    onCommentary: () -> Unit,
) {
    TopAppBar(
        navigationIcon = {
            TextButton(onClick = onBack) { Text("Back") }
        },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TextButton(onClick = onBookPicker, contentPadding = PaddingValues(horizontal = 4.dp)) {
                    Text(
                        "$bookName $chapter",
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                if (moduleName.isNotEmpty()) {
                    AssistChip(
                        onClick = onVersionPicker,
                        label = {
                            Text(
                                moduleName.take(8),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        },
                    )
                }
            }
        },
        actions = {
            TextButton(onClick = onSplit, contentPadding = PaddingValues(horizontal = 6.dp)) { Text("Split") }
            TextButton(onClick = onToggleStrongs, contentPadding = PaddingValues(horizontal = 6.dp)) {
                Text(
                    "S#",
                    fontWeight = if (showStrongs) FontWeight.Bold else FontWeight.Normal,
                    color = if (showStrongs) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onToggleTts, contentPadding = PaddingValues(horizontal = 4.dp)) {
                Text(if (isSpeaking) "\u23F9" else "\uD83D\uDD0A")
            }
            TextButton(onClick = onAppearance, contentPadding = PaddingValues(horizontal = 6.dp)) { Text("Aa") }
            TextButton(onClick = onCommentary, contentPadding = PaddingValues(horizontal = 6.dp)) { Text("Cm") }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ),
    )
}

// ── Chapter Content (LazyColumn with pericopes + verses) ─

@Composable
private fun ChapterContent(
    items: List<ReaderItem>,
    fontSize: Int,
    lineSpacing: Float,
    showStrongs: Boolean,
    onVerseLongClick: (Int) -> Unit,
    onStrongsClick: (String) -> Unit,
    onNotesClick: (ReaderItem.VerseItemData) -> Unit,
) {
    val listState = rememberLazyListState()

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    ) {
        items(items, key = { item ->
            when (item) {
                is ReaderItem.PericopeItem -> "pericope_${item.title.hashCode()}"
                is ReaderItem.VerseItemData -> "verse_${item.verse.ari}"
            }
        }) { item ->
            when (item) {
                is ReaderItem.PericopeItem -> PericopeHeader(title = item.title)
                is ReaderItem.VerseItemData -> EnhancedVerseItem(
                    data = item,
                    fontSize = fontSize,
                    lineSpacing = lineSpacing,
                    showStrongs = showStrongs,
                    onLongClick = { onVerseLongClick(item.verse.ari) },
                    onStrongsClick = onStrongsClick,
                    onNotesClick = { onNotesClick(item) },
                )
            }
        }
    }
}

// ── Pericope Header (#79) ────────────────────────────────

@Composable
fun PericopeHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(
            fontWeight = FontWeight.Bold,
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
    fontSize: Int,
    lineSpacing: Float,
    showStrongs: Boolean = false,
    onLongClick: () -> Unit,
    onStrongsClick: (String) -> Unit = {},
    onNotesClick: () -> Unit = {},
) {
    val verse = data.verse
    val fullVerseHighlight = data.highlights.lastOrNull { it.startOffset == null && it.endOffset == null }
        ?: data.highlights.takeIf { it.isNotEmpty() }?.lastOrNull()?.takeIf { it.startOffset == null }
    val bgColor = when {
        data.isSelected -> MaterialTheme.colorScheme.secondaryContainer
        fullVerseHighlight != null -> highlightColorForIndex(fullVerseHighlight.color) ?: Color.Transparent
        data.highlightColor != null && data.highlights.isEmpty() -> highlightColorForIndex(data.highlightColor) ?: Color.Transparent
        else -> Color.Transparent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor, RoundedCornerShape(4.dp))
            .combinedClickable(onClick = {}, onLongClick = onLongClick)
            .padding(vertical = 3.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        // Indicators column (bookmark, note, extra stacked highlight dots)
        if (data.hasBookmark || data.hasNote || data.highlights.size > 1) {
            Column(
                modifier = Modifier.padding(end = 4.dp, top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (data.hasBookmark) {
                    Box(
                        Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
                if (data.hasNote) {
                    Box(
                        Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.tertiary),
                    )
                }
                if (data.highlights.size > 1) {
                    data.highlights.mapNotNull { highlightColorForIndex(it.color) }.distinct().take(3).forEach { hlColor ->
                        Box(
                            Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(hlColor),
                        )
                    }
                }
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = formatVerseText(
                    verse = verse,
                    highlights = data.highlights,
                    showStrongs = showStrongs,
                    onStrongsClick = onStrongsClick,
                ),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = fontSize.sp,
                    lineHeight = (fontSize * lineSpacing).sp,
                ),
            )

            // Inline footnote & cross-reference chips
            if (data.footnotes.isNotEmpty() || data.crossRefs.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 2.dp),
                ) {
                    if (data.footnotes.isNotEmpty()) {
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
                    if (data.crossRefs.isNotEmpty()) {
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

// ── Formatted Verse Text (Rich OSIS + Partial Highlights + Strong's) ──

@Composable
fun formatVerseText(
    verse: Verse,
    highlights: List<com.adventdigital.hisword.domain.model.Marker> = emptyList(),
    showStrongs: Boolean = false,
    onStrongsClick: (String) -> Unit = {},
): AnnotatedString {
    val primaryColor = MaterialTheme.colorScheme.primary
    val strongsColor = MaterialTheme.colorScheme.tertiary
    val segments = remember(verse.text) { OsisTextFilter.parseRichSegments(verse.text) }
    val partialHighlights = remember(highlights) {
        highlights.filter { it.startOffset != null && it.endOffset != null && it.startOffset < it.endOffset }
    }

    return buildAnnotatedString {
        // Verse number prefix
        withStyle(
            SpanStyle(
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = primaryColor,
            ),
        ) {
            append("${verse.verse} ")
        }
        val bodyStart = length

        if (segments.isEmpty()) {
            append(verse.textWithoutFormatting ?: verse.text)
        } else {
            for (seg in segments) {
                val style = SpanStyle(
                    color = if (seg.isRedLetter) RedLetterColor else Color.Unspecified,
                    fontStyle = if (seg.isItalic) FontStyle.Italic else FontStyle.Normal,
                    fontWeight = if (seg.isDivineName) FontWeight.SemiBold else FontWeight.Normal,
                    letterSpacing = if (seg.isDivineName) 0.5.sp else 0.sp,
                )
                val rendered = if (seg.isDivineName) seg.text.uppercase() else seg.text
                if (seg.strongs.isNotEmpty()) {
                    val primaryStrongs = seg.strongs.first()
                    withLink(
                        LinkAnnotation.Clickable(
                            tag = "strongs",
                            styles = TextLinkStyles(style = style),
                            linkInteractionListener = { onStrongsClick(primaryStrongs) },
                        ),
                    ) {
                        append(rendered)
                    }
                    if (showStrongs) {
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
                } else {
                    withStyle(style) {
                        append(rendered)
                    }
                }
            }
        }

        // Apply partial character-range highlights on top of body text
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

// ── Chapter Navigation Bar ───────────────────────────────

@Composable
private fun ChapterNavBar(
    chapter: Int,
    totalChapters: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    BottomAppBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onPrevious, enabled = chapter > 1) {
                Text("\u25C0 Previous")
            }
            Text("$chapter / $totalChapters", style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = onNext, enabled = chapter < totalChapters) {
                Text("Next \u25B6")
            }
        }
    }
}

// ── Verse Actions Bar (multi-select, 8-color highlights, study actions) ──

@Composable
private fun VerseActionsBar(
    selectedCount: Int,
    onBookmark: () -> Unit,
    onHighlight: (Int) -> Unit,
    onHighlightWords: () -> Unit,
    onOpenNoteEditor: () -> Unit,
    onCompare: () -> Unit,
    onCrossRefs: () -> Unit,
    onShareCard: () -> Unit,
    onCancel: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shadowElevation = 6.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("$selectedCount selected", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HighlightPalette.forEach { (idx, color) ->
                        Box(
                            Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(color)
                                .clickable { onHighlight(idx) },
                        )
                    }
                }
                TextButton(onClick = onCancel) { Text("Done") }
            }

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(onClick = onBookmark) { Text("Bookmark") }
                if (selectedCount == 1) {
                    OutlinedButton(onClick = onHighlightWords) { Text("Highlight Words") }
                }
                OutlinedButton(onClick = onOpenNoteEditor) { Text("Note") }
                OutlinedButton(onClick = onCompare) { Text("Compare") }
                OutlinedButton(onClick = onCrossRefs) { Text("Cross-Refs") }
                if (selectedCount == 1) {
                    OutlinedButton(onClick = onShareCard) { Text("Card") }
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

// ── Text Appearance Panel (#83) ──────────────────────────

@Composable
fun TextAppearancePanel(
    fontSize: Int,
    lineSpacing: Float,
    onFontSizeChange: (Int) -> Unit,
    onLineSpacingChange: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp),
        shadowElevation = 8.dp,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Text Appearance", style = MaterialTheme.typography.titleSmall)
                TextButton(onClick = onDismiss) { Text("Done") }
            }

            Spacer(Modifier.height(8.dp))

            // Font size
            Text("Font Size: ${fontSize}sp", style = MaterialTheme.typography.labelMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { onFontSizeChange(fontSize - 1) }) { Text("A-") }
                Slider(
                    value = fontSize.toFloat(),
                    onValueChange = { onFontSizeChange(it.toInt()) },
                    valueRange = 10f..32f,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { onFontSizeChange(fontSize + 1) }) { Text("A+") }
            }

            Spacer(Modifier.height(8.dp))

            // Line spacing
            Text("Line Spacing: ${((lineSpacing * 10).toInt() / 10.0)}", style = MaterialTheme.typography.labelMedium)
            Slider(
                value = lineSpacing,
                onValueChange = onLineSpacingChange,
                valueRange = 1.0f..3.0f,
                modifier = Modifier.fillMaxWidth(),
            )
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
            .fillMaxHeight(0.45f),
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        shadowElevation = 8.dp,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Commentary & Dictionary", style = MaterialTheme.typography.titleSmall)
                TextButton(onClick = onDismiss) { Text("Close") }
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
                    modifier = Modifier.padding(vertical = 4.dp),
                ) {
                    items(commentaryModules, key = { it.first }) { (key, name) ->
                        FilterChip(
                            selected = key == selectedComKey,
                            onClick = { selectedComKey = key },
                            label = { Text(name.take(18)) },
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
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
                            Column {
                                Text(
                                    text = if (verseNum == 0) "Chapter Introduction" else "Verse $verseNum",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(text = text, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            // Dictionary lookup (uses actual SWORD dictionary modules)
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = lookupTerm,
                    onValueChange = { lookupTerm = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Strong's / Dictionary term...") },
                    singleLine = true,
                )
                TextButton(
                    onClick = {
                        if (lookupTerm.isNotBlank()) {
                            lookupResult = if (selectedDictKey.isNotBlank()) {
                                viewModel.lookupDictionary(selectedDictKey, lookupTerm)
                            } else {
                                viewModel.lookupStrongsAuto(lookupTerm)
                            }
                        }
                    },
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
