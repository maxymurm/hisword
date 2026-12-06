package com.adventdigital.hisword.domain.usecase

import com.adventdigital.hisword.data.sword.osis.OsisTextFilter
import kotlin.math.min

/**
 * Full-featured offline search query engine with CrossWire JSword (`JS.10`), Xiphos (`XI.4`),
 * and BibleTime (`BT.4`) parity:
 * - Boolean operators: `AND`, `OR`, `NOT`, `+required`, `-exclude`
 * - Exact phrase & proximity: `"living water"`, `"grace truth"~5`
 * - Wildcard matching: `shep*`, `l?ve` (`*` and `?`)
 * - Per-term fuzzy (`word~`) and global Levenshtein fuzzy mode
 * - Leading inline passage range (`+[Gen-Deut]`, `-[Ps]`, `[Matt-John]`)
 * - Fielded queries: `strong:G26`, `morph:V-AAI-3S`, `heading:`, `note:`, `xref:`
 * - Script normalization (Hebrew niqqud/cantillation, Greek accents, Arabic harakat/Alef/Yeh)
 * - Regex mode & Ezra Extended Verse Boundaries
 */
object SearchEngine {

    sealed class Token {
        data class Word(val text: String, val negated: Boolean = false, val rawText: String = text) : Token()
        data class Phrase(val text: String, val negated: Boolean = false, val rawText: String = text) : Token()
        data class Proximity(val words: List<String>, val maxGap: Int, val negated: Boolean = false) : Token()
        data class Wildcard(val pattern: String, val regex: Regex, val negated: Boolean = false) : Token()
        data class Fuzzy(val text: String, val negated: Boolean = false) : Token()
        data class Fielded(val field: String, val value: String, val negated: Boolean = false) : Token()
        data object OrOp : Token()
    }

    data class ParsedQuery(
        val orGroups: List<List<Token>>,
        val highlightTerms: List<String>,
        val rangeExpression: String? = null,
        val excludeRange: Boolean = false,
    )

    data class VerseFields(
        val text: String,
        val heading: String = "",
        val note: String = "",
        val strongs: List<String> = emptyList(),
        val morphs: List<String> = emptyList(),
        val xrefs: List<String> = emptyList(),
    )

    /**
     * Normalize Hebrew/Greek/Arabic diacritics & orthographic variants for script-insensitive search.
     */
    fun normalizeScript(input: String): String {
        if (input.isEmpty()) return ""
        var out = OsisTextFilter.stripHebrewCantillation(input)
        out = OsisTextFilter.stripHebrewVowelPoints(out)
        out = OsisTextFilter.stripGreekAccents(out)
        out = Regex("[\u064B-\u065F\u0670\u0640]").replace(out, "")
        return out
            .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا').replace('ٱ', 'ا')
            .replace('ة', 'ه').replace('ى', 'ي').replace('ی', 'ي').replace('ک', 'ك')
    }

    fun normalizeStrongs(raw: String): String {
        val m = Regex("""^([HG])0*(\d+)$""", RegexOption.IGNORE_CASE).matchEntire(raw.trim()) ?: return raw.uppercase()
        return m.groupValues[1].uppercase() + m.groupValues[2].padStart(4, '0')
    }

