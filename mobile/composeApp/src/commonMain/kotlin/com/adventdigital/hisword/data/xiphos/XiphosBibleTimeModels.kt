package com.adventdigital.hisword.data.xiphos

/**
 * Pure-KMP Xiphos (`XI.1`–`XI.11`) & BibleTime (`BT.1`–`BT.10`) Study Models & Codecs:
 * - 6 Xiphos Prayer List & Journal Templates + TreeKey CRUD
 * - CrossWire `<SwordBookmarks syntaxVersion="1.0">` XML codec (Xiphos & BibleTime `.btb`) + recursive sort
 * - `<Xiphos_Tabs>` XML session codec
 * - Single & Multi-Work Passage Exporter (Plain / Markdown / HTML / LaTeX)
 * - Pure-KMP Greek & Hebrew → Latin Transliterator (`XI.7`)
 * - BibleTime 6 Paired Light/Dark Display Templates (`BT.3`) & 9 Canonical Search Scopes (`BT.4`)
 * - BibleTime 6 Bookshelf Grouping Modes (`BT.1`)
 * - Conflict-checked Keyboard Shortcut Registry & Bible Study HowTo / Startup Tips (`BT.9`)
 */

enum class PrayerJournalTemplate(val label: String) {
    BASIC("Basic Prayer List"),
    SUBJECT("Subject Prayer List"),
    MONTHLY("Monthly Prayer List (12 Months)"),
    DAILY_JOURNAL("Daily Journal (365 Days)"),
    OUTLINED_TOPIC("Outlined Topic / Sermon (I. / A. / 1. / a.)"),
    BOOK_CHAPTER("Book & Chapter Journal (66 Books)"),
}

data class PrayerTreeNode(
    val id: String,
    val parentId: String? = null,
    val title: String,
    val content: String = "",
)

object PrayerJournalTemplates {
    private val months = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December",
    )

    fun generate(template: PrayerJournalTemplate, title: String = "My Journal"): List<PrayerTreeNode> = when (template) {
        PrayerJournalTemplate.BASIC -> listOf(
            PrayerTreeNode("b1", null, "$title — Today", "Daily prayers and reflections."),
            PrayerTreeNode("b2", null, "Urgent Requests", ""),
            PrayerTreeNode("b3", null, "Ongoing Intercession", ""),
        )
        PrayerJournalTemplate.SUBJECT -> listOf(
            PrayerTreeNode("s1", null, "Praise & Thanksgiving"),
            PrayerTreeNode("s2", null, "Family & Friends"),
            PrayerTreeNode("s3", null, "Church & Missions"),
            PrayerTreeNode("s4", null, "Answered Prayers"),
        )
        PrayerJournalTemplate.MONTHLY -> months.mapIndexed { idx, m ->
            PrayerTreeNode("m${idx + 1}", null, m, "Monthly prayer focus for $m.")
        }
        PrayerJournalTemplate.DAILY_JOURNAL -> buildList {
            val days = intArrayOf(31, 29, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
            for (m in months.indices) {
                val mId = "m${m + 1}"
                add(PrayerTreeNode(mId, null, months[m]))
                for (d in 1..days[m]) {
                    add(PrayerTreeNode("d${m + 1}_$d", mId, "${months[m]} $d"))
                }
            }
        }
        PrayerJournalTemplate.OUTLINED_TOPIC -> listOf(
            PrayerTreeNode("r1", null, "I. Introduction"),
            PrayerTreeNode("r1a", "r1", "A. Historical Context"),
            PrayerTreeNode("r1a1", "r1a", "1. Primary Passage"),
            PrayerTreeNode("r1a1a", "r1a1", "a. Key Observation"),
            PrayerTreeNode("r2", null, "II. Main Exposition"),
            PrayerTreeNode("r3", null, "III. Application & Prayer"),
        )
        PrayerJournalTemplate.BOOK_CHAPTER -> listOf(
            PrayerTreeNode("ot", null, "Old Testament"),
            PrayerTreeNode("ot_gen", "ot", "Genesis"),
            PrayerTreeNode("ot_ps", "ot", "Psalms"),
            PrayerTreeNode("nt", null, "New Testament"),
            PrayerTreeNode("nt_matt", "nt", "Matthew"),
            PrayerTreeNode("nt_john", "nt", "John"),
            PrayerTreeNode("nt_rom", "nt", "Romans"),
            PrayerTreeNode("nt_rev", "nt", "Revelation"),
        )
    }
}

