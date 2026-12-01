package com.adventdigital.hisword

import com.adventdigital.hisword.data.sync.SyncEventLog
import com.adventdigital.hisword.data.sync.SyncLogLevel
import com.adventdigital.hisword.domain.model.Label
import com.adventdigital.hisword.domain.model.Marker
import com.adventdigital.hisword.domain.repository.MarkerRepository
import com.adventdigital.hisword.domain.usecase.BackupConflictStrategy
import com.adventdigital.hisword.domain.usecase.MarkerExportService
import com.adventdigital.hisword.domain.usecase.SearchEngine
import com.adventdigital.hisword.ui.theme.ReaderPreferences
import com.adventdigital.hisword.ui.theme.VolumeNavMode
import com.adventdigital.hisword.util.Ari
import com.adventdigital.hisword.util.PassageReferenceParser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AndroidBibleParityTest {

    @Test
    fun passageReferenceParserHandlesDirectFuzzySingleChapterAndRanges() {
        val jn316 = PassageReferenceParser.parse("Jn 3:16")
        assertNotNull(jn316)
        assertEquals(43, jn316.bookId)
        assertEquals(3, jn316.chapter)
        assertEquals(16, jn316.verseStart)
        assertEquals(Ari.encode(43, 3, 16), jn316.startAri)

        val corRange = PassageReferenceParser.parse("1co 13:4-7")
        assertNotNull(corRange)
        assertEquals(46, corRange.bookId)
        assertEquals(13, corRange.chapter)
        assertEquals(4, corRange.verseStart)
        assertEquals(7, corRange.verseEnd)
        assertEquals("I Corinthians 13:4-7", corRange.displayText)

        // Single-chapter book shortcut ("Jude 9" -> Jude 1:9)
        val jude9 = PassageReferenceParser.parse("Jude 9")
        assertNotNull(jude9)
        assertEquals(65, jude9.bookId)
        assertEquals(1, jude9.chapter)
        assertEquals(9, jude9.verseStart)

        // Relative to current book ("3:16" while in John=43)
        val relative = PassageReferenceParser.parse("3:16", currentBookId = 43)
        assertNotNull(relative)
        assertEquals(43, relative.bookId)
        assertEquals(3, relative.chapter)
        assertEquals(16, relative.verseStart)

        // Fuzzy typo tolerance ("Revalation 21:4")
        val fuzzy = PassageReferenceParser.parse("Revalation 21:4")
        assertNotNull(fuzzy)
        assertEquals(66, fuzzy.bookId)
        assertEquals(21, fuzzy.chapter)
        assertEquals(4, fuzzy.verseStart)

        // Inline 66-book extraction
        val inline = PassageReferenceParser.extractInlineReferences(
            "Compare Genesis 1:1 with John 1:1-3 and 1 Corinthians 13:4 in your study.",
        )
        assertEquals(3, inline.size)
        assertEquals(1, inline[0].ref.bookId)
        assertEquals(43, inline[1].ref.bookId)
        assertEquals(3, inline[1].ref.verseEnd)
        assertEquals(46, inline[2].ref.bookId)
    }

    @Test
    fun searchEngineSupportsWholeWordVsSubstringAndBooleanQueries() {
        val parsedKing = SearchEngine.parse("king")
        assertTrue(SearchEngine.matches("The kingdom of heaven is at hand.", parsedKing, wholeWord = false))
        assertFalse(SearchEngine.matches("The kingdom of heaven is at hand.", parsedKing, wholeWord = true))
        assertTrue(SearchEngine.matches("The king sat upon his throne.", parsedKing, wholeWord = true))

        val parsedBool = SearchEngine.parse("grace AND truth -law")
        assertTrue(SearchEngine.matches("Full of grace and truth.", parsedBool, wholeWord = true))
        assertFalse(SearchEngine.matches("The law was given, but grace and truth came.", parsedBool, wholeWord = true))
    }

    @Test
    fun syncEventLogCapsAt500EntriesAndClears() {
        SyncEventLog.clear()
        assertTrue(SyncEventLog.entries.value.isEmpty())

        for (i in 1..520) {
            SyncEventLog.record(SyncLogLevel.INFO, "Sync", "Event #$i")
        }
        assertEquals(500, SyncEventLog.entries.value.size)
        assertEquals("Event #520", SyncEventLog.entries.value.first().message)

        SyncEventLog.clear()
        assertTrue(SyncEventLog.entries.value.isEmpty())
    }

    @Test
    fun readerPreferencesSupportsNightQuickModeAndAndroidBibleDefaults() {
        val day = ReaderPreferences(
            isNightQuickMode = false,
            boldText = true,
            showVerseNumbers = false,
            bottomToolbar = true,
            volumeButtonNavigation = VolumeNavMode.CHAPTER,
            alphabeticBookSort = true,
            copyWithVersionName = true,
            autoDictionaryAnalyze = true,
            tapToEditNote = true,
        )
        val night = day.copy(isNightQuickMode = true)
        assertTrue(day.effectiveBgColor != night.effectiveBgColor)
        assertEquals(VolumeNavMode.CHAPTER, day.volumeButtonNavigation)
        assertTrue(day.boldText)
        assertFalse(day.showVerseNumbers)
        assertTrue(day.bottomToolbar)
    }

    @Test
    fun markerExportServiceExportsV2BundlePreviewsAndDeduplicatesByGid() = runTest {
        val repo = InMemoryMarkerRepository()
        val label = repo.createLabel(Label(gid = "lbl-grace", title = "Grace", backgroundColor = 0xFF4CAF50.toInt()))
        val m1 = repo.createMarker(
            Marker(gid = "gid-1", ari = Ari.encode(43, 3, 16), kind = Marker.KIND_BOOKMARK, caption = "John 3:16"),
        )
        repo.attachLabel(m1.id, label.id)

        val service = MarkerExportService(repo)
        val backupJson = service.exportFullBackupJson()

        // Dry-run preview detects 1 duplicate when importing back into same repo
        val preview = service.previewBackupJson(backupJson)
        assertEquals(2, preview.formatVersion)
        assertEquals(1, preview.markerCount)
        assertEquals(1, preview.labelCount)
        assertEquals(1, preview.duplicateMarkerCount)

        // SKIP_EXISTING should not duplicate existing marker
        val skipSummary = service.importFullBackupJson(backupJson, BackupConflictStrategy.SKIP_EXISTING)
        assertEquals(0, skipSummary.importedMarkers)
        assertEquals(1, skipSummary.skippedMarkers)
        assertEquals(1, repo.getAllMarkersSnapshot().size)

        // MERGE updates in place without duplicating
        val mergeSummary = service.importFullBackupJson(backupJson, BackupConflictStrategy.MERGE)
        assertEquals(0, mergeSummary.importedMarkers)
        assertEquals(1, mergeSummary.updatedMarkers)
        assertEquals(1, repo.getAllMarkersSnapshot().size)

        // Legacy v1 array import into a fresh repository
        val freshRepo = InMemoryMarkerRepository()
        val freshService = MarkerExportService(freshRepo)
        val v1Json = service.exportAsJson()
        val v1Preview = freshService.previewBackupJson(v1Json)
        assertEquals(1, v1Preview.formatVersion)
        assertEquals(1, v1Preview.markerCount)
        assertEquals(0, v1Preview.duplicateMarkerCount)
        val imported = freshService.importFromJson(v1Json)
        assertEquals(1, imported)
    }

    private class InMemoryMarkerRepository : MarkerRepository {
        private var nextMarkerId = 1L
        private var nextLabelId = 1L
        private val markers = MutableStateFlow<List<Marker>>(emptyList())
        private val labels = MutableStateFlow<List<Label>>(emptyList())
        private val markerLabels = MutableStateFlow<Map<Long, Set<Long>>>(emptyMap())

        override fun getMarkers(kind: Int?): Flow<List<Marker>> =
            markers.map { list -> if (kind == null) list else list.filter { it.kind == kind } }

        override fun getMarkersByAri(ari: Int): Flow<List<Marker>> =
            markers.map { list -> list.filter { it.ari == ari } }

        override fun getMarkersByAriRange(startAri: Int, endAri: Int): Flow<List<Marker>> =
            markers.map { list -> list.filter { it.ari in startAri..endAri } }

        override fun getMarkersForLabel(labelId: Long): Flow<List<Marker>> =
            markers.map { list -> list.filter { labelId in (markerLabels.value[it.id].orEmpty()) } }

        override fun searchMarkers(query: String): Flow<List<Marker>> =
            markers.map { list -> list.filter { it.caption.contains(query, ignoreCase = true) } }

        override suspend fun getMarker(id: Long): Marker? = markers.value.find { it.id == id }

        override suspend fun createMarker(marker: Marker): Marker {
            val created = marker.copy(id = nextMarkerId++)
            markers.value = markers.value + created
            return created
        }

        override suspend fun updateMarker(marker: Marker): Marker {
            markers.value = markers.value.map { if (it.id == marker.id) marker else it }
            return marker
        }

        override suspend fun deleteMarker(id: Long) {
            markers.value = markers.value.filterNot { it.id == id }
        }

        override suspend fun deleteMarkers(ids: List<Long>) {
            val idSet = ids.toSet()
            markers.value = markers.value.filterNot { it.id in idSet }
        }

        override suspend fun getAllMarkersSnapshot(): List<Marker> = markers.value

        override fun getLabels(): Flow<List<Label>> = labels

        override suspend fun createLabel(label: Label): Label {
            val created = label.copy(id = nextLabelId++)
            labels.value = labels.value + created
            return created
        }

        override suspend fun updateLabel(label: Label): Label {
            labels.value = labels.value.map { if (it.id == label.id) label else it }
            return label
        }

        override suspend fun deleteLabel(id: Long) {
            labels.value = labels.value.filterNot { it.id == id }
        }

        override suspend fun attachLabel(markerId: Long, labelId: Long) {
            val current = markerLabels.value.toMutableMap()
            current[markerId] = current[markerId].orEmpty() + labelId
            markerLabels.value = current
        }

        override suspend fun detachLabel(markerId: Long, labelId: Long) {
            val current = markerLabels.value.toMutableMap()
            current[markerId] = current[markerId].orEmpty() - labelId
            markerLabels.value = current
        }

        override suspend fun attachLabelBulk(markerIds: List<Long>, labelId: Long) {
            markerIds.forEach { attachLabel(it, labelId) }
        }

        override fun getLabelsForMarker(markerId: Long): Flow<List<Label>> =
            markerLabels.map { map ->
                val ids = map[markerId].orEmpty()
                labels.value.filter { it.id in ids }
            }
    }
}
