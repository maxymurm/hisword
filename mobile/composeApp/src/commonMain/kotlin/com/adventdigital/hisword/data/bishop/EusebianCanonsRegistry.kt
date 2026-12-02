package com.adventdigital.hisword.data.bishop

import kotlinx.serialization.Serializable

/**
 * CrossWire Bishop Eusebian Canons I–X Offline Engine (`BS.3`).
 *
 * Supports both built-in canonical Gospel sections (Matt=40, Mark=41, Luke=42, John=43)
 * and parsing CrossWire's SWORD `Eusebian_num` XML (`assocates` attribute typo handled!).
 */
@Serializable
data class EusebianSection(
    val id: String,
    val table: String, // I..X
    val bookId: Int,   // 40=Matt, 41=Mark, 42=Luke, 43=John
    val chapter: Int,
    val verseStart: Int,
    val verseEnd: Int,
    val associates: List<String> = emptyList(),
)

data class EusebianChapterBadge(
    val verseStart: Int,
    val sectionId: String,
    val sectionNum: Int,
    val table: String,
    val hasParallels: Boolean,
)

data class ParsedSwordEusebianEntry(
    val id: String,
    val table: String,
    val osisRef: String,
    val associates: List<String>,
)

object EusebianCanonsRegistry {

    val canonDescriptions: Map<String, String> = mapOf(
        "I" to "All Four Gospels (Matthew, Mark, Luke, John)",
        "II" to "Three Synoptic Gospels (Matthew, Mark, Luke)",
        "III" to "Three Gospels (Matthew, Luke, John)",
        "IV" to "Three Gospels (Matthew, Mark, John)",
        "V" to "Two Gospels (Matthew, Luke)",
        "VI" to "Two Gospels (Matthew, Mark)",
        "VII" to "Two Gospels (Matthew, John)",
        "VIII" to "Two Gospels (Luke, Mark)",
        "IX" to "Two Gospels (Luke, John)",
        "X" to "Unique to a Single Gospel",
    )

    val sections: List<EusebianSection> = listOf(
        // Table I (All 4 Gospels)
        EusebianSection("1.8", "I", 40, 3, 3, 6, listOf("2.2", "3.7", "4.10")),
        EusebianSection("2.2", "I", 41, 1, 3, 6, listOf("1.8", "3.7", "4.10")),
        EusebianSection("3.7", "I", 42, 3, 4, 6, listOf("1.8", "2.2", "4.10")),
        EusebianSection("4.10", "I", 43, 1, 23, 23, listOf("1.8", "2.2", "3.7")),

        EusebianSection("1.11", "I", 40, 3, 11, 12, listOf("2.4", "3.10", "4.12")),
        EusebianSection("2.4", "I", 41, 1, 7, 8, listOf("1.11", "3.10", "4.12")),
        EusebianSection("3.10", "I", 42, 3, 16, 17, listOf("1.11", "2.4", "4.12")),
        EusebianSection("4.12", "I", 43, 1, 26, 27, listOf("1.11", "2.4", "3.10")),

        EusebianSection("1.14", "I", 40, 3, 16, 17, listOf("2.5", "3.13", "4.15")),
        EusebianSection("2.5", "I", 41, 1, 9, 11, listOf("1.14", "3.13", "4.15")),
        EusebianSection("3.13", "I", 42, 3, 21, 22, listOf("1.14", "2.5", "4.15")),
        EusebianSection("4.15", "I", 43, 1, 32, 34, listOf("1.14", "2.5", "3.13")),

        EusebianSection("1.147", "I", 40, 14, 15, 21, listOf("2.64", "3.93", "4.49")),
        EusebianSection("2.64", "I", 41, 6, 35, 44, listOf("1.147", "3.93", "4.49")),
        EusebianSection("3.93", "I", 42, 9, 12, 17, listOf("1.147", "2.64", "4.49")),
        EusebianSection("4.49", "I", 43, 6, 5, 13, listOf("1.147", "2.64", "3.93")),

        EusebianSection("1.331", "I", 40, 27, 35, 38, listOf("2.209", "3.318", "4.197")),
        EusebianSection("2.209", "I", 41, 15, 24, 27, listOf("1.331", "3.318", "4.197")),
        EusebianSection("3.318", "I", 42, 23, 33, 34, listOf("1.331", "2.209", "4.197")),
        EusebianSection("4.197", "I", 43, 19, 18, 24, listOf("1.331", "2.209", "3.318")),

        EusebianSection("1.352", "I", 40, 28, 1, 6, listOf("2.231", "3.336", "4.211")),
        EusebianSection("2.231", "I", 41, 16, 1, 6, listOf("1.352", "3.336", "4.211")),
        EusebianSection("3.336", "I", 42, 24, 1, 6, listOf("1.352", "2.231", "4.211")),
        EusebianSection("4.211", "I", 43, 20, 1, 2, listOf("1.352", "2.231", "3.336")),

        // Table II (Synoptics)
        EusebianSection("1.103", "II", 40, 11, 10, 10, listOf("2.1", "3.70")),
        EusebianSection("2.1", "II", 41, 1, 1, 2, listOf("1.103", "3.70")),
        EusebianSection("3.70", "II", 42, 7, 27, 27, listOf("1.103", "2.1")),

        EusebianSection("1.131", "II", 40, 13, 3, 9, listOf("2.36", "3.77")),
        EusebianSection("2.36", "II", 41, 4, 3, 9, listOf("1.131", "3.77")),
        EusebianSection("3.77", "II", 42, 8, 5, 8, listOf("1.131", "2.36")),

        EusebianSection("1.173", "II", 40, 17, 1, 8, listOf("2.88", "3.98")),
        EusebianSection("2.88", "II", 41, 9, 2, 8, listOf("1.173", "3.98")),
        EusebianSection("3.98", "II", 42, 9, 28, 36, listOf("1.173", "2.88")),

        // Table III (Matt, Luke, John)
        EusebianSection("1.112", "III", 40, 11, 27, 27, listOf("3.119", "4.30")),
        EusebianSection("3.119", "III", 42, 10, 22, 22, listOf("1.112", "4.30")),
        EusebianSection("4.30", "III", 43, 3, 35, 35, listOf("1.112", "3.119")),

        // Table IV (Matt, Mark, John)
        EusebianSection("1.149", "IV", 40, 14, 22, 27, listOf("2.65", "4.50")),
        EusebianSection("2.65", "IV", 41, 6, 45, 51, listOf("1.149", "4.50")),
        EusebianSection("4.50", "IV", 43, 6, 16, 21, listOf("1.149", "2.65")),

        // Table V (Matt, Luke)
        EusebianSection("1.25", "V", 40, 5, 3, 12, listOf("3.47")),
        EusebianSection("3.47", "V", 42, 6, 20, 23, listOf("1.25")),
        EusebianSection("1.43", "V", 40, 6, 9, 13, listOf("3.124")),
        EusebianSection("3.124", "V", 42, 11, 2, 4, listOf("1.43")),

        // Table VI–IX
        EusebianSection("1.158", "VI", 40, 15, 21, 28, listOf("2.74")),
        EusebianSection("2.74", "VI", 41, 7, 24, 30, listOf("1.158")),
        EusebianSection("1.23", "VII", 40, 4, 12, 12, listOf("4.27")),
        EusebianSection("4.27", "VII", 43, 3, 24, 24, listOf("1.23")),
        EusebianSection("2.13", "VIII", 41, 1, 23, 28, listOf("3.23")),
        EusebianSection("3.23", "VIII", 42, 4, 33, 37, listOf("2.13")),
        EusebianSection("3.340", "IX", 42, 24, 36, 40, listOf("4.219")),
        EusebianSection("4.219", "IX", 43, 20, 19, 20, listOf("3.340")),

        // Table X (Unique)
        EusebianSection("4.1", "X", 43, 1, 1, 5, emptyList()),
        EusebianSection("4.25", "X", 43, 3, 16, 18, emptyList()),
        EusebianSection("3.120", "X", 42, 10, 29, 37, emptyList()),
        EusebianSection("3.188", "X", 42, 15, 11, 32, emptyList()),
    )

