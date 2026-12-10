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

    private val lbRegex = Regex("""<(?:lb|br)\b[^>]*\/?>""", RegexOption.IGNORE_CASE)
    private val blockBreakRegex = Regex("""</?(?:p|form|div\d?|table)\b[^>]*>""", RegexOption.IGNORE_CASE)
    private val lineBreakBlockRegex = Regex("""</?(?:sense|def|etym|xr|row)\b[^>]*>""", RegexOption.IGNORE_CASE)
    private val itemOpenRegex = Regex("""<item\b[^>]*>""", RegexOption.IGNORE_CASE)

    fun stripMarkup(teiText: String, preserveLineBreaks: Boolean = false): String {
        if (teiText.isBlank()) return ""
        if (!teiText.contains('<') && !teiText.contains('&')) {
            return if (preserveLineBreaks) OsisTextFilter.normalizeMultiline(teiText) else teiText.replace(Regex("\\s+"), " ").trim()
        }

        // In TEI XML, source newlines are formatting whitespace; structural breaks come from tags
        var text = teiText.replace('\r', ' ').replace('\n', ' ')
        text = entryRegex.replace(text, "")
        text = orthRegex.replace(text, "$1 ")
        text = pronRegex.replace(text) { "[${it.groupValues[1]}] " }
        text = usgRegex.replace(text) { "(${it.groupValues[1]}) " }
        text = gramPosRegex.replace(text) { "${it.groupValues[1]} " }
        text = senseWithNRegex.replace(text) { m ->
            val n = m.groupValues[1].trim()
            val dot = if (n.isNotEmpty() && !n.endsWith(".") && !n.endsWith(")")) "." else ""
            if (preserveLineBreaks) "\n$n$dot " else "$n$dot "
        }
        text = refRegex.replace(text, "$1")
        text = etymRegex.replace(text) {
            if (preserveLineBreaks) "\n[Etym: ${it.groupValues[1]}]\n" else "[Etym: ${it.groupValues[1]}] "
        }
        text = noteRegex.replace(text) { "(${it.groupValues[1]}) " }
        if (preserveLineBreaks) {
            text = lbRegex.replace(text, "\n")
            text = itemOpenRegex.replace(text, "\n• ")
            text = blockBreakRegex.replace(text, "\n\n")
            text = lineBreakBlockRegex.replace(text, "\n")
        } else {
            text = lbRegex.replace(text, " ")
            text = itemOpenRegex.replace(text, " ")
            text = blockBreakRegex.replace(text, " ")
            text = lineBreakBlockRegex.replace(text, " ")
        }
        text = htmlTagRegex.replace(text, "")
        text = OsisTextFilter.decodeXmlEntities(text)
        return if (preserveLineBreaks) {
            OsisTextFilter.normalizeMultiline(text)
        } else {
            text.replace(Regex("\\s+"), " ").trim()
        }
    }
}
