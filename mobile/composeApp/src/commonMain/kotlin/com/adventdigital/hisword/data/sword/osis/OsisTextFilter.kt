package com.adventdigital.hisword.data.sword.osis

object OsisTextFilter {

    enum class VariantMode { PRIMARY, SECONDARY, ALL }

    fun decodeXmlEntities(text: String): String {
        if ('&' !in text) return text
        var out = text
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&nbsp;", " ")
        out = Regex("""&#x([0-9a-fA-F]+);""").replace(out) { m ->
            m.groupValues[1].toIntOrNull(16)?.toChar()?.toString() ?: m.value
        }
        out = Regex("""&#(\d+);""").replace(out) { m ->
            m.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: m.value
        }
        return out
    }

    /**
     * Filter OSIS textual variants (`<seg type="x-variant" subType="x-1|x-2">`) per JSword `JS.8` / Xiphos `XI.7`.
     */
    fun filterVariants(osisText: String, mode: VariantMode = VariantMode.PRIMARY, sigla: List<String> = emptyList()): String {
        if (!osisText.contains("x-variant", ignoreCase = true)) return osisText
        val regex = Regex(
            """<seg\s+([^>]*type=["']x-variant["'][^>]*)>(.*?)</seg>""",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        )
        return regex.replace(osisText) { m ->
            val attrs = m.groupValues[1]
            val inner = m.groupValues[2]
            val subType = Regex("""subType=["']x-(\d+)["']""", RegexOption.IGNORE_CASE)
                .find(attrs)?.groupValues?.get(1) ?: ""
            when (mode) {
                VariantMode.PRIMARY -> if (subType.isEmpty() || subType == "1") inner else ""
                VariantMode.SECONDARY -> if (subType == "2") inner else ""
                VariantMode.ALL -> {
                    val idx = subType.toIntOrNull()?.coerceAtLeast(1) ?: 1
                    val label = sigla.getOrNull(idx - 1) ?: idx.toString()
                    "[$label: $inner] "
                }
            }
        }
    }

