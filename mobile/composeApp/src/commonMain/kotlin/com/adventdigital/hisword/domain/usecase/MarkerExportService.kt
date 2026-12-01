package com.adventdigital.hisword.domain.usecase

import com.adventdigital.hisword.data.andbible.AndBibleStore
import com.adventdigital.hisword.data.andbible.GenericBookmark
import com.adventdigital.hisword.data.andbible.LabelStyleConfig
import com.adventdigital.hisword.data.andbible.SpeakBookmarkItem
import com.adventdigital.hisword.data.andbible.StudyPadEntryItem
import com.adventdigital.hisword.data.andbible.UserDocumentItem
import com.adventdigital.hisword.data.andbible.WorkspaceEntity
import com.adventdigital.hisword.data.ezra.EzraStateSnapshot
import com.adventdigital.hisword.data.repository.BookmarkFolderRepository
import com.adventdigital.hisword.data.repository.HistoryRepository
import com.russhwolf.settings.Settings
import com.adventdigital.hisword.domain.model.Label
import com.adventdigital.hisword.domain.model.Marker
import com.adventdigital.hisword.domain.model.ProgressMark
import com.adventdigital.hisword.domain.repository.MarkerRepository
import com.adventdigital.hisword.domain.repository.ProgressRepository
import com.adventdigital.hisword.ui.screens.bible.BibleReaderViewModel
import com.adventdigital.hisword.util.Ari
import kotlinx.coroutines.flow.first
import kotlinx.datetime.Clock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class BackupConflictStrategy(val label: String) {
    SKIP_EXISTING("Skip Existing"),
    MERGE("Merge & Update"),
    OVERWRITE("Overwrite All"),
}

@Serializable
data class BackupFolderRecord(
    val gid: String,
    val name: String,
    val colorHex: String = "#4F46E5",
    val sortOrder: Int = 0,
)

@Serializable
data class BackupHistoryRecord(
    val moduleKey: String,
    val bookId: Int,
    val chapter: Int,
    val verse: Int = 1,
    val visitedAt: String = "",
)

@Serializable
data class HisWordBackupBundle(
    val formatVersion: Int = 3,
    val exportedAt: String = "",
    val markers: List<Marker> = emptyList(),
    val labels: List<Label> = emptyList(),
    val markerLabelLinks: Map<String, List<String>> = emptyMap(),
    val bookmarkFolders: List<BackupFolderRecord> = emptyList(),
    val progressMarks: List<ProgressMark> = emptyList(),
    val readingHistory: List<BackupHistoryRecord> = emptyList(),
    // v3 AndBible Parity Data Sections (AN.14)
    val labelStyles: List<LabelStyleConfig> = emptyList(),
    val genericBookmarks: List<GenericBookmark> = emptyList(),
    val workspaces: List<WorkspaceEntity> = emptyList(),
    val studyPadEntries: List<StudyPadEntryItem> = emptyList(),
    val speakBookmarks: List<SpeakBookmarkItem> = emptyList(),
    val userDocuments: List<UserDocumentItem> = emptyList(),
    // v4 Ezra Parity Data Section (EZ.9: verseTags, tagGroups, tagNotes, noteFiles, bookNotes)
    val ezraSnapshot: EzraStateSnapshot? = null,
)

data class BackupPreview(
    val formatVersion: Int,
    val markerCount: Int,
    val labelCount: Int,
    val folderCount: Int,
    val pinCount: Int,
    val historyCount: Int,
    val duplicateMarkerCount: Int,
)

data class BackupImportSummary(
    val importedMarkers: Int,
    val updatedMarkers: Int,
    val skippedMarkers: Int,
    val importedLabels: Int,
    val importedFolders: Int,
    val importedPins: Int,
    val importedHistory: Int,
) {
    fun toHumanMessage(): String = buildString {
        append("Restored $importedMarkers new")
        if (updatedMarkers > 0) append(", $updatedMarkers updated")
        if (skippedMarkers > 0) append(", $skippedMarkers skipped")
        append(" markers")
        if (importedLabels > 0) append(", $importedLabels labels")
        if (importedFolders > 0) append(", $importedFolders folders")
        if (importedPins > 0) append(", $importedPins pins")
        if (importedHistory > 0) append(", $importedHistory history items")
        append(".")
    }
}

