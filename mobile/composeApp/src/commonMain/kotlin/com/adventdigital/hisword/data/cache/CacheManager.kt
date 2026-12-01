package com.adventdigital.hisword.data.cache

import com.adventdigital.hisword.data.local.AndroidBibleDatabase
import com.adventdigital.hisword.data.sword.SwordManager

/**
 * Unified Cache Manager (PS.11):
 * Manages bounded in-memory chapter LRU cache, SQLDelight `verse_cache`,
 * and SWORD reader block caches.
 */
class CacheManager(
    private val db: AndroidBibleDatabase,
    private val swordManager: SwordManager,
    private val maxMemoryChapters: Int = 32,
) {
    private val chapterCache = LinkedHashMap<String, List<String>>()

    fun getChapter(key: String): List<String>? {
        val value = chapterCache.remove(key) ?: return null
        chapterCache[key] = value
        return value
    }

    fun putChapter(key: String, verses: List<String>) {
        if (chapterCache.containsKey(key)) {
            chapterCache.remove(key)
        } else if (chapterCache.size >= maxMemoryChapters) {
            val oldest = chapterCache.keys.firstOrNull()
            if (oldest != null) chapterCache.remove(oldest)
        }
        chapterCache[key] = verses
    }

    fun memoryEntryCount(): Int = chapterCache.size

    fun diskCachedVerseCount(): Long = runCatching {
        db.bibleQueries.countAllCachedVerses().executeAsOne()
    }.getOrDefault(0L)

    fun clearMemoryCache() {
        chapterCache.clear()
        swordManager.clearAllCaches()
    }

    fun clearAllCaches(): Long {
        val diskCount = diskCachedVerseCount()
        chapterCache.clear()
        runCatching { db.bibleQueries.clearAllVerseCache() }
        runCatching { swordManager.clearAllCaches() }
        return diskCount
    }
}
