package com.adventdigital.hisword.util

import com.adventdigital.hisword.data.sword.SwordVersification

data class ParsedPassageRef(
    val bookId: Int,
    val bookName: String,
    val chapter: Int,
    val verseStart: Int,
    val verseEnd: Int = verseStart,
) {
    val startAri: Int get() = Ari.encode(bookId, chapter, verseStart)
    val endAri: Int get() = Ari.encode(bookId, chapter, verseEnd)
    val displayText: String
        get() = if (verseEnd > verseStart) "$bookName $chapter:$verseStart-$verseEnd" else "$bookName $chapter:$verseStart"
}

data class DetectedInlineRef(
    val range: IntRange,
    val ref: ParsedPassageRef,
)

/**
 * Full 66-book fuzzy Bible reference parser & inline linkifier (AndroidBible `Jumper` + `DesktopVerseFinder` parity).
 * Supports `"Jn 3:16"`, `"1co 13 4"`, `"Rom 8:28-39"`, `"3:16"` (relative to current book),
 * `"Jude 9"` (single-chapter books), and Levenshtein fuzzy book suggestions.
 */
object PassageReferenceParser {

    private val extraAliases: Map<String, Int> = mapOf(
        "ge" to 1, "gn" to 1, "gen" to 1,
        "ex" to 2, "exo" to 2, "exod" to 2,
        "le" to 3, "lv" to 3, "lev" to 3,
        "nu" to 4, "nm" to 4, "nb" to 4, "num" to 4,
        "dt" to 5, "deu" to 5, "deut" to 5,
        "jos" to 6, "josh" to 6,
        "jdg" to 7, "jg" to 7, "judg" to 7,
        "ru" to 8, "rth" to 8, "ruth" to 8,
        "1sa" to 9, "1sm" to 9, "1sam" to 9,
        "2sa" to 10, "2sm" to 10, "2sam" to 10,
        "1ki" to 11, "1kg" to 11, "1kgs" to 11,
        "2ki" to 12, "2kg" to 12, "2kgs" to 12,
        "1ch" to 13, "1chr" to 13,
        "2ch" to 14, "2chr" to 14,
        "ezr" to 15, "ezra" to 15,
        "ne" to 16, "neh" to 16,
        "es" to 17, "est" to 17, "esth" to 17,
        "jb" to 18, "job" to 18,
        "ps" to 19, "psa" to 19, "psm" to 19, "psalm" to 19, "psalms" to 19,
        "pr" to 20, "pro" to 20, "prv" to 20, "prov" to 20,
        "ec" to 21, "ecc" to 21, "eccl" to 21,
        "so" to 22, "sos" to 22, "ss" to 22, "song" to 22, "cant" to 22,
        "is" to 23, "isa" to 23,
        "je" to 24, "jr" to 24, "jer" to 24,
        "la" to 25, "lam" to 25,
        "eze" to 26, "ezk" to 26, "ezek" to 26,
        "da" to 27, "dn" to 27, "dan" to 27,
        "ho" to 28, "hos" to 28,
        "jl" to 29, "joe" to 29, "joel" to 29,
        "am" to 30, "amo" to 30, "amos" to 30,
        "ob" to 31, "oba" to 31, "obad" to 31,
        "jon" to 32, "jnh" to 32, "jonah" to 32,
        "mi" to 33, "mic" to 33,
        "na" to 34, "nah" to 34,
        "hab" to 35, "hb" to 35,
        "zep" to 36, "zp" to 36, "zeph" to 36,
        "hag" to 37, "hg" to 37,
        "zec" to 38, "zc" to 38, "zech" to 38,
        "mal" to 39, "ml" to 39,
        "mt" to 40, "mat" to 40, "matt" to 40,
        "mk" to 41, "mr" to 41, "mrk" to 41, "mark" to 41,
        "lk" to 42, "lu" to 42, "luk" to 42, "luke" to 42,
        "jn" to 43, "jhn" to 43, "joh" to 43, "john" to 43,
        "ac" to 44, "act" to 44, "acts" to 44,
        "ro" to 45, "rm" to 45, "rom" to 45,
        "1co" to 46, "1cor" to 46,
        "2co" to 47, "2cor" to 47,
        "ga" to 48, "gal" to 48,
        "ep" to 49, "eph" to 49,
        "php" to 50, "phil" to 50,
        "col" to 51,
        "1th" to 52, "1thess" to 52,
        "2th" to 53, "2thess" to 53,
        "1ti" to 54, "1tm" to 54, "1tim" to 54,
        "2ti" to 55, "2tm" to 55, "2tim" to 55,
        "tit" to 56, "ti" to 56, "titus" to 56,
        "phm" to 57, "phlm" to 57, "philem" to 57,
        "he" to 58, "heb" to 58,
        "ja" to 59, "jas" to 59, "jm" to 59, "jam" to 59, "james" to 59,
        "1pe" to 60, "1pt" to 60, "1pet" to 60,
        "2pe" to 61, "2pt" to 61, "2pet" to 61,
        "1jn" to 62, "1jo" to 62, "1john" to 62,
        "2jn" to 63, "2jo" to 63, "2john" to 63,
        "3jn" to 64, "3jo" to 64, "3john" to 64,
        "jud" to 65, "jde" to 65, "jude" to 65,
        "re" to 66, "rv" to 66, "rev" to 66, "apoc" to 66,
    )