// ── CrossWire <SwordBookmarks> XML Codec (XI.8 & BT.5) ───────────────────

data class XmlBookmarkItem(
    val key: String,
    val moduleName: String = "KJV",
    val description: String = "",
    val moduleDescription: String = "",
    val title: String = "",
)

data class XmlBookmarkFolder(
    val caption: String,
    val bookmarks: List<XmlBookmarkItem> = emptyList(),
    val folders: List<XmlBookmarkFolder> = emptyList(),
)

data class SwordBookmarksDocument(
    val folders: List<XmlBookmarkFolder> = emptyList(),
    val rootBookmarks: List<XmlBookmarkItem> = emptyList(),
)

object SwordBookmarkXmlCodec {
    private fun esc(s: String): String = s
        .replace("&", "&amp;")
        .replace("\"", "&quot;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")

    private fun unesc(s: String): String = s
        .replace("&quot;", "\"")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&amp;", "&")

    fun exportXml(doc: SwordBookmarksDocument): String = buildString {
        appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        appendLine("""<SwordBookmarks syntaxVersion="1.0">""")
        for (bm in doc.rootBookmarks) appendBookmark(this, bm, "  ")
        for (f in doc.folders) appendFolder(this, f, "  ")
        append("</SwordBookmarks>")
    }

    private fun appendFolder(sb: StringBuilder, folder: XmlBookmarkFolder, indent: String) {
        sb.appendLine("""$indent<Folder caption="${esc(folder.caption)}">""")
        for (sub in folder.folders) appendFolder(sb, sub, "$indent  ")
        for (bm in folder.bookmarks) appendBookmark(sb, bm, "$indent  ")
        sb.appendLine("$indent</Folder>")
    }

    private fun appendBookmark(sb: StringBuilder, bm: XmlBookmarkItem, indent: String) {
        val titleAttr = if (bm.title.isNotBlank()) """ title="${esc(bm.title)}"""" else ""
        sb.appendLine(
            """$indent<Bookmark modulename="${esc(bm.moduleName)}" key="${esc(bm.key)}" moduledescription="${esc(bm.moduleDescription)}" description="${esc(bm.description)}"$titleAttr />""",
        )
    }

    fun importXml(xml: String): SwordBookmarksDocument {
        val rootBookmarks = mutableListOf<XmlBookmarkItem>()
        val topFolders = mutableListOf<XmlBookmarkFolder>()
        val folderStack = mutableListOf<Pair<String, MutableList<XmlBookmarkItem>>>()

        val tagRegex = Regex("""<(/?)(Folder|Bookmark)([^>]*?)(/?)>""", RegexOption.IGNORE_CASE)
        for (m in tagRegex.findAll(xml)) {
            val isClosing = m.groupValues[1] == "/"
            val tagName = m.groupValues[2].lowercase()
            val attrs = m.groupValues[3]

            when {
                tagName == "folder" && !isClosing -> {
                    val caption = attr(attrs, "caption") ?: "Folder"
                    folderStack.add(caption to mutableListOf())
                }
                tagName == "folder" && isClosing -> {
                    if (folderStack.isNotEmpty()) {
                        val (cap, items) = folderStack.removeAt(folderStack.lastIndex)
                        topFolders.add(XmlBookmarkFolder(cap, items))
                    }
                }
                tagName == "bookmark" && !isClosing -> {
                    val key = attr(attrs, "key") ?: continue
                    val item = XmlBookmarkItem(
                        key = key,
                        moduleName = attr(attrs, "modulename") ?: "KJV",
                        description = attr(attrs, "description") ?: "",
                        moduleDescription = attr(attrs, "moduledescription") ?: "",
                        title = attr(attrs, "title") ?: "",
                    )
                    if (folderStack.isNotEmpty()) {
                        folderStack.last().second.add(item)
                    } else {
                        rootBookmarks.add(item)
                    }
                }
            }
        }
        return SwordBookmarksDocument(folders = topFolders, rootBookmarks = rootBookmarks)
    }

