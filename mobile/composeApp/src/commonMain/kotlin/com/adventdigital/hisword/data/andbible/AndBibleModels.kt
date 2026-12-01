package com.adventdigital.hisword.data.andbible

import com.russhwolf.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.Clock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

// ── AN.3: 31 Custom Bookmark/Label Icons & Rich Label Styles ─────

data class BookmarkIconDef(
    val id: String,
    val glyph: String,
    val label: String,
    val category: String,
)

val BOOKMARK_CUSTOM_ICONS: List<BookmarkIconDef> = listOf(
    BookmarkIconDef("star", "\u2B50", "Star", "General"),
    BookmarkIconDef("heart", "\u2764\uFE0F", "Heart", "General"),
    BookmarkIconDef("cross", "\u271D\uFE0F", "Cross", "Faith"),
    BookmarkIconDef("pray", "\uD83D\uDE4F", "Prayer", "Faith"),
    BookmarkIconDef("bible", "\uD83D\uDCD6", "Bible", "Study"),
    BookmarkIconDef("flame", "\uD83D\uDD25", "Spirit / Fire", "Faith"),
    BookmarkIconDef("crown", "\uD83D\uDC51", "Kingdom / Crown", "Faith"),
    BookmarkIconDef("dove", "\uD83D\uDD4A\uFE0F", "Peace / Dove", "Faith"),
    BookmarkIconDef("anchor", "\u2693", "Hope / Anchor", "Faith"),
    BookmarkIconDef("shield", "\uD83D\uDEE1\uFE0F", "Faith / Shield", "Faith"),
    BookmarkIconDef("lightbulb", "\uD83D\uDCA1", "Insight", "Study"),
    BookmarkIconDef("question", "\u2753", "Question", "Study"),
    BookmarkIconDef("exclamation", "\u2757", "Important", "Study"),
    BookmarkIconDef("magnifier", "\uD83D\uDD0D", "Word Study", "Study"),
    BookmarkIconDef("pen", "\u270F\uFE0F", "Note", "Study"),
    BookmarkIconDef("scroll", "\uD83D\uDCDC", "Prophecy", "Study"),
    BookmarkIconDef("balance", "\u2696\uFE0F", "Justice / Law", "Study"),
    BookmarkIconDef("compass", "\uD83E\uDDED", "Guidance", "Study"),
    BookmarkIconDef("key", "\uD83D\uDD11", "Key Verse", "Study"),
    BookmarkIconDef("link", "\uD83D\uDD17", "Cross-Ref", "Study"),
    BookmarkIconDef("music", "\uD83C\uDFB5", "Praise / Worship", "Worship"),
    BookmarkIconDef("sun", "\u2600\uFE0F", "Light / Promise", "Nature"),
    BookmarkIconDef("water", "\uD83D\uDCA7", "Living Water", "Nature"),
    BookmarkIconDef("seedling", "\uD83C\uDF31", "Growth", "Nature"),
    BookmarkIconDef("mountain", "\u26F0\uFE0F", "Refuge / Rock", "Nature"),
    BookmarkIconDef("family", "\uD83D\uDC6A", "Family", "Life"),
    BookmarkIconDef("handshake", "\uD83E\uDD1D", "Fellowship", "Life"),
    BookmarkIconDef("globe", "\uD83C\uDF0D", "Mission", "Life"),
    BookmarkIconDef("clock", "\u23F0", "End Times", "Prophecy"),
    BookmarkIconDef("trophy", "\uD83C\uDFC6", "Victory", "Life"),
    BookmarkIconDef("speaker", "\uD83D\uDD0A", "Speak Bookmark", "Audio"),
)

@Serializable
data class LabelStyleConfig(
    val labelId: Long,
    val favourite: Boolean = false,
    val customIcon: String? = null,
    val markerStyle: Boolean = false,
    val markerStyleWholeVerse: Boolean = false,
    val underlineStyle: Boolean = false,
    val underlineStyleWholeVerse: Boolean = false,
    val hideStyle: Boolean = false,
    val hideStyleWholeVerse: Boolean = false,
)

