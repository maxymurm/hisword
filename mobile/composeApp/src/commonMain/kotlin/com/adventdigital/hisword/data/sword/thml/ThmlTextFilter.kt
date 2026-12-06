package com.adventdigital.hisword.data.sword.thml

import com.adventdigital.hisword.data.sword.osis.OsisTextFilter

object ThmlTextFilter {
    private val scripRefRegex = Regex("""<scripRef[^>]*>(.*?)</scripRef>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val syncTagRegex = Regex("""<sync\s+([^>]*)/?>""", RegexOption.IGNORE_CASE)
    private val noteRegex = Regex("""<note[^>]*>(.*?)</note>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val addedRegex = Regex("""<added>(.*?)</added>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val fontColorRedRegex = Regex("""<font\s+color=["']red["'][^>]*>(.*?)</font>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val htmlTagRegex = Regex("""<[^>]+>""")

    fun stripMarkup(thmlText: String): String {
        if (thmlText.isBlank()) return ""
        if (!thmlText.contains('<') && !thmlText.contains('&')) return thmlText.trim()

        var text = thmlText
        text = scripRefRegex.replace(text, "$1")
        text = syncTagRegex.replace(text, "")
        text = noteRegex.replace(text, "")
        text = addedRegex.replace(text, "$1")
        text = fontColorRedRegex.replace(text, "$1")
        text = htmlTagRegex.replace(text, "")
        text = OsisTextFilter.decodeXmlEntities(text)
        return text.replace(Regex("\\s+"), " ").trim()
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