    fun parse(rawQuery: String): ParsedQuery {
        var trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return ParsedQuery(emptyList(), emptyList())

        var rangeExpr: String? = null
        var excludeRange = false
        val rangeMatch = Regex("""^([+-])?\[([^\]]+)\]\s*(.*)$""").matchEntire(trimmed)
        if (rangeMatch != null) {
            excludeRange = rangeMatch.groupValues[1] == "-"
            rangeExpr = rangeMatch.groupValues[2].trim()
            trimmed = rangeMatch.groupValues[3].trim()
        }

        val rawTokens = mutableListOf<String>()
        val regex = Regex("""[+-]?"[^"]+"(?:~\d+)?|\S+""")
        for (m in regex.findAll(trimmed)) {
            rawTokens.add(m.value)
        }

        val groups = mutableListOf<MutableList<Token>>(mutableListOf())
        val highlights = mutableListOf<String>()
        var negateNext = false

        for (raw in rawTokens) {
            when (raw.uppercase()) {
                "AND" -> continue
                "OR" -> {
                    if (groups.last().isNotEmpty()) groups.add(mutableListOf())
                    negateNext = false
                    continue
                }
                "NOT" -> {
                    negateNext = true
                    continue
                }
            }

            val isNegated = negateNext || (raw.startsWith("-") && raw.length > 1)
            negateNext = false
            val cleaned = when {
                raw.startsWith("-") && raw.length > 1 -> raw.substring(1)
                raw.startsWith("+") && raw.length > 1 -> raw.substring(1)
                else -> raw
            }

            val proxMatch = Regex("""^"([^"]+)"~(\d+)$""").matchEntire(cleaned)
            val fieldMatch = Regex("""^(strong|strongs|lemma|morph|heading|note|footnote|xref):(.+)$""", RegexOption.IGNORE_CASE).matchEntire(cleaned)

            val token: Token = when {
                proxMatch != null -> {
                    val words = proxMatch.groupValues[1].trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
                    val slop = proxMatch.groupValues[2].toIntOrNull()?.coerceAtLeast(1) ?: 3
                    if (!isNegated) highlights.addAll(words)
                    Token.Proximity(words.map { it.lowercase() }, slop, isNegated)
                }
                fieldMatch != null -> {
                    val rawField = fieldMatch.groupValues[1].lowercase()
                    val normField = when (rawField) {
                        "strongs", "lemma" -> "strong"
                        "footnote" -> "note"
                        else -> rawField
                    }
                    val v = fieldMatch.groupValues[2].trim('"')
                    Token.Fielded(normField, if (normField == "strong") normalizeStrongs(v) else v.lowercase(), isNegated)
                }
                cleaned.startsWith("\"") && cleaned.endsWith("\"") && cleaned.length >= 2 -> {
                    val phrase = cleaned.substring(1, cleaned.length - 1).trim()
                    if (!isNegated && phrase.isNotEmpty()) highlights.add(phrase)
                    Token.Phrase(phrase.lowercase(), isNegated, rawText = phrase)
                }
                cleaned.endsWith("~") && cleaned.length > 2 -> {
                    val base = cleaned.dropLast(1)
                    if (!isNegated) highlights.add(base)
                    Token.Fuzzy(base.lowercase(), isNegated)
                }
                cleaned.contains('*') || cleaned.contains('?') -> {
                    val sb = StringBuilder("\\b")
                    for (ch in cleaned) {
                        when (ch) {
                            '*' -> sb.append(".*")
                            '?' -> sb.append(".")
                            else -> sb.append(Regex.escape(ch.toString()))
                        }
                    }
                    sb.append("\\b")
                    val rx = Regex(sb.toString(), RegexOption.IGNORE_CASE)
                    val base = cleaned.replace("*", "").replace("?", "")
                    if (!isNegated && base.length >= 2) highlights.add(base)
                    Token.Wildcard(cleaned.lowercase(), rx, isNegated)
                }
                else -> {
                    if (!isNegated && cleaned.isNotEmpty()) highlights.add(cleaned)
                    Token.Word(cleaned.lowercase(), isNegated, rawText = cleaned)
                }
            }
            groups.last().add(token)
        }

        return ParsedQuery(
            orGroups = groups.filter { it.isNotEmpty() },
            highlightTerms = highlights.distinct(),
            rangeExpression = rangeExpr,
            excludeRange = excludeRange,
        )
    }

    fun matches(
        text: String,
        query: ParsedQuery,
        fuzzy: Boolean = false,
        wholeWord: Boolean = false,
        caseSensitive: Boolean = false,
    ): Boolean = matchesFields(VerseFields(text = text), query, fuzzy, wholeWord, caseSensitive)

