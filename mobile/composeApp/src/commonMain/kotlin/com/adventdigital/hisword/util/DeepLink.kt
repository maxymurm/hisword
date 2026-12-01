package com.adventdigital.hisword.util

import com.adventdigital.hisword.data.sword.SwordVersification

/**
 * Universal deep link parser & builder supporting:
 * - `bible://Gen.1.1?version=KJV`
 * - `sword://KJV/Gen.1.1` or `sword://Gen.1.1` (PocketSword URI scheme)
 * - `andbible://KJV/John.3.16` or `https://read.andbible.org/KJV/John.3.16`
 * - `https://stepbible.org/?q=version=KJV|reference=John.3.16`
 * - `https://www.bible.com/bible/1/JHN.3.16.KJV`
 * - Strong's / Morphology URIs: `strong:G26`, `gdef:00026`, `hdef:01254`, `robinson:V-AAI-3S`
 * - `hisword://read/KJV/Gen/1?verse=3`, `hisword://bookmarks`, `hisword://search?q=grace`, `hisword://plans`
 * - HTTPS Universal Links (`https://hisword.app/read/KJV/Gen/1`, `/bookmarks`, `/search`, `/plans`, `/word-study/G26`)
 */
object DeepLink {

    data class BibleReference(
        val bookId: Int,
        val chapter: Int,
        val verse: Int,
        val versionKey: String?,
    )

    sealed class DeepLinkTarget {
        data class Passage(val ref: BibleReference) : DeepLinkTarget()
        data class Search(val query: String) : DeepLinkTarget()
        data class WordStudy(val strongsNumber: String) : DeepLinkTarget()
        data object Bookmarks : DeepLinkTarget()
        data object ReadingPlans : DeepLinkTarget()
    }

    fun parseTarget(uri: String): DeepLinkTarget? {
        val trimmed = uri.trim()
        if (trimmed.isBlank()) return null

        val lower = trimmed.lowercase()

        // Strong's & Morphology custom schemes (AndBible UriAnalyzer parity)
        when {
            lower.startsWith("strong:") -> {
                val raw = trimmed.substringAfter(":").trimStart('/').uppercase()
                if (raw.isNotBlank()) return DeepLinkTarget.WordStudy(raw)
            }
            lower.startsWith("gdef:") -> {
                val num = trimmed.substringAfter(":").trimStart('/', '0').ifBlank { "0" }
                return DeepLinkTarget.WordStudy("G$num")
            }
            lower.startsWith("hdef:") -> {
                val num = trimmed.substringAfter(":").trimStart('/', '0').ifBlank { "0" }
                return DeepLinkTarget.WordStudy("H$num")
            }
            lower.startsWith("robinson:") -> {
                val code = trimmed.substringAfter(":").trimStart('/').uppercase()
                if (code.isNotBlank()) return DeepLinkTarget.WordStudy(code)
            }
        }

        // External Bible web URLs: stepbible.org, bible.com, read.andbible.org
        if (lower.startsWith("https://") || lower.startsWith("http://")) {
            val host = lower.substringAfter("://").substringBefore("/")
            if (host.contains("stepbible.org")) {
                parseStepBibleUrl(trimmed)?.let { return DeepLinkTarget.Passage(it) }
            }
            if (host.contains("bible.com")) {
                parseYouVersionUrl(trimmed)?.let { return DeepLinkTarget.Passage(it) }
            }
            if (host.contains("read.andbible.org")) {
                parse(trimmed)?.let { return DeepLinkTarget.Passage(it) }
            }
        }

        val (path, query) = extractPathAndQuery(trimmed)
        val queryMap = parseQuery(query)
        val segments = path.split("/").filter { it.isNotBlank() }

        // Route-based links (hisword:// or https://...)
        if (lower.startsWith("hisword://") || lower.startsWith("https://") || lower.startsWith("http://")) {
            val first = segments.firstOrNull()?.lowercase()
            return when (first) {
                "bookmarks" -> DeepLinkTarget.Bookmarks
                "plans", "reading-plans" -> DeepLinkTarget.ReadingPlans
                "search" -> DeepLinkTarget.Search(queryMap["q"].orEmpty())
                "word-study", "wordstudy" -> {
                    val num = segments.getOrNull(1) ?: queryMap["s"] ?: return null
                    DeepLinkTarget.WordStudy(num.uppercase())
                }
                "read", "link" -> {
                    val mod = segments.getOrNull(1)
                    val bookOsis = segments.getOrNull(2) ?: return null
                    val ch = segments.getOrNull(3)?.toIntOrNull() ?: 1
                    val verse = queryMap["verse"]?.toIntOrNull() ?: segments.getOrNull(4)?.toIntOrNull() ?: 0
                    val bookId = resolveBookId(bookOsis) ?: return null
                    DeepLinkTarget.Passage(BibleReference(bookId, ch, verse, mod))
                }
                "verse" -> {
                    // hisword://verse/{bookId}/{chapter}/{verse}
                    val bId = segments.getOrNull(1)?.toIntOrNull() ?: return null
                    val ch = segments.getOrNull(2)?.toIntOrNull() ?: 1
                    val v = segments.getOrNull(3)?.toIntOrNull() ?: 1
                    DeepLinkTarget.Passage(BibleReference(bId, ch, v, queryMap["version"]))
                }
                else -> parse(trimmed)?.let { DeepLinkTarget.Passage(it) }
            }
        }

        // sword://, bible://, andbible:// passage links
        return parse(trimmed)?.let { DeepLinkTarget.Passage(it) }
    }

