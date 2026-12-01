package com.adventdigital.hisword.data.sword

/**
 * Multi-versification registry mirroring the backend `VersificationRegistry`
 * (`KJV`, `KJVA`, `NRSV`, `Catholic`, `Synodal`, `German`, `Luther`, `Vulgate`).
 *
 * Provides versification metadata, deuterocanonical book awareness, and
 * canonical KJV chapter/verse mapping for cross-versification ARI translation.
 */
object SwordVersificationRegistry {

    enum class VersificationType(
        val id: String,
        val displayName: String,
        val hasDeuterocanon: Boolean,
        val usesSeptuagintPsalms: Boolean,
    ) {
        KJV("KJV", "King James Version (Protestant 66)", false, false),
        KJVA("KJVA", "King James Version with Apocrypha", true, false),
        NRSV("NRSV", "New Revised Standard Version", false, false),
        NRSVA("NRSVA", "NRSV with Apocrypha", true, false),
        CATHOLIC("Catholic", "Catholic (73 Books)", true, false),
        SYNODAL("Synodal", "Russian Synodal (Orthodox)", true, true),
        GERMAN("German", "German (Elberfelder / Schlachter)", false, false),
        LUTHER("Luther", "Luther Bible", true, false),
        VULGATE("Vulgate", "Latin Vulgate", true, true),
        LXX("LXX", "Septuagint", true, true);

        companion object {
            fun fromConfValue(raw: String?): VersificationType {
                val normalized = raw?.trim()?.lowercase() ?: return KJV
                return when (normalized) {
                    "kjv", "" -> KJV
                    "kjva" -> KJVA
                    "nrsv" -> NRSV
                    "nrsva" -> NRSVA
                    "catholic", "catholic2" -> CATHOLIC
                    "synodal", "synodalprot" -> SYNODAL
                    "german" -> GERMAN
                    "luther" -> LUTHER
                    "vulgate", "vulg" -> VULGATE
                    "lxx" -> LXX
                    else -> KJV
                }
            }
        }
    }

    /**
     * Map a Psalm chapter number from a Septuagint/Vulgate/Synodal versification
     * to its canonical KJV Psalm number (and vice versa).
     */
    fun mapPsalmToKjv(versification: VersificationType, chapter: Int): Int {
        if (!versification.usesSeptuagintPsalms) return chapter
        return when {
            chapter <= 8 -> chapter
            chapter == 9 -> 9
            chapter in 10..112 -> chapter + 1
            chapter == 113 -> 114
            chapter in 114..115 -> 116
            chapter in 116..145 -> chapter + 1
            chapter in 146..147 -> 147
            else -> chapter
        }
    }

    /**
     * Map a canonical KJV Psalm chapter number to a Septuagint/Vulgate/Synodal Psalm number.
     */
    fun mapPsalmFromKjv(versification: VersificationType, kjvChapter: Int): Int {
        if (!versification.usesSeptuagintPsalms) return kjvChapter
        return when {
            kjvChapter <= 9 -> kjvChapter
            kjvChapter == 10 -> 9
            kjvChapter in 11..113 -> kjvChapter - 1
            kjvChapter in 114..115 -> 113
            kjvChapter == 116 -> 114
            kjvChapter in 117..146 -> kjvChapter - 1
            kjvChapter == 147 -> 146
            else -> kjvChapter
        }
    }

    /**
     * Resolve versification for a loaded SWORD module configuration.
     */
    fun resolve(config: SwordModuleConfig?): VersificationType {
        val v11n = config?.rawEntries?.get("versification")
        return VersificationType.fromConfValue(v11n)
    }

    /**
     * All supported versification identifiers.
     */
    fun supportedIds(): List<String> = VersificationType.entries.map { it.id }
}
