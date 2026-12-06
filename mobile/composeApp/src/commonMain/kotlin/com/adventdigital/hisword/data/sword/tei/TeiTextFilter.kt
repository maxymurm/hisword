package com.adventdigital.hisword.data.sword.tei

import com.adventdigital.hisword.data.sword.osis.OsisTextFilter

object TeiTextFilter {
    private val entryRegex = Regex("""</?entry(?:Free)?[^>]*>""", RegexOption.IGNORE_CASE)
    private val orthRegex = Regex("""<orth[^>]*>(.*?)</orth>""", RegexOption.DOT_MATCHES_ALL)
    private val pronRegex = Regex("""<pron[^>]*>(.*?)</pron>""", RegexOption.DOT_MATCHES_ALL)
    private val usgRegex = Regex("""<usg[^>]*>(.*?)</usg>""", RegexOption.DOT_MATCHES_ALL)
    private val gramPosRegex = Regex("""<gram\s+type=["']pos["'][^>]*>(.*?)</gram>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val senseWithNRegex = Regex("""<sense\s+n=["']([^"']*)["'][^>]*>""", RegexOption.DOT_MATCHES_ALL)
    private val refRegex = Regex("""<ref[^>]*>(.*?)</ref>""", RegexOption.DOT_MATCHES_ALL)
    private val etymRegex = Regex("""<etym[^>]*>(.*?)</etym>""", RegexOption.DOT_MATCHES_ALL)
    private val noteRegex = Regex("""<note[^>]*>(.*?)</note>""", RegexOption.DOT_MATCHES_ALL)
    private val htmlTagRegex = Regex("""<[^>]+>""")

    fun stripMarkup(teiText: String): String {
        if (teiText.isBlank()) return ""
        if (!teiText.contains('<') && !teiText.contains('&')) return teiText.trim()

        var text = teiText
        text = entryRegex.replace(text, "")
        text = orthRegex.replace(text, "$1 ")
        text = pronRegex.replace(text) { "[${it.groupValues[1]}] " }
        text = usgRegex.replace(text) { "(${it.groupValues[1]}) " }
        text = gramPosRegex.replace(text) { "${it.groupValues[1]} " }
        text = senseWithNRegex.replace(text) { "${it.groupValues[1]}. " }
        text = refRegex.replace(text, "$1")
        text = etymRegex.replace(text) { "[Etym: ${it.groupValues[1]}] " }
        text = noteRegex.replace(text) { "(${it.groupValues[1]}) " }
        text = htmlTagRegex.replace(text, " ")
        text = OsisTextFilter.decodeXmlEntities(text)
        return text.replace(Regex("\\s+"), " ").trim()
    }
}