@Serializable
data class MarkerEditAction(
    val mode: String = "APPEND", // APPEND | PREPEND | PARAGRAPH_BREAK
    val content: String = "",
)

@Serializable
data class MarkerExtraMeta(
    val markerId: Long,
    val primaryLabelId: Long? = null,
    val wholeVerse: Boolean = true,
    val customIcon: String? = null,
    val editAction: MarkerEditAction? = null,
)

// ── AN.4: Generic Bookmarks (Commentaries, GenBooks, Dictionaries, ePubs) ──

@Serializable
data class GenericBookmark(
    val id: String,
    val moduleKey: String,
    val entryKey: String,
    val ordinalStart: Int = 0,
    val ordinalEnd: Int = 0,
    val startOffset: Int? = null,
    val endOffset: Int? = null,
    val caption: String = "",
    val notes: String = "",
    val primaryLabelId: Long? = null,
    val labelIds: List<Long> = emptyList(),
    val customIcon: String? = null,
    val createdAt: String = "",
)

// ── AN.5 & AN.6: Unlimited Named Workspaces & N-Pane Multi-Window Manager ──

@Serializable
enum class WindowDocType(val label: String) {
    BIBLE("Bible"),
    COMMENTARY("Commentary"),
    DICTIONARY("Dictionary"),
    GENBOOK("GenBook"),
    COMPARE("Compare"),
    MY_NOTES("MyNotes"),
    STUDY_PAD("StudyPad"),
    MEMORIZE("Memorize"),
}

@Serializable
data class WindowPaneEntity(
    val id: String,
    val docType: WindowDocType = WindowDocType.BIBLE,
    val moduleKey: String = "KJV",
    val bookId: Int = 1,
    val chapter: Int = 1,
    val verse: Int = 1,
    val entryKey: String = "",
    val studyPadLabelId: Long? = null,
    val isPinned: Boolean = true,
    val isMinimized: Boolean = false,
    val isLinksWindow: Boolean = false,
    val syncGroup: Int = 1, // 0 = unsynced, 1..6 = sync groups
    val weight: Float = 1f,
    val historyStack: List<String> = emptyList(),
)

@Serializable
data class WorkspaceEntity(
    val id: String,
    val name: String,
    val orderNumber: Int = 0,
    val workspaceColorArgb: Long = 0xFF4F46E5,
    val autoPin: Boolean = false,
    val reverseSplitMode: Boolean = false,
    val maximizedWindowId: String? = null,
    val hiddenLabelIds: List<Long> = emptyList(),
    val autoAssignLabelIds: List<Long> = emptyList(),
    val autoAssignPrimaryLabelId: Long? = null,
    val hiddenCompareModules: List<String> = emptyList(),
    val windows: List<WindowPaneEntity> = listOf(WindowPaneEntity(id = "win_main")),
) {
    fun contentsSummary(): String = windows.joinToString(" · ") { w ->
        when (w.docType) {
            WindowDocType.BIBLE -> "${w.moduleKey} ${w.bookId}:${w.chapter}"
            WindowDocType.MY_NOTES -> "MyNotes"
            WindowDocType.STUDY_PAD -> "StudyPad"
            WindowDocType.COMPARE -> "Compare"
            WindowDocType.MEMORIZE -> "Memorize"
            else -> "${w.docType.label} (${w.moduleKey})"
        }
    }
}

// ── AN.7: Label-Backed Interleaved StudyPads ──────────────────────

@Serializable
enum class StudyPadEntryType { TEXT, BIBLE_BOOKMARK, GENERIC_BOOKMARK }

@Serializable
data class StudyPadEntryItem(
    val id: String,
    val labelId: Long,
    val entryType: StudyPadEntryType = StudyPadEntryType.TEXT,
    val markerId: Long? = null,
    val genericBookmarkId: String? = null,
    val referenceLabel: String = "",
    val content: String = "",
    val orderNumber: Int = 0,
    val indentLevel: Int = 0, // 0..2
    val expandContent: Boolean = true,
    val updatedAt: String = "",
)

