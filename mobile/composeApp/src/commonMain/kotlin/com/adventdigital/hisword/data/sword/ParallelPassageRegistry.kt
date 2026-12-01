package com.adventdigital.hisword.data.sword

import com.adventdigital.hisword.util.Ari

enum class ParallelCategory(val label: String) {
    ALL("All"),
    GOSPELS("Gospels"),
    OT_HISTORY("OT History"),
    OT_IN_NT("OT in NT"),
}

data class ParallelRef(
    val label: String,
    val osisBook: String,
    val bookId: Int,
    val chapter: Int,
    val verseStart: Int,
    val verseEnd: Int,
) {
    val startAri: Int get() = Ari.encode(bookId, chapter, verseStart)
}

data class ParallelPassageSet(
    val id: String,
    val category: ParallelCategory,
    val title: String,
    val passages: List<ParallelRef>,
)

/**
 * Offline canonical Parallel Passages Registry (Synoptic Gospels Harmony,
 * Samuel/Kings vs Chronicles, and Old Testament Quotes in the New Testament).
 */
object ParallelPassageRegistry {
    val all: List<ParallelPassageSet> = listOf(
        // Synoptic Gospels
        ParallelPassageSet(
            id = "baptism-of-jesus",
            category = ParallelCategory.GOSPELS,
            title = "The Baptism of Jesus",
            passages = listOf(
                ParallelRef("Matthew 3:13–17", "Matt", 40, 3, 13, 17),
                ParallelRef("Mark 1:9–11", "Mark", 41, 1, 9, 11),
                ParallelRef("Luke 3:21–22", "Luke", 42, 3, 21, 22),
            ),
        ),
        ParallelPassageSet(
            id = "temptation-in-wilderness",
            category = ParallelCategory.GOSPELS,
            title = "Temptation in the Wilderness",
            passages = listOf(
                ParallelRef("Matthew 4:1–11", "Matt", 40, 4, 1, 11),
                ParallelRef("Mark 1:12–13", "Mark", 41, 1, 12, 13),
                ParallelRef("Luke 4:1–13", "Luke", 42, 4, 1, 13),
            ),
        ),
        ParallelPassageSet(
            id = "beatitudes",
            category = ParallelCategory.GOSPELS,
            title = "The Beatitudes",
            passages = listOf(
                ParallelRef("Matthew 5:1–12", "Matt", 40, 5, 1, 12),
                ParallelRef("Luke 6:20–26", "Luke", 42, 6, 20, 26),
            ),
        ),
        ParallelPassageSet(
            id = "lords-prayer",
            category = ParallelCategory.GOSPELS,
            title = "The Lord's Prayer",
            passages = listOf(
                ParallelRef("Matthew 6:9–13", "Matt", 40, 6, 9, 13),
                ParallelRef("Luke 11:2–4", "Luke", 42, 11, 2, 4),
            ),
        ),
        ParallelPassageSet(
            id = "feeding-5000",
            category = ParallelCategory.GOSPELS,
            title = "Feeding of the Five Thousand",
            passages = listOf(
                ParallelRef("Matthew 14:13–21", "Matt", 40, 14, 13, 21),
                ParallelRef("Mark 6:30–44", "Mark", 41, 6, 30, 44),
                ParallelRef("Luke 9:10–17", "Luke", 42, 9, 10, 17),
                ParallelRef("John 6:1–14", "John", 43, 6, 1, 14),
            ),
        ),
        ParallelPassageSet(
            id = "transfiguration",
            category = ParallelCategory.GOSPELS,
            title = "The Transfiguration",
            passages = listOf(
                ParallelRef("Matthew 17:1–8", "Matt", 40, 17, 1, 8),
                ParallelRef("Mark 9:2–8", "Mark", 41, 9, 2, 8),
                ParallelRef("Luke 9:28–36", "Luke", 42, 9, 28, 36),
            ),
        ),
        ParallelPassageSet(
            id = "last-supper",
            category = ParallelCategory.GOSPELS,
            title = "The Lord's Supper",
            passages = listOf(
                ParallelRef("Matthew 26:26–29", "Matt", 40, 26, 26, 29),
                ParallelRef("Mark 14:22–25", "Mark", 41, 14, 22, 25),
                ParallelRef("Luke 22:14–20", "Luke", 42, 22, 14, 20),
                ParallelRef("1 Cor 11:23–26", "1Cor", 46, 11, 23, 26),
            ),
        ),
        ParallelPassageSet(
            id = "resurrection",
            category = ParallelCategory.GOSPELS,
            title = "The Empty Tomb & Resurrection",
            passages = listOf(
                ParallelRef("Matthew 28:1–10", "Matt", 40, 28, 1, 10),
                ParallelRef("Mark 16:1–8", "Mark", 41, 16, 1, 8),
                ParallelRef("Luke 24:1–12", "Luke", 42, 24, 1, 12),
                ParallelRef("John 20:1–10", "John", 43, 20, 1, 10),
            ),
        ),
        // OT Histories
        ParallelPassageSet(
            id = "ten-commandments",
            category = ParallelCategory.OT_HISTORY,
            title = "The Ten Commandments",
            passages = listOf(
                ParallelRef("Exodus 20:1–17", "Exod", 2, 20, 1, 17),
                ParallelRef("Deuteronomy 5:6–21", "Deut", 5, 5, 6, 21),
            ),
        ),
        ParallelPassageSet(
            id = "davidic-covenant",
            category = ParallelCategory.OT_HISTORY,
            title = "The Davidic Covenant",
            passages = listOf(
                ParallelRef("2 Samuel 7:8–16", "2Sam", 10, 7, 8, 16),
                ParallelRef("1 Chronicles 17:7–14", "1Chr", 13, 17, 7, 14),
            ),
        ),
        ParallelPassageSet(
            id = "solomon-wisdom",
            category = ParallelCategory.OT_HISTORY,
            title = "Solomon Prays for Wisdom",
            passages = listOf(
                ParallelRef("1 Kings 3:5–14", "1Kgs", 11, 3, 5, 14),
                ParallelRef("2 Chronicles 1:7–12", "2Chr", 14, 1, 7, 12),
            ),
        ),
        // OT Quotes in NT
        ParallelPassageSet(
            id = "new-covenant",
            category = ParallelCategory.OT_IN_NT,
            title = "The New Covenant Promise",
            passages = listOf(
                ParallelRef("Jeremiah 31:31–34", "Jer", 24, 31, 31, 34),
                ParallelRef("Hebrews 8:8–12", "Heb", 58, 8, 8, 12),
            ),
        ),
        ParallelPassageSet(
            id = "spirit-poured-out",
            category = ParallelCategory.OT_IN_NT,
            title = "Outpouring of the Spirit",
            passages = listOf(
                ParallelRef("Joel 2:28–32", "Joel", 29, 2, 28, 32),
                ParallelRef("Acts 2:17–21", "Acts", 44, 2, 17, 21),
            ),
        ),
        ParallelPassageSet(
            id = "suffering-servant",
            category = ParallelCategory.OT_IN_NT,
            title = "The Suffering Servant",
            passages = listOf(
                ParallelRef("Isaiah 53:4–7", "Isa", 23, 53, 4, 7),
                ParallelRef("1 Peter 2:22–25", "1Pet", 60, 2, 22, 25),
            ),
        ),
    )

    fun byCategory(category: ParallelCategory): List<ParallelPassageSet> =
        if (category == ParallelCategory.ALL) all else all.filter { it.category == category }
}
