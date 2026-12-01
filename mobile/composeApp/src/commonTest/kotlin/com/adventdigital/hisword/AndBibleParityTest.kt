package com.adventdigital.hisword

import com.adventdigital.hisword.data.andbible.BOOKMARK_CUSTOM_ICONS
import com.adventdigital.hisword.data.andbible.ReadingPlanCatalog
import com.adventdigital.hisword.domain.model.Label
import com.adventdigital.hisword.domain.model.Marker
import com.adventdigital.hisword.domain.repository.MarkerRepository
import com.adventdigital.hisword.domain.usecase.BookmarkCsvService
import com.adventdigital.hisword.ui.screens.study.MemorizationScreen
import com.adventdigital.hisword.ui.screens.versions.ModuleCatalogScreen
import com.adventdigital.hisword.ui.screens.versions.SwordRepoSourceRegistry
import com.adventdigital.hisword.ui.theme.ReaderPreferences
import com.adventdigital.hisword.ui.theme.StrongsDisplayMode
import com.adventdigital.hisword.util.Ari
import com.adventdigital.hisword.util.CalculatorEvaluator
import com.adventdigital.hisword.util.DeepLink
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AndBibleParityTest {

    @Test
    fun calculatorEvaluatorEvaluatesArithmeticAndGuardsStealthPin() {
        assertEquals("42", CalculatorEvaluator.evaluate("6×7"))
        assertEquals("14", CalculatorEvaluator.evaluate("(2+5)*2"))
        assertEquals("2.5", CalculatorEvaluator.evaluate("5÷2"))
        assertEquals("Error", CalculatorEvaluator.evaluate("9/0"))

        // Bare numeric PIN matches (with leading zero normalization)
        assertTrue(CalculatorEvaluator.isPinMatch("1234", "1234"))
        assertTrue(CalculatorEvaluator.isPinMatch("01234", "1234"))
        // Operator expressions MUST NEVER accidentally unlock!
        assertFalse(CalculatorEvaluator.isPinMatch("1200+34", "1234"))
        assertFalse(CalculatorEvaluator.isPinMatch("1234+0", "1234"))
        assertFalse(CalculatorEvaluator.isPinMatch("9999", "1234"))
    }

    @Test
    fun deepLinkParsesAndBibleStepBibleYouVersionAndStrongsSchemes() {
        val ab = DeepLink.parseTarget("andbible://KJV/John.3.16")
        assertTrue(ab is DeepLink.DeepLinkTarget.Passage)
        assertEquals(43, ab.ref.bookId)
        assertEquals(3, ab.ref.chapter)
        assertEquals(16, ab.ref.verse)
        assertEquals("KJV", ab.ref.versionKey)

        val step = DeepLink.parseTarget("https://stepbible.org/?q=version=ESV|reference=Rom.8.28")
        assertTrue(step is DeepLink.DeepLinkTarget.Passage)
        assertEquals(45, step.ref.bookId)
        assertEquals(8, step.ref.chapter)
        assertEquals(28, step.ref.verse)

        val yv = DeepLink.parseTarget("https://www.bible.com/bible/1/JHN.3.16.KJV")
        assertTrue(yv is DeepLink.DeepLinkTarget.Passage)
        assertEquals(43, yv.ref.bookId)

        val gdef = DeepLink.parseTarget("gdef:00026")
        assertTrue(gdef is DeepLink.DeepLinkTarget.WordStudy)
        assertEquals("G26", gdef.strongsNumber)

        val hdef = DeepLink.parseTarget("hdef:01254")
        assertTrue(hdef is DeepLink.DeepLinkTarget.WordStudy)
        assertEquals("H1254", hdef.strongsNumber)
    }

    @Test
    fun tenRepositoriesRelevantLanguageSorterAndVersionCompareWork() {
        assertEquals(10, SwordRepoSourceRegistry.builtInSources.size)
        assertEquals(31, BOOKMARK_CUSTOM_ICONS.size)

        val sorted = ModuleCatalogScreen.sortLanguagesByRelevance(
            languages = listOf("zh", "sw", "fr", "en", "es"),
            activeLocale = "sw",
            installedLanguages = setOf("fr"),
        )
        assertEquals("sw", sorted[0])
        assertEquals("fr", sorted[1])
        assertEquals("en", sorted[2])

        assertTrue(ModuleCatalogScreen.compareVersions("2.10", "2.9") > 0)
        assertEquals(0, ModuleCatalogScreen.compareVersions("1.4.0", "1.4"))
        assertTrue(ModuleCatalogScreen.compareVersions("1.1", "1.2") < 0)
    }

    @Test
    fun readingPlanCatalogHas7ClassicPlansAndParsesPropertiesFormat() {
        assertEquals(7, ReadingPlanCatalog.SEVEN_CLASSIC_PLANS.size)
        val mcheyneDays = ReadingPlanCatalog.buildDaysForClassicPlan(-10L)
        assertEquals(365, mcheyneDays.size)

        val rawProps = """
            # Custom Plan
            Name=Gospels Fast Track
            Description=Read the 4 Gospels quickly
            Versification=KJV
            Jan-1=Matt 1-4
            Jan-2=Matt 5-7
        """.trimIndent()
        val parsed = ReadingPlanCatalog.parsePropertiesPlan(rawProps)
        assertEquals("Gospels Fast Track", parsed.title)
        assertTrue(parsed.isDateBased)
        assertEquals(2, parsed.days.size)
    }

    @Test
    fun memorizationBlurLevelsScrambleTilesAndTypeAccuracyWork() {
        val words = listOf("The", "LORD", "is", "my", "shepherd", "I", "shall", "not", "want")
        val blur5 = MemorizationScreen.computeBlurredWordIndices(words.size, 5)
        assertEquals(words.size, blur5.size)

        val tiles = MemorizationScreen.buildScrambleTileCounts(listOf("love", "is", "love"), placedCount = 0)
        assertEquals(listOf("is" to 1, "love" to 2), tiles)

        val accuracy = MemorizationScreen.computeTypeRecallAccuracy(words, "The Lord is my shepherd I shall not want")
        assertEquals(100, accuracy)
    }

    @Test
    fun eInkMonochromeModeOverridesReaderColorsCleanly() {
        val eInk = ReaderPreferences(
            eInkMonochromeMode = true,
            strongsDisplayMode = StrongsDisplayMode.INLINE_DOTTED,
            globalFontScalePercent = 250,
        )
        assertEquals(androidx.compose.ui.graphics.Color.White, eInk.effectiveBgColor)
        assertEquals(androidx.compose.ui.graphics.Color.Black, eInk.effectiveTextColor)
        assertEquals(StrongsDisplayMode.INLINE_DOTTED, eInk.strongsDisplayMode)
    }

    @Test
    fun bookmarkCsvServiceExportsAndImports18ColumnsWithAutoLabels() = runTest {
        val repo1 = SimpleMarkerRepo()
        val lbl = repo1.createLabel(Label(title = "Faith"))
        val m = repo1.createMarker(
            Marker(gid = "m-1", ari = Ari.encode(43, 3, 16), kind = Marker.KIND_BOOKMARK, caption = "God so loved"),
        )
        repo1.attachLabel(m.id, lbl.id)

        val csv = BookmarkCsvService.exportCsv(repo1)
        assertTrue(csv.startsWith("osisRef;bibleRef;document;"))
        assertTrue(csv.contains("John.3.16"))
        assertTrue(csv.contains("Faith"))

        val repo2 = SimpleMarkerRepo()
        val report = BookmarkCsvService.importCsv(repo2, csv)
        assertEquals(1, report.created)
        assertEquals(1, report.labelsCreated)
        assertEquals(0, report.errors)
        assertEquals(1, repo2.getAllMarkersSnapshot().size)
    }

    private class SimpleMarkerRepo : MarkerRepository {
        private var mSeq = 1L
        private var lSeq = 1L
        private val markers = MutableStateFlow<List<Marker>>(emptyList())
        private val labels = MutableStateFlow<List<Label>>(emptyList())
        private val links = MutableStateFlow<Map<Long, Set<Long>>>(emptyMap())

        override fun getMarkers(kind: Int?): Flow<List<Marker>> = markers
        override fun getMarkersByAri(ari: Int): Flow<List<Marker>> = markers.map { it.filter { m -> m.ari == ari } }
        override fun getMarkersByAriRange(startAri: Int, endAri: Int): Flow<List<Marker>> = markers
        override fun getMarkersForLabel(labelId: Long): Flow<List<Marker>> = markers
        override fun searchMarkers(query: String): Flow<List<Marker>> = markers
        override suspend fun getMarker(id: Long): Marker? = markers.value.find { it.id == id }
        override suspend fun createMarker(marker: Marker): Marker {
            val c = marker.copy(id = mSeq++)
            markers.value = markers.value + c
            return c
        }
        override suspend fun updateMarker(marker: Marker): Marker = marker
        override suspend fun deleteMarker(id: Long) { markers.value = markers.value.filterNot { it.id == id } }
        override suspend fun deleteMarkers(ids: List<Long>) { markers.value = markers.value.filterNot { it.id in ids } }
        override suspend fun getAllMarkersSnapshot(): List<Marker> = markers.value
        override fun getLabels(): Flow<List<Label>> = labels
        override suspend fun createLabel(label: Label): Label {
            val c = label.copy(id = lSeq++)
            labels.value = labels.value + c
            return c
        }
        override suspend fun updateLabel(label: Label): Label = label
        override suspend fun deleteLabel(id: Long) { labels.value = labels.value.filterNot { it.id == id } }
        override suspend fun attachLabel(markerId: Long, labelId: Long) {
            val m = links.value.toMutableMap()
            m[markerId] = m[markerId].orEmpty() + labelId
            links.value = m
        }
        override suspend fun detachLabel(markerId: Long, labelId: Long) = Unit
        override suspend fun attachLabelBulk(markerIds: List<Long>, labelId: Long) = Unit
        override fun getLabelsForMarker(markerId: Long): Flow<List<Label>> =
            links.map { map -> labels.value.filter { it.id in map[markerId].orEmpty() } }
    }
}
