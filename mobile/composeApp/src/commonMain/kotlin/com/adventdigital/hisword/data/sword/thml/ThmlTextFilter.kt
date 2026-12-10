package com.adventdigital.hisword.data.sword.thml

import com.adventdigital.hisword.data.sword.osis.OsisTextFilter

object ThmlTextFilter {
    private val scripRefRegex = Regex("""<scripRef[^>]*>(.*?)</scripRef>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val syncTagRegex = Regex("""<sync\s+([^>]*)/?>""", RegexOption.IGNORE_CASE)
    private val noteRegex = Regex("""<note[^>]*>(.*?)</note>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val addedRegex = Regex("""<added>(.*?)</added>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val fontColorRedRegex = Regex("""<font\s+color=["']red["'][^>]*>(.*?)</font>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val htmlTagRegex = Regex("""<[^>]+>""")

    private val blockTagRegex = Regex("""</?(?:p|h[1-6]|div\d*|blockquote|scripture|argument|ul|ol|table|pb|hr)\b[^>]*>""", RegexOption.IGNORE_CASE)
    private val lineTagRegex = Regex("""<br\s*/?>|</?(?:l|lg|verse|tr)\b[^>]*>""", RegexOption.IGNORE_CASE)
    private val listItemOpenRegex = Regex("""<li\b[^>]*>""", RegexOption.IGNORE_CASE)
    private val cellTagRegex = Regex("""</?(?:td|th)\b[^>]*>""", RegexOption.IGNORE_CASE)
    private val hasStructuralMarkupRegex = Regex("""<(?:p|br|h[1-6]|div\d*|blockquote|ul|ol|li|table|l|lg)\b""", RegexOption.IGNORE_CASE)

    fun stripMarkup(thmlText: String, preserveLineBreaks: Boolean = false): String {
        if (thmlText.isBlank()) return ""
        if (!thmlText.contains('<') && !thmlText.contains('&')) {
            return if (preserveLineBreaks) OsisTextFilter.normalizeMultiline(thmlText) else thmlText.replace(Regex("\\s+"), " ").trim()
        }

        var text = thmlText
        val hasBlockTags = hasStructuralMarkupRegex.containsMatchIn(text)
        if (hasBlockTags) {
            // In HTML/ThML with explicit block tags, raw source newlines are soft-wrap whitespace
            text = text.replace('\r', ' ').replace('\n', ' ')
        }
        text = scripRefRegex.replace(text, "$1")
        text = syncTagRegex.replace(text, "")
        text = noteRegex.replace(text, "")
        text = addedRegex.replace(text, "$1")
        text = fontColorRedRegex.replace(text, "$1")
        if (preserveLineBreaks) {
            text = blockTagRegex.replace(text, "\n\n")
            text = listItemOpenRegex.replace(text, "\n• ")
            text = lineTagRegex.replace(text, "\n")
            text = cellTagRegex.replace(text, "  ")
        } else {
            text = blockTagRegex.replace(text, " ")
            text = listItemOpenRegex.replace(text, " ")
            text = lineTagRegex.replace(text, " ")
            text = cellTagRegex.replace(text, " ")
        }
        text = htmlTagRegex.replace(text, "")
        text = OsisTextFilter.decodeXmlEntities(text)
        return if (preserveLineBreaks) {
            OsisTextFilter.normalizeMultiline(text)
        } else {
            text.replace(Regex("\\s+"), " ").trim()
        }
    }

    fun extractWithStrongs(thmlText: String): String {
        if (thmlText.isBlank()) return ""
        if (!thmlText.contains('<') && !thmlText.contains('&')) return thmlText.trim()

        var text = thmlText
        text = scripRefRegex.replace(text, "$1")
        text = syncTagRegex.replace(text) { m ->
            val attrs = m.groupValues[1]
            val isStrongs = Regex("""type=["']Strongs["']""", RegexOption.IGNORE_CASE).containsMatchIn(attrs)
            val value = Regex("""value=["']([HGT]?\d+)["']""", RegexOption.IGNORE_CASE).find(attrs)?.groupValues?.get(1)
            if (isStrongs && value != null) " [$value]" else ""
        }
        text = noteRegex.replace(text, "")
        text = addedRegex.replace(text, "$1")
        text = fontColorRedRegex.replace(text, "$1")
        text = htmlTagRegex.replace(text, "")
        text = OsisTextFilter.decodeXmlEntities(text)
        return text.replace(Regex("\\s+"), " ").trim()
    }

    fun extractStrongsNumbers(thmlText: String): List<String> =
        syncTagRegex.findAll(thmlText).mapNotNull { m ->
            val attrs = m.groupValues[1]
            if (!Regex("""type=["']Strongs["']""", RegexOption.IGNORE_CASE).containsMatchIn(attrs)) return@mapNotNull null
            Regex("""value=["']([HGT]?\d+)["']""", RegexOption.IGNORE_CASE).find(attrs)?.groupValues?.get(1)
        }.toList()

    fun extractFootnotes(thmlText: String): List<String> =
        noteRegex.findAll(thmlText).mapNotNull { m ->
            OsisTextFilter.decodeXmlEntities(htmlTagRegex.replace(m.groupValues[1], "")).trim().ifEmpty { null }
        }.toList()
}
