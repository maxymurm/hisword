package com.adventdigital.hisword.data.ezra

import com.russhwolf.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

/**
 * Ezra Bible App Parity Data Models & Persistent Store (`EZ.9`–`EZ.14`):
 * - Direct Verse Tagging (`VerseTagEntity`) decoupled from Bookmarks/Highlights
 * - Many-to-Many Tag Groups (`TagGroupEntity`)
 * - Tag Introduction & Conclusion Markdown Notes (`TagNoteEntity`)
 * - Switchable Named Note Files / Notebooks (`NoteFileEntity`) + Book-Level Notes (`0:0`)
 * - Book Tag Statistics with Ezra top-4 >=2% high-frequency clustering
 * - 2D Tag x Bible Book Distribution Matrix (5-step heatmap) + Multi-Tag OR/AND Verse Lists
 */

@Serializable
data class VerseTagEntity(
    val id: String,
    val tagId: String,
    val tagName: String,
    val tagColorHex: String = "#6366f1",
    val bookId: Int,
    val chapter: Int,
    val verse: Int,
    val createdAt: Long = 0L,
)

@Serializable
data class TagGroupEntity(
    val id: String,
    val title: String,
    val tagIds: List<String> = emptyList(),
    val sortOrder: Int = 0,
)

@Serializable
data class TagNoteEntity(
    val tagId: String,
    val introduction: String = "",
    val conclusion: String = "",
    val updatedAt: Long = 0L,
)

@Serializable
data class NoteFileEntity(
    val id: String,
    val title: String,
    val linkedTagId: String? = null,
    val createdAt: Long = 0L,
)

@Serializable
data class BookLevelNoteEntity(
    val bookId: Int,
    val noteFileId: String? = null,
    val content: String = "",
    val updatedAt: Long = 0L,
)

@Serializable
data class RecentPassageEntry(
    val bookId: Int,
    val chapter: Int,
    val label: String,
    val timestamp: Long = 0L,
)

@Serializable
data class EzraStateSnapshot(
    val verseTags: List<VerseTagEntity> = emptyList(),
    val tagGroups: List<TagGroupEntity> = emptyList(),
    val tagNotes: List<TagNoteEntity> = emptyList(),
    val noteFiles: List<NoteFileEntity> = emptyList(),
    val bookNotes: List<BookLevelNoteEntity> = emptyList(),
    val activeNoteFileId: String? = null,
    val activeTagGroupId: String? = null,
    val lastAssignedTagId: String? = null,
    val lastAssignedTagName: String? = null,
    val tagLastUsedAt: Map<String, Long> = emptyMap(),
    val collapsedCommentaries: Set<String> = emptySet(),
    val hiddenCommentaries: Set<String> = emptySet(),
    val selectedDictionaryKey: String? = null,
    val recentPassages: List<RecentPassageEntry> = emptyList(),
)

data class BookTagStatRow(
    val tagId: String,
    val tagName: String,
    val colorHex: String,
    val count: Int,
    val percentage: Int,
    val isHighFrequency: Boolean,
)

data class BookTagStatsResult(
    val bookId: Int,
    val overallTagCount: Int,
    val taggedChapters: List<Int>,
    val highFrequencyTagIds: Set<String>,
    val mostFrequent: List<BookTagStatRow>,
    val lessFrequent: List<BookTagStatRow>,
)

data class TagMatrixCell(
    val bookId: Int,
    val count: Int,
    val intensity: Int, // 0..5
)

data class TagMatrixRow(
    val tagId: String,
    val tagName: String,
    val total: Int,
    val cells: List<TagMatrixCell>,
)

data class TagDistributionMatrixResult(
    val bookIds: List<Int>,
    val maxValue: Int,
    val rows: List<TagMatrixRow>,
)

