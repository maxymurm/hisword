package com.adventdigital.hisword.ui.screens.bible

import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import com.russhwolf.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.adventdigital.hisword.data.repository.HistoryRepository
import com.adventdigital.hisword.data.sword.SwordManager
import com.adventdigital.hisword.data.sword.osis.OsisTextFilter
import com.adventdigital.hisword.domain.model.Label
import com.adventdigital.hisword.domain.model.Marker
import com.adventdigital.hisword.domain.model.Verse
import com.adventdigital.hisword.domain.repository.BibleReader
import com.adventdigital.hisword.domain.repository.BibleReaderFactory
import com.adventdigital.hisword.domain.repository.BibleVersionRepository
import com.adventdigital.hisword.domain.repository.MarkerRepository
import com.adventdigital.hisword.domain.repository.ModuleInfo
import com.adventdigital.hisword.domain.repository.ProgressRepository
import com.adventdigital.hisword.ui.theme.ReaderPreferences
import com.adventdigital.hisword.ui.theme.ReaderPreferencesStore
import com.adventdigital.hisword.util.Ari
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

enum class CopyVerseFormat(val label: String) {
    PLAIN("Plain Text"),
    WITH_REFERENCE("With Reference"),
    WITH_TRANSLATION("With Translation"),
}

/**
 * UI item in the verse list — either a pericope header or a verse.
 */
sealed class ReaderItem {
    data class PericopeItem(val title: String, val isCanonical: Boolean = false) : ReaderItem()
    data class VerseItemData(
        val verse: Verse,
        val isSelected: Boolean = false,
        val hasBookmark: Boolean = false,
        val hasNote: Boolean = false,
        val pinPresets: List<Int> = emptyList(),
        val highlightColor: Int? = null,
        val highlights: List<Marker> = emptyList(),
        val footnotes: List<OsisTextFilter.OsisNote> = emptyList(),
        val crossRefs: List<OsisTextFilter.OsisCrossRef> = emptyList(),
    ) : ReaderItem()
}

data class ReaderState(
    val moduleKey: String = "",
    val moduleEngine: String = "sword",
    val moduleName: String = "",
    val isRtl: Boolean = false,
    val bookId: Int = 1,
    val bookName: String = "Genesis",
    val chapter: Int = 1,
    val totalChapters: Int = 50,
    val items: List<ReaderItem> = emptyList(),
    val selectedAris: Set<Int> = emptySet(),
    val isLoading: Boolean = false,
    val showVerseActions: Boolean = false,
    val modules: List<ModuleInfo> = emptyList(),
    val commentaryModules: List<Pair<String, String>> = emptyList(),
    val dictionaryModules: List<Pair<String, String>> = emptyList(),
    val labels: List<Label> = emptyList(),
    // Text appearance & SWORD display options
    val fontSize: Int = 16,
    val fontFamily: String = "default",
    val lineSpacing: Float = 1.5f,
    val showStrongs: Boolean = false,
    val prefs: ReaderPreferences = ReaderPreferences(),
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val scrollTargetVerse: Int = 0,
)

/**
 * SWORD Bible reader ViewModel.
 */
class BibleReaderViewModel : ScreenModel, KoinComponent {
    private val readerFactory: BibleReaderFactory by inject()
    private val versionRepo: BibleVersionRepository by inject()
    private val markerRepo: MarkerRepository by inject()
    private val progressRepo: ProgressRepository by inject()
    private val historyRepo: HistoryRepository by inject()
    private val swordManager: SwordManager by inject()
    private val settings: Settings by inject()

    private val _state = MutableStateFlow(ReaderState())
    val state: StateFlow<ReaderState> = _state.asStateFlow()

    private var bookmarkCache = mapOf<Int, Marker>()
    private var highlightCache = mapOf<Int, List<Marker>>()
    private var noteCache = mapOf<Int, Marker>()
    private var pinCache = mapOf<Int, List<Int>>()
    private val navStack = mutableListOf<Pair<Int, Int>>()
    private var navIndex = -1