    /**
     * Parse a `bible://`, `sword://`, `andbible://`, `hisword://`, or universal URL into a BibleReference.
     */
    fun parse(uri: String): BibleReference? {
        val trimmed = uri.trim()
        val (path, query) = extractPathAndQuery(trimmed)
        val queryMap = parseQuery(query)

        val slashParts = path.split("/").filter { it.isNotBlank() }
        if (slashParts.size >= 2) {
            if (slashParts[0].equals("read", ignoreCase = true) || slashParts[0].equals("link", ignoreCase = true)) {
                val mod = slashParts.getOrNull(1)
                val osis = slashParts.getOrNull(2) ?: return null
                val ch = slashParts.getOrNull(3)?.toIntOrNull() ?: 1
                val v = queryMap["verse"]?.toIntOrNull() ?: slashParts.getOrNull(4)?.toIntOrNull() ?: 0
                val bookId = resolveBookId(osis) ?: return null
                return BibleReference(bookId, ch, v, mod)
            }
            // sword://KJV/Gen.1.1 or andbible://KJV/John.3.16 or read.andbible.org/KJV/John.3.16
            val firstAsBook = SwordVersification.findBookByOsisId(slashParts[0])
            if (firstAsBook == null) {
                val mod = slashParts[0]
                val refPart = slashParts[1]
                val dotSegments = refPart.split(".", ":")
                val osis = dotSegments[0]
                val ch = dotSegments.getOrNull(1)?.toIntOrNull() ?: slashParts.getOrNull(2)?.toIntOrNull() ?: 1
                val v = dotSegments.getOrNull(2)?.toIntOrNull() ?: slashParts.getOrNull(3)?.toIntOrNull() ?: queryMap["verse"]?.toIntOrNull() ?: 0
                val bookId = resolveBookId(osis) ?: return null
                return BibleReference(bookId, ch, v, mod)
            }
        }

        // Dot-based path: bible://Gen.1.1?version=KJV or sword://Gen.1.1
        val segments = path.split(".", ":")
        if (segments.isEmpty()) return null

        val osisId = segments[0]
        val chapter = segments.getOrNull(1)?.toIntOrNull() ?: 1
        val verse = segments.getOrNull(2)?.toIntOrNull() ?: queryMap["verse"]?.toIntOrNull() ?: 0

        val bookId = resolveBookId(osisId) ?: return null
        val versionKey = queryMap["version"] ?: queryMap["module"]

        return BibleReference(bookId, chapter, verse, versionKey)
    }