// ── AN.9: Speak Bookmarks & Advanced Speak Settings ───────────────

@Serializable
data class SpeakSettingsConfig(
    val speed: Float = 1.0f,
    val sleepTimerMinutes: Int = 0,
    val speakTitles: Boolean = true,
    val speakFootnotes: Boolean = false,
    val speakChapterChanges: Boolean = true,
    val replaceDivineName: Boolean = false,
    val paragraphPauseMs: Int = 350,
    val autoBookmark: Boolean = true,
    val synchronizeScroll: Boolean = true,
    val repeatStartAri: Int? = null,
    val repeatEndAri: Int? = null,
)

@Serializable
data class SpeakBookmarkItem(
    val id: String,
    val moduleKey: String,
    val bookId: Int,
    val chapter: Int,
    val verse: Int,
    val label: String,
    val speed: Float = 1.0f,
    val savedAt: String = "",
)

// ── AN.15: MyDocuments & BYO-Key AI Study Assistant ───────────────

@Serializable
data class UserDocumentPage(
    val id: String,
    val title: String,
    val content: String = "",
)

@Serializable
data class UserDocumentItem(
    val id: String,
    val title: String,
    val description: String = "",
    val format: String = "markdown", // markdown | html | osis
    val pages: List<UserDocumentPage> = emptyList(),
    val updatedAt: String = "",
)

@Serializable
data class AiPromptTemplate(
    val id: String,
    val name: String,
    val systemPrompt: String,
    val userTemplate: String,
    val isBuiltIn: Boolean = false,
)

@Serializable
data class AiCachedStudy(
    val id: String,
    val promptName: String,
    val passageRef: String,
    val moduleKey: String,
    val provider: String,
    val model: String,
    val responseText: String,
    val createdAt: String = "",
)

/**
 * Unified offline-first store for AndBible parity entities (`AN.3`–`AN.15`),
 * backed by Multiplatform `Settings` JSON so Android, iOS, and unit tests share
 * identical reactive state and v3 Backup export/restore support.
 */