    init {
        restoreLastPosition()
        loadModules()
        loadMarkerCaches()
        screenModelScope.launch {
            ReaderPreferencesStore.prefs.collect { p ->
                _state.value = _state.value.copy(
                    prefs = p,
                    fontSize = p.fontSize,
                    lineSpacing = p.lineSpacing,
                    showStrongs = p.showStrongs,
                )
                rebuildItems()
            }
        }
    }

    private fun loadModules() {
        screenModelScope.launch {
            versionRepo.refreshModules()
            val commentaries = swordManager.getCommentaryModules()
                .map { (k, c) -> k to c.description.ifBlank { c.moduleName } }
                .sortedBy { it.second }
            val dictionaries = swordManager.getDictionaryModules()
                .map { (k, c) -> k to c.description.ifBlank { c.moduleName } }
                .sortedBy { it.second }
            _state.value = _state.value.copy(
                commentaryModules = commentaries,
                dictionaryModules = dictionaries,
            )
            versionRepo.getInstalledModules().collect { modules ->
                _state.value = _state.value.copy(modules = modules)
                if (modules.isNotEmpty() && _state.value.moduleKey.isEmpty()) {
                    selectModule(modules.first())
                }
            }
        }
    }

    private fun loadMarkerCaches() {
        screenModelScope.launch {
            markerRepo.getMarkers(Marker.KIND_BOOKMARK).collect { markers ->
                bookmarkCache = markers.associateBy { it.ari }
                rebuildItems()
            }
        }
        screenModelScope.launch {
            markerRepo.getMarkers(Marker.KIND_HIGHLIGHT).collect { markers ->
                highlightCache = markers.groupBy { it.ari }
                rebuildItems()
            }
        }
        screenModelScope.launch {
            markerRepo.getMarkers(Marker.KIND_NOTE).collect { markers ->
                noteCache = markers.associateBy { it.ari }
                rebuildItems()
            }
        }
        screenModelScope.launch {
            markerRepo.getLabels().collect { labels ->
                _state.value = _state.value.copy(labels = labels)
            }
        }
        screenModelScope.launch {
            progressRepo.getProgressMarks().collect { marks ->
                pinCache = marks.groupBy({ it.ari }, { it.preset })
                rebuildItems()
            }
        }
    }

    fun selectModule(module: ModuleInfo) {
        val loadedPrefs = ReaderPreferencesStore.load(settings, module.key)
        val isRtl = OsisTextFilter.isRtlLanguage(module.language)
        _state.value = _state.value.copy(
            moduleKey = module.key,
            moduleEngine = module.engine,
            moduleName = module.name,
            isRtl = isRtl,
            prefs = loadedPrefs,
            fontSize = loadedPrefs.fontSize,
            lineSpacing = loadedPrefs.lineSpacing,
            showStrongs = loadedPrefs.showStrongs,
        )
        loadChapter(_state.value.bookId, _state.value.chapter)
    }

    fun navigateTo(bookId: Int, chapter: Int, verse: Int = 0, recordStack: Boolean = true) {
        val totalChapters = getBookChapterCount(bookId)
        val bookName = getBookName(bookId)
        if (recordStack) {
            val pair = bookId to chapter
            if (navIndex < 0 || navStack.getOrNull(navIndex) != pair) {
                while (navStack.size > navIndex + 1) {
                    navStack.removeAt(navStack.lastIndex)
                }
                navStack.add(pair)
                if (navStack.size > 50) navStack.removeAt(0)
                navIndex = navStack.lastIndex
            }
        }
        _state.value = _state.value.copy(
            bookId = bookId,
            bookName = bookName,
            chapter = chapter,
            totalChapters = totalChapters,
            selectedAris = emptySet(),
            showVerseActions = false,
            canGoBack = navIndex > 0,
            canGoForward = navIndex >= 0 && navIndex < navStack.lastIndex,
            scrollTargetVerse = verse,
        )
        loadChapter(bookId, chapter)
        saveLastPosition()
        historyRepo.recordVisit(_state.value.moduleKey.ifBlank { "KJV" }, bookId, chapter, verse.coerceAtLeast(1))
    }

