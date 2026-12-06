package com.adventdigital.hisword.data.sword

import com.adventdigital.hisword.data.sword.io.SwordEncoding

data class SwordModuleConfig(
    val moduleName: String,
    val description: String = "",
    val modDrv: ModDrv = ModDrv.UNKNOWN,
    val dataPath: String = "",
    val compressType: CompressType = CompressType.NONE,
    val blockType: BlockType = BlockType.CHAPTER,
    val sourceType: SourceType = SourceType.PLAIN,
    val encoding: String = "Latin-1",
    val language: String = "en",
    val version: String = "",
    val about: String = "",
    val rawEntries: Map<String, String> = emptyMap(),
    val multiValueEntries: Map<String, List<String>> = emptyMap(),
) {
    enum class ModDrv {
        Z_TEXT, Z_TEXT4, RAW_TEXT, RAW_TEXT4,
        Z_COM, Z_COM4, RAW_COM, RAW_COM4, RAW_FILES,
        RAW_LD, RAW_LD4, Z_LD,
        RAW_GEN_BOOK, UNKNOWN;

        val isBible: Boolean
            get() = this == Z_TEXT || this == Z_TEXT4 || this == RAW_TEXT || this == RAW_TEXT4

        val isCommentary: Boolean
            get() = this == Z_COM || this == Z_COM4 || this == RAW_COM || this == RAW_COM4 || this == RAW_FILES

        val isDictionary: Boolean
            get() = this == RAW_LD || this == RAW_LD4 || this == Z_LD

        val isGenBook: Boolean
            get() = this == RAW_GEN_BOOK

        val isCompressed: Boolean
            get() = this == Z_TEXT || this == Z_TEXT4 || this == Z_COM || this == Z_COM4 || this == Z_LD

        val isWritable: Boolean
            get() = this == RAW_FILES

        companion object {
            fun from(s: String): ModDrv = when (s.lowercase().trim()) {
                "ztext" -> Z_TEXT
                "ztext4" -> Z_TEXT4
                "rawtext" -> RAW_TEXT
                "rawtext4" -> RAW_TEXT4
                "zcom" -> Z_COM
                "zcom4" -> Z_COM4
                "rawcom" -> RAW_COM
                "rawcom4" -> RAW_COM4
                "rawfiles" -> RAW_FILES
                "rawld" -> RAW_LD
                "rawld4" -> RAW_LD4
                "zld" -> Z_LD
                "rawgenbook" -> RAW_GEN_BOOK
                else -> UNKNOWN
            }
        }
    }

    val features: List<String>
        get() = multiValueEntries["feature"] ?: rawEntries["feature"]?.let { listOf(it) }.orEmpty()

    val globalOptionFilters: List<String>
        get() = multiValueEntries["globaloptionfilter"] ?: rawEntries["globaloptionfilter"]?.let { listOf(it) }.orEmpty()

    val localStripFilters: List<String>
        get() = multiValueEntries["localstripfilter"] ?: rawEntries["localstripfilter"]?.let { listOf(it) }.orEmpty()

    val versification: String
        get() = rawEntries["versification"]?.ifBlank { "KJV" } ?: "KJV"

    val isDailyDevotional: Boolean
        get() = features.any { it.contains("DailyDevotion", ignoreCase = true) } ||
            rawEntries["category"]?.contains("Devotional", ignoreCase = true) == true

    val isImages: Boolean
        get() = features.any { it.equals("Images", ignoreCase = true) } ||
            rawEntries["category"]?.contains("Images", ignoreCase = true) == true

    // Bishop & Xiphos & JSword .conf metadata helpers (BS.6, JS.7, XI.11)
    val abbreviation: String
        get() = rawEntries["preferredabbreviation"]?.ifBlank { null }
            ?: rawEntries["abbreviation"]?.ifBlank { null }
            ?: moduleName

    val unlockInfo: String get() = decodeRtf(rawEntries["unlockinfo"].orEmpty())
    val unlockUrl: String get() = rawEntries["unlockurl"].orEmpty()
    val shortCopyright: String get() = rawEntries["shortcopyright"].orEmpty()
    val shortPromo: String get() = rawEntries["shortpromo"].orEmpty()
    val distributionLicense: String get() = rawEntries["distributionlicense"]?.ifBlank { "Public Domain" } ?: "Public Domain"
    val swordVersionDate: String get() = rawEntries["swordversiondate"].orEmpty()
    val osisQToTick: Boolean get() = !rawEntries["osisqtotick"].equals("false", ignoreCase = true)
    val strongsPadding: Boolean get() = !rawEntries["strongspadding"].equals("false", ignoreCase = true)
    val caseSensitiveKeys: Boolean get() = rawEntries["casesensitivekeys"].equals("true", ignoreCase = true)
    val sigla: List<String>
        get() = (1..5).mapNotNull { rawEntries["siglum$it"]?.takeIf { s -> s.isNotBlank() } }

    val isUnorthodox: Boolean
        get() = rawEntries["category"]?.let {
            it.contains("Cults / Unorthodox", ignoreCase = true) || it.contains("Questionable", ignoreCase = true)
        } == true

    fun localizedDescription(localeCode: String): String =
        rawEntries["description_${localeCode.lowercase()}"]
            ?: rawEntries["description_${localeCode.substringBefore('-').lowercase()}"]
            ?: description

    enum class CompressType { NONE, ZIP, LZSS, BZIP2, XZ }

    enum class BlockType(val filePrefix: Char) {
        BOOK('b'), CHAPTER('c'), VERSE('v');
    }

    enum class SourceType { OSIS, THML, GBF, TEI, PLAIN }

    companion object {
        private val MULTI_VALUE_KEYS = setOf("globaloptionfilter", "feature", "localstripfilter")

        fun parse(confText: String): SwordModuleConfig {
            val cleaned = confText.removePrefix("\uFEFF").replace("\r\n", "\n").replace("\r", "\n")
            val lines = cleaned.lines()
            if (lines.isEmpty()) return SwordModuleConfig("unknown")

            var moduleName = "unknown"
            val entries = mutableMapOf<String, String>()
            val multiEntries = mutableMapOf<String, MutableList<String>>()
            var currentKey: String? = null
            var currentValue = StringBuilder()
            var continueWithBackslash = false

            fun flushCurrent() {
                val k = currentKey ?: return
                val value = currentValue.toString().trimEnd()
                entries[k] = value
                if (k in MULTI_VALUE_KEYS) {
                    multiEntries.getOrPut(k) { mutableListOf() }.add(value)
                }
            }

            for (rawLine in lines) {
                val trimmed = rawLine.trim()

                if (continueWithBackslash && currentKey != null) {
                    val hasTrailing = rawLine.endsWith("\\") && !rawLine.endsWith("\\\\")
                    val piece = if (hasTrailing) rawLine.dropLast(1) else rawLine
                    currentValue.append(piece)
                    continueWithBackslash = hasTrailing
                    continue
                }

                if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith(";")) continue

                if (trimmed.startsWith("[") && trimmed.endsWith("]") && trimmed.length > 2) {
                    flushCurrent()
                    currentKey = null
                    moduleName = trimmed.substring(1, trimmed.length - 1).trim()
                    continue
                }

                if (rawLine.isNotEmpty() && (rawLine[0] == ' ' || rawLine[0] == '\t') && currentKey != null) {
                    currentValue.append("\n").append(trimmed)
                    continue
                }

                val eqIdx = rawLine.indexOf('=')
                if (eqIdx > 0) {
                    flushCurrent()
                    val key = rawLine.substring(0, eqIdx).trim().lowercase()
                    val rawVal = rawLine.substring(eqIdx + 1).trimStart()
                    val hasTrailing = rawVal.endsWith("\\") && !rawVal.endsWith("\\\\")
                    val value = if (hasTrailing) rawVal.dropLast(1) else rawVal.trimEnd()
                    currentKey = key
                    currentValue = StringBuilder(value)
                    continueWithBackslash = hasTrailing
                }
            }
            flushCurrent()

            val modDrv = ModDrv.from(entries["moddrv"] ?: "")

            return SwordModuleConfig(
                moduleName = moduleName,
                description = entries["description"] ?: "",
                modDrv = modDrv,
                dataPath = normalizeDataPath(entries["datapath"] ?: ""),
                compressType = when (entries["compresstype"]?.lowercase()?.trim()) {
                    "zip" -> CompressType.ZIP
                    "lzss" -> CompressType.LZSS
                    "bzip2" -> CompressType.BZIP2
                    "xz" -> CompressType.XZ
                    else -> if (modDrv.isCompressed) CompressType.LZSS else CompressType.NONE
                },
                blockType = when (entries["blocktype"]?.lowercase()?.trim()) {
                    "book" -> BlockType.BOOK
                    "chapter" -> BlockType.CHAPTER
                    "verse" -> BlockType.VERSE
                    else -> BlockType.CHAPTER
                },
                sourceType = when (entries["sourcetype"]?.lowercase()?.trim()) {
                    "osis" -> SourceType.OSIS
                    "thml" -> SourceType.THML
                    "gbf" -> SourceType.GBF
                    "tei" -> SourceType.TEI
                    else -> SourceType.PLAIN
                },
                encoding = entries["encoding"]?.ifBlank { "Latin-1" } ?: "Latin-1",
                language = entries["lang"] ?: "en",
                version = entries["version"] ?: "",
                about = decodeRtf(entries["about"] ?: ""),
                rawEntries = entries,
                multiValueEntries = multiEntries,
            )
        }

        fun decodeRtf(text: String): String {
            if (text.isEmpty()) return ""
            var out = text
                .replace("\\par ", "\n")
                .replace("\\par", "\n")
                .replace("\\pard", "")
                .replace("\\qc", "")
            // CP1252 hex escapes \'XX
            out = Regex("""\\'([0-9a-fA-F]{2})""").replace(out) { m ->
                val b = m.groupValues[1].toInt(16).toByte()
                SwordEncoding.decodeCp1252(byteArrayOf(b))
            }
            // Signed/unsigned Unicode escapes \uNNNN? or \u-NNNN?
            out = Regex("""\\u(-?\d+)\??""").replace(out) { m ->
                var code = m.groupValues[1].toInt()
                if (code < 0) code += 65536
                code.toChar().toString()
            }
            out = Regex("""\\[a-z]+\d*\s?""").replace(out, "")
            return out.trim()
        }

        private fun normalizeDataPath(path: String): String {
            var result = path.trim()
            if (result.startsWith("./")) result = result.substring(2)
            if (result.endsWith("/")) result = result.substring(0, result.length - 1)
            return result
        }
    }
}
