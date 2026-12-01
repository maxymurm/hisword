package com.adventdigital.hisword

import com.adventdigital.hisword.data.ezra.EzraStore
import com.adventdigital.hisword.data.sword.DictSubtype
import com.adventdigital.hisword.data.sword.SwordRepoCatalogParser
import com.adventdigital.hisword.domain.usecase.EzraExportService
import com.adventdigital.hisword.domain.usecase.SearchEngine
import com.adventdigital.hisword.util.HisWordStrings
import com.adventdigital.hisword.util.LocalizationUtils
import com.adventdigital.hisword.util.SwordUrlRouter
import com.adventdigital.hisword.util.SwordUrlTarget
import com.russhwolf.settings.Settings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class InMemorySettings : Settings {
    private val map = mutableMapOf<String, Any>()
    override val keys: Set<String> get() = map.keys
    override val size: Int get() = map.size
    override fun clear() = map.clear()
    override fun remove(key: String) { map.remove(key) }
    override fun hasKey(key: String): Boolean = map.containsKey(key)
    override fun putInt(key: String, value: Int) { map[key] = value }
    override fun getInt(key: String, defaultValue: Int): Int = map[key] as? Int ?: defaultValue
    override fun getIntOrNull(key: String): Int? = map[key] as? Int
    override fun putLong(key: String, value: Long) { map[key] = value }
    override fun getLong(key: String, defaultValue: Long): Long = map[key] as? Long ?: defaultValue
    override fun getLongOrNull(key: String): Long? = map[key] as? Long
    override fun putString(key: String, value: String) { map[key] = value }
    override fun getString(key: String, defaultValue: String): String = map[key] as? String ?: defaultValue
    override fun getStringOrNull(key: String): String? = map[key] as? String
    override fun putFloat(key: String, value: Float) { map[key] = value }
    override fun getFloat(key: String, defaultValue: Float): Float = map[key] as? Float ?: defaultValue
    override fun getFloatOrNull(key: String): Float? = map[key] as? Float
    override fun putDouble(key: String, value: Double) { map[key] = value }
    override fun getDouble(key: String, defaultValue: Double): Double = map[key] as? Double ?: defaultValue
    override fun getDoubleOrNull(key: String): Double? = map[key] as? Double
    override fun putBoolean(key: String, value: Boolean) { map[key] = value }
    override fun getBoolean(key: String, defaultValue: Boolean): Boolean = map[key] as? Boolean ?: defaultValue
    override fun getBooleanOrNull(key: String): Boolean? = map[key] as? Boolean
}

class EzraParityTest {

    @Test
    fun directVerseTaggingGroupsBookStatsAndMatrixWork() {
        val store = EzraStore(InMemorySettings())
        val group = store.createTagGroup("Theology")
        store.addTagsToGroup(group.id, listOf("t_grace", "t_love"))

        store.assignTagToVerses("t_grace", "Grace", bookId = 43, chapter = 1, verses = listOf(14, 17))
        store.assignTagToVerses("t_grace", "Grace", bookId = 45, chapter = 3, verses = listOf(24))
        store.assignTagToVerses("t_love", "Love", bookId = 43, chapter = 3, verses = listOf(16))

        assertEquals(setOf(1, 3), store.getTaggedChaptersForBook(43, group.id))
        assertEquals("t_love", store.state.value.lastAssignedTagId)

        val stats = store.computeBookTagStatistics(43, group.id)
        assertEquals(3, stats.overallTagCount)
        assertEquals("Grace", stats.mostFrequent.first().tagName)
        assertEquals(2, stats.mostFrequent.first().count)
        assertTrue("t_grace" in stats.highFrequencyTagIds)

        val matrix = store.computeDistributionMatrix()
        assertEquals(listOf(43, 45), matrix.bookIds)
        assertEquals(2, matrix.rows.size)
        assertTrue(matrix.maxValue == 2)

        // Multi-tag OR vs AND verse list
        assertEquals(4, store.findVersesForTags(setOf("t_grace", "t_love"), matchAll = false).size)
        assertEquals(0, store.findVersesForTags(setOf("t_grace", "t_love"), matchAll = true).size)
    }