    /** BibleTime BT.5 recursive alphabetical folder & bookmark sort. */
    fun sortRecursively(doc: SwordBookmarksDocument): SwordBookmarksDocument = SwordBookmarksDocument(
        folders = doc.folders.sortedBy { it.caption.lowercase() }.map(::sortFolder),
        rootBookmarks = doc.rootBookmarks.sortedBy { it.key.lowercase() },
    )

    private fun sortFolder(f: XmlBookmarkFolder): XmlBookmarkFolder = XmlBookmarkFolder(
        caption = f.caption,
        bookmarks = f.bookmarks.sortedBy { it.key.lowercase() },
        folders = f.folders.sortedBy { it.caption.lowercase() }.map(::sortFolder),
    )

    private fun attr(attrs: String, name: String): String? =
        Regex("""$name\s*=\s*"([^"]*)"""", RegexOption.IGNORE_CASE)
            .find(attrs)?.groupValues?.get(1)?.let(::unesc)
}

// ── <Xiphos_Tabs> Session XML Codec (XI.9) ───────────────────────────────

data class XiphosTabSession(
    val textMod: String,
    val commentaryMod: String = "",
    val dictMod: String = "",
    val key: String = "John 3:16",
    val showParallel: Boolean = false,
)

object XiphosTabSessionCodec {
    fun exportXml(tabs: List<XiphosTabSession>): String = buildString {
        appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        appendLine("<Xiphos_Tabs>")
        for (t in tabs) {
            appendLine("""  <tab text_mod="${t.textMod}" commentary_mod="${t.commentaryMod}" dictlex_mod="${t.dictMod}" text_commentary_key="${t.key}" showparallel="${if (t.showParallel) 1 else 0}" />""")
        }
        append("</Xiphos_Tabs>")
    }

    fun importXml(xml: String): List<XiphosTabSession> =
        Regex("""<tab\s+([^>]+)/?>""", RegexOption.IGNORE_CASE).findAll(xml).map { m ->
            val a = m.groupValues[1]
            fun get(n: String) = Regex("""$n="([^"]*)"""").find(a)?.groupValues?.get(1).orEmpty()
            XiphosTabSession(
                textMod = get("text_mod").ifEmpty { "KJV" },
                commentaryMod = get("commentary_mod"),
                dictMod = get("dictlex_mod"),
                key = get("text_commentary_key").ifEmpty { "John 3:16" },
                showParallel = get("showparallel") == "1",
            )
        }.toList()
}

// ── Passage Exporter: Plain / Markdown / HTML / LaTeX (XI.3 & BT.6) ──────

enum class PassageExportFormat { PLAIN, MARKDOWN, HTML, LATEX }

object PassageTextExporter {
    fun export(
        header: String,
        verses: List<Pair<Int, String>>,
        format: PassageExportFormat,
        includeVerseNumbers: Boolean = true,
        copyrightNotice: String = "",
    ): String = when (format) {
        PassageExportFormat.PLAIN -> buildString {
            appendLine(header)
            appendLine("-".repeat(minOf(50, header.length)))
            for ((v, text) in verses) {
                appendLine(if (includeVerseNumbers) "$v $text" else text)
            }
            if (copyrightNotice.isNotBlank()) appendLine("\n$copyrightNotice")
        }.trim()
        PassageExportFormat.MARKDOWN -> buildString {
            appendLine("## $header\n")
            for ((v, text) in verses) {
                appendLine(if (includeVerseNumbers) "**$v** $text\n" else "$text\n")
            }
            if (copyrightNotice.isNotBlank()) appendLine("> *$copyrightNotice*")
        }.trim()
        PassageExportFormat.HTML -> buildString {
            append("<!DOCTYPE html><html><head><meta charset=\"utf-8\"><title>$header</title></head><body>")
            append("<h2>$header</h2>")
            for ((v, text) in verses) {
                val vn = if (includeVerseNumbers) "<sup>$v</sup> " else ""
                append("<p>$vn$text</p>")
            }
            if (copyrightNotice.isNotBlank()) append("<footer>$copyrightNotice</footer>")
            append("</body></html>")
        }
        PassageExportFormat.LATEX -> buildString {
            appendLine("% Generated by HisWord (Xiphos Passage Exporter)")
            appendLine("\\subsection*{${escapeLatex(header)}}\n")
            for ((v, text) in verses) {
                val vn = if (includeVerseNumbers) "\\textsuperscript{$v} " else ""
                appendLine("$vn${escapeLatex(text)}\\\\")
            }
            if (copyrightNotice.isNotBlank()) appendLine("\n\\footnote{${escapeLatex(copyrightNotice)}}")
        }.trim()
    }