    fun goBackInHistory() {
        if (navIndex > 0) {
            navIndex--
            val (b, c) = navStack[navIndex]
            navigateTo(b, c, recordStack = false)
        }
    }

    fun goForwardInHistory() {
        if (navIndex >= 0 && navIndex < navStack.lastIndex) {
            navIndex++
            val (b, c) = navStack[navIndex]
            navigateTo(b, c, recordStack = false)
        }
    }

    fun navigateToAri(ari: Int) {
        val bookId = com.adventdigital.hisword.util.Ari.decodeBook(ari)
        val chapter = com.adventdigital.hisword.util.Ari.decodeChapter(ari)
        val verse = com.adventdigital.hisword.util.Ari.decodeVerse(ari)
        if (bookId in 1..66 && chapter > 0) {
            navigateTo(bookId, chapter, verse)
        }
    }

    fun nextChapter() {
        val s = _state.value
        if (s.chapter < s.totalChapters) {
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
            navigateTo(prevBook, getBookChapterCount(prevBook))
        }
    }

    fun toggleVerseSelection(ari: Int) {
        val current = _state.value.selectedAris.toMutableSet()
        if (ari in current) current.remove(ari) else current.add(ari)
        _state.value = _state.value.copy(
            selectedAris = current,
            showVerseActions = current.isNotEmpty(),
        )
        rebuildItems()
    }

    fun clearSelection() {
        _state.value = _state.value.copy(selectedAris = emptySet(), showVerseActions = false)
        rebuildItems()
    }

    fun bookmarkSelected(customCaption: String? = null, labelId: Long? = null) {
        val sorted = _state.value.selectedAris.sorted()
        if (sorted.isEmpty()) return
        screenModelScope.launch {
            val isContiguous = sorted.size > 1 && sorted.zipWithNext().all { (a, b) -> b - a == 1 }
            if (isContiguous || sorted.size == 1) {
                val firstAri = sorted.first()
                val defaultRef = if (sorted.size > 1) {
                    "${formatReference(firstAri)}-${Ari.decodeVerse(sorted.last())}"
                } else {
                    formatReference(firstAri)
                }
                val created = markerRepo.createMarker(
                    Marker(
                        ari = firstAri,
                        kind = Marker.KIND_BOOKMARK,
                        caption = customCaption?.takeIf { it.isNotBlank() } ?: defaultRef,
                        verseCount = sorted.size,
                    )
                )
                if (labelId != null) {
                    markerRepo.attachLabel(created.id, labelId)
                }
            } else {
                for (ari in sorted) {
                    val created = markerRepo.createMarker(
                        Marker(
                            ari = ari,
                            kind = Marker.KIND_BOOKMARK,
                            caption = customCaption?.takeIf { it.isNotBlank() } ?: formatReference(ari),
                        )
                    )
                    if (labelId != null) {
                        markerRepo.attachLabel(created.id, labelId)
                    }
                }
            }
            clearSelection()
        }
    }

    fun highlightSelected(colorIndex: Int) {
        screenModelScope.launch {
            for (ari in _state.value.selectedAris) {
                markerRepo.createMarker(
                    Marker(
                        ari = ari,
                        kind = Marker.KIND_HIGHLIGHT,
                        color = colorIndex,
                    )
                )
            }
            clearSelection()
        }
    }

    /**
     * Create a partial character-range highlight within a single verse.
     * Supports multiple non-overwriting highlights per verse.
     */
    fun highlightRange(ari: Int, startOffset: Int, endOffset: Int, colorIndex: Int) {
        if (endOffset <= startOffset || startOffset < 0) return
        screenModelScope.launch {
            markerRepo.createMarker(
                Marker(
                    ari = ari,
                    kind = Marker.KIND_HIGHLIGHT,
                    color = colorIndex,
                    startOffset = startOffset,
                    endOffset = endOffset,
                )
            )
            clearSelection()
        }
    }

