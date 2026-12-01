package com.adventdigital.hisword.data.repository

import kotlinx.datetime.Clock
import com.adventdigital.hisword.data.local.AndroidBibleDatabase
import com.adventdigital.hisword.data.sword.SwordManager
import com.adventdigital.hisword.data.sword.SwordModuleConfig
import com.adventdigital.hisword.data.sword.SwordVersification
import com.adventdigital.hisword.domain.model.SearchResult
import com.adventdigital.hisword.domain.model.Verse
import com.adventdigital.hisword.domain.repository.BibleReader
import com.adventdigital.hisword.domain.repository.ModuleInfo
import com.adventdigital.hisword.util.Ari

/**
 * BibleReader implementation backed by the SWORD engine with optional
 * SQLite verse_cache indexing for fast offline full-text search.
 *
 * Translates between integer bookId (1-based: Gen=1, Rev=66)
 * and OSIS IDs used by the SWORD API.
 */
class SwordBibleReader(
    private val swordManager: SwordManager,
    private val db: AndroidBibleDatabase? = null,
) : BibleReader {

    override suspend fun readChapter(moduleKey: String, bookId: Int, chapter: Int): List<Verse> {
        val bookDef = bookDefForId(bookId) ?: return emptyList()
        val rawVerses = swordManager.readChapter(moduleKey, bookDef.osisId, chapter, stripMarkup = false)
        return rawVerses.map { (verseNum, rawText) ->
            val ari = Ari.encode(bookId, chapter, verseNum)
            val plain = swordManager.filterMarkup(moduleKey, rawText)
            Verse(
                bibleVersionId = 0,
                ari = ari,
                bookId = bookId,
                chapter = chapter,
                verse = verseNum,
                text = rawText,
                textWithoutFormatting = plain,
            )
        }
    }

    override suspend fun readVerse(moduleKey: String, ari: Int): Verse? {
        val bookId = Ari.decodeBook(ari)
        val chapter = Ari.decodeChapter(ari)
        val verse = Ari.decodeVerse(ari)
        val bookDef = bookDefForId(bookId) ?: return null

        val rawText = swordManager.readVerse(moduleKey, bookDef.osisId, chapter, verse, stripMarkup = false)
        if (rawText.isBlank()) return null
        val plain = swordManager.filterMarkup(moduleKey, rawText)

        return Verse(
            bibleVersionId = 0,
            ari = ari,
            bookId = bookId,
            chapter = chapter,
            verse = verse,
            text = rawText,
            textWithoutFormatting = plain,
        )
    }

    override suspend fun hasDataFiles(moduleKey: String): Boolean {
        return swordManager.getModules().containsKey(moduleKey.lowercase())
    }

    override suspend fun search(moduleKey: String, query: String, maxResults: Int): List<SearchResult> {
        val cleanedQuery = query.trim().removeSurrounding("\"")
        if (cleanedQuery.isBlank()) return emptyList()

        // Fast path: query SQLite verse_cache index if this module has been indexed
        val database = db
        if (database != null) {
            val cachedCount = database.bibleQueries.countCachedVersesForModule(moduleKey.lowercase()).executeAsOne()
            if (cachedCount > 0L) {
                return database.bibleQueries.searchCachedVerses(
                    moduleKey = moduleKey.lowercase(),
                    query = cleanedQuery,
                    limit = maxResults.toLong(),
                ).executeAsList().map { row ->
                    val bookDef = bookDefForId(row.book_id.toInt())
                    SearchResult(
                        verse = Verse(
                            bibleVersionId = 0,
                            ari = row.ari.toInt(),
                            bookId = row.book_id.toInt(),
                            chapter = row.chapter.toInt(),
                            verse = row.verse.toInt(),
                            text = row.text,
                            textWithoutFormatting = row.text_plain ?: row.text,
                        ),
                        bookName = bookDef?.name ?: "Book ${row.book_id}",
                    )
                }
            }
        }

        // Fallback: direct SWORD binary scan
        val results = mutableListOf<SearchResult>()
        val lowerQuery = cleanedQuery.lowercase()

        for ((index, bookDef) in SwordVersification.allBooks.withIndex()) {
            val bookId = index + 1
            for (chapter in 1..bookDef.chapterCount) {
                val verses = swordManager.readChapter(moduleKey, bookDef.osisId, chapter)
                for ((verseNum, text) in verses) {
                    if (text.lowercase().contains(lowerQuery)) {
                        val ari = Ari.encode(bookId, chapter, verseNum)
                        results.add(
                            SearchResult(
                                verse = Verse(
                                    bibleVersionId = 0,
                                    ari = ari,
                                    bookId = bookId,
                                    chapter = chapter,
                                    verse = verseNum,
                                    text = text,
                                    textWithoutFormatting = text,
                                ),
                                bookName = bookDef.name,
                            )
                        )
                        if (results.size >= maxResults) return results
                    }
                }
            }
        }
        return results
    }

    /**
     * Index an installed SWORD module into SQLite verse_cache for instant offline searches.
     */
    suspend fun indexModule(moduleKey: String, onProgress: (Int, Int) -> Unit = { _, _ -> }): Int {
        val database = db ?: return 0
        val normalizedKey = moduleKey.lowercase()
        val now = Clock.System.now().toString()
        var indexed = 0
        val totalBooks = SwordVersification.allBooks.size

        for ((index, bookDef) in SwordVersification.allBooks.withIndex()) {
            val bookId = index + 1
            database.transaction {
                for (chapter in 1..bookDef.chapterCount) {
                    val verses = swordManager.readChapter(moduleKey, bookDef.osisId, chapter, stripMarkup = false)
                    for ((verseNum, rawText) in verses) {
                        val plain = swordManager.filterMarkup(moduleKey, rawText)
                        val ari = Ari.encode(bookId, chapter, verseNum)
                        database.bibleQueries.insertCachedVerse(
                            module_key = normalizedKey,
                            book_id = bookId.toLong(),
                            chapter = chapter.toLong(),
                            verse = verseNum.toLong(),
                            ari = ari.toLong(),
                            text = rawText,
                            text_plain = plain,
                            cached_at = now,
                        )
                        indexed++
                    }
                }
            }
            onProgress(index + 1, totalBooks)
        }
        return indexed
    }

    override suspend fun getModuleInfo(moduleKey: String): ModuleInfo? {
        val config = swordManager.getModules()[moduleKey.lowercase()] ?: return null
        return ModuleInfo(
            key = moduleKey,
            name = config.description.ifBlank { config.moduleName },
            description = config.rawEntries["about"] ?: "",
            language = config.language,
            engine = "sword",
            hasOT = config.modDrv.isBible,
            hasNT = config.modDrv.isBible,
        )
    }

    companion object {
        /**
         * Maps 1-based bookId to SwordVersification BookDef.
         * bookId 1 = Genesis (index 0), bookId 66 = Revelation (index 65).
         */
        fun bookDefForId(bookId: Int): SwordVersification.BookDef? {
            val index = bookId - 1
            if (index < 0 || index >= SwordVersification.allBooks.size) return null
            return SwordVersification.allBooks[index]
        }

        /**
         * Maps OSIS ID to 1-based bookId.
         */
        fun bookIdForOsis(osisId: String): Int? {
            val (index, _) = SwordVersification.findBookByOsisId(osisId) ?: return null
            return index + 1
        }
    }
}