    @Test
    fun noteFilesBookNotesTagNotesAndExportsWork() {
        val store = EzraStore(InMemorySettings())
        val nf = store.createNoteFile("Sermon Prep")
        store.setActiveNoteFile(nf.id)
        store.upsertBookNote(43, "Gospel of John overview note")
        assertEquals("Gospel of John overview note", store.getBookNote(43))

        store.upsertTagNote("t_grace", "Grace intro", "Grace conclusion")
        assertNotNull(store.getTagNote("t_grace"))
        // Blank save auto-deletes tag note (Ezra behavior)
        store.upsertTagNote("t_grace", "  ", "")
        assertNull(store.getTagNote("t_grace"))

        store.assignTagToVerses("t_grace", "Grace", 43, 1, listOf(14))
        val exporter = EzraExportService(store)
        val csv = exporter.exportEzraCsv()
        assertTrue(csv.startsWith("Book;Chapter;Verse;Tags;TagGroups;Notes"))
        assertTrue(csv.contains("Grace"))

        val docxXml = exporter.buildBookNotesDocxXml(
            bookId = 43,
            verses = listOf(EzraExportService.VerseExportEntry(43, 1, 14, "And the Word was made flesh", "Incarnation note")),
            moduleName = "KJV",
        )
        assertTrue(docxXml.contains("<w:tbl>"))
        assertTrue(docxXml.contains("Gospel of John overview note"))
        assertTrue(docxXml.contains("KJV"))
    }

    @Test
    fun swordUrlRouterAndCatalogParserWork() {
        val s1 = SwordUrlRouter.parse("sword://StrongsGreek/G00026")
        assertIs<SwordUrlTarget.Strongs>(s1)
        assertEquals("G26", s1.key)

        val s2 = SwordUrlRouter.parse("sword://Easton/Aaron")
        assertIs<SwordUrlTarget.Dictionary>(s2)
        assertEquals("Easton", s2.moduleKey)
        assertEquals("Aaron", s2.entryKey)

        val s3 = SwordUrlRouter.parse("sword:///John.3.16")
        assertIs<SwordUrlTarget.Scripture>(s3)
        assertEquals("John.3.16", s3.reference)

        val conf = """
            [KJV]
            Description=King James Version
            Lang=en
            Version=2.10
            ModDrv=zText
            GlobalOptionFilter=OSISStrongs
            GlobalOptionFilter=OSISHeadings
            GlobalOptionFilter=OSISFootnotes
            GlobalOptionFilter=OSISScripref
            GlobalOptionFilter=OSISRedLetterWords
            History_2.10=Updated Strong's tags
            [StrongsRealGreek]
            Description=Strong's Greek Lexicon
            Lang=en
            ModDrv=RawLD4
            Feature=GreekDef
        """.trimIndent()

        val parsed = SwordRepoCatalogParser.parseConfBundle(conf)
        assertEquals(2, parsed.size)
        assertTrue(parsed[0].hasStrongs && parsed[0].hasRedLetter && parsed[0].hasHeadings)
        assertEquals("Updated Strong's tags", parsed[0].changelog["2.10"])
        assertEquals(DictSubtype.GREEK_STRONGS, parsed[1].dictSubtype)
        assertTrue(SwordRepoCatalogParser.isNewerVersion("2.2", "2.10"))
    }

    @Test
    fun searchCaseSensitiveExtendedBoundariesAndLocalesWork() {
        val q = SearchEngine.parse("God created")
        assertTrue(SearchEngine.matches("In the beginning God created the heaven", q, caseSensitive = true))
        assertFalse(SearchEngine.matches("In the beginning god created the heaven", q, caseSensitive = true))
        assertTrue(SearchEngine.matchesExtended("In the beginning God", "created the heaven", q))

        val ro = LocalizationUtils.autoDetect("ro_RO")
        assertEquals("ro", ro.code)
        assertEquals("Citește", HisWordStrings.get("read", "ro"))
        assertEquals("3,16", LocalizationUtils.formatChapterVerse(3, 16, "de"))
    }
}
