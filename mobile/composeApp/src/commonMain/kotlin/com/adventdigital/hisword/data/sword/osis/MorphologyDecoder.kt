package com.adventdigital.hisword.data.sword.osis

/**
 * Decodes Robinson's Greek NT morphology codes (e.g. `robinson:V-AAI-3S`, `N-NSM`)
 * and OSHM / WLC Hebrew morphology codes (e.g. `oshm:HVqp3ms`, `HNcmsa`) into
 * human-readable grammatical descriptions.
 */
object MorphologyDecoder {

    data class MorphParse(
        val rawCode: String,
        val shortCode: String,
        val language: String,
        val partOfSpeech: String,
        val features: List<Pair<String, String>>,
        val summary: String,
    )

    private val greekPos = mapOf(
        "N" to "Noun", "A" to "Adjective", "V" to "Verb", "T" to "Definite Article",
        "P" to "Personal Pronoun", "R" to "Relative Pronoun", "D" to "Demonstrative Pronoun",
        "C" to "Reciprocal Pronoun", "K" to "Correlative Pronoun", "I" to "Interrogative Pronoun",
        "X" to "Indefinite Pronoun", "F" to "Reflexive Pronoun", "S" to "Possessive Pronoun",
        "ADV" to "Adverb", "CONJ" to "Conjunction", "COND" to "Conditional Particle",
        "PRT" to "Particle", "PREP" to "Preposition", "INJ" to "Interjection",
        "ARAM" to "Aramaic Transliterated", "HEB" to "Hebrew Transliterated",
    )

    private val greekTense = mapOf(
        'P' to "Present", 'I' to "Imperfect", 'F' to "Future", 'A' to "Aorist",
        'R' to "Perfect", 'L' to "Pluperfect", 'X' to "No Tense",
    )

    private val greekVoice = mapOf(
        'A' to "Active", 'M' to "Middle", 'P' to "Passive",
        'E' to "Middle or Passive", 'D' to "Middle Deponent", 'O' to "Passive Deponent",
        'N' to "Middle/Passive Deponent", 'Q' to "Impersonal Active", 'X' to "No Voice",
    )

    private val greekMood = mapOf(
        'I' to "Indicative", 'S' to "Subjunctive", 'O' to "Optative",
        'M' to "Imperative", 'N' to "Infinitive", 'P' to "Participle",
    )

    private val greekCase = mapOf(
        'N' to "Nominative", 'G' to "Genitive", 'D' to "Dative", 'A' to "Accusative", 'V' to "Vocative",
    )

    private val greekNumber = mapOf('S' to "Singular", 'P' to "Plural")
    private val greekGender = mapOf('M' to "Masculine", 'F' to "Feminine", 'N' to "Neuter")

    private val hebrewPos = mapOf(
        'N' to "Noun", 'V' to "Verb", 'A' to "Adjective", 'P' to "Pronoun",
        'R' to "Preposition", 'C' to "Conjunction", 'D' to "Adverb", 'T' to "Particle", 'S' to "Suffix",
    )

    private val hebrewStem = mapOf(
        'q' to "Qal", 'N' to "Niphal", 'p' to "Piel", 'P' to "Pual",
        'h' to "Hiphil", 'H' to "Hophal", 't' to "Hithpael", 'o' to "Polel",
    )

    private val hebrewConjugation = mapOf(
        'p' to "Perfect (Qatal)", 'q' to "Sequential Perfect", 'i' to "Imperfect (Yiqtol)",
        'w' to "Sequential Imperfect", 'v' to "Imperative", 'r' to "Active Participle",
        's' to "Passive Participle", 'a' to "Infinitive Absolute", 'c' to "Infinitive Construct",
    )

    fun decode(raw: String): MorphParse {
        val trimmed = raw.trim()
        val prefix = trimmed.substringBefore(':', "").lowercase()
        val code = trimmed.substringAfter(':').trim()
        val isHebrew = prefix.contains("oshm") || prefix.contains("hebrew") ||
            (code.startsWith("H") && code.length >= 3 && !code.startsWith("HEB"))

        return if (isHebrew) decodeHebrew(trimmed, code) else decodeGreek(trimmed, code)
    }