    fun stripMarkup(
        osisText: String,
        variantMode: VariantMode = VariantMode.PRIMARY,
        preserveLineBreaks: Boolean = false,
    ): String {
        if (osisText.isBlank()) return ""
        val preFiltered = filterVariants(osisText, variantMode)
        if (!preFiltered.contains('<') && !preFiltered.contains('&')) {
            return if (preserveLineBreaks) normalizeMultiline(preFiltered) else preFiltered.replace(Regex("\\s+"), " ").trim()
        }

        val result = StringBuilder(preFiltered.length)
        var i = 0
        var inTag = false
        val tagName = StringBuilder()
        var readingTagName = false
        var skipContent = false
        var skipTagDepth = 0

        fun appendParagraphBreak() {
            if (!preserveLineBreaks) {
                if (result.isNotEmpty() && result.last() != ' ' && result.last() != '\n') result.append(' ')
                return
            }
            if (result.isEmpty()) return
            if (result.endsWith("\n\n")) return
            if (result.endsWith("\n")) result.append('\n') else result.append("\n\n")
        }

        fun appendLineBreak() {
            if (!preserveLineBreaks) {
                if (result.isNotEmpty() && result.last() != ' ' && result.last() != '\n') result.append(' ')
                return
            }
            if (result.isEmpty() || result.endsWith("\n")) return
            result.append('\n')
        }

        while (i < preFiltered.length) {
            val c = preFiltered[i]

            if (c == '<') {
                inTag = true
                readingTagName = true
                tagName.clear()
                i++
                continue
            }

            if (inTag) {
                if (c == '>') {
                    inTag = false
                    readingTagName = false
                    val tag = tagName.toString().trim()
                    val tagLower = tag.lowercase()
                    val isSelfClosing = tag.endsWith("/")
                    val isClosing = tagLower.startsWith("/")
                    val baseName = tagLower.removePrefix("/").substringBefore(' ').substringBefore('/').trim()

                    if (baseName == "note") {
                        if (!isSelfClosing) {
                            if (!isClosing) {
                                skipContent = true
                                skipTagDepth++
                            } else if (skipContent) {
                                skipTagDepth--
                                if (skipTagDepth <= 0) {
                                    skipContent = false
                                    skipTagDepth = 0
                                }
                            }
                        }
                    } else if (!skipContent) {
                        when (baseName) {
                            "lb" -> appendLineBreak()
                            "milestone" -> {
                                if (tagLower.contains("type=\"x-p\"") || tagLower.contains("type='x-p'")) {
                                    appendParagraphBreak()
                                } else if (tagLower.contains("type=\"line\"") || tagLower.contains("type='line'")) {
                                    appendLineBreak()
                                }
                            }
                            "p", "title", "titlepage", "lg", "list", "table" -> appendParagraphBreak()
                            "div" -> {
                                if (tagLower.contains("paragraph") || tagLower.contains("x-p") ||
                                    tagLower.contains("section") || tagLower.contains("entry") ||
                                    tagLower.contains("introduction") || isClosing
                                ) {
                                    appendParagraphBreak()
                                }
                            }
                            "l", "row" -> appendLineBreak()
                            "item" -> {
                                if (!isClosing) {
                                    appendLineBreak()
                                    if (preserveLineBreaks) result.append("• ")
                                } else {
                                    appendLineBreak()
                                }
                            }
                            "cell" -> {
                                if (result.isNotEmpty() && result.last() != ' ' && result.last() != '\n') {
                                    result.append("  ")
                                }
                            }
                            "q" -> {
                                if (isSelfClosing) {
                                    val marker = Regex("""marker=["']([^"']*)["']""", RegexOption.IGNORE_CASE)
                                        .find(tag)?.groupValues?.get(1)
                                    if (!marker.isNullOrEmpty()) {
                                        result.append(marker)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (readingTagName) {
                        tagName.append(c)
                    }
                }
                i++
                continue
            }

            if (!skipContent) {
                // Inside OSIS XML, raw source newlines are soft-wrap whitespace; real breaks come from tags
                result.append(if (c == '\r' || c == '\n') ' ' else c)
            }
            i++
        }

        val decoded = decodeXmlEntities(result.toString())
        return if (preserveLineBreaks) {
            normalizeMultiline(decoded)
        } else {
            decoded.replace(Regex("\\s+"), " ").trim()
        }
    }

    internal fun normalizeMultiline(text: String): String {
        return text
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .split('\n')
            .joinToString("\n") { line -> line.replace(Regex("[ \\t]+"), " ").trim() }
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    fun extractWithStrongs(osisText: String): String {
        if (osisText.isBlank()) return ""
        if (!osisText.contains('<')) return osisText.trim()

        val result = StringBuilder(osisText.length)
        var i = 0
        var inTag = false
        var tagContent = StringBuilder()
        var currentLemma: String? = null
        var skipNote = false
        var noteDepth = 0

        while (i < osisText.length) {
            val c = osisText[i]

            if (c == '<') {
                inTag = true
                tagContent.clear()
                i++
                continue
            }

            if (inTag) {
                if (c == '>') {
                    inTag = false
                    val tag = tagContent.toString()
                    val tagLower = tag.lowercase()

                    if (tagLower.startsWith("w ")) {
                        val lemmaMatch = Regex("""lemma="([^"]+)"""").find(tag)
                        currentLemma = lemmaMatch?.groupValues?.get(1)
                            ?.replace("strong:", "")
                            ?.replace("Strong:", "")
                    } else if (tagLower == "/w") {
                        if (currentLemma != null) {
                            result.append(" [$currentLemma]")
                            currentLemma = null
                        }
                    } else if (tagLower.startsWith("note") && !tagLower.startsWith("/")) {
                        skipNote = true
                        noteDepth = 1
                    } else if (tagLower.startsWith("/note")) {
                        noteDepth--
                        if (noteDepth <= 0) {
                            skipNote = false
                            noteDepth = 0
                        }
                    }
                } else {
                    tagContent.append(c)
                }
                i++
                continue
            }

            if (!skipNote) {
                result.append(c)
            }
            i++
        }

        return result.toString()
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun extractStrongsNumbers(osisText: String): List<String> {
        if (!osisText.contains("lemma")) return emptyList()

        val results = mutableListOf<String>()
        val regex = Regex("""lemma="([^"]+)"""")
        for (match in regex.findAll(osisText)) {
            val lemma = match.groupValues[1]
            for (ref in lemma.split(" ")) {
                val cleaned = ref.replace("strong:", "").replace("Strong:", "").trim()
                if (cleaned.isNotEmpty()) {
                    results.add(cleaned)
                }
            }
        }
        return results
    }

    data class OsisNote(
        val type: String,
        val text: String,
    )

    data class OsisCrossRef(
        val text: String,
        val osisRefs: List<String>,
    )

    data class DisplayOptions(
        val showRedLetter: Boolean = true,
        val showStrongs: Boolean = false,
        val showMorph: Boolean = false,
        val showFootnotes: Boolean = true,
        val showCrossRefs: Boolean = true,
        val showHeadings: Boolean = true,
        val showGlosses: Boolean = false,
        val stripHebrewVowelPoints: Boolean = false,
        val stripHebrewCantillation: Boolean = false,
        val stripGreekAccents: Boolean = false,
    )

    data class OsisWordSegment(
        val text: String,
        val strongs: List<String> = emptyList(),
        val morph: String? = null,
        val gloss: String? = null,
        val isRedLetter: Boolean = false,
        val isItalic: Boolean = false,
        val isDivineName: Boolean = false,
        val poetryLevel: Int = 0,
    )

    private val HEBREW_CANTILLATION_REGEX = Regex("[\u0591-\u05AF]")
    private val HEBREW_VOWEL_POINTS_REGEX = Regex("[\u05B0-\u05BC\u05BD\u05BF\u05C1\u05C2\u05C4\u05C5\u05C7]")
    private val RTL_LANGUAGE_CODES = setOf("he", "heb", "ar", "ara", "fa", "fas", "ur", "urd", "syr", "yi", "yid")

    fun isRtlLanguage(langCode: String?): Boolean {
        if (langCode.isNullOrBlank()) return false
        val primary = langCode.lowercase().substringBefore('-').substringBefore('_')
        return primary in RTL_LANGUAGE_CODES
    }

    fun stripHebrewCantillation(text: String): String = HEBREW_CANTILLATION_REGEX.replace(text, "")

    fun stripHebrewVowelPoints(text: String): String = HEBREW_VOWEL_POINTS_REGEX.replace(text, "")

    /**
     * Strip Greek polytonic diacritics/accents (monotonic + extended polytonic range U+1F00..U+1FFF)
     * in pure KMP without JVM-only Normalizer dependency.
     */
    fun stripGreekAccents(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            val mapped = when (ch) {
                'ά', 'ὰ', 'ᾶ', 'ἀ', 'ἁ', 'ἂ', 'ἃ', 'ἄ', 'ἅ', 'ἆ', 'ἇ', 'ᾀ', 'ᾁ', 'ᾂ', 'ᾃ', 'ᾄ', 'ᾅ', 'ᾆ', 'ᾇ', 'ᾰ', 'ᾱ', 'ᾲ', 'ᾳ', 'ᾴ', 'ᾷ' -> 'α'
                'Ά', 'Ὰ', 'Ἀ', 'Ἁ', 'Ἂ', 'Ἃ', 'Ἄ', 'Ἅ', 'Ἆ', 'Ἇ' -> 'Α'
                'έ', 'ὲ', 'ἐ', 'ἑ', 'ἒ', 'ἓ', 'ἔ', 'ἕ' -> 'ε'
                'Έ', 'Ὲ', 'Ἐ', 'Ἑ', 'Ἒ', 'Ἓ', 'Ἔ', 'Ἕ' -> 'Ε'
                'ή', 'ὴ', 'ῆ', 'ἠ', 'ἡ', 'ἢ', 'ἣ', 'ἤ', 'ἥ', 'ἦ', 'ἧ', 'ᾐ', 'ᾑ', 'ᾒ', 'ᾓ', 'ᾔ', 'ᾕ', 'ᾖ', 'ᾗ', 'ῂ', 'ῃ', 'ῄ', 'ῇ' -> 'η'
                'Ή', 'Ὴ', 'Ἠ', 'Ἡ', 'Ἢ', 'Ἣ', 'Ἤ', 'Ἥ', 'Ἦ', 'Ἧ' -> 'Η'
                'ί', 'ὶ', 'ῖ', 'ἰ', 'ἱ', 'ἲ', 'ἳ', 'ἴ', 'ἵ', 'ἶ', 'ἷ', 'ϊ', 'ΐ', 'ῒ', 'ῗ', 'ῐ', 'ῑ' -> 'ι'
                'Ί', 'Ὶ', 'Ἰ', 'Ἱ', 'Ἲ', 'Ἳ', 'Ἴ', 'Ἵ', 'Ἶ', 'Ἷ', 'Ϊ' -> 'Ι'
                'ό', 'ὸ', 'ὀ', 'ὁ', 'ὂ', 'ὃ', 'ὄ', 'ὅ' -> 'ο'
                'Ό', 'Ὸ', 'Ὀ', 'Ὁ', 'Ὂ', 'Ὃ', 'Ὄ', 'Ὅ' -> 'Ο'
                'ύ', 'ὺ', 'ῦ', 'ὐ', 'ὑ', 'ὒ', 'ὓ', 'ὔ', 'ὕ', 'ὖ', 'ὗ', 'ϋ', 'ΰ', 'ῢ', 'ῧ', 'ῠ', 'ῡ' -> 'υ'
                'Ύ', 'Ὺ', 'Ὑ', 'Ὓ', 'Ὕ', 'Ὗ', 'Ϋ' -> 'Υ'
                'ώ', 'ὼ', 'ῶ', 'ὠ', 'ὡ', 'ὢ', 'ὣ', 'ὤ', 'ὥ', 'ὦ', 'ὧ', 'ᾠ', 'ᾡ', 'ᾢ', 'ᾣ', 'ᾤ', 'ᾥ', 'ᾦ', 'ᾧ', 'ῲ', 'ῳ', 'ῴ', 'ῷ' -> 'ω'
                'Ώ', 'Ὼ', 'Ὠ', 'Ὡ', 'Ὢ', 'Ὣ', 'Ὤ', 'Ὥ', 'Ὦ', 'Ὧ' -> 'Ω'
                'ῤ', 'ῥ' -> 'ρ'
                'Ῥ' -> 'Ρ'
                else -> ch
            }
            // Also drop combining diacritical marks U+0300..U+036F
            if (mapped.code !in 0x0300..0x036F) {
                sb.append(mapped)
            }
        }
        return sb.toString()
    }

    fun applyDiacriticOptions(text: String, options: DisplayOptions): String {
        var out = text
        if (options.stripHebrewCantillation) out = stripHebrewCantillation(out)
        if (options.stripHebrewVowelPoints) out = stripHebrewVowelPoints(out)
        if (options.stripGreekAccents) out = stripGreekAccents(out)
        return out
    }

    /**
     * Extract section/pericope title from OSIS `<title>`.
     * Canonical Psalm titles (`type="psalm"` or `canonical="true"`) are ALWAYS returned even when
     * `showNonCanonicalHeadings` is false (Classic PocketSword behavior).
     */
    fun extractTitle(osisText: String, showNonCanonicalHeadings: Boolean = true): Pair<String, Boolean>? {
        val match = Regex("""<title([^>]*)>(.*?)</title>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)).find(osisText)
            ?: return null
        val attrs = match.groupValues[1].lowercase()
        val isCanonical = attrs.contains("type=\"psalm\"") || attrs.contains("canonical=\"true\"")
        if (!isCanonical && !showNonCanonicalHeadings) return null
        val titleText = stripMarkup(match.groupValues[2])
        return if (titleText.isNotBlank()) titleText to isCanonical else null
    }

    /**
     * Extract structured footnotes from OSIS `<note>` tags (excluding crossReference notes).
     */
    fun extractFootnotes(osisText: String): List<OsisNote> {
        if (!osisText.contains("<note", ignoreCase = true)) return emptyList()
        val notes = mutableListOf<OsisNote>()
        val regex = Regex("""<note(?:\s+([^>]*))?>(.*?)</note>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        for (match in regex.findAll(osisText)) {
            val attrs = match.groupValues[1]
            if (attrs.contains("crossReference", ignoreCase = true)) continue
            val type = Regex("""type="([^"]+)"""").find(attrs)?.groupValues?.get(1) ?: "footnote"
            val clean = stripMarkup(match.groupValues[2])
            if (clean.isNotBlank()) {
                notes.add(OsisNote(type = type, text = clean))
            }
        }
        return notes
    }

    /**
     * Extract structured cross-references from OSIS `<note type="crossReference">` tags.
     */
    fun extractCrossReferences(osisText: String): List<OsisCrossRef> {
        if (!osisText.contains("crossReference", ignoreCase = true)) return emptyList()
        val xrefs = mutableListOf<OsisCrossRef>()
        val noteRegex = Regex(
            """<note\s+[^>]*type="crossReference"[^>]*>(.*?)</note>""",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        )
        val refRegex = Regex("""osisRef="([^"]+)"""")
        for (match in noteRegex.findAll(osisText)) {
            val inner = match.groupValues[1]
            val refs = refRegex.findAll(inner).map { it.groupValues[1] }.toList()
            val clean = stripMarkup(inner)
            if (clean.isNotBlank() || refs.isNotEmpty()) {
                xrefs.add(OsisCrossRef(text = clean, osisRefs = refs))
            }
        }
        return xrefs
    }

    /**
     * Parse OSIS verse text into styled/tagged word segments (red-letter, italics,
     * divine name, Strong's lemma, and morphology) for rich inline rendering.
     */
    fun parseRichSegments(osisText: String, variantMode: VariantMode = VariantMode.PRIMARY): List<OsisWordSegment> {
        if (osisText.isBlank()) return emptyList()
        val filtered = filterVariants(osisText, variantMode)
        if (!filtered.contains('<')) return listOf(OsisWordSegment(decodeXmlEntities(filtered.trim())))

        val segments = mutableListOf<OsisWordSegment>()
        val buf = StringBuilder()
        var i = 0
        var inRedLetter = false
        var inItalic = false
        var inDivineName = false
        var inNote = false
        var noteDepth = 0
        var inTitle = false
        var currentStrongs: List<String> = emptyList()
        var currentMorph: String? = null
        var currentGloss: String? = null
        var poetryLevel = 0

        fun flush() {
            if (buf.isNotEmpty()) {
                segments.add(
                    OsisWordSegment(
                        text = decodeXmlEntities(buf.toString()),
                        strongs = currentStrongs,
                        morph = currentMorph,
                        gloss = currentGloss,
                        isRedLetter = inRedLetter,
                        isItalic = inItalic,
                        isDivineName = inDivineName,
                        poetryLevel = poetryLevel,
                    ),
                )
                buf.clear()
            }
        }

        while (i < filtered.length) {
            val c = filtered[i]
            if (c == '<') {
                val closeIdx = filtered.indexOf('>', i + 1)
                if (closeIdx == -1) break
                val rawTag = filtered.substring(i + 1, closeIdx).trim()
                val tagLower = rawTag.lowercase()
                val isSelfClosing = rawTag.endsWith("/")

                when {
                    tagLower.startsWith("note") && !isSelfClosing -> {
                        flush()
                        inNote = true
                        noteDepth++
                    }
                    tagLower.startsWith("/note") -> {
                        noteDepth = (noteDepth - 1).coerceAtLeast(0)
                        if (noteDepth == 0) inNote = false
                    }
                    tagLower.startsWith("title") && !isSelfClosing -> {
                        flush()
                        inTitle = true
                    }
                    tagLower.startsWith("/title") -> {
                        inTitle = false
                    }
                    !inNote && !inTitle && tagLower.startsWith("q ") && (tagLower.contains("who=\"jesus\"") || tagLower.contains("who='jesus'")) -> {
                        val marker = Regex("""marker=["']([^"']*)["']""", RegexOption.IGNORE_CASE).find(rawTag)?.groupValues?.get(1)
                        val isEnd = tagLower.contains("eid=")
                        if (isEnd && !marker.isNullOrEmpty()) buf.append(marker)
                        flush()
                        inRedLetter = !isEnd
                        if (!isEnd && !marker.isNullOrEmpty()) buf.append(marker)
                    }
                    !inNote && !inTitle && (tagLower == "/q" || (tagLower.startsWith("q ") && tagLower.contains("eid="))) -> {
                        val marker = Regex("""marker=["']([^"']*)["']""", RegexOption.IGNORE_CASE).find(rawTag)?.groupValues?.get(1)
                        if (!marker.isNullOrEmpty()) buf.append(marker)
                        flush()
                        inRedLetter = false
                    }
                    !inNote && !inTitle && tagLower.startsWith("q ") -> {
                        val marker = Regex("""marker=["']([^"']*)["']""", RegexOption.IGNORE_CASE).find(rawTag)?.groupValues?.get(1)
                        if (!marker.isNullOrEmpty()) buf.append(marker)
                    }
                    !inNote && !inTitle && tagLower.startsWith("transchange") && !isSelfClosing -> {
                        flush()
                        inItalic = true
                    }
                    !inNote && !inTitle && tagLower.startsWith("/transchange") -> {
                        flush()
                        inItalic = false
                    }
                    !inNote && !inTitle && tagLower.startsWith("divinename") && !isSelfClosing -> {
                        flush()
                        inDivineName = true
                    }
                    !inNote && !inTitle && tagLower.startsWith("/divinename") -> {
                        flush()
                        inDivineName = false
                    }
                    !inNote && !inTitle && tagLower.startsWith("w ") && !isSelfClosing -> {
                        flush()
                        val lemmaMatch = Regex("""lemma=["']([^"']+)["']""").find(rawTag)
                        currentStrongs = lemmaMatch?.groupValues?.get(1)
                            ?.split(" ")
                            ?.map { it.replace("strong:", "", ignoreCase = true).trim() }
                            ?.filter { it.isNotEmpty() }
                            ?: emptyList()
                        currentMorph = Regex("""morph=["']([^"']+)["']""").find(rawTag)?.groupValues?.get(1)
                        currentGloss = Regex("""gloss=["']([^"']+)["']""").find(rawTag)?.groupValues?.get(1)
                    }
                    !inNote && !inTitle && tagLower == "/w" -> {
                        flush()
                        currentStrongs = emptyList()
                        currentMorph = null
                        currentGloss = null
                    }
                    !inNote && !inTitle && ((tagLower == "l" || tagLower.startsWith("l ")) && (!isSelfClosing || tagLower.contains("sid="))) -> {
                        flush()
                        val lvl = Regex("""level=["'](\d+)["']""").find(rawTag)?.groupValues?.get(1)?.toIntOrNull() ?: 1
                        poetryLevel = lvl
                        if (segments.isNotEmpty()) buf.append("\n${"  ".repeat(lvl)}")
                    }
                    !inNote && !inTitle && (tagLower == "/l" || (tagLower.startsWith("l ") && tagLower.contains("eid="))) -> {
                        flush()
                        poetryLevel = 0
                    }
                    !inNote && !inTitle && (tagLower.startsWith("lb") || tagLower.startsWith("milestone")) -> {
                        buf.append(' ')
                    }
                }
                i = closeIdx + 1
                continue
            }

            if (!inNote && !inTitle) {
                buf.append(c)
            }
            i++
        }
        flush()
        return segments
    }
}