class EzraStore(private val settings: Settings) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val storageKey = "hisword_ezra_store_v1"

    private val _state = MutableStateFlow(load())
    val state: StateFlow<EzraStateSnapshot> = _state.asStateFlow()

    private fun load(): EzraStateSnapshot {
        val raw = settings.getStringOrNull(storageKey) ?: return EzraStateSnapshot()
        return runCatching { json.decodeFromString<EzraStateSnapshot>(raw) }
            .getOrDefault(EzraStateSnapshot())
    }

    private fun commit(transform: (EzraStateSnapshot) -> EzraStateSnapshot) {
        val updated = transform(_state.value)
        _state.value = updated
        runCatching { settings.putString(storageKey, json.encodeToString(updated)) }
    }

    fun exportSnapshot(): EzraStateSnapshot = _state.value

    fun restoreSnapshot(snapshot: EzraStateSnapshot, overwrite: Boolean = false) {
        commit { current ->
            if (overwrite) snapshot
            else current.copy(
                verseTags = (current.verseTags + snapshot.verseTags).distinctBy { "${it.tagId}:${it.bookId}:${it.chapter}:${it.verse}" },
                tagGroups = (current.tagGroups + snapshot.tagGroups).distinctBy { it.id },
                tagNotes = (current.tagNotes + snapshot.tagNotes).distinctBy { it.tagId },
                noteFiles = (current.noteFiles + snapshot.noteFiles).distinctBy { it.id },
                bookNotes = (current.bookNotes + snapshot.bookNotes).distinctBy { "${it.bookId}:${it.noteFileId}" },
            )
        }
    }

    // ── Direct Verse Tagging ───────────────────────────────────────

    fun assignTagToVerses(
        tagId: String,
        tagName: String,
        bookId: Int,
        chapter: Int,
        verses: List<Int>,
        colorHex: String = "#6366f1",
        timestamp: Long = currentTimeMs(),
    ) {
        commit { s ->
            val existingKeys = s.verseTags.map { "${it.tagId}:${it.bookId}:${it.chapter}:${it.verse}" }.toSet()
            val added = verses.distinct().mapNotNull { v ->
                val key = "$tagId:$bookId:$chapter:$v"
                if (key in existingKeys) null
                else VerseTagEntity(
                    id = "vt_${tagId}_${bookId}_${chapter}_$v",
                    tagId = tagId,
                    tagName = tagName,
                    tagColorHex = colorHex,
                    bookId = bookId,
                    chapter = chapter,
                    verse = v,
                    createdAt = timestamp,
                )
            }
            s.copy(
                verseTags = s.verseTags + added,
                lastAssignedTagId = tagId,
                lastAssignedTagName = tagName,
                tagLastUsedAt = s.tagLastUsedAt + (tagId to timestamp),
            )
        }
    }

    fun removeTagFromVerses(tagId: String, bookId: Int, chapter: Int, verses: List<Int>) {
        val vSet = verses.toSet()
        commit { s ->
            s.copy(
                verseTags = s.verseTags.filterNot {
                    it.tagId == tagId && it.bookId == bookId && it.chapter == chapter && it.verse in vSet
                }
            )
        }
    }

    fun getTagsForVerse(bookId: Int, chapter: Int, verse: Int, tagGroupId: String? = null): List<VerseTagEntity> {
        val s = _state.value
        val allowed = allowedTagIdsForGroup(s, tagGroupId)
        return s.verseTags.filter {
            it.bookId == bookId && it.chapter == chapter && it.verse == verse &&
                (allowed == null || it.tagId in allowed)
        }
    }

    fun getTaggedChaptersForBook(bookId: Int, tagGroupId: String? = null): Set<Int> {
        val s = _state.value
        val allowed = allowedTagIdsForGroup(s, tagGroupId)
        return s.verseTags
            .filter { it.bookId == bookId && (allowed == null || it.tagId in allowed) }
            .map { it.chapter }
            .toSet()
    }

    // ── Tag Groups ─────────────────────────────────────────────────

    fun createTagGroup(title: String, tagIds: List<String> = emptyList()): TagGroupEntity {
        val clean = title.trim()
        val existing = _state.value.tagGroups.find { it.title.equals(clean, ignoreCase = true) }
        if (existing != null) return existing
        val group = TagGroupEntity(
            id = "tg_${_state.value.tagGroups.size + 1}_${clean.hashCode().toUInt()}",
            title = clean,
            tagIds = tagIds.distinct(),
            sortOrder = _state.value.tagGroups.size,
        )
        commit { it.copy(tagGroups = it.tagGroups + group) }
        return group
    }

    fun renameTagGroup(groupId: String, newTitle: String) {
        commit { s ->
            s.copy(tagGroups = s.tagGroups.map { if (it.id == groupId) it.copy(title = newTitle.trim()) else it })
        }
    }

    fun deleteTagGroup(groupId: String) {
        commit { s ->
            s.copy(
                tagGroups = s.tagGroups.filterNot { it.id == groupId },
                activeTagGroupId = if (s.activeTagGroupId == groupId) null else s.activeTagGroupId,
            )
        }
    }

    fun addTagsToGroup(groupId: String, tagIds: List<String>) {
        commit { s ->
            s.copy(tagGroups = s.tagGroups.map { g ->
                if (g.id == groupId) g.copy(tagIds = (g.tagIds + tagIds).distinct()) else g
            })
        }
    }

    fun removeTagFromGroup(groupId: String, tagId: String) {
        commit { s ->
            s.copy(tagGroups = s.tagGroups.map { g ->
                if (g.id == groupId) g.copy(tagIds = g.tagIds.filterNot { it == tagId }) else g
            })
        }
    }

    fun setActiveTagGroup(groupId: String?) {
        commit { it.copy(activeTagGroupId = groupId) }
    }

    // ── Tag Introduction & Conclusion Notes ────────────────────────

    fun upsertTagNote(tagId: String, introduction: String, conclusion: String, timestamp: Long = currentTimeMs()) {
        val cleanIntro = introduction.trim()
        val cleanConc = conclusion.trim()
        commit { s ->
            val others = s.tagNotes.filterNot { it.tagId == tagId }
            if (cleanIntro.isEmpty() && cleanConc.isEmpty()) {
                s.copy(tagNotes = others)
            } else {
                s.copy(tagNotes = others + TagNoteEntity(tagId, cleanIntro, cleanConc, timestamp))
            }
        }
    }

    fun getTagNote(tagId: String): TagNoteEntity? = _state.value.tagNotes.find { it.tagId == tagId }

    // ── Note Files (Switchable Notebooks) & Book-Level Notes (0:0) ─

    fun createNoteFile(title: String, linkedTagId: String? = null, timestamp: Long = currentTimeMs()): NoteFileEntity {
        val clean = title.trim()
        val file = NoteFileEntity(
            id = "nf_${_state.value.noteFiles.size + 1}_${clean.hashCode().toUInt()}",
            title = clean,
            linkedTagId = linkedTagId,
            createdAt = timestamp,
        )
        commit { it.copy(noteFiles = it.noteFiles + file) }
        return file
    }

    fun renameNoteFile(fileId: String, newTitle: String) {
        commit { s ->
            s.copy(noteFiles = s.noteFiles.map { if (it.id == fileId) it.copy(title = newTitle.trim()) else it })
        }
    }

    fun deleteNoteFile(fileId: String) {
        commit { s ->
            s.copy(
                noteFiles = s.noteFiles.filterNot { it.id == fileId },
                bookNotes = s.bookNotes.filterNot { it.noteFileId == fileId },
                activeNoteFileId = if (s.activeNoteFileId == fileId) null else s.activeNoteFileId,
            )
        }
    }

    fun setActiveNoteFile(fileId: String?) {
        commit { it.copy(activeNoteFileId = fileId) }
    }

    fun upsertBookNote(bookId: Int, content: String, noteFileId: String? = _state.value.activeNoteFileId, timestamp: Long = currentTimeMs()) {
        val clean = content.trim()
        commit { s ->
            val others = s.bookNotes.filterNot { it.bookId == bookId && it.noteFileId == noteFileId }
            if (clean.isEmpty()) s.copy(bookNotes = others)
            else s.copy(bookNotes = others + BookLevelNoteEntity(bookId, noteFileId, clean, timestamp))
        }
    }

    fun getBookNote(bookId: Int, noteFileId: String? = _state.value.activeNoteFileId): String =
        _state.value.bookNotes.find { it.bookId == bookId && it.noteFileId == noteFileId }?.content.orEmpty()

    // ── Commentary Collapse/Visibility & Dictionary & Recents ──────

    fun toggleCommentaryCollapsed(moduleKey: String) {
        commit { s ->
            val next = if (moduleKey in s.collapsedCommentaries) s.collapsedCommentaries - moduleKey
            else s.collapsedCommentaries + moduleKey
            s.copy(collapsedCommentaries = next)
        }
    }

    fun toggleCommentaryHidden(moduleKey: String) {
        commit { s ->
            val next = if (moduleKey in s.hiddenCommentaries) s.hiddenCommentaries - moduleKey
            else s.hiddenCommentaries + moduleKey
            s.copy(hiddenCommentaries = next)
        }
    }

    fun setSelectedDictionary(moduleKey: String?) {
        commit { it.copy(selectedDictionaryKey = moduleKey) }
    }

    fun recordRecentPassage(bookId: Int, chapter: Int, label: String, timestamp: Long = currentTimeMs()) {
        commit { s ->
            val filtered = s.recentPassages.filterNot { it.bookId == bookId }
            s.copy(
                recentPassages = (listOf(RecentPassageEntry(bookId, chapter, label, timestamp)) + filtered).take(10)
            )
        }
    }

    // ── Ezra Analytics: Book Tag Statistics, 2D Matrix & Multi-Tag Lists ─

    fun computeBookTagStatistics(bookId: Int, tagGroupId: String? = _state.value.activeTagGroupId): BookTagStatsResult {
        val s = _state.value
        val allowed = allowedTagIdsForGroup(s, tagGroupId)
        val rows = s.verseTags.filter { it.bookId == bookId && (allowed == null || it.tagId in allowed) }
        val total = rows.size
        val chapters = rows.map { it.chapter }.distinct().sorted()

        val grouped = rows.groupBy { it.tagId }
            .map { (tid, list) ->
                val sample = list.first()
                val pct = if (total > 0) ((list.size.toDouble() / total) * 100.0).roundToInt() else 0
                BookTagStatRow(tid, sample.tagName, sample.tagColorHex, list.size, pct, false)
            }
            .sortedByDescending { it.count }

        val distinctPcts = grouped.map { it.percentage }.distinct().sortedDescending()
        val maxPct = distinctPcts.firstOrNull() ?: 0
        val minThreshold = if (maxPct <= 2) 1 else 2
        val topClusters = distinctPcts.filter { it >= minThreshold }.take(4).toSet()

        val classified = grouped.map { it.copy(isHighFrequency = it.percentage in topClusters) }
        val most = classified.filter { it.isHighFrequency }
        val less = classified.filterNot { it.isHighFrequency }

        return BookTagStatsResult(
            bookId = bookId,
            overallTagCount = total,
            taggedChapters = chapters,
            highFrequencyTagIds = most.map { it.tagId }.toSet(),
            mostFrequent = most,
            lessFrequent = less,
        )
    }

    fun computeDistributionMatrix(tagIds: Set<String>? = null): TagDistributionMatrixResult {
        val rows = _state.value.verseTags.filter { tagIds == null || tagIds.isEmpty() || it.tagId in tagIds }
        val books = rows.map { it.bookId }.distinct().sorted()
        val byTag = rows.groupBy { it.tagId }
        val maxVal = byTag.values.flatMap { list -> list.groupingBy { it.bookId }.eachCount().values }.maxOrNull() ?: 0

        val matrixRows = byTag.map { (tid, list) ->
            val counts = list.groupingBy { it.bookId }.eachCount()
            val cells = books.map { b ->
                val c = counts[b] ?: 0
                val intensity = if (c == 0 || maxVal == 0) 0 else {
                    val ratio = c.toDouble() / maxVal
                    when {
                        ratio <= 0.2 -> 1
                        ratio <= 0.4 -> 2
                        ratio <= 0.6 -> 3
                        ratio <= 0.8 -> 4
                        else -> 5
                    }
                }
                TagMatrixCell(b, c, intensity)
            }
            TagMatrixRow(tid, list.first().tagName, list.size, cells)
        }.sortedByDescending { it.total }

        return TagDistributionMatrixResult(books, maxVal, matrixRows)
    }

    fun findVersesForTags(tagIds: Set<String>, matchAll: Boolean = false, onlyBookId: Int? = null): List<Triple<Int, Int, Int>> {
        if (tagIds.isEmpty()) return emptyList()
        val matching = _state.value.verseTags.filter {
            it.tagId in tagIds && (onlyBookId == null || it.bookId == onlyBookId)
        }
        val grouped = matching.groupBy { Triple(it.bookId, it.chapter, it.verse) }
        return grouped.entries
            .filter { (_, list) ->
                if (matchAll) list.map { it.tagId }.toSet().size >= tagIds.size else true
            }
            .map { it.key }
            .sortedWith(compareBy({ it.first }, { it.second }, { it.third }))
    }

    private fun allowedTagIdsForGroup(s: EzraStateSnapshot, tagGroupId: String?): Set<String>? {
        if (tagGroupId.isNullOrBlank()) return null
        return s.tagGroups.find { it.id == tagGroupId }?.tagIds?.toSet()
    }

    private fun currentTimeMs(): Long = 1733000000000L + _state.value.verseTags.size.toLong()
}
