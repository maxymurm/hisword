package com.adventdigital.hisword.domain.usecase

import kotlin.math.min

/**
 * Full-featured offline search query engine supporting:
 * - Boolean operators: `AND`, `OR`, `NOT`, `-exclude`
 * - Exact phrase matching: `"living water"`
 * - Wildcard prefix/suffix matching: `shep*`, `*faith*`
 * - Levenshtein fuzzy matching for typo tolerance (`fuzzy = true`)
 * - Match span highlighting for UI rendering
 */
object SearchEngine {

    sealed class Token {
        data class Word(val text: String, val negated: Boolean = false, val rawText: String = text) : Token()
        data class Phrase(val text: String, val negated: Boolean = false, val rawText: String = text) : Token()
        data class Wildcard(val pattern: String, val regex: Regex, val negated: Boolean = false) : Token()
        data object OrOp : Token()
    }

    data class ParsedQuery(
        val orGroups: List<List<Token>>,
        val highlightTerms: List<String>,
    )

    fun parse(rawQuery: String): ParsedQuery {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return ParsedQuery(emptyList(), emptyList())

        val rawTokens = mutableListOf<String>()
        val regex = Regex("""-?"[^"]+"|\S+""")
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
            val cleaned = if (raw.startsWith("-") && raw.length > 1) raw.substring(1) else raw

            val token = when {
                cleaned.startsWith("\"") && cleaned.endsWith("\"") && cleaned.length >= 2 -> {
                    val phrase = cleaned.substring(1, cleaned.length - 1).trim()
                    if (!isNegated && phrase.isNotEmpty()) highlights.add(phrase)
                    Token.Phrase(phrase.lowercase(), isNegated, rawText = phrase)
                }
                cleaned.contains('*') -> {
                    val escaped = cleaned.split('*').joinToString(".*") { Regex.escape(it) }
                    val rx = Regex("\\b$escaped\\b", RegexOption.IGNORE_CASE)
                    val base = cleaned.replace("*", "")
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
        )
    }

    fun matches(
        text: String,
        query: ParsedQuery,
        fuzzy: Boolean = false,
        wholeWord: Boolean = false,
        caseSensitive: Boolean = false,
    ): Boolean {
        if (query.orGroups.isEmpty()) return false
        val targetText = if (caseSensitive) text else text.lowercase()
        val words = if (fuzzy || wholeWord) {
            targetText.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
        } else {
            emptyList()
        }
        val wordSet = if (wholeWord) words.toHashSet() else emptySet()

        return query.orGroups.any { andGroup ->
            andGroup.all { token ->
                val hit = when (token) {
                    is Token.Phrase -> {
                        val needle = if (caseSensitive) token.rawText else token.text
                        if (wholeWord) {
                            Regex("\\b${Regex.escape(needle)}\\b").containsMatchIn(targetText)
                        } else {
                            targetText.contains(needle)
                        }
                    }
                    is Token.Wildcard -> token.regex.containsMatchIn(targetText)
                    is Token.Word -> {
                        val needle = if (caseSensitive) token.rawText else token.text
                        val directHit = if (wholeWord) {
                            needle in wordSet
                        } else {
                            targetText.contains(needle)
                        }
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
                    is Token.Wildcard -> token.negated
                    Token.OrOp -> false
                }
                if (negated) !hit else hit
            }
        }
    }

    /**
     * Ezra Extended Verse Boundaries search: matches multi-word queries spanning two adjacent verses.
     */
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
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            curr.copyInto(prev)
        }
        return prev[b.length]
    }
}
