package com.adventdigital.hisword

import com.adventdigital.hisword.data.sword.SwordModuleConfig
import com.adventdigital.hisword.data.sword.gbf.GbfTextFilter
import com.adventdigital.hisword.data.sword.io.SapphireCipher
import com.adventdigital.hisword.data.sword.io.SwordDecompressor
import com.adventdigital.hisword.data.sword.io.SwordEncoding
import com.adventdigital.hisword.data.sword.osis.OsisTextFilter
import com.adventdigital.hisword.data.sword.passage.PassageParser
import com.adventdigital.hisword.data.sword.tei.TeiTextFilter
import com.adventdigital.hisword.data.sword.thml.ThmlTextFilter
import com.adventdigital.hisword.data.sword.versification.VersificationMapper
import com.adventdigital.hisword.data.sword.versification.VersificationSystem
import com.adventdigital.hisword.domain.usecase.SearchEngine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class JSwordParityTest {

    @Test
    fun js1_sapphireIICipherRoundTripAndNotXor() {
        val key = "CrossWireSecretKey"
        val plain = "In the beginning God created the heaven and the earth."
        val enc = SapphireCipher.encryptBytes(plain.encodeToByteArray(), key)
        assertNotEquals(plain, enc.decodeToString())
        assertNotEquals((plain[0].code xor key[0].code).toByte(), enc[0])
        assertEquals(plain, SapphireCipher.decryptBytes(enc, key).decodeToString())
    }

    @Test
    fun js4_js5_all18VersificationsAndCrossV11nMapping() {
        assertEquals(18, VersificationSystem.supportedNames.size)
        assertEquals(55, VersificationSystem.get("KJV").verseCount("Gen", 31))
        assertEquals(54, VersificationSystem.get("German").verseCount("Gen", 31))
        assertEquals(24, VersificationSystem.get("Synodal").verseCount("Rom", 16))
        assertEquals("SynodalProt", VersificationSystem.get("SynodalP").name)
        assertEquals("Vulg", VersificationSystem.get("Vulgate").name)

        assertEquals("Gen.31.55", VersificationMapper.mapPrimary("Gen", 32, 1, "MT", "KJV").osis)
        assertEquals("Ps.51.0!a", VersificationMapper.mapPrimary("Ps", 51, 1, "MT", "KJV").osis)
        assertEquals("3John.1.14!b", VersificationMapper.mapPrimary("3John", 1, 15, "NRSV", "KJV").osis)
    }

    @Test
    fun js6_js7_js8_lzssEncodingConfAndMarkupFilters() {
        val sample = "Grace and peace to you from God our Father. ".repeat(15)
        val lzss = SwordDecompressor.compressLzss(sample.encodeToByteArray())
        assertEquals(sample, SwordDecompressor.decompressLzss(lzss).decodeToString())

        // CP1252 smart quotes + accented é
        val cp1252 = byteArrayOf(0x93.toByte(), 'A'.code.toByte(), 0xE9.toByte(), 0x94.toByte())
        assertEquals("\u201CAé\u201D", SwordEncoding.decode(cp1252, "Latin-1"))

        val conf = """
            ; comment line
            [TestMod]
            ModDrv=zText4
            Description=Part 1 \
            Part 2
            About=Caf\'e9 \par \u8212?
            GlobalOptionFilter=OSISStrongs
            GlobalOptionFilter=OSISFootnotes
            PreferredAbbreviation=TST
            Category=Images
        """.trimIndent()
        val cfg = SwordModuleConfig.parse(conf)
        assertEquals(SwordModuleConfig.ModDrv.Z_TEXT4, cfg.modDrv)
        assertEquals("Latin-1", cfg.encoding)
        assertEquals(SwordModuleConfig.BlockType.CHAPTER, cfg.blockType)
        assertEquals(SwordModuleConfig.CompressType.LZSS, cfg.compressType)
        assertEquals(2, cfg.globalOptionFilters.size)
        assertEquals("TST", cfg.abbreviation)
        assertTrue(cfg.isImages)
        assertTrue(cfg.about.contains("Café"))
        assertTrue(cfg.about.contains("—"))

        // OSIS variants + entities + ThML + GBF + TEI
        val raw = """<q marker="“">Peace</q> &amp; <seg type="x-variant" subType="x-1">first</seg><seg type="x-variant" subType="x-2">second</seg><note>hidden</note>"""
        val primary = OsisTextFilter.stripMarkup(raw, OsisTextFilter.VariantMode.PRIMARY)
        assertTrue(primary.contains("first") && primary.contains("&"))
        assertFalse(primary.contains("second") || primary.contains("hidden"))
        assertTrue(OsisTextFilter.stripMarkup(raw, OsisTextFilter.VariantMode.SECONDARY).contains("second"))

        assertEquals(listOf("G26"), ThmlTextFilter.extractStrongsNumbers("""love<sync value="G26" type="Strongs"/>"""))
        assertEquals("a < b > c", GbfTextFilter.stripMarkup("a <CT> b <CG> c<RF>note<Rf>"))
        assertEquals("agape", TeiTextFilter.stripMarkup("""<entryFree><ref target="Strong:G26">agape</ref></entryFree>"""))
    }

    @Test
    fun js9_js10_passageParserAndFieldedSearchEngine() {
        val ranges = PassageParser.parse("Gen 1:1-5, 10; Ps 23:1-ff; 3Jn 1:14!a; يوحنا ٣:١٦")
        assertEquals("Gen.1.1-Gen.1.5", ranges[0].osis)
        assertEquals("Gen.1.10", ranges[1].osis)
        assertEquals("Ps.23.1-Ps.23.6", ranges[2].osis)
        assertEquals("3John.1.14!a", ranges[3].osis)
        assertEquals("John.3.16", ranges[4].osis)
        assertEquals(listOf("Gen", "Exod", "Lev", "Num", "Deut"), PassageParser.expandToBooks("Gen-Deut"))

        val q = SearchEngine.parse("""+[Gen-Deut] strong:G26 "grace truth"~3""")
        assertEquals("Gen-Deut", q.rangeExpression)
        assertTrue(
            SearchEngine.matchesFields(
                SearchEngine.VerseFields(text = "full of grace and wondrous truth", strongs = listOf("G0026")),
                q,
            ),
        )
        assertTrue(SearchEngine.matches("בְּרֵאשִׁית", SearchEngine.parse("בראשית")))
    }
}