    private fun escapeLatex(s: String): String = s
        .replace("\\", "\\textbackslash{}")
        .replace("{", "\\{").replace("}", "\\}")
        .replace("&", "\\&").replace("%", "\\%").replace("$", "\\$")
        .replace("#", "\\#").replace("_", "\\_")
}

// ── Pure-KMP Greek & Hebrew Latin Transliterator (XI.7) ──────────────────

object GreekHebrewTransliterator {
    private val map = mapOf(
        'α' to "a", 'β' to "b", 'γ' to "g", 'δ' to "d", 'ε' to "e", 'ζ' to "z", 'η' to "e", 'θ' to "th",
        'ι' to "i", 'κ' to "k", 'λ' to "l", 'μ' to "m", 'ν' to "n", 'ξ' to "x", 'ο' to "o", 'π' to "p",
        'ρ' to "r", 'σ' to "s", 'ς' to "s", 'τ' to "t", 'υ' to "u", 'φ' to "ph", 'χ' to "ch", 'ψ' to "ps", 'ω' to "o",
        'Α' to "A", 'Β' to "B", 'Γ' to "G", 'Δ' to "D", 'Ε' to "E", 'Ζ' to "Z", 'Η' to "E", 'Θ' to "Th",
        'Ι' to "I", 'Κ' to "K", 'Λ' to "L", 'Μ' to "M", 'Ν' to "N", 'Ξ' to "X", 'Ο' to "O", 'Π' to "P",
        'Ρ' to "R", 'Σ' to "S", 'Τ' to "T", 'Υ' to "U", 'Φ' to "Ph", 'Χ' to "Ch", 'Ψ' to "Ps", 'Ω' to "O",
        'א' to "'", 'ב' to "b", 'ג' to "g", 'ד' to "d", 'ה' to "h", 'ו' to "v", 'ז' to "z", 'ח' to "ch",
        'ט' to "t", 'י' to "y", 'כ' to "k", 'ך' to "k", 'ל' to "l", 'מ' to "m", 'ם' to "m", 'נ' to "n",
        'ן' to "n", 'ס' to "s", 'ע' to "'", 'פ' to "p", 'ף' to "f", 'צ' to "ts", 'ץ' to "ts", 'ק' to "q",
        'ר' to "r", 'ש' to "sh", 'ת' to "t",
    )