    fun noteSelected(text: String) {
        val sorted = _state.value.selectedAris.sorted()
        if (sorted.isEmpty()) return
        screenModelScope.launch {
            val isContiguous = sorted.size > 1 && sorted.zipWithNext().all { (a, b) -> b - a == 1 }
            if (isContiguous || sorted.size == 1) {
                markerRepo.createMarker(
                    Marker(
                        ari = sorted.first(),
                        kind = Marker.KIND_NOTE,
                        caption = text,
                        verseCount = sorted.size,
                    )
                )
            } else {
                for (ari in sorted) {
                    markerRepo.createMarker(
                        Marker(
                            ari = ari,
                            kind = Marker.KIND_NOTE,
                            caption = text,
                        )
                    )
                }
            }
            clearSelection()
        }
    }

    /**
     * Select a contiguous range of verses between two ARIs (inclusive).
     * Selects all verses in the current chapter whose ARI falls in [startAri..endAri].
     */
    fun selectRange(startAri: Int, endAri: Int) {
        val low = minOf(startAri, endAri)
        val high = maxOf(startAri, endAri)
        val verseAris = _state.value.items
            .filterIsInstance<ReaderItem.VerseItemData>()
            .map { it.verse.ari }
            .filter { it in low..high }
            .toSet()
        _state.value = _state.value.copy(
            selectedAris = verseAris,
            showVerseActions = verseAris.isNotEmpty(),
        )
        rebuildItems()
    }

    /** Attach a topic/label to selected verses (auto-creating a bookmark marker if none exists yet). */
    fun attachLabelToSelected(labelId: Long) {
        val selected = _state.value.selectedAris.sorted()
        if (selected.isEmpty()) return
        screenModelScope.launch {
            for (ari in selected) {
                val existing = bookmarkCache[ari] ?: highlightCache[ari]?.firstOrNull() ?: noteCache[ari]
                val marker = existing ?: markerRepo.createMarker(
                    Marker(
                        ari = ari,
                        kind = Marker.KIND_BOOKMARK,
                        caption = formatReference(ari),
                    ),
                )
                markerRepo.attachLabel(marker.id, labelId)
            }
            clearSelection()
        }
    }