    private val byId = sections.associateBy { it.id }

    fun isGospel(bookId: Int): Boolean = bookId in 40..43

    fun chapterBadges(bookId: Int, chapter: Int): Map<Int, EusebianChapterBadge> {
        if (!isGospel(bookId)) return emptyMap()
        return sections
            .filter { it.bookId == bookId && it.chapter == chapter }
            .associate { s ->
                val secNum = s.id.substringAfter('.').toIntOrNull() ?: 0
                s.verseStart to EusebianChapterBadge(
                    verseStart = s.verseStart,
                    sectionId = s.id,
                    sectionNum = secNum,
                    table = s.table,
                    hasParallels = s.table != "X" && s.associates.isNotEmpty(),
                )
            }
    }

    fun parallelsForVerse(bookId: Int, chapter: Int, verse: Int): List<EusebianSection> {
        val primary = sections.firstOrNull {
            it.bookId == bookId && it.chapter == chapter && verse in it.verseStart..it.verseEnd
        } ?: return emptyList()
        val ids = (listOf(primary.id) + primary.associates).distinct()
        return ids.mapNotNull { byId[it] }.sortedBy { it.bookId }
    }

    fun groupsForTable(roman: String): List<List<EusebianSection>> {
        val t = roman.uppercase()
        val seen = mutableSetOf<String>()
        val result = mutableListOf<List<EusebianSection>>()
        for (sec in sections.filter { it.table == t }) {
            val groupIds = (listOf(sec.id) + sec.associates).sorted()
            val sig = groupIds.joinToString("|")
            if (seen.add(sig)) {
                result.add(groupIds.mapNotNull { byId[it] }.sortedBy { it.bookId })
            }
        }
        return result
    }

    /**
     * Parse CrossWire `Eusebian_num` XML (`assocates` typo supported alongside `associates`).
     */
    fun parseSwordEusebianXml(xml: String): ParsedSwordEusebianEntry? {
        val tag = Regex("<EusebianNumber\\b([^>]+)/?>", RegexOption.IGNORE_CASE).find(xml)?.groupValues?.get(1)
            ?: return null
        fun attr(name: String): String =
            Regex("\\b$name=\"([^\"]*)\"", RegexOption.IGNORE_CASE).find(tag)?.groupValues?.get(1)?.trim().orEmpty()
        val assoc = attr("assocates").ifBlank { attr("associates") }
        return ParsedSwordEusebianEntry(
            id = attr("id"),
            table = attr("table"),
            osisRef = attr("osisRef"),
            associates = assoc.split(Regex("\\s+")).filter { it.isNotBlank() },
        )
    }
}