/**
 * Full Local Backup & Export service (PS.5 + AB.12):
 * - Exports & restores complete HisWordBackupBundle (markers, labels + links, folders, pins, history)
 * - Supports legacy v1 `List<Marker>` JSON arrays transparently
 * - Dry-run preview + GID deduplication with Skip / Merge / Overwrite conflict strategies
 */
class MarkerExportService(
    private val markerRepo: MarkerRepository,
    private val progressRepo: ProgressRepository? = null,
    private val historyRepo: HistoryRepository? = null,
    private val folderRepo: BookmarkFolderRepository? = null,
) {

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    /**
     * Export complete study database bundle (v2 JSON).
     */
    suspend fun exportFullBackupJson(): String {
        val markers = markerRepo.getAllMarkersSnapshot()
        val labels = runCatching { markerRepo.getLabels().first() }.getOrDefault(emptyList())
        val labelById = labels.associateBy { it.id }

        val links = mutableMapOf<String, List<String>>()
        for (marker in markers) {
            val key = marker.gid.ifBlank { "ari:${marker.ari}:${marker.kind}" }
            val attached = runCatching { markerRepo.getLabelsForMarker(marker.id).first() }
                .getOrDefault(emptyList())
                .map { lbl -> labelById[lbl.id]?.gid?.ifBlank { lbl.title } ?: lbl.title }
            if (attached.isNotEmpty()) links[key] = attached
        }

        val folders = folderRepo?.getAllFolders().orEmpty().map {
            BackupFolderRecord(
                gid = it.gid,
                name = it.name,
                colorHex = it.colorHex,
                sortOrder = it.sortOrder,
            )
        }
        val pins = runCatching { progressRepo?.getProgressMarks()?.first() }.getOrNull().orEmpty()
        val history = historyRepo?.getRecentHistory(200).orEmpty().map {
            BackupHistoryRecord(
                moduleKey = it.moduleKey,
                bookId = it.bookId,
                chapter = it.chapter,
                verse = it.verse,
                visitedAt = it.visitedAt,
            )
        }

        val bundle = HisWordBackupBundle(
            formatVersion = 3,
            exportedAt = Clock.System.now().toString(),
            markers = markers,
            labels = labels,
            markerLabelLinks = links,
            bookmarkFolders = folders,
            progressMarks = pins,
            readingHistory = history,
            labelStyles = AndBibleStore.labelStyles.value.values.toList(),
            genericBookmarks = AndBibleStore.genericBookmarks.value,
            workspaces = AndBibleStore.workspaces.value,
            studyPadEntries = AndBibleStore.studyPadEntries.value,
            speakBookmarks = AndBibleStore.speakBookmarks.value,
            userDocuments = AndBibleStore.userDocuments.value,
        )
        return json.encodeToString(bundle)
    }

    /**
     * Parse a v2 bundle or legacy v1 marker list without mutating local data.
     */
    suspend fun previewBackupJson(jsonText: String): BackupPreview {
        val bundle = decodeBundleOrLegacy(jsonText)
        val existingGids = markerRepo.getAllMarkersSnapshot()
            .mapNotNull { it.gid.takeIf { g -> g.isNotBlank() } }
            .toSet()
        val dupes = bundle.markers.count { it.gid.isNotBlank() && it.gid in existingGids }
        return BackupPreview(
            formatVersion = bundle.formatVersion,
            markerCount = bundle.markers.size,
            labelCount = bundle.labels.size,
            folderCount = bundle.bookmarkFolders.size,
            pinCount = bundle.progressMarks.size,
            historyCount = bundle.readingHistory.size,
            duplicateMarkerCount = dupes,
        )
    }

    /**
     * Restore a v2 bundle or legacy v1 marker array with GID deduplication and chosen conflict strategy.
     */
    suspend fun importFullBackupJson(
        jsonText: String,
        strategy: BackupConflictStrategy = BackupConflictStrategy.MERGE,
    ): BackupImportSummary {
        val bundle = decodeBundleOrLegacy(jsonText)

        if (strategy == BackupConflictStrategy.OVERWRITE) {
            val allIds = markerRepo.getAllMarkersSnapshot().map { it.id }
            if (allIds.isNotEmpty()) markerRepo.deleteMarkers(allIds)
        }

        val existingMarkers = markerRepo.getAllMarkersSnapshot()
        val existingByGid = existingMarkers
            .filter { it.gid.isNotBlank() }
            .associateBy { it.gid }

        // 1. Labels
        val existingLabels = runCatching { markerRepo.getLabels().first() }.getOrDefault(emptyList())
        val labelIdByKey = mutableMapOf<String, Long>()
        existingLabels.forEach { lbl ->
            if (lbl.gid.isNotBlank()) labelIdByKey[lbl.gid] = lbl.id
            labelIdByKey[lbl.title.lowercase()] = lbl.id
        }
        var importedLabels = 0
        for (label in bundle.labels) {
            val existingId = labelIdByKey[label.gid] ?: labelIdByKey[label.title.lowercase()]
            if (existingId == null) {
                val created = markerRepo.createLabel(label.copy(id = 0))
                if (created.gid.isNotBlank()) labelIdByKey[created.gid] = created.id
                labelIdByKey[created.title.lowercase()] = created.id
                importedLabels++
            }
        }

        // 2. Markers
        var importedMarkers = 0
        var updatedMarkers = 0
        var skippedMarkers = 0
        for (marker in bundle.markers) {
            val existing = marker.gid.takeIf { it.isNotBlank() }?.let { existingByGid[it] }
            val resolvedMarker = when {
                existing == null -> {
                    importedMarkers++
                    markerRepo.createMarker(marker.copy(id = 0))
                }
                strategy == BackupConflictStrategy.SKIP_EXISTING -> {
                    skippedMarkers++
                    existing
                }
                else -> {
                    updatedMarkers++
                    markerRepo.updateMarker(marker.copy(id = existing.id))
                }
            }

            // Re-attach labels
            val linkKey = marker.gid.ifBlank { "ari:${marker.ari}:${marker.kind}" }
            val labelKeys = bundle.markerLabelLinks[linkKey].orEmpty()
            for (lk in labelKeys) {
                val lblId = labelIdByKey[lk] ?: labelIdByKey[lk.lowercase()]
                if (lblId != null) {
                    runCatching { markerRepo.attachLabel(resolvedMarker.id, lblId) }
                }
            }
        }

        // 3. Bookmark folders
        var importedFolders = 0
        if (folderRepo != null && bundle.bookmarkFolders.isNotEmpty()) {
            val existingFolderNames = folderRepo.getAllFolders().map { it.name.lowercase() }.toSet()
            for (folder in bundle.bookmarkFolders) {
                if (folder.name.lowercase() !in existingFolderNames) {
                    folderRepo.createFolder(folder.name, folder.colorHex)
                    importedFolders++
                }
            }
        }

        // 4. Progress marks (pins)
        var importedPins = 0
        if (progressRepo != null && bundle.progressMarks.isNotEmpty()) {
            for (pin in bundle.progressMarks) {
                val existingPin = progressRepo.getProgressMark(pin.preset)
                if (existingPin == null || strategy != BackupConflictStrategy.SKIP_EXISTING) {
                    progressRepo.createOrUpdate(pin.copy(id = existingPin?.id ?: 0))
                    importedPins++
                }
            }
        }

        // 5. Reading history
        var importedHistory = 0
        if (historyRepo != null && bundle.readingHistory.isNotEmpty()) {
            val existingSet = historyRepo.getRecentHistory(500)
                .map { Triple(it.moduleKey, it.bookId, it.chapter) }
                .toSet()
            for (item in bundle.readingHistory.take(100)) {
                if (Triple(item.moduleKey, item.bookId, item.chapter) !in existingSet) {
                    historyRepo.recordVisit(item.moduleKey, item.bookId, item.chapter, item.verse)
                    importedHistory++
                }
            }
        }

        return BackupImportSummary(
            importedMarkers = importedMarkers,
            updatedMarkers = updatedMarkers,
            skippedMarkers = skippedMarkers,
            importedLabels = importedLabels,
            importedFolders = importedFolders,
            importedPins = importedPins,
            importedHistory = importedHistory,
        )
    }

    private fun decodeBundleOrLegacy(jsonText: String): HisWordBackupBundle {
        val trimmed = jsonText.trim()
        return if (trimmed.startsWith("[")) {
            val legacyMarkers = json.decodeFromString<List<Marker>>(trimmed)
            HisWordBackupBundle(formatVersion = 1, markers = legacyMarkers)
        } else {
            json.decodeFromString<HisWordBackupBundle>(trimmed)
        }
    }

    /**
     * Backwards-compatible marker import (supports both v1 arrays and v2 bundles).
     */
    suspend fun importFromJson(jsonText: String): Int {
        val summary = importFullBackupJson(jsonText, BackupConflictStrategy.MERGE)
        return summary.importedMarkers + summary.updatedMarkers
    }

    /**
     * Export all markers (or filtered by kind) as JSON string.
     */
    suspend fun exportAsJson(kind: Int? = null): String {
        val markers = markerRepo.getAllMarkersSnapshot()
            .let { all -> if (kind != null) all.filter { it.kind == kind } else all }
        return json.encodeToString(markers)
    }

    /**
     * Export markers as human-readable plain text.
     */
    suspend fun exportAsPlainText(kind: Int? = null): String {
        val markers = markerRepo.getAllMarkersSnapshot()
            .let { all -> if (kind != null) all.filter { it.kind == kind } else all }
            .sortedBy { it.ari }

        return buildString {
            appendLine("HisWord Markers Export")
            appendLine("=".repeat(40))
            appendLine()

            for (marker in markers) {
                val ref = formatReference(marker.ari)
                val kindLabel = when (marker.kind) {
                    Marker.KIND_BOOKMARK -> "Bookmark"
                    Marker.KIND_NOTE -> "Note"
                    Marker.KIND_HIGHLIGHT -> "Highlight"
                    else -> "Marker"
                }

                append("[$kindLabel] $ref")

                when (marker.kind) {
                    Marker.KIND_NOTE -> {
                        if (marker.caption.isNotBlank()) {
                            appendLine()
                            appendLine("  ${marker.caption}")
                        } else {
                            appendLine()
                        }
                    }
                    Marker.KIND_HIGHLIGHT -> {
                        val colorName = when (marker.color) {
                            1 -> "yellow"
                            2 -> "green"
                            3 -> "blue"
                            4 -> "pink"
                            5 -> "purple"
                            6 -> "orange"
                            7 -> "red"
                            8 -> "teal"
                            else -> "default"
                        }
                        appendLine(" ($colorName)")
                    }
                    else -> appendLine()
                }
            }

            appendLine()
            appendLine("Total: ${markers.size} markers")
        }
    }

    /**
     * Export selected markers (by IDs) as JSON.
     */
    suspend fun exportSelectedAsJson(ids: List<Long>): String {
        val markers = markerRepo.getAllMarkersSnapshot().filter { it.id in ids.toSet() }
        return json.encodeToString(markers)
    }

    private fun formatReference(ari: Int): String {
        val bookId = Ari.decodeBook(ari)
        val chapter = Ari.decodeChapter(ari)
        val verse = Ari.decodeVerse(ari)
        val bookName = BibleReaderViewModel.getBookName(bookId)
        return "$bookName $chapter:$verse"
    }
}
