package com.adventdigital.hisword

import com.adventdigital.hisword.data.xiphos.*
import com.adventdigital.hisword.util.LocalizationUtils
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class XiphosBibleTimeParityTest {

    @Test
    fun xi1_all6PrayerJournalTemplatesGenerated() {
        assertEquals(6, PrayerJournalTemplate.entries.size)
        val daily = PrayerJournalTemplates.generate(PrayerJournalTemplate.DAILY_JOURNAL)
        assertTrue(daily.size > 365)
        val outline = PrayerJournalTemplates.generate(PrayerJournalTemplate.OUTLINED_TOPIC)
        assertTrue(outline.any { it.title.startsWith("I.") } && outline.any { it.title.startsWith("a.") })
    }

    @Test
    fun xi8_bt5_swordBookmarksXmlRoundTripAndRecursiveSort() {
        val doc = SwordBookmarksDocument(
            folders = listOf(
                XmlBookmarkFolder(
                    caption = "Zeta",
                    bookmarks = listOf(
                        XmlBookmarkItem("Rom.8.28", "KJV", "Promise"),
                        XmlBookmarkItem("Gen.1.1", "KJV", "Creation"),
                    ),
                ),
                XmlBookmarkFolder(
                    caption = "Alpha",
                    bookmarks = listOf(XmlBookmarkItem("John.3.16", "KJV", "Love")),
                ),
            ),
        )
        val xml = SwordBookmarkXmlCodec.exportXml(doc)
        assertTrue(xml.contains("""syntaxVersion="1.0""""))
        val parsed = SwordBookmarkXmlCodec.importXml(xml)
        assertEquals(2, parsed.folders.size)
        val sorted = SwordBookmarkXmlCodec.sortRecursively(parsed)
        assertEquals("Alpha", sorted.folders[0].caption)
        assertEquals("Gen.1.1", sorted.folders[1].bookmarks[0].key)
    }

    @Test
    fun xi3_xi7_xi9_latexExportTransliteratorAndTabSessionsXml() {
        val tex = PassageTextExporter.export(
            header = "John 3:16 (KJV)",
            verses = listOf(16 to "For God so loved the world & gave His Son."),
            format = PassageExportFormat.LATEX,
        )
        assertTrue(tex.contains("\\subsection*{John 3:16 (KJV)}"))
        assertTrue(tex.contains("\\&"))

        val latinGreek = GreekHebrewTransliterator.toLatin("ἀγάπη")
        assertEquals("agape", latinGreek)
        val latinHeb = GreekHebrewTransliterator.toLatin("בְּרֵאשִׁית")
        assertTrue(latinHeb.startsWith("br"))

        val tabsXml = XiphosTabSessionCodec.exportXml(listOf(XiphosTabSession("KJV", "MHCC", key = "Rom 8:28", showParallel = true)))
        val restored = XiphosTabSessionCodec.importXml(tabsXml)
        assertEquals(1, restored.size)
        assertEquals("Rom 8:28", restored[0].key)
        assertTrue(restored[0].showParallel)
    }

    @Test
    fun bt1_bt3_bt4_bt9_bt10_catalogsAnd43Locales() {
        assertEquals(6, BookshelfGroupingMode.entries.size)
        assertEquals(6, BibleTimeCatalog.displayTemplates.size)
        assertEquals(9, BibleTimeCatalog.canonicalSearchScopes.size)
        assertEquals(3, BibleTimeCatalog.studyHowToChapters.size)
        assertTrue(BibleTimeCatalog.startupTips.size >= 5)

        assertEquals(43, LocalizationUtils.supportedLocales.size)
        assertTrue(LocalizationUtils.findLocale("fa").isRtl)
        assertTrue(LocalizationUtils.findLocale("he").isRtl)
        assertEquals("br", LocalizationUtils.findLocale("br").code)
        assertEquals("et", LocalizationUtils.findLocale("et").code)
        assertEquals("zh-Hant", LocalizationUtils.findLocale("zh-Hant").code)
    }
}