    fun matchesFields(
        fields: VerseFields,
        query: ParsedQuery,
        fuzzy: Boolean = false,
        wholeWord: Boolean = false,
        caseSensitive: Boolean = false,
    ): Boolean {
        if (query.orGroups.isEmpty()) return false
        val normalized = normalizeScript(fields.text)
        val targetText = if (caseSensitive) normalized else normalized.lowercase()
        val words = targetText.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
        val wordSet = if (wholeWord) words.toHashSet() else emptySet()

        return query.orGroups.any { andGroup ->
            andGroup.all { token ->
                val hit = when (token) {
                    is Token.Phrase -> {
                        val needle = if (caseSensitive) normalizeScript(token.rawText) else normalizeScript(token.text)
                        if (wholeWord) Regex("\\b${Regex.escape(needle)}\\b").containsMatchIn(targetText) else targetText.contains(needle)
                    }
                    is Token.Proximity -> matchesProximity(words, token.words, token.maxGap)
                    is Token.Wildcard -> token.regex.containsMatchIn(targetText)
                    is Token.Fuzzy -> {
                        val needle = normalizeScript(token.text)
                        val maxDist = if (needle.length >= 7) 2 else 1
                        words.any { w -> w == needle || levenshtein(w, needle) <= maxDist }
                    }
                    is Token.Fielded -> when (token.field) {
                        "strong" -> fields.strongs.any { normalizeStrongs(it) == token.value }
                        "morph" -> fields.morphs.any { it.lowercase().contains(token.value) }
                        "heading" -> normalizeScript(fields.heading).lowercase().contains(token.value)
                        "note" -> normalizeScript(fields.note).lowercase().contains(token.value)
                        "xref" -> fields.xrefs.any { it.lowercase().contains(token.value) }
                        else -> targetText.contains(token.value)
                    }
                    is Token.Word -> {
                        val needle = if (caseSensitive) normalizeScript(token.rawText) else normalizeScript(token.text)
                        val directHit = if (wholeWord) needle in wordSet else targetText.contains(needle)
                        if (directHit) {
                            true
                        } else if (fuzzy && needle.length >= 4) {
                            val maxDist = if (needle.length >= 7) 2 else 1
                            words.any { w -> levenshtein(w, needle) <= maxDist }
                        } else {
                            false
                        }
                    }
                    Token.OrOp -> true
                }
                val negated = when (token) {
                    is Token.Word -> token.negated
                    is Token.Phrase -> token.negated
                    is Token.Proximity -> token.negated
                    is Token.Wildcard -> token.negated
                    is Token.Fuzzy -> token.negated
                    is Token.Fielded -> token.negated
                    Token.OrOp -> false
                }
                if (negated) !hit else hit
            }
        }
    }

    fun matchesRegex(text: String, pattern: String, caseSensitive: Boolean = false): Boolean =
        runCatching {
            val opts = if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
            Regex(pattern, opts).containsMatchIn(text)
        }.getOrDefault(false)

    private fun matchesProximity(words: List<String>, targets: List<String>, maxGap: Int): Boolean {
        if (targets.size < 2 || words.isEmpty()) return targets.all { t -> words.any { it == t } }
        val firstPositions = words.indices.filter { words[it] == targets[0] }
        for (startPos in firstPositions) {
            var cur = startPos
            var ok = true
            for (ti in 1 until targets.size) {
                val nextTarget = targets[ti]
                val found = ((cur + 1)..minOf(words.lastIndex, cur + maxGap + 1)).firstOrNull { words[it] == nextTarget }
                if (found == null) {
                    ok = false
                    break
                }
                cur = found
            }
            if (ok) return true
        }
        return false
    }

    fun matchesExtended(
        verseText: String,
        nextVerseText: String?,
        query: ParsedQuery,
        fuzzy: Boolean = false,
        wholeWord: Boolean = false,
        caseSensitive: Boolean = false,
    ): Boolean {
        if (matches(verseText, query, fuzzy, wholeWord, caseSensitive)) return true
        if (nextVerseText.isNullOrBlank()) return false
        return matches("$verseText $nextVerseText", query, fuzzy, wholeWord, caseSensitive)
    }

    fun findHighlightRanges(text: String, highlightTerms: List<String>): List<IntRange> {
        if (highlightTerms.isEmpty() || text.isEmpty()) return emptyList()
        val lower = text.lowercase()
        val ranges = mutableListOf<IntRange>()
        for (term in highlightTerms) {
            val needle = term.lowercase()
            if (needle.isEmpty()) continue
            var idx = lower.indexOf(needle)
            while (idx >= 0) {
                ranges.add(idx until (idx + needle.length))
                idx = lower.indexOf(needle, idx + needle.length)
            }
        }
        return ranges.sortedBy { it.first }
    }

    fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }
}
