package com.adventdigital.hisword.domain.repository

import com.adventdigital.hisword.domain.model.SearchResult
import com.adventdigital.hisword.domain.model.Verse

/**
 * Interface for reading Bible text from SWORD modules.
 * Implementation: SwordBibleReader (OSIS/GBF/ThML/TEI/Plain SWORD modules).
 *
 * bookId is 1-based: Genesis=1, Exodus=2, ... Revelation=66
 */
interface BibleReader {
    suspend fun readChapter(moduleKey: String, bookId: Int, chapter: Int): List<Verse>
    suspend fun readVerse(moduleKey: String, ari: Int): Verse?
    suspend fun hasDataFiles(moduleKey: String): Boolean
    suspend fun search(moduleKey: String, query: String, maxResults: Int = 200): List<SearchResult>
    suspend fun getModuleInfo(moduleKey: String): ModuleInfo?
}

data class ModuleInfo(
    val key: String,
    val name: String,
    val description: String,
    val language: String,
    val engine: String = "sword",
    val hasOT: Boolean,
    val hasNT: Boolean,
)

/**
 * Provides the SWORD BibleReader instance.
 */
class BibleReaderFactory(
    private val swordReader: BibleReader,
) {
    fun readerFor(engine: String = "sword"): BibleReader = swordReader

    fun allReaders(): Map<String, BibleReader> = mapOf(
        "sword" to swordReader,
    )
}

/**
 * No-op placeholder reader for testing.
 */
object NoOpBibleReader : BibleReader {
    override suspend fun readChapter(moduleKey: String, bookId: Int, chapter: Int): List<Verse> = emptyList()
    override suspend fun readVerse(moduleKey: String, ari: Int): Verse? = null
    override suspend fun hasDataFiles(moduleKey: String): Boolean = false
    override suspend fun search(moduleKey: String, query: String, maxResults: Int): List<SearchResult> = emptyList()
    override suspend fun getModuleInfo(moduleKey: String): ModuleInfo? = null
}
