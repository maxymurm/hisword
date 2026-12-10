package com.adventdigital.hisword.data.sword

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Cross-verifies the Kotlin Multiplatform SWORD binary engine against real CrossWire / AndBible / eBible
 * SWORD modules across ALL 12 drivers:
 *   - Commentaries: zCom (MHCC), zCom4 (JFB), RawCom (DTN), RawCom4 (Augustin), RawFiles (Personal)
 *   - Dictionaries / Lexicons / Glossaries: RawLD4 (StrongsRealGreek, StrongsRealHebrew, BereanStrongsGreek),
 *     zLD (Robinson, StrongsGreek, StrongsHebrew, AbbottSmith), RawLD (Smith, la_en)
 *   - Daily Devotionals: zLD (SME), RawLD (Daily, MCheyne)
 *   - General Books & Essays: RawGenBook (BaptistConfession1689, AWPSovereignty, DidacheEnglish,
 *     ABS_Essay_GoodSam_SWB, Pilgrim, Westminster)
 *   - SWORD Hymnal: RawGenBook (OpenHymnal)
 *   - Bibles (Edge Drivers & Languages): zText (KJV, WLC, AraSVD, SBLGNT, RusSynodal),
 *     RawText (BSBdraft), zText4 (KtuVB + Catholic Deuterocanon Tobit 1)
 */
class RealSwordModulesIntegrationTest {

