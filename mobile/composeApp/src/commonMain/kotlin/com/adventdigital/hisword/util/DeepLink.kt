package com.adventdigital.hisword.util

import com.adventdigital.hisword.data.sword.SwordVersification

/**
 * Universal deep link parser & builder supporting:
 * - `bible://Gen.1.1?version=KJV`
 * - `sword://KJV/Gen.1.1` or `sword://Gen.1.1` (Classic PocketSword URI scheme)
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
                    // /read/{module}/{book}/{chapter}?verse=N
                    val mod = segments.getOrNull(1)
                    val bookOsis = segments.getOrNull(2) ?: return null
                    val ch = segments.getOrNull(3)?.toIntOrNull() ?: 1
                    val verse = queryMap["verse"]?.toIntOrNull() ?: segments.getOrNull(4)?.toIntOrNull() ?: 0
                    val (bookIdx, _) = SwordVersification.findBookByOsisId(bookOsis) ?: return null
                    DeepLinkTarget.Passage(BibleReference(bookIdx + 1, ch, verse, mod))
                }
                else -> parse(trimmed)?.let { DeepLinkTarget.Passage(it) }
            }
        }

        // sword:// or bible:// passage links
        return parse(trimmed)?.let { DeepLinkTarget.Passage(it) }
    }

    /**
     * Parse a `bible://`, `sword://`, `hisword://`, or universal `/read/...` URI into a BibleReference.
     */
    fun parse(uri: String): BibleReference? {
        val trimmed = uri.trim()
        val (path, query) = extractPathAndQuery(trimmed)
        val queryMap = parseQuery(query)

        // Handle slash-based paths: sword://KJV/Gen.1.1 or /read/KJV/Gen/1
        val slashParts = path.split("/").filter { it.isNotBlank() }
        if (slashParts.size >= 2) {
            if (slashParts[0].equals("read", ignoreCase = true) || slashParts[0].equals("link", ignoreCase = true)) {
                val mod = slashParts.getOrNull(1)
                val osis = slashParts.getOrNull(2) ?: return null
                val ch = slashParts.getOrNull(3)?.toIntOrNull() ?: 1
                val v = queryMap["verse"]?.toIntOrNull() ?: slashParts.getOrNull(4)?.toIntOrNull() ?: 0
                val (idx, _) = SwordVersification.findBookByOsisId(osis) ?: return null
                return BibleReference(idx + 1, ch, v, mod)
            }
            // sword://KJV/Gen.1.1 or sword://KJV/Gen/1/1
            val firstAsBook = SwordVersification.findBookByOsisId(slashParts[0])
            if (firstAsBook == null) {
                val mod = slashParts[0]
                val refPart = slashParts[1]
                val dotSegments = refPart.split(".", ":")
                val osis = dotSegments[0]
                val ch = dotSegments.getOrNull(1)?.toIntOrNull() ?: slashParts.getOrNull(2)?.toIntOrNull() ?: 1
                val v = dotSegments.getOrNull(2)?.toIntOrNull() ?: slashParts.getOrNull(3)?.toIntOrNull() ?: queryMap["verse"]?.toIntOrNull() ?: 0
                val (idx, _) = SwordVersification.findBookByOsisId(osis) ?: return null
                return BibleReference(idx + 1, ch, v, mod)
            }
        }

        // Dot-based path: bible://Gen.1.1?version=KJV or sword://Gen.1.1
        val segments = path.split(".", ":")
        if (segments.isEmpty()) return null

        val osisId = segments[0]
        val chapter = segments.getOrNull(1)?.toIntOrNull() ?: 1
        val verse = segments.getOrNull(2)?.toIntOrNull() ?: queryMap["verse"]?.toIntOrNull() ?: 0

        val (bookIndex, _) = SwordVersification.findBookByOsisId(osisId) ?: return null
        val bookId = bookIndex + 1
        val versionKey = queryMap["version"] ?: queryMap["module"]

        return BibleReference(bookId, chapter, verse, versionKey)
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