    private val directRefRegex = Regex(
        """^\s*([1-3]?\s*[A-Za-z][A-Za-z.\s]*?)?\s*(\d{1,3})(?:[:.\s]+(\d{1,3})(?:\s*[-–]\s*(\d{1,3}))?)?\s*$"""
    )

    private val inlineRefRegex = Regex(
        """\b((?:[1-3]\s*)?[A-Z][a-z]+(?:\s+of\s+[A-Z][a-z]+)?\.?)\s+(\d{1,3}):(\d{1,3})(?:\s*[-–]\s*(\d{1,3}))?\b"""
    )

    fun parse(input: String, currentBookId: Int = 1): ParsedPassageRef? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null

        val match = directRefRegex.matchEntire(trimmed) ?: return null
        val rawBook = match.groupValues[1].trim()
        val firstNum = match.groupValues[2].toIntOrNull() ?: return null
        val secondNum = match.groupValues[3].toIntOrNull()
        val thirdNum = match.groupValues[4].toIntOrNull()

        val bookId = if (rawBook.isEmpty()) {
            currentBookId.coerceIn(1, 66)
        } else {
            resolveBookId(rawBook) ?: return null
        }

        val bookInfo = SwordVersification.allBooks.getOrNull(bookId - 1) ?: return null
        val (chapter, verseStart, verseEnd) = if (bookInfo.chapterCount == 1 && secondNum == null) {
            Triple(1, firstNum, thirdNum ?: firstNum)
        } else {
            val ch = firstNum.coerceIn(1, bookInfo.chapterCount)
            val maxV = SwordVersification.getVerseCount(bookId - 1, ch).coerceAtLeast(1)
            val vs = (secondNum ?: 1).coerceIn(1, maxV)
            val ve = (thirdNum ?: vs).coerceIn(vs, maxV)
            Triple(ch, vs, ve)
        }

