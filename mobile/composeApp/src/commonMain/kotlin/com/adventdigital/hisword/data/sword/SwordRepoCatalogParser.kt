package com.adventdigital.hisword.data.sword

import kotlinx.serialization.Serializable

/**
 * Ezra-style SWORD `.conf` catalog parser (`EZ.14`):
 * Extracts Bible 5-feature matrix (Strong's, Headings, Footnotes, CrossRefs, RedLetter),
 * Dictionary subtype (General / Hebrew Strong's / Greek Strong's), and `History_X.Y` changelogs
 * from live `mods.d` repository listings.
 */
enum class DictSubtype { ALL, GENERAL, HEBREW_STRONGS, GREEK_STRONGS }

@Serializable
data class ParsedConfCatalogEntry(
    val key: String,
    val description: String,
    val language: String = "en",
    val version: String = "1.0",
    val modDrv: String = "",
    val category: String = "Bible",
    val about: String = "",
    val hasStrongs: Boolean = false,
    val hasHeadings: Boolean = false,
    val hasFootnotes: Boolean = false,
    val hasCrossRefs: Boolean = false,
    val hasRedLetter: Boolean = false,
    val isEncrypted: Boolean = false,
    val dictSubtype: DictSubtype = DictSubtype.GENERAL,
    val changelog: Map<String, String> = emptyMap(),
)

object SwordRepoCatalogParser {
    private val SECTION_HEADER = Regex("^\\[([^\\]]+)]\\s*$")

    /**
     * Parse one or more concatenated SWORD `.conf` files (such as extracted from `mods.d.tar.gz`).
     */
    fun parseConfBundle(confText: String): List<ParsedConfCatalogEntry> {
        val entries = mutableListOf<ParsedConfCatalogEntry>()
        var currentKey: String? = null
        val fields = mutableMapOf<String, MutableList<String>>()

        fun flush() {
            val key = currentKey ?: return
            entries.add(buildEntry(key, fields))
            fields.clear()
        }

        for (rawLine in confText.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            val headerMatch = SECTION_HEADER.matchEntire(line)
            if (headerMatch != null) {
                flush()
                currentKey = headerMatch.groupValues[1].trim()
                continue
            }
            val eq = line.indexOf('=')
            if (eq > 0 && currentKey != null) {
                val k = line.substring(0, eq).trim()
                val v = line.substring(eq + 1).trim()
                fields.getOrPut(k) { mutableListOf() }.add(v)
            }
        }
        flush()
        return entries
    }

    private fun buildEntry(key: String, fields: Map<String, List<String>>): ParsedConfCatalogEntry {
        val modDrv = fields["ModDrv"]?.firstOrNull().orEmpty()
        val features = (fields["Feature"].orEmpty() + fields["GlobalOptionFilter"].orEmpty()).joinToString(" ")
        val featuresLower = features.lowercase()
        val keyLower = key.lowercase()

        val categoryField = fields["Category"]?.firstOrNull().orEmpty()
        val cat = when {
            categoryField.contains("Daily Devotional", ignoreCase = true) -> "Devotional"
            modDrv.contains("Com", ignoreCase = true) || modDrv.equals("RawFiles", ignoreCase = true) -> "Commentary"
            modDrv.contains("LD", ignoreCase = true) || modDrv.contains("Dict", ignoreCase = true) -> "Dictionary"
            modDrv.contains("GenBook", ignoreCase = true) || modDrv.equals("EpubBook", ignoreCase = true) || categoryField.contains("Generic Books", ignoreCase = true) -> "GenBook"
            else -> "Bible"
        }

        val dictSubtype = when {
            featuresLower.contains("hebrewdef") || keyLower.contains("hebrew") -> DictSubtype.HEBREW_STRONGS
            featuresLower.contains("greekdef") || keyLower.contains("greek") -> DictSubtype.GREEK_STRONGS
            else -> DictSubtype.GENERAL
        }

        val changelog = fields.entries
            .filter { it.key.startsWith("History_", ignoreCase = true) }
            .associate { (k, vals) -> k.substringAfter("_") to vals.joinToString(" ") }

        return ParsedConfCatalogEntry(
            key = key,
            description = fields["Description"]?.firstOrNull() ?: key,
            language = fields["Lang"]?.firstOrNull() ?: "en",
            version = fields["Version"]?.firstOrNull() ?: "1.0",
            modDrv = modDrv,
            category = cat,
            about = fields["About"]?.joinToString("\n")?.replace("\\pard", "\n")?.replace("\\par", "\n").orEmpty(),
            hasStrongs = featuresLower.contains("strongs"),
            hasHeadings = featuresLower.contains("headings"),
            hasFootnotes = featuresLower.contains("footnotes"),
            hasCrossRefs = featuresLower.contains("scripref"),
            hasRedLetter = featuresLower.contains("redletter"),
            isEncrypted = fields.containsKey("CipherKey"),
            dictSubtype = dictSubtype,
            changelog = changelog,
        )
    }

    /**
     * Compare semantic versions (`"2.10"` > `"2.2"`). Returns true if remote > installed.
     */
    fun isNewerVersion(installed: String, remote: String): Boolean {
        val a = installed.split('.').mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
        val b = remote.split('.').mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
        val len = maxOf(a.size, b.size)
        for (i in 0 until len) {
            val av = a.getOrElse(i) { 0 }
            val bv = b.getOrElse(i) { 0 }
            if (bv != av) return bv > av
        }
        return false
    }
}
