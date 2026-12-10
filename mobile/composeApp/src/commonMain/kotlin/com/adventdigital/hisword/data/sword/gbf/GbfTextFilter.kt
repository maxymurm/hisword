package com.adventdigital.hisword.data.sword.gbf

object GbfTextFilter {
    private val footnoteRegex = Regex("<RF>(.*?)<Rf>", RegexOption.DOT_MATCHES_ALL)
    private val pairRegex = Regex("<(FI|FB|FR|FO|FS|FU|PP|JR)>(.*?)<[A-Z][a-z]>", RegexOption.DOT_MATCHES_ALL)
    private val titleRegex = Regex("<(TS|TT|TH|TP)>(.*?)<T[sthp]>", RegexOption.DOT_MATCHES_ALL)
    private val boundaryStrongsRegex = Regex("<WT?[GH]\\s*\\d+[-:][0-9a-zA-Z-]+>")
    private val strongsRegex = Regex("<W([HG])\\s*(\\d+)>")
    private val morphRegex = Regex("<WT[^>]*>")
    private val pairedCrossRefRegex = Regex("<RX\\s*[^>]*>(.*?)<Rx>", RegexOption.DOT_MATCHES_ALL)
    private val crossRefRegex = Regex("<RX\\s*([^>]*)>", RegexOption.DOT_MATCHES_ALL)
    private val remainingTagRegex = Regex("<[A-Z][A-Za-z0-9]*>")

    fun stripMarkup(gbfText: String, preserveLineBreaks: Boolean = false): String {
        if (gbfText.isBlank()) return ""
        if (!gbfText.contains('<')) {
            return if (preserveLineBreaks) {
                com.adventdigital.hisword.data.sword.osis.OsisTextFilter.normalizeMultiline(gbfText)
            } else {
                gbfText.replace(Regex("\\s+"), " ").trim()
            }
        }

        var text = gbfText
        text = footnoteRegex.replace(text, "")
        text = text.replace("<RB>", "")
        text = text.replace("<CG>", "\u0001GT\u0001").replace("<CT>", "\u0001LT\u0001")
        if (preserveLineBreaks) {
            text = Regex("<PP>(.*?)<Pp>", RegexOption.DOT_MATCHES_ALL).replace(text, "\n$1\n")
            text = titleRegex.replace(text, "\n\n$2\n\n")
        } else {
            text = titleRegex.replace(text, "$2 ")
        }
        text = pairRegex.replace(text, "$2")
        text = text.replace("<FN>", "").replace("<Fn>", "")
        text = boundaryStrongsRegex.replace(text, "")
        text = strongsRegex.replace(text, "")
        text = morphRegex.replace(text, "")
        text = pairedCrossRefRegex.replace(text, "$1")
        text = crossRefRegex.replace(text, "")
        text = if (preserveLineBreaks) {
            text.replace("<CM>", "\n\n").replace("<CL>", "\n").replace("<CI>", "  ")
        } else {
            text.replace("<CM>", " ").replace("<CL>", " ").replace("<CI>", " ")
        }
        text = remainingTagRegex.replace(text, "")
        text = text.replace("\u0001GT\u0001", ">").replace("\u0001LT\u0001", "<")
        return if (preserveLineBreaks) {
            com.adventdigital.hisword.data.sword.osis.OsisTextFilter.normalizeMultiline(text)
        } else {
            text.replace(Regex("\\s+"), " ").trim()
        }
    }

    fun extractWithStrongs(gbfText: String): String {
        if (gbfText.isBlank()) return ""
        if (!gbfText.contains('<')) return gbfText.trim()

        var text = gbfText
        text = footnoteRegex.replace(text, "")
        text = text.replace("<RB>", "")
        text = text.replace("<CG>", ">").replace("<CT>", "<")
        text = pairRegex.replace(text, "$2")
        text = titleRegex.replace(text, "$2 ")
        text = text.replace("<FN>", "").replace("<Fn>", "")
        text = boundaryStrongsRegex.replace(text, "")
        text = strongsRegex.replace(text) { m -> " [${m.groupValues[1]}${m.groupValues[2]}]" }
        text = morphRegex.replace(text, "")
        text = pairedCrossRefRegex.replace(text, "$1")
        text = crossRefRegex.replace(text, "")
        text = text.replace("<CM>", " ").replace("<CL>", " ").replace("<CI>", " ")
        text = remainingTagRegex.replace(text, "")
        return text.replace(Regex("\\s+"), " ").trim()
    }

    fun extractStrongsNumbers(gbfText: String): List<String> {
        val cleaned = boundaryStrongsRegex.replace(gbfText, "")
        return strongsRegex.findAll(cleaned).map { "${it.groupValues[1]}${it.groupValues[2]}" }.toList()
    }

    fun extractFootnotes(gbfText: String): List<String> =
        footnoteRegex.findAll(gbfText).map { it.groupValues[1].trim() }.filter { it.isNotEmpty() }.toList()
}
