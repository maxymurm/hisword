package com.adventdigital.hisword.data.sword

import com.adventdigital.hisword.data.sword.gbf.GbfTextFilter
import com.adventdigital.hisword.data.sword.io.CipherUtils
import com.adventdigital.hisword.data.sword.io.FileSystem
import com.adventdigital.hisword.data.sword.osis.OsisTextFilter
import com.adventdigital.hisword.data.sword.reader.RawComReader
import com.adventdigital.hisword.data.sword.reader.RawFilesReader
import com.adventdigital.hisword.data.sword.reader.RawGenBookReader
import com.adventdigital.hisword.data.sword.reader.RawLD4Reader
import com.adventdigital.hisword.data.sword.reader.RawTextReader
import com.adventdigital.hisword.data.sword.reader.ZComReader
import com.adventdigital.hisword.data.sword.reader.ZLDReader
import com.adventdigital.hisword.data.sword.reader.ZTextReader
import com.adventdigital.hisword.data.sword.tei.TeiTextFilter
import com.adventdigital.hisword.data.sword.thml.ThmlTextFilter

/**
 * High-level manager for SWORD modules (Bibles, Commentaries, Dictionaries, Devotionals, GenBooks).
 */
class SwordManager(
    private val basePath: String,
) {
    private val configs = mutableMapOf<String, SwordModuleConfig>()
    private val zTextReaders = mutableMapOf<String, ZTextReader>()
    private val rawTextReaders = mutableMapOf<String, RawTextReader>()
    private val zComReaders = mutableMapOf<String, ZComReader>()
    private val rawComReaders = mutableMapOf<String, RawComReader>()
    private val rawFilesReaders = mutableMapOf<String, RawFilesReader>()
    private val rawLD4Readers = mutableMapOf<String, RawLD4Reader>()
    private val rawGenBookReaders = mutableMapOf<String, RawGenBookReader>()
    private val zLDReaders = mutableMapOf<String, ZLDReader>()

    fun loadModules() {
        configs.clear()
        clearAllCaches()

        val modsDir = "$basePath/mods.d"
        if (!FileSystem.exists(modsDir)) return

        val confFiles = FileSystem.listDir(modsDir).filter { it.endsWith(".conf") }

        for (confFile in confFiles) {
            try {
                val confText = FileSystem.readText("$modsDir/$confFile")
                val config = SwordModuleConfig.parse(confText)
                val key = confFile.removeSuffix(".conf").lowercase()
                configs[key] = config.copy(moduleName = config.moduleName.ifBlank { key })
            } catch (_: Exception) {
            }
        }
    }

    fun getModules(): Map<String, SwordModuleConfig> = configs.toMap()

    fun getModulesByType(modDrv: SwordModuleConfig.ModDrv): Map<String, SwordModuleConfig> =
        configs.filter { it.value.modDrv == modDrv }

    fun getBibleModules(): Map<String, SwordModuleConfig> =
        configs.filter { it.value.modDrv.isBible }

    fun getCommentaryModules(): Map<String, SwordModuleConfig> =
        configs.filter { it.value.modDrv.isCommentary }

    fun getDictionaryModules(): Map<String, SwordModuleConfig> =
        configs.filter { it.value.modDrv.isDictionary && !it.value.isDailyDevotional }

    fun getDevotionalModules(): Map<String, SwordModuleConfig> =
        configs.filter { it.value.modDrv.isDictionary && it.value.isDailyDevotional }

    fun getGenBookModules(): Map<String, SwordModuleConfig> =
        configs.filter { it.value.modDrv.isGenBook }

    fun getImageModules(): Map<String, SwordModuleConfig> =
        configs.filter { it.value.isImages }

    /**
     * Resolve a SWORD `PreferredAbbreviation`/`Abbreviation` or canonical key to the loaded module key (`XI.11`).
     */
    fun resolveModuleKey(keyOrAbbrev: String): String? {
        val lower = keyOrAbbrev.trim().lowercase()
        if (lower in configs) return lower
        return configs.entries.firstOrNull { (_, cfg) ->
            cfg.abbreviation.equals(keyOrAbbrev.trim(), ignoreCase = true) ||
                cfg.moduleName.equals(keyOrAbbrev.trim(), ignoreCase = true)
        }?.key
    }

    // ── Bible (zText / rawText / rawText4) API ───────────────

    fun readVerse(
        moduleKey: String,
        bookOsisId: String,
        chapter: Int,
        verse: Int,
        stripMarkup: Boolean = true,
    ): String {
        val raw = readRawBibleVerse(moduleKey, bookOsisId, chapter, verse)
        return if (stripMarkup) filterMarkup(moduleKey, raw, preserveLineBreaks = false) else raw
    }

    fun readChapter(
        moduleKey: String,
        bookOsisId: String,
        chapter: Int,
        stripMarkup: Boolean = true,
    ): List<Pair<Int, String>> {
        val verses = readRawBibleChapter(moduleKey, bookOsisId, chapter)
        return if (stripMarkup) {
            verses.map { (num, text) -> num to filterMarkup(moduleKey, text) }
        } else {
            verses
        }
    }

    private fun readRawBibleVerse(
        moduleKey: String,
        bookOsisId: String,
        chapter: Int,
        verse: Int,
    ): String {
        val config = configs[moduleKey.lowercase()] ?: return ""
        return when (config.modDrv) {
            SwordModuleConfig.ModDrv.Z_TEXT,
            SwordModuleConfig.ModDrv.Z_TEXT4 -> getZTextReader(moduleKey)?.readVerse(bookOsisId, chapter, verse) ?: ""
            SwordModuleConfig.ModDrv.RAW_TEXT,
            SwordModuleConfig.ModDrv.RAW_TEXT4 -> getRawTextReader(moduleKey)?.readVerse(bookOsisId, chapter, verse) ?: ""
            else -> ""
        }
    }

    private fun readRawBibleChapter(
        moduleKey: String,
        bookOsisId: String,
        chapter: Int,
    ): List<Pair<Int, String>> {
        val config = configs[moduleKey.lowercase()] ?: return emptyList()
        return when (config.modDrv) {
            SwordModuleConfig.ModDrv.Z_TEXT,
            SwordModuleConfig.ModDrv.Z_TEXT4 -> getZTextReader(moduleKey)?.readChapter(bookOsisId, chapter) ?: emptyList()
            SwordModuleConfig.ModDrv.RAW_TEXT,
            SwordModuleConfig.ModDrv.RAW_TEXT4 -> getRawTextReader(moduleKey)?.readChapter(bookOsisId, chapter) ?: emptyList()
            else -> emptyList()
        }
    }

    // ── Markup Filter Dispatch ───────────────────────────────

    fun filterMarkup(moduleKey: String, text: String, preserveLineBreaks: Boolean = false): String {
        val config = configs[moduleKey.lowercase()]
        return when (config?.sourceType) {
            SwordModuleConfig.SourceType.OSIS -> OsisTextFilter.stripMarkup(text, preserveLineBreaks = preserveLineBreaks)
            SwordModuleConfig.SourceType.GBF -> GbfTextFilter.stripMarkup(text, preserveLineBreaks = preserveLineBreaks)
            SwordModuleConfig.SourceType.THML -> ThmlTextFilter.stripMarkup(text, preserveLineBreaks = preserveLineBreaks)
            SwordModuleConfig.SourceType.TEI -> TeiTextFilter.stripMarkup(text, preserveLineBreaks = preserveLineBreaks)
            SwordModuleConfig.SourceType.PLAIN, null -> {
                if (preserveLineBreaks) OsisTextFilter.normalizeMultiline(text) else text.trim()
            }
        }
    }

    fun extractStrongsNumbers(moduleKey: String, text: String): List<String> {
        val config = configs[moduleKey.lowercase()]
        return when (config?.sourceType) {
            SwordModuleConfig.SourceType.OSIS -> OsisTextFilter.extractStrongsNumbers(text)
            SwordModuleConfig.SourceType.GBF -> GbfTextFilter.extractStrongsNumbers(text)
            SwordModuleConfig.SourceType.THML -> ThmlTextFilter.extractStrongsNumbers(text)
            else -> emptyList()
        }
    }

    fun searchStrongsOccurrences(
        moduleKey: String,
        strongsNumber: String,
    ): List<StrongsOccurrence> {
        val config = configs[moduleKey.lowercase()] ?: return emptyList()
        if (!config.modDrv.isBible) return emptyList()

        val results = mutableListOf<StrongsOccurrence>()
        val normalizedTarget = strongsNumber.uppercase()

        for (book in SwordVersification.allBooks) {
            for (chapter in 1..book.chapterCount) {
                val verses = readRawBibleChapter(moduleKey, book.osisId, chapter)
                for ((verseNum, rawText) in verses) {
                    if (rawText.isBlank()) continue
                    val strongs = extractStrongsNumbers(moduleKey, rawText)
                    if (strongs.any { it.uppercase() == normalizedTarget }) {
                        results.add(
                            StrongsOccurrence(
                                bookOsisId = book.osisId,
                                bookName = book.name,
                                chapter = chapter,
                                verse = verseNum,
                                text = filterMarkup(moduleKey, rawText),
                            ),
                        )
                    }
                }
            }
        }
        return results
    }

    data class StrongsOccurrence(
        val bookOsisId: String,
        val bookName: String,
        val chapter: Int,
        val verse: Int,
        val text: String,
    )

    // ── Commentary (zCom / zCom4 / RawCom / RawCom4) API ─────

    fun readCommentary(
        moduleKey: String,
        bookOsisId: String,
        chapter: Int,
        verse: Int,
        stripMarkup: Boolean = true,
    ): String {
        val config = configs[moduleKey.lowercase()] ?: return ""
        val raw = when (config.modDrv) {
            SwordModuleConfig.ModDrv.Z_COM,
            SwordModuleConfig.ModDrv.Z_COM4 -> getZComReader(moduleKey)?.readVerse(bookOsisId, chapter, verse) ?: ""
            SwordModuleConfig.ModDrv.RAW_COM,
            SwordModuleConfig.ModDrv.RAW_COM4 -> getRawComReader(moduleKey)?.readVerse(bookOsisId, chapter, verse) ?: ""
            SwordModuleConfig.ModDrv.RAW_FILES -> getRawFilesReader(moduleKey)?.readVerse(bookOsisId, chapter, verse) ?: ""
            else -> ""
        }
        return if (stripMarkup) filterMarkup(moduleKey, raw, preserveLineBreaks = true) else raw
    }

    fun writePersonalCommentary(
        moduleKey: String,
        bookOsisId: String,
        chapter: Int,
        verse: Int,
        content: String,
    ): Boolean {
        val reader = getRawFilesReader(moduleKey) ?: return false
        reader.writeVerse(bookOsisId, chapter, verse, content)
        return true
    }

    fun readCommentaryChapter(
        moduleKey: String,
        bookOsisId: String,
        chapter: Int,
        stripMarkup: Boolean = true,
    ): List<Pair<Int, String>> {
        val config = configs[moduleKey.lowercase()] ?: return emptyList()
        val entries = when (config.modDrv) {
            SwordModuleConfig.ModDrv.Z_COM,
            SwordModuleConfig.ModDrv.Z_COM4 -> getZComReader(moduleKey)?.readChapter(bookOsisId, chapter) ?: emptyList()
            SwordModuleConfig.ModDrv.RAW_COM,
            SwordModuleConfig.ModDrv.RAW_COM4 -> getRawComReader(moduleKey)?.readChapter(bookOsisId, chapter) ?: emptyList()
            SwordModuleConfig.ModDrv.RAW_FILES -> getRawFilesReader(moduleKey)?.readChapter(bookOsisId, chapter) ?: emptyList()
            else -> emptyList()
        }
        return if (stripMarkup) {
            entries.map { (v, raw) -> v to filterMarkup(moduleKey, raw, preserveLineBreaks = true) }
        } else {
            entries
        }
    }

    // ── Dictionary / Devotional / GenBook API ────────────────

    fun lookupDictionary(moduleKey: String, key: String, stripMarkup: Boolean = true): String {
        val config = configs[moduleKey.lowercase()] ?: return ""
        val raw = when (config.modDrv) {
            SwordModuleConfig.ModDrv.RAW_LD4,
            SwordModuleConfig.ModDrv.RAW_LD -> getRawLD4Reader(moduleKey)?.lookup(key) ?: ""
            SwordModuleConfig.ModDrv.Z_LD -> getZLDReader(moduleKey)?.lookup(key) ?: ""
            SwordModuleConfig.ModDrv.RAW_GEN_BOOK -> getRawGenBookReader(moduleKey)?.lookup(key) ?: ""
            else -> ""
        }
        return if (stripMarkup) filterMarkup(moduleKey, raw, preserveLineBreaks = true) else raw
    }

    fun getDictionaryKeys(moduleKey: String): List<String> {
        val config = configs[moduleKey.lowercase()] ?: return emptyList()
        return when (config.modDrv) {
            SwordModuleConfig.ModDrv.RAW_LD4,
            SwordModuleConfig.ModDrv.RAW_LD -> getRawLD4Reader(moduleKey)?.getAllKeys() ?: emptyList()
            SwordModuleConfig.ModDrv.Z_LD -> getZLDReader(moduleKey)?.getAllKeys() ?: emptyList()
            SwordModuleConfig.ModDrv.RAW_GEN_BOOK -> getRawGenBookReader(moduleKey)?.getAllKeys() ?: emptyList()
            else -> emptyList()
        }
    }

    fun getGenBookKeys(moduleKey: String): List<String> {
        return getRawGenBookReader(moduleKey)?.getAllKeys() ?: emptyList()
    }

    fun readGenBookEntry(moduleKey: String, key: String, stripMarkup: Boolean = true): String {
        val raw = getRawGenBookReader(moduleKey)?.lookup(key) ?: return ""
        return if (stripMarkup) filterMarkup(moduleKey, raw, preserveLineBreaks = true) else raw
    }

    // ── Cipher key management ────────────────────────────────

    fun isModuleLocked(moduleKey: String): Boolean {
        val config = configs[moduleKey.lowercase()] ?: return false
        return CipherUtils.isLocked(config)
    }

    fun moduleRequiresCipherKey(moduleKey: String): Boolean {
        val config = configs[moduleKey.lowercase()] ?: return false
        return CipherUtils.requiresCipherKey(config)
    }

    fun setCipherKey(moduleKey: String, cipherKey: String) {
        val key = moduleKey.lowercase()
        val config = configs[key] ?: return
        val updatedEntries = config.rawEntries.toMutableMap()
        updatedEntries["cipherkey"] = cipherKey
        configs[key] = config.copy(rawEntries = updatedEntries)
        zTextReaders.remove(key)?.clearCache()
        rawTextReaders.remove(key)
        zComReaders.remove(key)?.clearCache()
        rawComReaders.remove(key)
        rawLD4Readers.remove(key)?.clearCache()
        rawGenBookReaders.remove(key)?.clearCache()
        zLDReaders.remove(key)
    }

    // ── Book/Chapter/Verse metadata ──────────────────────────

    fun getBooks(): List<SwordVersification.BookDef> = SwordVersification.allBooks

    fun getOTBooks(): List<SwordVersification.BookDef> = SwordVersification.otBooks

    fun getNTBooks(): List<SwordVersification.BookDef> = SwordVersification.ntBooks

    fun getVerseCount(bookOsisId: String, chapter: Int): Int {
        val (bookIndex, _) = SwordVersification.findBookByOsisId(bookOsisId) ?: return 0
        return SwordVersification.getVerseCount(bookIndex, chapter)
    }

    // ── Reader factory methods ───────────────────────────────

    private fun getZTextReader(moduleKey: String): ZTextReader? {
        val key = moduleKey.lowercase()
        zTextReaders[key]?.let { return it }
        val config = configs[key] ?: return null
        if (config.modDrv != SwordModuleConfig.ModDrv.Z_TEXT &&
            config.modDrv != SwordModuleConfig.ModDrv.Z_TEXT4
        ) return null
        val reader = ZTextReader(config, basePath)
        zTextReaders[key] = reader
        return reader
    }

    private fun getRawFilesReader(moduleKey: String): RawFilesReader? {
        val key = moduleKey.lowercase()
        rawFilesReaders[key]?.let { return it }
        val config = configs[key] ?: return null
        if (config.modDrv != SwordModuleConfig.ModDrv.RAW_FILES) return null
        val reader = RawFilesReader(config, basePath)
        rawFilesReaders[key] = reader
        return reader
    }

    private fun getRawTextReader(moduleKey: String): RawTextReader? {
        val key = moduleKey.lowercase()
        rawTextReaders[key]?.let { return it }
        val config = configs[key] ?: return null
        if (config.modDrv != SwordModuleConfig.ModDrv.RAW_TEXT &&
            config.modDrv != SwordModuleConfig.ModDrv.RAW_TEXT4
        ) return null
        val reader = RawTextReader(config, basePath)
        rawTextReaders[key] = reader
        return reader
    }

    private fun getZComReader(moduleKey: String): ZComReader? {
        val key = moduleKey.lowercase()
        zComReaders[key]?.let { return it }
        val config = configs[key] ?: return null
        if (config.modDrv != SwordModuleConfig.ModDrv.Z_COM &&
            config.modDrv != SwordModuleConfig.ModDrv.Z_COM4
        ) return null
        val reader = ZComReader(config, basePath)
        zComReaders[key] = reader
        return reader
    }

    private fun getRawComReader(moduleKey: String): RawComReader? {
        val key = moduleKey.lowercase()
        rawComReaders[key]?.let { return it }
        val config = configs[key] ?: return null
        if (config.modDrv != SwordModuleConfig.ModDrv.RAW_COM &&
            config.modDrv != SwordModuleConfig.ModDrv.RAW_COM4
        ) return null
        val reader = RawComReader(config, basePath)
        rawComReaders[key] = reader
        return reader
    }

    private fun getRawLD4Reader(moduleKey: String): RawLD4Reader? {
        val key = moduleKey.lowercase()
        rawLD4Readers[key]?.let { return it }
        val config = configs[key] ?: return null
        val reader = RawLD4Reader(config, basePath)
        rawLD4Readers[key] = reader
        return reader
    }

    private fun getZLDReader(moduleKey: String): ZLDReader? {
        val key = moduleKey.lowercase()
        zLDReaders[key]?.let { return it }
        val config = configs[key] ?: return null
        val reader = ZLDReader(config, basePath)
        zLDReaders[key] = reader
        return reader
    }

    private fun getRawGenBookReader(moduleKey: String): RawGenBookReader? {
        val key = moduleKey.lowercase()
        rawGenBookReaders[key]?.let { return it }
        val config = configs[key] ?: return null
        if (config.modDrv != SwordModuleConfig.ModDrv.RAW_GEN_BOOK) return null
        val reader = RawGenBookReader(config, basePath)
        rawGenBookReaders[key] = reader
        return reader
    }

    fun clearAllCaches() {
        zTextReaders.values.forEach { it.clearCache() }
        zComReaders.values.forEach { it.clearCache() }
        rawLD4Readers.values.forEach { it.clearCache() }
        rawGenBookReaders.values.forEach { it.clearCache() }
        zTextReaders.clear()
        rawTextReaders.clear()
        zComReaders.clear()
        rawComReaders.clear()
        rawFilesReaders.clear()
        rawLD4Readers.clear()
        rawGenBookReaders.clear()
        zLDReaders.clear()
    }
}