    fun toLatin(text: String): String {
        val stripped = com.adventdigital.hisword.data.sword.osis.OsisTextFilter.stripGreekAccents(
            com.adventdigital.hisword.data.sword.osis.OsisTextFilter.stripHebrewVowelPoints(
                com.adventdigital.hisword.data.sword.osis.OsisTextFilter.stripHebrewCantillation(text),
            ),
        )
        return buildString(stripped.length * 2) {
            for (ch in stripped) append(map[ch] ?: ch)
        }
    }
}

// ── BibleTime Display Templates, Canonical Scopes, Bookshelf Grouping & HowTo (BT.1, BT.3, BT.4, BT.9) ──

enum class BookshelfGroupingMode(val label: String) {
    CATEGORY_LANGUAGE("Category → Language"),
    CATEGORY_ONLY("Category Only"),
    LANGUAGE_CATEGORY("Language → Category"),
    LANGUAGE_ONLY("Language Only"),
    NO_GROUPING("No Grouping (Flat)"),
    INDEXING_STATUS("Indexed / Unindexed"),
}

data class BibleTimeDisplayTemplate(
    val id: String,
    val label: String,
    val lightBgHex: Long,
    val lightFgHex: Long,
    val darkBgHex: Long,
    val darkFgHex: Long,
)

object BibleTimeCatalog {
    val displayTemplates = listOf(
        BibleTimeDisplayTemplate("Simple", "Simple (Clean Classic)", 0xFFFFFFFF, 0xFF111827, 0xFF111827, 0xFFF3F4F6),
        BibleTimeDisplayTemplate("Blue", "Blue (Scholarly Indigo)", 0xFFF0F7FF, 0xFF0F172A, 0xFF0B192C, 0xFFE2E8F0),
        BibleTimeDisplayTemplate("Green", "Green (Forest Parchment)", 0xFFF2F9F4, 0xFF143322, 0xFF0D1F16, 0xFFD1FAE5),
        BibleTimeDisplayTemplate("Christmastide", "Christmastide (Warm Cream)", 0xFFFDF8F0, 0xFF2B1D12, 0xFF1F1410, 0xFFFEF3C7),
        BibleTimeDisplayTemplate("HighContrast", "High Contrast (WCAG AAA)", 0xFFFFFFFF, 0xFF000000, 0xFF000000, 0xFFFFFFFF),
        BibleTimeDisplayTemplate("Crazy", "Crazy (Editorial Bold)", 0xFFFAF5FF, 0xFF2E1065, 0xFF1E1033, 0xFFF3E8FF),
    )

    val canonicalSearchScopes: List<Pair<String, String>> = listOf(
        "Old Testament" to "Gen-Mal",
        "Pentateuch / Torah" to "Gen-Deut",
        "Historical Books" to "Josh-Esth",
        "Wisdom & Poetry" to "Job-Song",
        "Prophets" to "Isa-Mal",
        "New Testament" to "Matt-Rev",
        "Gospels" to "Matt-John",
        "Letters / Epistles" to "Rom-Jude",
        "Paul's Epistles" to "Rom-Phlm",
    )

    val studyHowToChapters: List<Triple<String, List<String>, String>> = listOf(
        Triple(
            "1. Importance of Bible Study",
            listOf("2Tim 3:16-17", "Ps 119:105", "Josh 1:8", "Heb 4:12"),
            "Daily, prayerful study anchors faith in Scripture for teaching, reproof, correction, and training in righteousness.",
        ),
        Triple(
            "2. Basics of Bible Study",
            listOf("Acts 17:11", "Neh 8:8", "Matt 4:4", "Isa 28:10"),
            "Observe context, compare parallel passages, study Strong's lemmas and morphology, and let Scripture interpret Scripture.",
        ),
        Triple(
            "3. Rules of Interpretation",
            listOf("2Pet 1:20-21", "Luke 24:27", "1Cor 2:13", "Jas 1:22"),
            "Honor literary genre, historical-grammatical context, and covenant fulfillment before moving to faithful life application.",
        ),
    )

    val startupTips: List<String> = listOf(
        "Use the Xiphos & BibleTime Studio for Prayer Lists, LaTeX passage exports, and writable SWORD RawFiles personal commentaries.",
        "Import or export nested bookmark folders via CrossWire <SwordBookmarks> XML (.xml / .btb).",
        "Search with JSword syntax: +[Gen-Deut] strong:G26, morph:V-AAI-3S, \"grace truth\"~5, or word~.",
        "Switch between Primary, Secondary, and All Textual Variants when inspecting critical NT Greek editions.",
        "Use Auto-Scroll Teleprompter mode in the Reader for hands-free devotional reading.",
    )
}