    /** Create a new topic/label and immediately attach it to the selected verse(s). */
    fun createAndAttachLabelToSelected(title: String, backgroundColor: Int = 0xFF14532D.toInt()) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val selected = _state.value.selectedAris.sorted()
        if (selected.isEmpty()) return
        screenModelScope.launch {
            val existingLabel = _state.value.labels.firstOrNull { it.title.equals(clean, ignoreCase = true) }
            val label = existingLabel ?: markerRepo.createLabel(
                Label(
                    title = clean,
                    backgroundColor = backgroundColor,
                ),
            )
            for (ari in selected) {
                val existingMarker = bookmarkCache[ari] ?: highlightCache[ari]?.firstOrNull() ?: noteCache[ari]
                val marker = existingMarker ?: markerRepo.createMarker(
                    Marker(
                        ari = ari,
                        kind = Marker.KIND_BOOKMARK,
                        caption = formatReference(ari),
                    ),
                )
                markerRepo.attachLabel(marker.id, label.id)
            }
            clearSelection()
        }
    }

    /** Delete all markers at the selected verse ARIs. */
    fun deleteSelectedMarkers() {
        screenModelScope.launch {
            val ids = _state.value.selectedAris.flatMap { ari ->
                listOfNotNull(
                    bookmarkCache[ari]?.id,
                    noteCache[ari]?.id,
                )
            }
            if (ids.isNotEmpty()) {
                markerRepo.deleteMarkers(ids)
            }
            clearSelection()
        }
    }

    /** Remove all highlights at the selected verse ARIs. */
    fun removeHighlightsForSelected() {
        screenModelScope.launch {
            val ids = _state.value.selectedAris.flatMap { ari ->
                highlightCache[ari].orEmpty().map { it.id }
            }
            if (ids.isNotEmpty()) {
                markerRepo.deleteMarkers(ids)
            }
            clearSelection()
        }
    }

    /** Pin the primary selected verse to Pin #1 (quick pin). */
    fun pinSelectedVerse(presetId: Int = 1) {
        val primaryAri = _state.value.selectedAris.firstOrNull() ?: return
        screenModelScope.launch {
            progressRepo.createOrUpdate(
                com.adventdigital.hisword.domain.model.ProgressMark(
                    preset = presetId,
                    ari = primaryAri,
                    caption = formatReference(primaryAri),
                ),
            )
            clearSelection()
        }
    }

    /** Format selected verses for copy or text share in Plain / With Reference / With Translation formats. */
    fun formatSelectedVerses(format: CopyVerseFormat): String {
        val selected = _state.value.selectedAris.sorted()
        if (selected.isEmpty()) return ""
        val versesMap = _state.value.items
            .filterIsInstance<ReaderItem.VerseItemData>()
            .associateBy { it.verse.ari }
        val prefs = _state.value.prefs
        val lines = selected.mapNotNull { ari ->
            val v = versesMap[ari]?.verse ?: return@mapNotNull null
            val plain = (v.textWithoutFormatting ?: OsisTextFilter.stripMarkup(v.text)).trim()
            if (selected.size > 1 && prefs.copyWithVerseNumbers) "${v.verse} $plain" else plain
        }
        val body = lines.joinToString("\n")
        val firstV = Ari.decodeVerse(selected.first())
        val lastV = Ari.decodeVerse(selected.last())
        val ref = if (firstV == lastV) {
            "${_state.value.bookName} ${_state.value.chapter}:$firstV"
        } else {
            "${_state.value.bookName} ${_state.value.chapter}:$firstV-$lastV"
        }
        val modLabel = _state.value.moduleName.ifBlank { _state.value.moduleKey }
        val shareUrlSuffix = if (prefs.copyWithShareUrl) {
            val osis = com.adventdigital.hisword.data.repository.SwordBibleReader.bookDefForId(_state.value.bookId)?.osisId ?: "Gen"
            "\nhttps://hisword.app/read/${_state.value.moduleKey.ifBlank { "KJV" }}/$osis/${_state.value.chapter}#v$firstV"
        } else {
            ""
        }
        return when (format) {
            CopyVerseFormat.PLAIN -> "$body$shareUrlSuffix"
            CopyVerseFormat.WITH_REFERENCE -> "$body\n\u2014 $ref$shareUrlSuffix"
            CopyVerseFormat.WITH_TRANSLATION -> {
                if (prefs.copyWithVersionName) "$body\n\u2014 $ref ($modLabel)$shareUrlSuffix"
                else "$body\n\u2014 $ref$shareUrlSuffix"
            }
        }
    }

    fun toggleQuickNightMode() {
        updatePreferences { it.copy(isNightQuickMode = !it.isNightQuickMode) }
    }

    fun getHistoryStack(): List<Pair<Int, Int>> = navStack.toList()

    fun jumpToStackIndex(index: Int) {
        if (index in navStack.indices) {
            navIndex = index
            val (b, c) = navStack[index]
            navigateTo(b, c, recordStack = false)
        }
    }

    fun previewVerseReference(ref: com.adventdigital.hisword.util.ParsedPassageRef): String {
        val key = _state.value.moduleKey.ifBlank { return "" }
        val def = com.adventdigital.hisword.data.repository.SwordBibleReader.bookDefForId(ref.bookId) ?: return ""
        val lines = mutableListOf<String>()
        for (v in ref.verseStart..ref.verseEnd.coerceAtMost(ref.verseStart + 5)) {
            val raw = swordManager.readVerse(key, def.osisId, ref.chapter, v)
            val clean = OsisTextFilter.stripMarkup(raw).trim()
            if (clean.isNotBlank()) lines.add("$v $clean")
        }
        return lines.joinToString("\n")
    }

    fun lookupDictionaryWordsForSelected(): List<Pair<String, String>> {
        val dicts = _state.value.dictionaryModules
        if (dicts.isEmpty()) return emptyList()
        val dictKey = dicts.first().first
        val selected = _state.value.selectedAris
        val words = _state.value.items
            .filterIsInstance<ReaderItem.VerseItemData>()
            .filter { it.verse.ari in selected }
            .flatMap {
                val plain = it.verse.textWithoutFormatting ?: OsisTextFilter.stripMarkup(it.verse.text)
                Regex("[A-Za-z]{4,}").findAll(plain).map { m -> m.value }
            }
            .distinctBy { it.lowercase() }
            .take(25)

        return words.mapNotNull { word ->
            val def = swordManager.lookupDictionary(dictKey, word).trim()
            if (def.isNotBlank()) word to def else null
        }
    }

    fun updatePreferences(transform: (ReaderPreferences) -> ReaderPreferences) {
        val next = transform(_state.value.prefs)
        ReaderPreferencesStore.save(settings, next, _state.value.moduleKey.ifBlank { null })
        _state.value = _state.value.copy(
            prefs = next,
            fontSize = next.fontSize,
            lineSpacing = next.lineSpacing,
            showStrongs = next.showStrongs,
        )
        rebuildItems()
    }

    fun setFontSize(size: Int) {
        val clamped = size.coerceIn(10, 32)
        updatePreferences { it.copy(fontSize = clamped) }
    }

    fun setLineSpacing(spacing: Float) {
        val clamped = spacing.coerceIn(1.0f, 3.0f)
        updatePreferences { it.copy(lineSpacing = clamped) }
    }

    fun toggleShowStrongs() {
        updatePreferences { it.copy(showStrongs = !it.showStrongs) }
    }

    fun toggleParagraphMode() {
        updatePreferences { it.copy(paragraphMode = !it.paragraphMode) }
    }

    fun toggleShowMorph() {
        updatePreferences { it.copy(showMorph = !it.showMorph) }
    }

    fun getNoteText(ari: Int): String = noteCache[ari]?.caption ?: ""

    // ── Commentary / Dictionary (SWORD) ──────────────────

    fun readCommentary(moduleKey: String, bookId: Int, chapter: Int, verse: Int): String {
        val def = com.adventdigital.hisword.data.repository.SwordBibleReader.bookDefForId(bookId) ?: return ""
        return swordManager.readCommentary(moduleKey, def.osisId, chapter, verse)
    }

    fun readCommentaryChapter(moduleKey: String, bookId: Int, chapter: Int): List<Pair<Int, String>> {
        val def = com.adventdigital.hisword.data.repository.SwordBibleReader.bookDefForId(bookId) ?: return emptyList()
        return swordManager.readCommentaryChapter(moduleKey, def.osisId, chapter)
    }

    fun lookupDictionary(moduleKey: String, term: String): String {
        return swordManager.lookupDictionary(moduleKey, term)
    }

    fun lookupStrongsAuto(strongsNumber: String): String {
        val isHebrew = strongsNumber.uppercase().startsWith("H")
        val dicts = _state.value.dictionaryModules
        val preferred = dicts.firstOrNull { (k, name) ->
            val target = if (isHebrew) "hebrew" else "greek"
            k.contains(target, ignoreCase = true) || name.contains(target, ignoreCase = true)
        } ?: dicts.firstOrNull() ?: return ""
        return swordManager.lookupDictionary(preferred.first, strongsNumber)
    }

    // ── Private ──────────────────────────────────────────

    private fun loadChapter(bookId: Int, chapter: Int) {
        val key = _state.value.moduleKey
        if (key.isEmpty()) return
        val reader = readerFactory.readerFor(_state.value.moduleEngine)

        _state.value = _state.value.copy(isLoading = true)
        screenModelScope.launch {
            val verses = reader.readChapter(key, bookId, chapter)
            if (_state.value.bookId == bookId && _state.value.chapter == chapter && _state.value.moduleKey == key) {
                _state.value = _state.value.copy(
                    items = buildReaderItems(verses),
                    isLoading = false,
                )
            }
        }
    }

    private fun buildReaderItems(verses: List<Verse>): List<ReaderItem> {
        val items = mutableListOf<ReaderItem>()
        val selected = _state.value.selectedAris

        for (verse in verses) {
            // Check for OSIS pericope/section heading before this verse (canonical Psalm titles always preserved)
            val titlePair = OsisTextFilter.extractTitle(verse.text, _state.value.prefs.showHeadings)
            if (titlePair != null) {
                items.add(ReaderItem.PericopeItem(titlePair.first, isCanonical = titlePair.second))
            }

            val verseHighlights = highlightCache[verse.ari].orEmpty()
            val fullHighlightColor = verseHighlights.lastOrNull()?.color
            items.add(
                ReaderItem.VerseItemData(
                    verse = verse,
                    isSelected = verse.ari in selected,
                    hasBookmark = verse.ari in bookmarkCache,
                    hasNote = verse.ari in noteCache,
                    pinPresets = pinCache[verse.ari].orEmpty(),
                    highlightColor = fullHighlightColor,
                    highlights = verseHighlights,
                    footnotes = if (_state.value.prefs.showFootnotes) OsisTextFilter.extractFootnotes(verse.text) else emptyList(),
                    crossRefs = if (_state.value.prefs.showCrossRefs) OsisTextFilter.extractCrossReferences(verse.text) else emptyList(),
                )
            )
        }
        return items
    }

    private fun rebuildItems() {
        val currentVerses = _state.value.items.mapNotNull {
            (it as? ReaderItem.VerseItemData)?.verse
        }
        if (currentVerses.isNotEmpty()) {
            _state.value = _state.value.copy(items = buildReaderItems(currentVerses))
        }
    }

    private fun restoreLastPosition() {
        val bookId = settings.getInt(KEY_BOOK_ID, 1)
        val chapter = settings.getInt(KEY_CHAPTER, 1)
        val totalChapters = getBookChapterCount(bookId)
        val loadedPrefs = ReaderPreferencesStore.load(settings)
        navStack.clear()
        navStack.add(bookId to chapter)
        navIndex = 0
        _state.value = _state.value.copy(
            bookId = bookId,
            bookName = getBookName(bookId),
            chapter = chapter,
            totalChapters = totalChapters,
            fontSize = loadedPrefs.fontSize,
            lineSpacing = loadedPrefs.lineSpacing,
            showStrongs = loadedPrefs.showStrongs,
            prefs = loadedPrefs,
            canGoBack = false,
            canGoForward = false,
        )
    }

    private fun saveLastPosition() {
        settings.putInt(KEY_BOOK_ID, _state.value.bookId)
        settings.putInt(KEY_CHAPTER, _state.value.chapter)
    }

    private fun formatReference(ari: Int): String {
        val book = Ari.decodeBook(ari)
        val ch = Ari.decodeChapter(ari)
        val v = Ari.decodeVerse(ari)
        return "${getBookName(book)} $ch:$v"
    }

    companion object {
        private const val KEY_BOOK_ID = "reader_book_id"
        private const val KEY_CHAPTER = "reader_chapter"
        private const val KEY_FONT_SIZE = "reader_font_size"
        private const val KEY_LINE_SPACING = "reader_line_spacing"
        private const val KEY_SHOW_STRONGS = "reader_show_strongs"

        /** Book name lookup using SwordVersification (1-based bookId). */
        fun getBookName(bookId: Int): String {
            val def = com.adventdigital.hisword.data.repository.SwordBibleReader.bookDefForId(bookId)
            return def?.name ?: "Book $bookId"
        }

        /** Chapter count using SwordVersification (1-based bookId). */
        fun getBookChapterCount(bookId: Int): Int {
            val def = com.adventdigital.hisword.data.repository.SwordBibleReader.bookDefForId(bookId)
            return def?.chapterCount ?: 0
        }

        /**
         * Extract pericope/section title from OSIS `<title>` tags.
         */
        fun extractPericopeTitle(text: String): String? {
            val titleMatch = Regex("<title[^>]*>(.*?)</title>", RegexOption.DOT_MATCHES_ALL).find(text)
            if (titleMatch != null) return titleMatch.groupValues[1].trim()

            return null
        }
    }
}
