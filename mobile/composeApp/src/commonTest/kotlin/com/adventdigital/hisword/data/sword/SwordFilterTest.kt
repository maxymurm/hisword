package com.adventdigital.hisword.data.sword

import com.adventdigital.hisword.data.sword.gbf.GbfTextFilter
import com.adventdigital.hisword.data.sword.osis.OsisTextFilter
import com.adventdigital.hisword.data.sword.thml.ThmlTextFilter
import com.adventdigital.hisword.data.sword.tei.TeiTextFilter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OsisTextFilterTest {

    @Test
    fun stripSimpleOsis() {
        val osis = """<verse osisID="Gen.1.1">In the beginning God created the heaven and the earth.</verse>"""
        val result = OsisTextFilter.stripMarkup(osis)
        assertTrue(result.contains("In the beginning"))
    }

    @Test
    fun stripOsisWithStrongs() {
        val osis = """<w lemma="strong:H07225">beginning</w> <w lemma="strong:H0430">God</w>"""
        val result = OsisTextFilter.stripMarkup(osis)
        assertTrue(result.contains("beginning"))
        assertTrue(result.contains("God"))
    }

    @Test
    fun stripOsisRemovesNotes() {
        val osis = """Text before <note type="study">Some note</note> text after"""
        val result = OsisTextFilter.stripMarkup(osis)
        assertEquals("Text before text after", result)
    }

    @Test
    fun extractStrongsNumbers() {
        val osis = """<w lemma="strong:H07225">beginning</w> <w lemma="strong:H0430">God</w>"""
        val strongs = OsisTextFilter.extractStrongsNumbers(osis)
        assertEquals(listOf("H07225", "H0430"), strongs)
    }

    @Test
    fun plainTextPassthrough() {
        assertEquals("hello", OsisTextFilter.stripMarkup("hello"))
    }

    @Test
    fun blankInput() {
        assertEquals("", OsisTextFilter.stripMarkup(""))
        assertEquals("", OsisTextFilter.stripMarkup("   "))
    }
}

class GbfTextFilterTest {

    @Test
    fun stripGbfFormatting() {
        val gbf = "<FI>In the beginning<Fi> God created"
        val result = GbfTextFilter.stripMarkup(gbf)
        assertEquals("In the beginning God created", result)
    }

    @Test
    fun stripGbfFootnotes() {
        val gbf = "Text <RF>footnote content<Rf> more text"
        val result = GbfTextFilter.stripMarkup(gbf)
        assertEquals("Text more text", result)
    }

    @Test
    fun extractGbfStrongs() {
        val gbf = "word<WH1234>other<WG5678>"
        val strongs = GbfTextFilter.extractStrongsNumbers(gbf)
        assertEquals(listOf("H1234", "G5678"), strongs)
    }

    @Test
    fun stripGbfRedLetter() {
        val gbf = "<FR>Verily I say<Fr>"
        val result = GbfTextFilter.stripMarkup(gbf)
        assertEquals("Verily I say", result)
    }
}

class ThmlTextFilterTest {

    @Test
    fun stripThmlBasic() {
        val thml = "<scripRef passage=\"Gen.1.1\">Gen 1:1</scripRef>"
        val result = ThmlTextFilter.stripMarkup(thml)
        assertEquals("Gen 1:1", result)
    }

    @Test
    fun stripThmlNotes() {
        val thml = "Before <note>note content</note> after"
        val result = ThmlTextFilter.stripMarkup(thml)
        assertEquals("Before after", result)
    }

    @Test
    fun stripThmlEntities() {
        val thml = "Tom &amp; Jerry"
        val result = ThmlTextFilter.stripMarkup(thml)
        assertEquals("Tom & Jerry", result)
    }
}

class TeiTextFilterTest {

    @Test
    fun stripTeiEntry() {
        val tei = "<entry><orth>agape</orth><def>love</def></entry>"
        val result = TeiTextFilter.stripMarkup(tei)
        assertTrue(result.contains("agape"))
        assertTrue(result.contains("love"))
    }

    @Test
    fun stripTeiSense() {
        val tei = """<sense n="1">first meaning</sense>"""
        val result = TeiTextFilter.stripMarkup(tei)
        assertTrue(result.contains("1."))
        assertTrue(result.contains("first meaning"))
    }