    @Test
    fun verifyAllRealDownloadedSwordModulesInKotlinEngine() {
        val unifiedDir = File(System.getenv("TEMP") ?: System.getProperty("java.io.tmpdir"), "hisword_sword_unified")
        if (!unifiedDir.exists() || !File(unifiedDir, "mods.d").exists()) {
            println("[SKIP] Real SWORD unified directory not present at ${unifiedDir.absolutePath}")
            return
        }

        val manager = SwordManager(unifiedDir.absolutePath)
        manager.loadModules()
        val loaded = manager.getModules()
        println("=== KOTLIN KMP SWORD ENGINE: ${loaded.size} REAL MODULES LOADED ===")
        println("Loaded keys: ${loaded.keys.sorted()}")

        val failures = mutableListOf<String>()

        fun check(label: String, ok: Boolean, detail: String) {
            val status = if (ok) "PASS" else "FAIL"
            println("  [$status] $label -> $detail")
            if (!ok) failures.add("$label: $detail")
        }

        // 1. Commentaries (all 5 drivers)
        for ((key, book, ch) in listOf(
            Triple("mhcc", "John", 3),
            Triple("jfb", "John", 3),
            Triple("dtn", "John", 3),
            Triple("augustin", "John", 3),
        )) {
            val resolved = manager.resolveModuleKey(key) ?: key
            val entries = manager.readCommentaryChapter(resolved, book, ch)
            val nonEmpty = entries.filter { it.second.isNotBlank() }
            val sample = nonEmpty.firstOrNull()?.second?.replace(Regex("\\s+"), " ")?.take(90) ?: ""
            check("Commentary:$key", nonEmpty.isNotEmpty() && !sample.contains('\uFFFD'), "entries=${nonEmpty.size} | $sample")
        }

        // RawFiles write/read round-trip on Personal
        val personalKey = manager.resolveModuleKey("personal")
        if (personalKey != null) {
            val wrote = manager.writePersonalCommentary(personalKey, "John", 3, 16, "Kotlin RawFiles QA note on John 3:16")
            val readBack = manager.readCommentary(personalKey, "John", 3, 16)
            check("Commentary:personal(RawFiles)", wrote && readBack.contains("Kotlin RawFiles QA note"), "readBack=$readBack")
        }

        // 2. Dictionaries, Lexicons & Glossaries (zLD, RawLD, RawLD4)
        for ((key, probes) in listOf(
            "strongsrealgreek" to listOf("00026", "G26", "G00026"),
            "strongsrealhebrew" to listOf("00430", "H430", "H00430"),
            "robinson" to listOf("N-NSM", "V-AAI-3S"),
            "strongsgreek" to listOf("00026", "G26"),
            "strongshebrew" to listOf("00430", "H430"),
            "smith" to listOf("AARON", "JERUSALEM"),
            "bereanstrongsgreek" to listOf("00026", "G26"),
            "abbottsmith" to listOf("ἈΓΆΠΗ", "Α", "ἀγάπη"),
            "la_en" to listOf("AMOR", "DEUS"),
        )) {
            val resolved = manager.resolveModuleKey(key)
            if (resolved == null) {
                check("Dict:$key", false, "module not loaded")
                continue
            }
            val keys = manager.getDictionaryKeys(resolved)
            val hit = probes.firstNotNullOfOrNull { p ->
                val v = manager.lookupDictionary(resolved, p).trim()
                if (v.isNotEmpty()) p to v else null
            } ?: keys.firstOrNull()?.let { k -> k to manager.lookupDictionary(resolved, k).trim() }
            val text = hit?.second?.replace(Regex("\\s+"), " ")?.take(90) ?: ""
            check("Dict:$key", keys.isNotEmpty() && text.isNotEmpty() && !text.contains('\uFFFD'), "keys=${keys.size} probe=${hit?.first} | $text")
        }

        // 3. Daily Devotionals (zLD & RawLD)
        for (key in listOf("sme", "daily", "mcheyne")) {
            val resolved = manager.resolveModuleKey(key)
            if (resolved == null) {
                check("Devotional:$key", false, "module not loaded")
                continue
            }
            val keys = manager.getDictionaryKeys(resolved)
            val entry = manager.lookupDictionary(resolved, "12.09").trim()
            val sample = entry.replace(Regex("\\s+"), " ").take(90)
            check("Devotional:$key", keys.size >= 365 && entry.isNotEmpty() && !entry.contains('\uFFFD'), "keys=${keys.size} 12.09_len=${entry.length} | $sample")
        }

        // 4. General Books & Essays + SWORD Hymnal (RawGenBook) — verify real paragraph/line breaks!
        for (key in listOf("baptistconfession1689", "awpsovereignty", "didacheenglish", "abs_essay_goodsam_swb", "pilgrim", "westminster", "openhymnal")) {
            val resolved = manager.resolveModuleKey(key)
            if (resolved == null) {
                check("GenBook:$key", false, "module not loaded")
                continue
            }
            val keys = manager.getGenBookKeys(resolved)
            val hit = keys.take(25).firstNotNullOfOrNull { k ->
                val txt = manager.readGenBookEntry(resolved, k).trim()
                if (txt.length > 250) k to txt else null
            } ?: keys.take(15).firstNotNullOfOrNull { k ->
                val txt = manager.readGenBookEntry(resolved, k).trim()
                if (txt.length > 20) k to txt else null
            }
            val fullText = hit?.second ?: ""
            val hasLineBreaks = fullText.contains('\n')
            val paraCount = fullText.split(Regex("\\n{2,}")).count { it.isNotBlank() }
            val sample = fullText.replace("\n", " ↵ ").take(100)
            check(
                "GenBook:$key",
                keys.isNotEmpty() && hit != null && hasLineBreaks && !fullText.contains('\uFFFD'),
                "keys=${keys.size} section=${hit?.first} paras=$paraCount hasNewlines=$hasLineBreaks | $sample",
            )
        }

        // 4b. Verify line breaks on multi-line Devotionals, Dictionaries & Commentaries too!
        val sme1209 = manager.lookupDictionary(manager.resolveModuleKey("sme")!!, "12.09")
        check("LineBreaks:sme", sme1209.contains("\n\n"), "paras=${sme1209.split("\n\n").size}")
        val mcheyne1209 = manager.lookupDictionary(manager.resolveModuleKey("mcheyne")!!, "12.09")
        check("LineBreaks:mcheyne", mcheyne1209.lines().size >= 4 && !mcheyne1209.contains("9Family"), "lines=${mcheyne1209.lines().size}")
        val robinsonMorph = manager.lookupDictionary(manager.resolveModuleKey("robinson")!!, "V-AAI-3S")
        check("LineBreaks:robinson", robinsonMorph.lines().size >= 5, "lines=${robinsonMorph.lines().size}")
        val augustinJn3 = manager.readCommentary(manager.resolveModuleKey("augustin")!!, "John", 3, 1)
        check("LineBreaks:augustin", augustinJn3.split("\n\n").size >= 10, "paras=${augustinJn3.split("\n\n").size}")
        val dtnJn316 = manager.readCommentary(manager.resolveModuleKey("dtn")!!, "John", 3, 16)
        check("LineBreaks:dtn", dtnJn316.contains("\n\n"), "paras=${dtnJn316.split("\n\n").size}")

        // 5. Bibles: Edge drivers & languages
        for ((key, book, ch, v) in listOf(
            Quad("bsbdraft", "John", 3, 16),
            Quad("ktuvb", "John", 3, 16),
            Quad("ktuvb", "Tob", 1, 1),
            Quad("wlc", "Gen", 1, 1),
            Quad("arasvd", "John", 3, 16),
            Quad("sblgnt", "John", 3, 16),
            Quad("russynodal", "John", 3, 16),
        )) {
            val resolved = manager.resolveModuleKey(key)
            if (resolved == null) {
                check("Bible:$key($book $ch:$v)", false, "module not loaded")
                continue
            }
            val text = manager.readVerse(resolved, book, ch, v).replace(Regex("\\s+"), " ").trim()
            check("Bible:$key($book $ch:$v)", text.isNotEmpty() && !text.contains('\uFFFD'), "len=${text.length} | ${text.take(90)}")
        }

        assertTrue(failures.isEmpty(), "Kotlin SWORD engine failures (${failures.size}):\n${failures.joinToString("\n")}")
    }

    private data class Quad(val a: String, val b: String, val c: Int, val d: Int)
}