    private fun decodeGreek(raw: String, code: String): MorphParse {
        val parts = code.uppercase().split("-")
        val posCode = parts.firstOrNull().orEmpty()
        val pos = greekPos[posCode] ?: posCode
        val features = mutableListOf<Pair<String, String>>()

        if (posCode == "V" && parts.size >= 2) {
            val tvm = parts[1]
            if (tvm.isNotEmpty()) greekTense[tvm[0]]?.let { features += "Tense" to it }
            if (tvm.length >= 2) greekVoice[tvm[1]]?.let { features += "Voice" to it }
            if (tvm.length >= 3) greekMood[tvm[2]]?.let { features += "Mood" to it }
            val detail = parts.getOrNull(2).orEmpty()
            if (detail.length == 2 && detail[0] in '1'..'3') {
                features += "Person" to "${detail[0]}${when (detail[0]) { '1' -> "st"; '2' -> "nd"; else -> "rd" }}"
                greekNumber[detail[1]]?.let { features += "Number" to it }
            } else if (detail.length >= 3) {
                greekCase[detail[0]]?.let { features += "Case" to it }
                greekNumber[detail[1]]?.let { features += "Number" to it }
                greekGender[detail[2]]?.let { features += "Gender" to it }
            }
        } else if (parts.size >= 2) {
            val cng = parts[1]
            if (cng.isNotEmpty() && cng[0] in '1'..'3') {
                features += "Person" to "${cng[0]}${when (cng[0]) { '1' -> "st"; '2' -> "nd"; else -> "rd" }}"
                if (cng.length >= 2) greekCase[cng[1]]?.let { features += "Case" to it }
                if (cng.length >= 3) greekNumber[cng[2]]?.let { features += "Number" to it }
            } else {
                if (cng.isNotEmpty()) greekCase[cng[0]]?.let { features += "Case" to it }
                if (cng.length >= 2) greekNumber[cng[1]]?.let { features += "Number" to it }
                if (cng.length >= 3) greekGender[cng[2]]?.let { features += "Gender" to it }
            }
        }

        val summary = buildString {
            append(pos)
            if (features.isNotEmpty()) {
                append(" — ")
                append(features.joinToString(", ") { it.second })
            }
        }

        return MorphParse(
            rawCode = raw,
            shortCode = code,
            language = "Greek (Robinson)",
            partOfSpeech = pos,
            features = features,
            summary = summary,
        )
    }

    private fun decodeHebrew(raw: String, code: String): MorphParse {
        val body = code.removePrefix("H").removePrefix("A")
        val segments = body.split("/")
        val main = segments.lastOrNull().orEmpty()
        val pos = hebrewPos[main.firstOrNull()] ?: "Hebrew Word"
        val features = mutableListOf<Pair<String, String>>()

        if (segments.size > 1) {
            val prefixes = segments.dropLast(1).mapNotNull { hebrewPos[it.firstOrNull()] }
            if (prefixes.isNotEmpty()) features += "Prefixes" to prefixes.joinToString(" + ")
        }

        if (main.startsWith("V") && main.length >= 3) {
            hebrewStem[main[1]]?.let { features += "Stem (Binyan)" to it }
            hebrewConjugation[main[2]]?.let { features += "Conjugation" to it }
            if (main.length >= 4 && main[3] in '1'..'3') {
                features += "Person" to "${main[3]}${when (main[3]) { '1' -> "st"; '2' -> "nd"; else -> "rd" }}"
            }
            if (main.length >= 5) {
                when (main[4]) {
                    'm' -> features += "Gender" to "Masculine"
                    'f' -> features += "Gender" to "Feminine"
                    'c' -> features += "Gender" to "Common"
                }
            }
            if (main.length >= 6) {
                when (main[5]) {
                    's' -> features += "Number" to "Singular"
                    'p' -> features += "Number" to "Plural"
                }
            }
        } else if (main.startsWith("N") && main.length >= 2) {
            when (main[1]) {
                'c' -> features += "Type" to "Common"
                'p' -> features += "Type" to "Proper"
                'g' -> features += "Type" to "Gentilic"
            }
            if (main.length >= 3) {
                when (main[2]) {
                    'm' -> features += "Gender" to "Masculine"
                    'f' -> features += "Gender" to "Feminine"
                    'b' -> features += "Gender" to "Both"
                }
            }
            if (main.length >= 4) {
                when (main[3]) {
                    's' -> features += "Number" to "Singular"
                    'p' -> features += "Number" to "Plural"
                    'd' -> features += "Number" to "Dual"
                }
            }
            if (main.length >= 5) {
                when (main[4]) {
                    'a' -> features += "State" to "Absolute"
                    'c' -> features += "State" to "Construct"
                    'd' -> features += "State" to "Determined"
                }
            }
        }

        val summary = buildString {
            append(pos)
            if (features.isNotEmpty()) {
                append(" — ")
                append(features.joinToString(", ") { it.second })
            }
        }

        return MorphParse(
            rawCode = raw,
            shortCode = code,
            language = "Hebrew (OSHM)",
            partOfSpeech = pos,
            features = features,
            summary = summary,
        )
    }

    val quickReferenceLegend: List<Pair<String, String>> = listOf(
        "V-AAI-3S" to "Verb · Aorist Active Indicative · 3rd Singular",
        "V-PAI-1S" to "Verb · Present Active Indicative · 1st Singular",
        "V-PAP-NSM" to "Verb · Present Active Participle · Nom Sing Masc",
        "N-NSM" to "Noun · Nominative Singular Masculine",
        "N-GSF" to "Noun · Genitive Singular Feminine",
        "HVqp3ms" to "Hebrew Verb · Qal Perfect · 3rd Masc Sing",
        "HNcmsa" to "Hebrew Noun · Common Masc Sing Absolute",
    )
}
