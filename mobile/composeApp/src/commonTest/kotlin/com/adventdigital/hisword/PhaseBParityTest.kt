package com.adventdigital.hisword

import com.adventdigital.hisword.data.sword.osis.MorphologyDecoder
import com.adventdigital.hisword.data.sword.osis.OsisTextFilter
import com.adventdigital.hisword.util.DeepLink
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PhaseBParityTest {

    @Test
    fun canonicalPsalmTitlesPreservedWhenHeadingsHidden() {
        val psalmOsis = """<title type="psalm" canonical="true">A Psalm of David.</title>The LORD is my shepherd."""
        val nonCanonical = """<title>The Creation</title>In the beginning."""

        val psalmTitle = OsisTextFilter.extractTitle(psalmOsis, showNonCanonicalHeadings = false)
        assertNotNull(psalmTitle)
        assertEquals("A Psalm of David.", psalmTitle.first)
        assertTrue(psalmTitle.second)

        val hiddenHeading = OsisTextFilter.extractTitle(nonCanonical, showNonCanonicalHeadings = false)
        assertNull(hiddenHeading)

        val shownHeading = OsisTextFilter.extractTitle(nonCanonical, showNonCanonicalHeadings = true)
        assertNotNull(shownHeading)
        assertEquals("The Creation", shownHeading.first)
        assertFalse(shownHeading.second)
    }

    @Test
    fun hebrewAndGreekDiacriticStrippingAndRtlDetection() {
        val hebrewWithVowels = "בְּרֵאשִׁ֖ית"
        val noCant = OsisTextFilter.stripHebrewCantillation(hebrewWithVowels)
        assertFalse(noCant.contains('\u0596'))
        val noVowels = OsisTextFilter.stripHebrewVowelPoints(noCant)
        assertEquals("בראשית", noVowels)

        val greekPolytonic = "Ἐν ἀρχῇ ἦν ὁ λόγος"
        val strippedGreek = OsisTextFilter.stripGreekAccents(greekPolytonic)
        assertEquals("Εν αρχη ην ο λογος", strippedGreek)

        assertTrue(OsisTextFilter.isRtlLanguage("he"))
        assertTrue(OsisTextFilter.isRtlLanguage("ar-SA"))
        assertFalse(OsisTextFilter.isRtlLanguage("en"))
    }

    @Test
    fun morphologyDecoderParsesGreekAndHebrew() {
        val greek = MorphologyDecoder.decode("robinson:V-AAI-3S")
        assertEquals("Verb", greek.partOfSpeech)
        assertTrue(greek.summary.contains("Aorist"))
        assertTrue(greek.summary.contains("Active"))
        assertTrue(greek.summary.contains("Indicative"))

        val hebrew = MorphologyDecoder.decode("oshm:HVqp3ms")
        assertEquals("Verb", hebrew.partOfSpeech)
        assertTrue(hebrew.summary.contains("Qal"))
        assertTrue(hebrew.summary.contains("Perfect"))
    }

    @Test
    fun universalDeepLinkParsesAllSchemes() {
        val swordRef = DeepLink.parse("sword://KJV/John.3.16")
        assertNotNull(swordRef)
        assertEquals("KJV", swordRef.versionKey)
        assertEquals(3, swordRef.chapter)
        assertEquals(16, swordRef.verse)

        val httpsTarget = DeepLink.parseTarget("https://hisword.app/read/ESV/Ps/23?verse=1")
        val passage = assertIs<DeepLink.DeepLinkTarget.Passage>(httpsTarget)
        assertEquals("ESV", passage.ref.versionKey)
        assertEquals(23, passage.ref.chapter)
        assertEquals(1, passage.ref.verse)

        val wordStudy = DeepLink.parseTarget("hisword://word-study/G26")
        val ws = assertIs<DeepLink.DeepLinkTarget.WordStudy>(wordStudy)
        assertEquals("G26", ws.strongsNumber)

        assertIs<DeepLink.DeepLinkTarget.Bookmarks>(DeepLink.parseTarget("hisword://bookmarks"))
        assertIs<DeepLink.DeepLinkTarget.ReadingPlans>(DeepLink.parseTarget("https://hisword.app/plans"))
    }
}
