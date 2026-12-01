package com.adventdigital.hisword

import com.adventdigital.hisword.domain.usecase.SearchEngine
import com.adventdigital.hisword.ui.screens.study.BibleGeography
import com.adventdigital.hisword.ui.screens.study.EpubParser
import com.adventdigital.hisword.ui.screens.study.NavesTopicalBible
import com.adventdigital.hisword.ui.screens.study.TskReverseIndex
import com.adventdigital.hisword.ui.screens.study.VerseStatisticsAnalyzer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PhaseCParityTest {

    @Test
    fun booleanWildcardPhraseAndFuzzySearchEngineWorks() {
        val text = "The LORD is my shepherd; I shall not want. He maketh me to lie down in green pastures."

        assertTrue(SearchEngine.matches(text, SearchEngine.parse("shepherd AND pastures")))
        assertFalse(SearchEngine.matches(text, SearchEngine.parse("shepherd AND ocean")))
        assertTrue(SearchEngine.matches(text, SearchEngine.parse("ocean OR shepherd")))
        assertTrue(SearchEngine.matches(text, SearchEngine.parse("shepherd -ocean")))
        assertFalse(SearchEngine.matches(text, SearchEngine.parse("shepherd -pastures")))
        assertTrue(SearchEngine.matches(text, SearchEngine.parse("\"green pastures\"")))
        assertFalse(SearchEngine.matches(text, SearchEngine.parse("\"blue pastures\"")))
        assertTrue(SearchEngine.matches(text, SearchEngine.parse("shep*")))
        // Fuzzy typo tolerance: "shephard" (1 edit from "shepherd")
        assertTrue(SearchEngine.matches(text, SearchEngine.parse("shephard"), fuzzy = true))
        assertFalse(SearchEngine.matches(text, SearchEngine.parse("shephard"), fuzzy = false))
    }

    @Test
    fun verseStatisticsAnalyzerComputesFrequency() {
        val stats = VerseStatisticsAnalyzer.analyze("Grace and truth came by Jesus Christ. Grace upon grace.", excludeStopWords = true)
        assertEquals(10, stats.totalWords)
        assertEquals(2, stats.sentenceCount)
        assertEquals("grace", stats.topWords.first().first)
        assertEquals(3, stats.topWords.first().second)
    }

    @Test
    fun studyHubReferenceEnginesWorkOffline() {
        assertTrue(NavesTopicalBible.search("Grace").isNotEmpty())
        assertTrue(BibleGeography.places.any { it.name == "Jerusalem" })
        assertTrue(TskReverseIndex.getForward("Gen 1:1").contains("John 1:1"))
        assertTrue(TskReverseIndex.getReverse("John 1:1").contains("Gen 1:1"))
        assertNotNull(TskReverseIndex.parseRefToAri("John 3:16"))
        assertEquals("Hello world", EpubParser.stripXhtml("<p>Hello <b>world</b></p>"))
    }
}
