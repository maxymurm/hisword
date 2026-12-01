package com.adventdigital.hisword.data.sword.osis

object OsisTextFilter {

    fun stripMarkup(osisText: String): String {
        if (osisText.isBlank()) return ""
        if (!osisText.contains('<')) return osisText.trim()

        val result = StringBuilder(osisText.length)
        var i = 0
        var inTag = false
        var tagName = StringBuilder()
        var readingTagName = false
        var skipContent = false
        var skipTagDepth = 0

        while (i < osisText.length) {
            val c = osisText[i]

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

                    if (tag.endsWith("/")) {
                        if (tagLower.startsWith("lb") || tagLower.startsWith("milestone")) {
                            if (result.isNotEmpty() && result.last() != '\n' && result.last() != ' ') {
                                result.append(' ')
                            }
                        }
                    } else if (tagLower.startsWith("note") && !tagLower.startsWith("/note")) {
                        skipContent = true
                        skipTagDepth = 1
                    } else if (tagLower.startsWith("/note") && skipContent) {
                        skipTagDepth--
                        if (skipTagDepth <= 0) {
                            skipContent = false
                            skipTagDepth = 0
                        }
                    } else if (tagLower.startsWith("p") || tagLower.startsWith("l ") ||
                        tagLower.startsWith("l>") || tagLower == "lg" ||
                        tagLower.startsWith("title") || tagLower == "div"
                    ) {
                        if (result.isNotEmpty() && result.last() != ' ' && result.last() != '\n') {
                            result.append(' ')
                        }
                    } else if (tagLower.startsWith("/p") || tagLower.startsWith("/l") ||
                        tagLower.startsWith("/title") || tagLower.startsWith("/div")
                    ) {
                        if (result.isNotEmpty() && result.last() != ' ' && result.last() != '\n') {
                            result.append(' ')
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
                result.append(c)
            }
            i++
        }

        return result.toString()
            .replace(Regex("\\s+"), " ")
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

    data class OsisWordSegment(
        val text: String,
        val strongs: List<String> = emptyList(),
        val morph: String? = null,
        val isRedLetter: Boolean = false,
        val isItalic: Boolean = false,
        val isDivineName: Boolean = false,
    )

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
    fun parseRichSegments(osisText: String): List<OsisWordSegment> {
        if (osisText.isBlank()) return emptyList()
        if (!osisText.contains('<')) return listOf(OsisWordSegment(osisText.trim()))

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

        fun flush() {
            if (buf.isNotEmpty()) {
                segments.add(
                    OsisWordSegment(
                        text = buf.toString(),
                        strongs = currentStrongs,
                        morph = currentMorph,
                        isRedLetter = inRedLetter,
                        isItalic = inItalic,
                        isDivineName = inDivineName,
                    ),
                )
                buf.clear()
            }
        }

        while (i < osisText.length) {
            val c = osisText[i]
            if (c == '<') {
                val closeIdx = osisText.indexOf('>', i + 1)
                if (closeIdx == -1) break
                val rawTag = osisText.substring(i + 1, closeIdx).trim()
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
                    !inNote && !inTitle && tagLower.startsWith("q ") && tagLower.contains("who=\"jesus\"") -> {
                        flush()
                        inRedLetter = !tagLower.contains("eid=")
                    }
                    !inNote && !inTitle && (tagLower == "/q" || (tagLower.startsWith("q ") && tagLower.contains("eid="))) -> {
                        flush()
                        inRedLetter = false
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
                        val lemmaMatch = Regex("""lemma="([^"]+)"""").find(rawTag)
                        currentStrongs = lemmaMatch?.groupValues?.get(1)
                            ?.split(" ")
                            ?.map { it.replace("strong:", "", ignoreCase = true).trim() }
                            ?.filter { it.isNotEmpty() }
                            ?: emptyList()
                        currentMorph = Regex("""morph="([^"]+)"""").find(rawTag)?.groupValues?.get(1)
                    }
                    !inNote && !inTitle && tagLower == "/w" -> {
                        flush()
                        currentStrongs = emptyList()
                        currentMorph = null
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