        return ParsedPassageRef(
            bookId = bookId,
            bookName = bookInfo.name,
            chapter = chapter,
            verseStart = verseStart,
            verseEnd = verseEnd,
        )
    }

    fun suggest(input: String, currentBookId: Int = 1, limit: Int = 6): List<ParsedPassageRef> {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return emptyList()

        val results = mutableListOf<ParsedPassageRef>()
        parse(trimmed, currentBookId)?.let { results.add(it) }

        val lettersOnly = trimmed.replace(Regex("""\d.*$"""), "").trim()
        val numbersPart = trimmed.substring(lettersOnly.length).trim()
        val nums = Regex("""\d+""").findAll(numbersPart).mapNotNull { it.value.toIntOrNull() }.toList()

        if (lettersOnly.isNotEmpty()) {
            val ranked = rankBooks(lettersOnly).take(limit)
            for (bookId in ranked) {
                val info = SwordVersification.allBooks[bookId - 1]
                val ch = (nums.getOrNull(0) ?: 1).coerceIn(1, info.chapterCount)
                val maxV = SwordVersification.getVerseCount(bookId - 1, ch).coerceAtLeast(1)
                val v = (nums.getOrNull(1) ?: 1).coerceIn(1, maxV)
                val ref = ParsedPassageRef(bookId, info.name, ch, v, v)
                if (results.none { it.bookId == ref.bookId && it.chapter == ref.chapter && it.verseStart == ref.verseStart }) {
                    results.add(ref)
                }
            }
        }

        return results.take(limit)
    }

    fun extractInlineReferences(text: String): List<DetectedInlineRef> {
        val detected = mutableListOf<DetectedInlineRef>()
        for (match in inlineRefRegex.findAll(text)) {
            val rawBook = match.groupValues[1].trim().trimEnd('.')
            val bookId = resolveBookId(rawBook) ?: continue
            val info = SwordVersification.allBooks.getOrNull(bookId - 1) ?: continue
            val ch = match.groupValues[2].toIntOrNull() ?: continue
            if (ch !in 1..info.chapterCount) continue
            val maxV = SwordVersification.getVerseCount(bookId - 1, ch).coerceAtLeast(1)
            val vs = match.groupValues[3].toIntOrNull()?.coerceIn(1, maxV) ?: continue
            val ve = match.groupValues[4].toIntOrNull()?.coerceIn(vs, maxV) ?: vs
            detected.add(
                DetectedInlineRef(
                    range = match.range,
                    ref = ParsedPassageRef(bookId, info.name, ch, vs, ve),
                )
            )
        }
        return detected
    }

    fun resolveBookId(raw: String): Int? {
        val norm = raw.lowercase().replace(".", "").replace(Regex("\\s+"), "")
        if (norm.isEmpty()) return null

        val romanNorm = when {
            norm.startsWith("3") -> "iii" + norm.substring(1)
            norm.startsWith("2") -> "ii" + norm.substring(1)
            norm.startsWith("1") -> "i" + norm.substring(1)
            else -> norm
        }

        extraAliases[norm]?.let { return it }
        extraAliases[romanNorm]?.let { return it }

        // Exact or prefix match on full name / abbrev / osisId
        SwordVersification.allBooks.forEachIndexed { idx, book ->
            val n = book.name.lowercase().replace(" ", "")
            val a = book.abbrev.lowercase().replace(" ", "")
            val o = book.osisId.lowercase()
            if (n == norm || n == romanNorm || a == norm || a == romanNorm || o == norm || o == romanNorm) return idx + 1
        }
        SwordVersification.allBooks.forEachIndexed { idx, book ->
            val n = book.name.lowercase().replace(" ", "")
            val a = book.abbrev.lowercase().replace(" ", "")
            val o = book.osisId.lowercase()
            if (n.startsWith(norm) || n.startsWith(romanNorm) || a.startsWith(norm) || o.startsWith(norm)) return idx + 1
        }

        // Fuzzy Levenshtein fallback (distance <= 2 for queries >= 3 chars)
        if (norm.length >= 3) {
            var bestIdx = -1
            var bestDist = Int.MAX_VALUE
            SwordVersification.allBooks.forEachIndexed { idx, book ->
                val target = book.name.lowercase().replace(" ", "")
                val d = minOf(
                    levenshtein(norm, target.take(norm.length.coerceAtMost(target.length))),
                    levenshtein(romanNorm, target.take(romanNorm.length.coerceAtMost(target.length))),
                )
                if (d < bestDist) {
                    bestDist = d
                    bestIdx = idx
                }
            }
            if (bestIdx >= 0 && bestDist <= 2) return bestIdx + 1
        }
        return null
    }

    private fun rankBooks(query: String): List<Int> {
        val norm = query.lowercase().replace(".", "").replace(Regex("\\s+"), "")
        return SwordVersification.allBooks.mapIndexed { idx, book ->
            val id = idx + 1
            val name = book.name.lowercase().replace(" ", "")
            val abbrev = book.abbrev.lowercase().replace(" ", "")
            val score = when {
                name == norm || abbrev == norm || extraAliases[norm] == id -> 0
                name.startsWith(norm) || abbrev.startsWith(norm) -> 1
                name.contains(norm) -> 2
                else -> 3 + levenshtein(norm, name.take((norm.length + 2).coerceAtMost(name.length)))
            }
            id to score
        }.filter { it.second <= 5 }.sortedBy { it.second }.map { it.first }
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = minOf(curr[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost)
            }
            val tmp = prev; prev = curr; curr = tmp
        }
        return prev[b.length]
    }
}