object AndBibleStore {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = false }

    private const val KEY_LABEL_STYLES = "ab_label_styles"
    private const val KEY_MARKER_EXTRAS = "ab_marker_extras"
    private const val KEY_GENERIC_BOOKMARKS = "ab_generic_bookmarks"
    private const val KEY_WORKSPACES = "ab_workspaces"
    private const val KEY_ACTIVE_WORKSPACE = "ab_active_workspace_id"
    private const val KEY_STUDYPAD_ENTRIES = "ab_studypad_entries"
    private const val KEY_STUDYPAD_CURSORS = "ab_studypad_cursors"
    private const val KEY_SPEAK_SETTINGS = "ab_speak_settings"
    private const val KEY_SPEAK_BOOKMARKS = "ab_speak_bookmarks"
    private const val KEY_USER_DOCUMENTS = "ab_user_documents"
    private const val KEY_AI_PROMPTS = "ab_ai_prompts"
    private const val KEY_AI_CACHE = "ab_ai_cache"

    private val _labelStyles = MutableStateFlow<Map<Long, LabelStyleConfig>>(emptyMap())
    val labelStyles: StateFlow<Map<Long, LabelStyleConfig>> = _labelStyles.asStateFlow()

    private val _markerExtras = MutableStateFlow<Map<Long, MarkerExtraMeta>>(emptyMap())
    val markerExtras: StateFlow<Map<Long, MarkerExtraMeta>> = _markerExtras.asStateFlow()

    private val _genericBookmarks = MutableStateFlow<List<GenericBookmark>>(emptyList())
    val genericBookmarks: StateFlow<List<GenericBookmark>> = _genericBookmarks.asStateFlow()

    private val _workspaces = MutableStateFlow<List<WorkspaceEntity>>(defaultWorkspaces())
    val workspaces: StateFlow<List<WorkspaceEntity>> = _workspaces.asStateFlow()

    private val _activeWorkspaceId = MutableStateFlow("ws_default")
    val activeWorkspaceId: StateFlow<String> = _activeWorkspaceId.asStateFlow()

    private val _studyPadEntries = MutableStateFlow<List<StudyPadEntryItem>>(emptyList())
    val studyPadEntries: StateFlow<List<StudyPadEntryItem>> = _studyPadEntries.asStateFlow()

    private val _studyPadCursors = MutableStateFlow<Map<Long, Int>>(emptyMap())
    val studyPadCursors: StateFlow<Map<Long, Int>> = _studyPadCursors.asStateFlow()

    private val _speakSettings = MutableStateFlow(SpeakSettingsConfig())
    val speakSettings: StateFlow<SpeakSettingsConfig> = _speakSettings.asStateFlow()

    private val _speakBookmarks = MutableStateFlow<List<SpeakBookmarkItem>>(emptyList())
    val speakBookmarks: StateFlow<List<SpeakBookmarkItem>> = _speakBookmarks.asStateFlow()

    private val _userDocuments = MutableStateFlow<List<UserDocumentItem>>(emptyList())
    val userDocuments: StateFlow<List<UserDocumentItem>> = _userDocuments.asStateFlow()

    private val _aiPrompts = MutableStateFlow<List<AiPromptTemplate>>(builtInAiPrompts())
    val aiPrompts: StateFlow<List<AiPromptTemplate>> = _aiPrompts.asStateFlow()

    private val _aiCache = MutableStateFlow<List<AiCachedStudy>>(emptyList())
    val aiCache: StateFlow<List<AiCachedStudy>> = _aiCache.asStateFlow()

    fun hydrate(settings: Settings) {
        settings.getStringOrNull(KEY_LABEL_STYLES)?.let { raw ->
            runCatching { json.decodeFromString<List<LabelStyleConfig>>(raw) }.getOrNull()?.let { list ->
                _labelStyles.value = list.associateBy { it.labelId }
            }
        }
        settings.getStringOrNull(KEY_MARKER_EXTRAS)?.let { raw ->
            runCatching { json.decodeFromString<List<MarkerExtraMeta>>(raw) }.getOrNull()?.let { list ->
                _markerExtras.value = list.associateBy { it.markerId }
            }
        }
        settings.getStringOrNull(KEY_GENERIC_BOOKMARKS)?.let { raw ->
            runCatching { json.decodeFromString<List<GenericBookmark>>(raw) }.getOrNull()?.let {
                _genericBookmarks.value = it
            }
        }
        settings.getStringOrNull(KEY_WORKSPACES)?.let { raw ->
            runCatching { json.decodeFromString<List<WorkspaceEntity>>(raw) }.getOrNull()?.takeIf { it.isNotEmpty() }?.let {
                _workspaces.value = it
            }
        }
        settings.getStringOrNull(KEY_ACTIVE_WORKSPACE)?.let { _activeWorkspaceId.value = it }
        settings.getStringOrNull(KEY_STUDYPAD_ENTRIES)?.let { raw ->
            runCatching { json.decodeFromString<List<StudyPadEntryItem>>(raw) }.getOrNull()?.let {
                _studyPadEntries.value = it
            }
        }
        settings.getStringOrNull(KEY_STUDYPAD_CURSORS)?.let { raw ->
            runCatching { json.decodeFromString<Map<Long, Int>>(raw) }.getOrNull()?.let {
                _studyPadCursors.value = it
            }
        }
        settings.getStringOrNull(KEY_SPEAK_SETTINGS)?.let { raw ->
            runCatching { json.decodeFromString<SpeakSettingsConfig>(raw) }.getOrNull()?.let {
                _speakSettings.value = it
            }
        }
        settings.getStringOrNull(KEY_SPEAK_BOOKMARKS)?.let { raw ->
            runCatching { json.decodeFromString<List<SpeakBookmarkItem>>(raw) }.getOrNull()?.let {
                _speakBookmarks.value = it
            }
        }
        settings.getStringOrNull(KEY_USER_DOCUMENTS)?.let { raw ->
            runCatching { json.decodeFromString<List<UserDocumentItem>>(raw) }.getOrNull()?.let {
                _userDocuments.value = it
            }
        }
        settings.getStringOrNull(KEY_AI_PROMPTS)?.let { raw ->
            runCatching { json.decodeFromString<List<AiPromptTemplate>>(raw) }.getOrNull()?.takeIf { it.isNotEmpty() }?.let {
                _aiPrompts.value = it
            }
        }
        settings.getStringOrNull(KEY_AI_CACHE)?.let { raw ->
            runCatching { json.decodeFromString<List<AiCachedStudy>>(raw) }.getOrNull()?.let {
                _aiCache.value = it
            }
        }
    }

    // Label style operations
    fun upsertLabelStyle(settings: Settings, config: LabelStyleConfig) {
        val next = _labelStyles.value.toMutableMap()
        next[config.labelId] = config
        _labelStyles.value = next
        settings.putString(KEY_LABEL_STYLES, json.encodeToString(next.values.toList()))
    }

    fun getLabelStyle(labelId: Long): LabelStyleConfig =
        _labelStyles.value[labelId] ?: LabelStyleConfig(labelId = labelId)

    fun upsertMarkerExtra(settings: Settings, extra: MarkerExtraMeta) {
        val next = _markerExtras.value.toMutableMap()
        next[extra.markerId] = extra
        _markerExtras.value = next
        settings.putString(KEY_MARKER_EXTRAS, json.encodeToString(next.values.toList()))
    }

    // Generic bookmarks operations
    fun addGenericBookmark(settings: Settings, item: GenericBookmark): GenericBookmark {
        val withMeta = item.copy(
            id = item.id.ifBlank { "gb_${Clock.System.now().toEpochMilliseconds()}" },
            createdAt = item.createdAt.ifBlank { Clock.System.now().toString() },
        )
        val next = listOf(withMeta) + _genericBookmarks.value.filterNot { it.id == withMeta.id }
        _genericBookmarks.value = next
        settings.putString(KEY_GENERIC_BOOKMARKS, json.encodeToString(next))
        return withMeta
    }

    fun deleteGenericBookmark(settings: Settings, id: String) {
        val next = _genericBookmarks.value.filterNot { it.id == id }
        _genericBookmarks.value = next
        settings.putString(KEY_GENERIC_BOOKMARKS, json.encodeToString(next))
    }

    // Workspaces operations
    fun activeWorkspace(): WorkspaceEntity =
        _workspaces.value.find { it.id == _activeWorkspaceId.value } ?: _workspaces.value.first()

    fun setActiveWorkspace(settings: Settings, id: String) {
        _activeWorkspaceId.value = id
        settings.putString(KEY_ACTIVE_WORKSPACE, id)
    }

    fun createWorkspace(settings: Settings, name: String, colorArgb: Long = 0xFF4F46E5): WorkspaceEntity {
        val ws = WorkspaceEntity(
            id = "ws_${Clock.System.now().toEpochMilliseconds()}",
            name = name.trim().ifBlank { "Workspace ${_workspaces.value.size + 1}" },
            orderNumber = _workspaces.value.size,
            workspaceColorArgb = colorArgb,
            windows = listOf(WindowPaneEntity(id = "win_${Clock.System.now().toEpochMilliseconds()}")),
        )
        val next = _workspaces.value + ws
        _workspaces.value = next
        settings.putString(KEY_WORKSPACES, json.encodeToString(next))
        return ws
    }

    fun cloneWorkspace(settings: Settings, sourceId: String, newName: String? = null): WorkspaceEntity? {
        val src = _workspaces.value.find { it.id == sourceId } ?: return null
        val ts = Clock.System.now().toEpochMilliseconds()
        val cloned = src.copy(
            id = "ws_$ts",
            name = newName?.takeIf { it.isNotBlank() } ?: "${src.name} (Copy)",
            orderNumber = _workspaces.value.size,
            windows = src.windows.mapIndexed { idx, w -> w.copy(id = "win_${ts}_$idx") },
        )
        val next = _workspaces.value + cloned
        _workspaces.value = next
        settings.putString(KEY_WORKSPACES, json.encodeToString(next))
        return cloned
    }

    fun updateWorkspace(settings: Settings, updated: WorkspaceEntity) {
        val next = _workspaces.value.map { if (it.id == updated.id) updated else it }
        _workspaces.value = next
        settings.putString(KEY_WORKSPACES, json.encodeToString(next))
    }

    fun moveWorkspace(settings: Settings, index: Int, delta: Int) {
        val list = _workspaces.value.toMutableList()
        val target = index + delta
        if (index !in list.indices || target !in list.indices) return
        val item = list.removeAt(index)
        list.add(target, item)
        val renumbered = list.mapIndexed { i, w -> w.copy(orderNumber = i) }
        _workspaces.value = renumbered
        settings.putString(KEY_WORKSPACES, json.encodeToString(renumbered))
    }

    fun deleteWorkspace(settings: Settings, id: String) {
        if (_workspaces.value.size <= 1) return
        val next = _workspaces.value.filterNot { it.id == id }
        _workspaces.value = next
        settings.putString(KEY_WORKSPACES, json.encodeToString(next))
        if (_activeWorkspaceId.value == id) {
            setActiveWorkspace(settings, next.first().id)
        }
    }

    // StudyPad interleaved entries
    fun getStudyPadEntries(labelId: Long): List<StudyPadEntryItem> =
        _studyPadEntries.value.filter { it.labelId == labelId }.sortedBy { it.orderNumber }

    fun addStudyPadEntry(settings: Settings, entry: StudyPadEntryItem): StudyPadEntryItem {
        val existing = getStudyPadEntries(entry.labelId).toMutableList()
        val cursor = _studyPadCursors.value[entry.labelId]
        val insertAt = if (cursor != null && cursor in 0..existing.size) cursor else existing.size
        val created = entry.copy(
            id = entry.id.ifBlank { "spe_${Clock.System.now().toEpochMilliseconds()}" },
            updatedAt = Clock.System.now().toString(),
        )
        existing.add(insertAt, created)
        val renumbered = existing.mapIndexed { idx, item -> item.copy(orderNumber = idx) }
        val others = _studyPadEntries.value.filterNot { it.labelId == entry.labelId }
        val combined = others + renumbered
        _studyPadEntries.value = combined
        settings.putString(KEY_STUDYPAD_ENTRIES, json.encodeToString(combined))
        if (cursor != null) setStudyPadCursor(settings, entry.labelId, insertAt + 1)
        return created
    }

    fun updateStudyPadEntry(settings: Settings, updated: StudyPadEntryItem) {
        val next = _studyPadEntries.value.map {
            if (it.id == updated.id) updated.copy(updatedAt = Clock.System.now().toString()) else it
        }
        _studyPadEntries.value = next
        settings.putString(KEY_STUDYPAD_ENTRIES, json.encodeToString(next))
    }

    fun moveStudyPadEntry(settings: Settings, labelId: Long, entryId: String, delta: Int) {
        val list = getStudyPadEntries(labelId).toMutableList()
        val idx = list.indexOfFirst { it.id == entryId }
        val target = idx + delta
        if (idx !in list.indices || target !in list.indices) return
        val item = list.removeAt(idx)
        list.add(target, item)
        val renumbered = list.mapIndexed { i, e -> e.copy(orderNumber = i) }
        val combined = _studyPadEntries.value.filterNot { it.labelId == labelId } + renumbered
        _studyPadEntries.value = combined
        settings.putString(KEY_STUDYPAD_ENTRIES, json.encodeToString(combined))
    }

    fun deleteStudyPadEntry(settings: Settings, entryId: String) {
        val next = _studyPadEntries.value.filterNot { it.id == entryId }
        _studyPadEntries.value = next
        settings.putString(KEY_STUDYPAD_ENTRIES, json.encodeToString(next))
    }

    fun setStudyPadCursor(settings: Settings, labelId: Long, index: Int?) {
        val next = _studyPadCursors.value.toMutableMap()
        if (index == null) next.remove(labelId) else next[labelId] = index
        _studyPadCursors.value = next
        settings.putString(KEY_STUDYPAD_CURSORS, json.encodeToString(next))
    }

    fun searchStudyPadEntries(query: String): List<StudyPadEntryItem> {
        val q = query.trim()
        if (q.isBlank()) return emptyList()
        return _studyPadEntries.value.filter {
            it.content.contains(q, ignoreCase = true) || it.referenceLabel.contains(q, ignoreCase = true)
        }
    }

    // Speak settings & bookmarks
    fun updateSpeakSettings(settings: Settings, config: SpeakSettingsConfig) {
        _speakSettings.value = config
        settings.putString(KEY_SPEAK_SETTINGS, json.encodeToString(config))
    }

    fun saveSpeakBookmark(settings: Settings, item: SpeakBookmarkItem) {
        val withMeta = item.copy(
            id = item.id.ifBlank { "spk_${Clock.System.now().toEpochMilliseconds()}" },
            savedAt = Clock.System.now().toString(),
        )
        val next = (listOf(withMeta) + _speakBookmarks.value.filterNot {
            it.moduleKey == withMeta.moduleKey && it.bookId == withMeta.bookId && it.chapter == withMeta.chapter && it.verse == withMeta.verse
        }).take(30)
        _speakBookmarks.value = next
        settings.putString(KEY_SPEAK_BOOKMARKS, json.encodeToString(next))
    }

    fun deleteSpeakBookmark(settings: Settings, id: String) {
        val next = _speakBookmarks.value.filterNot { it.id == id }
        _speakBookmarks.value = next
        settings.putString(KEY_SPEAK_BOOKMARKS, json.encodeToString(next))
    }

    // MyDocuments
    fun saveUserDocument(settings: Settings, doc: UserDocumentItem): UserDocumentItem {
        val withMeta = doc.copy(
            id = doc.id.ifBlank { "doc_${Clock.System.now().toEpochMilliseconds()}" },
            updatedAt = Clock.System.now().toString(),
        )
        val next = listOf(withMeta) + _userDocuments.value.filterNot { it.id == withMeta.id }
        _userDocuments.value = next
        settings.putString(KEY_USER_DOCUMENTS, json.encodeToString(next))
        return withMeta
    }

    fun deleteUserDocument(settings: Settings, id: String) {
        val next = _userDocuments.value.filterNot { it.id == id }
        _userDocuments.value = next
        settings.putString(KEY_USER_DOCUMENTS, json.encodeToString(next))
    }

    // AI Prompts & Offline Cache
    fun saveAiPrompt(settings: Settings, prompt: AiPromptTemplate) {
        val next = _aiPrompts.value.filterNot { it.id == prompt.id } + prompt
        _aiPrompts.value = next
        settings.putString(KEY_AI_PROMPTS, json.encodeToString(next))
    }

    fun deleteAiPrompt(settings: Settings, id: String) {
        val next = _aiPrompts.value.filterNot { it.id == id && !it.isBuiltIn }
        _aiPrompts.value = next
        settings.putString(KEY_AI_PROMPTS, json.encodeToString(next))
    }

    fun addAiCacheEntry(settings: Settings, item: AiCachedStudy) {
        val next = (listOf(item) + _aiCache.value).take(100)
        _aiCache.value = next
        settings.putString(KEY_AI_CACHE, json.encodeToString(next))
    }

    fun resetSection(settings: Settings, section: String) {
        when (section) {
            "workspaces" -> {
                settings.remove(KEY_WORKSPACES)
                _workspaces.value = defaultWorkspaces()
                setActiveWorkspace(settings, "ws_default")
            }
            "studypads" -> {
                settings.remove(KEY_STUDYPAD_ENTRIES)
                settings.remove(KEY_STUDYPAD_CURSORS)
                _studyPadEntries.value = emptyList()
                _studyPadCursors.value = emptyMap()
            }
            "generic_bookmarks" -> {
                settings.remove(KEY_GENERIC_BOOKMARKS)
                _genericBookmarks.value = emptyList()
            }
            "my_documents" -> {
                settings.remove(KEY_USER_DOCUMENTS)
                _userDocuments.value = emptyList()
            }
            "ai_cache" -> {
                settings.remove(KEY_AI_CACHE)
                _aiCache.value = emptyList()
            }
        }
    }

    private fun defaultWorkspaces(): List<WorkspaceEntity> = listOf(
        WorkspaceEntity(
            id = "ws_default",
            name = "Main Study",
            orderNumber = 0,
            workspaceColorArgb = 0xFF4F46E5,
            windows = listOf(
                WindowPaneEntity(id = "win_main_1", docType = WindowDocType.BIBLE, moduleKey = "KJV", bookId = 1, chapter = 1, syncGroup = 1),
                WindowPaneEntity(id = "win_main_2", docType = WindowDocType.COMMENTARY, moduleKey = "MHCC", bookId = 1, chapter = 1, syncGroup = 1),
            ),
        ),
        WorkspaceEntity(
            id = "ws_devotional",
            name = "Devotional Reading",
            orderNumber = 1,
            workspaceColorArgb = 0xFF0F766E,
            windows = listOf(
                WindowPaneEntity(id = "win_dev_1", docType = WindowDocType.BIBLE, moduleKey = "KJV", bookId = 19, chapter = 23, syncGroup = 1),
                WindowPaneEntity(id = "win_dev_2", docType = WindowDocType.MY_NOTES, moduleKey = "KJV", bookId = 19, chapter = 23, syncGroup = 1),
            ),
        ),
    )

    fun builtInAiPrompts(): List<AiPromptTemplate> = listOf(
        AiPromptTemplate(
            id = "ai_context",
            name = "Historical & Literary Context",
            systemPrompt = "You are a careful, balanced biblical scholar. Cite Scripture references clearly.",
            userTemplate = "Explain the historical, literary, and theological context of {{reference}} ({{module}}):\n\n{{text}}",
            isBuiltIn = true,
        ),
        AiPromptTemplate(
            id = "ai_word_study",
            name = "Original Language Word Study",
            systemPrompt = "You are a biblical Hebrew and Koine Greek scholar.",
            userTemplate = "Analyze the key Hebrew or Greek words, nuances, and usage across Scripture in {{reference}}:\n\n{{text}}",
            isBuiltIn = true,
        ),
        AiPromptTemplate(
            id = "ai_crossrefs",
            name = "Cross-References & Biblical Theology",
            systemPrompt = "You are a biblical theology researcher.",
            userTemplate = "List the most insightful Old and New Testament cross-references that illuminate {{reference}} and explain their connection:\n\n{{text}}",
            isBuiltIn = true,
        ),
        AiPromptTemplate(
            id = "ai_sermon",
            name = "Expository Sermon / Teaching Outline",
            systemPrompt = "You are a pastoral Bible teacher.",
            userTemplate = "Create a clear 3-point expository teaching outline with practical applications based on {{reference}}:\n\n{{text}}",
            isBuiltIn = true,
        ),
        AiPromptTemplate(
            id = "ai_devotional",
            name = "Personal Devotional & Prayer",
            systemPrompt = "You are a warm devotional writer.",
            userTemplate = "Write a concise devotional reflection, 2 reflection questions, and a short prayer grounded in {{reference}}:\n\n{{text}}",
            isBuiltIn = true,
        ),
    )
}