    private fun parseStepBibleUrl(url: String): BibleReference? {
        val (_, query) = extractPathAndQuery(url)
        val qVal = parseQuery(query)["q"] ?: return null
        val decoded = qVal.replace("%7C", "|").replace("%3D", "=").replace("%20", " ")
        var version: String? = null
        var refStr: String? = null
        decoded.split("|", "&").forEach { token ->
            val kv = token.split("=", limit = 2)
            if (kv.size == 2) {
                when (kv[0].lowercase()) {
                    "version" -> version = kv[1]
                    "reference" -> refStr = kv[1]
                }
            }
        }
        val ref = refStr ?: return null
        val parsed = PassageReferenceParser.parse(ref.replace('.', ' ')) ?: return null
        return BibleReference(parsed.bookId, parsed.chapter, parsed.verseStart, version)
    }

    private fun parseYouVersionUrl(url: String): BibleReference? {
        // https://www.bible.com/bible/1/JHN.3.16.KJV or /en/bible/111/GEN.1.1.NIV
        val (path, _) = extractPathAndQuery(url)
        val segs = path.split("/").filter { it.isNotBlank() }
        val bibleIdx = segs.indexOfFirst { it.equals("bible", ignoreCase = true) }
        if (bibleIdx < 0) return null
        val refSeg = segs.getOrNull(bibleIdx + 2) ?: return null
        val parts = refSeg.split(".")
        if (parts.size < 2) return null
        val bookId = resolveBookId(parts[0]) ?: return null
        val ch = parts[1].toIntOrNull() ?: 1
        val v = parts.getOrNull(2)?.toIntOrNull() ?: 1
        val ver = parts.getOrNull(3)
        return BibleReference(bookId, ch, v, ver)
    }

    private fun resolveBookId(raw: String): Int? {
        SwordVersification.findBookByOsisId(raw)?.let { return it.first + 1 }
        return PassageReferenceParser.resolveBookId(raw)
    }

    fun build(bookId: Int, chapter: Int, verse: Int = 0, versionKey: String? = null): String {
        val bookDef = com.adventdigital.hisword.data.repository.SwordBibleReader.bookDefForId(bookId) ?: return ""
        val sb = StringBuilder("bible://${bookDef.osisId}.$chapter")
        if (verse > 0) sb.append(".$verse")
        if (!versionKey.isNullOrBlank()) sb.append("?version=$versionKey")
        return sb.toString()
    }

    fun buildSwordUri(bookId: Int, chapter: Int, verse: Int = 1, versionKey: String = "KJV"): String {
        val bookDef = com.adventdigital.hisword.data.repository.SwordBibleReader.bookDefForId(bookId) ?: return ""
        return "sword://$versionKey/${bookDef.osisId}.$chapter.$verse"
    }

    private fun extractPathAndQuery(uri: String): Pair<String, String?> {
        val withoutScheme = when {
            uri.startsWith("https://", ignoreCase = true) -> uri.substring(8).substringAfter("/", "")
            uri.startsWith("http://", ignoreCase = true) -> uri.substring(7).substringAfter("/", "")
            uri.startsWith("andbible://", ignoreCase = true) -> uri.substring(11)
            uri.startsWith("bible://", ignoreCase = true) -> uri.substring(8)
            uri.startsWith("sword://", ignoreCase = true) -> uri.substring(8)
            uri.startsWith("hisword://", ignoreCase = true) -> uri.substring(10)
            uri.startsWith("bible:", ignoreCase = true) -> uri.substring(6)
            uri.startsWith("sword:", ignoreCase = true) -> uri.substring(6)
            else -> uri
        }
        val parts = withoutScheme.split("?", limit = 2)
        return parts[0] to parts.getOrNull(1)
    }

    private fun parseQuery(query: String?): Map<String, String> {
        if (query.isNullOrBlank()) return emptyMap()
        return query.split("&")
            .mapNotNull { pair ->
                val kv = pair.split("=", limit = 2)
                if (kv.size == 2) kv[0].lowercase() to kv[1] else null
            }
            .toMap()
    }
}