    @Test
    fun preserveLineBreaksAcrossAllFourFilters() {
        val osis = "<title>Chapter 1</title><p>First paragraph.</p><p>Second paragraph.</p>"
        val osisFormatted = OsisTextFilter.stripMarkup(osis, preserveLineBreaks = true)
        assertTrue(osisFormatted.contains("\n\n"), "OSIS must preserve paragraph breaks: $osisFormatted")
        assertTrue(osisFormatted.contains("Chapter 1\n\nFirst paragraph.\n\nSecond paragraph."))

        val thml = "<h3>Hymn</h3><p>Stanza 1</p><p>Stanza 2</p>"
        val thmlFormatted = ThmlTextFilter.stripMarkup(thml, preserveLineBreaks = true)
        assertEquals("Hymn\n\nStanza 1\n\nStanza 2", thmlFormatted)

        val thmlBr = "<br />Family Reading: <scripRef>2Chr 9</scripRef><br />Secret Reading: <scripRef>Luke 23</scripRef>"
        val thmlBrFormatted = ThmlTextFilter.stripMarkup(thmlBr, preserveLineBreaks = true)
        assertEquals("Family Reading: 2Chr 9\nSecret Reading: Luke 23", thmlBrFormatted)

        val gbf = "3:16\n  on (a-16)\n  <FI>Eis<Fi>.\n\n  so (b-3)\n  Next note."
        val gbfFormatted = GbfTextFilter.stripMarkup(gbf, preserveLineBreaks = true)
        assertTrue(gbfFormatted.contains("\n\n"), "GBF must preserve blank-line paragraphs: $gbfFormatted")

        val tei = """<hi type="italic">Part of Speech</hi>: Verb<lb/><hi type="italic">Tense</hi>: Aorist"""
        val teiFormatted = TeiTextFilter.stripMarkup(tei, preserveLineBreaks = true)
        assertEquals("Part of Speech: Verb\nTense: Aorist", teiFormatted)
    }
}

class ByteUtilsTest {
    @Test
    fun readUInt32LE() {
        val data = byteArrayOf(0x01, 0x02, 0x03, 0x04)
        val result = com.adventdigital.hisword.data.sword.reader.ByteUtils.readUInt32LE(data, 0)
        assertEquals(0x04030201L, result)
    }

    @Test
    fun readUInt16LE() {
        val data = byteArrayOf(0x01, 0x02)
        val result = com.adventdigital.hisword.data.sword.reader.ByteUtils.readUInt16LE(data, 0)
        assertEquals(0x0201, result)
    }

    @Test
    fun readInt32LENegative() {
        val data = byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte())
        val result = com.adventdigital.hisword.data.sword.reader.ByteUtils.readInt32LE(data, 0)
        assertEquals(-1, result)
    }
}

class OsisRichAndNotesTest {
    @Test
    fun extractFootnotes_excludesCrossRefs() {
        val osis = """In the beginning <note type="x-footnote">Or: When God began</note> God created <note type="crossReference"><reference osisRef="John.1.1">John 1:1</reference></note>."""
        val footnotes = com.adventdigital.hisword.data.sword.osis.OsisTextFilter.extractFootnotes(osis)
        assertEquals(1, footnotes.size)
        assertEquals("Or: When God began", footnotes.first().text)
    }

    @Test
    fun extractCrossReferences_returnsOsisRefs() {
        val osis = """Text <note type="crossReference"><reference osisRef="John.1.1">John 1:1</reference>; <reference osisRef="Heb.11.3">Heb 11:3</reference></note>"""
        val xrefs = com.adventdigital.hisword.data.sword.osis.OsisTextFilter.extractCrossReferences(osis)
        assertEquals(1, xrefs.size)
        assertEquals(listOf("John.1.1", "Heb.11.3"), xrefs.first().osisRefs)
    }

    @Test
    fun parseRichSegments_handlesRedLetterItalicsStrongs() {
        val osis = """<q who="Jesus"><w lemma="strong:G1473">I</w> <transChange type="added">am</transChange></q> <divineName>Lord</divineName>"""
        val segs = com.adventdigital.hisword.data.sword.osis.OsisTextFilter.parseRichSegments(osis)
        assertTrue(segs.any { it.text == "I" && it.isRedLetter && it.strongs.contains("G1473") })
        assertTrue(segs.any { it.text == "am" && it.isRedLetter && it.isItalic })
        assertTrue(segs.any { it.text == "Lord" && it.isDivineName })
    }

    @Test
    fun modDrv_parsesZComAndRawText4() {
        assertEquals(SwordModuleConfig.ModDrv.Z_COM, SwordModuleConfig.ModDrv.from("zCom"))
        assertEquals(SwordModuleConfig.ModDrv.Z_COM4, SwordModuleConfig.ModDrv.from("zCom4"))
        assertEquals(SwordModuleConfig.ModDrv.RAW_TEXT4, SwordModuleConfig.ModDrv.from("RawText4"))
        assertTrue(SwordModuleConfig.ModDrv.Z_COM.isCommentary)
        assertTrue(SwordModuleConfig.ModDrv.RAW_TEXT4.isBible)
    }
}
