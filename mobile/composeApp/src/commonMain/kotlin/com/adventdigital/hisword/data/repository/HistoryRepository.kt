package com.adventdigital.hisword.data.repository

import com.adventdigital.hisword.data.local.AndroidBibleDatabase
import com.adventdigital.hisword.util.Ari
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

data class ReadingHistoryItem(
    val id: Long,
    val moduleKey: String,
    val bookId: Int,
    val chapter: Int,
    val verse: Int,
    val ari: Int,
    val visitedAt: String,
    val visitedEpochMs: Long,
)

data class MostReadBookStat(
    val bookId: Int,
    val bookName: String,
    val readCount: Long,
)

class HistoryRepository(
    private val db: AndroidBibleDatabase,
) {
    fun recordVisit(moduleKey: String, bookId: Int, chapter: Int, verse: Int = 1) {
        val now = Clock.System.now()
        val epochMs = now.toEpochMilliseconds()
        val iso = now.toLocalDateTime(TimeZone.currentSystemDefault()).toString()
        val ari = Ari.encode(bookId, chapter, verse)
        runCatching {
            db.syncQueries.insertReadingHistory(
                module_key = moduleKey,
                book_id = bookId.toLong(),
                chapter = chapter.toLong(),
                verse = verse.toLong(),
                ari = ari.toLong(),
                visited_at = iso,
                visited_epoch_ms = epochMs,
            )
        }
    }

    fun getRecentHistory(limit: Long = 200): List<ReadingHistoryItem> {
        return runCatching {
            db.syncQueries.getRecentHistory(limit).executeAsList().map { row ->
                ReadingHistoryItem(
                    id = row.id,
                    moduleKey = row.module_key,
                    bookId = row.book_id.toInt(),
                    chapter = row.chapter.toInt(),
                    verse = row.verse.toInt(),
                    ari = row.ari.toInt(),
                    visitedAt = row.visited_at,
                    visitedEpochMs = row.visited_epoch_ms,
                )
            }
        }.getOrDefault(emptyList())
    }

    fun deleteEntry(id: Long) {
        runCatching { db.syncQueries.deleteHistoryEntry(id) }
    }

    fun clearAll() {
        runCatching { db.syncQueries.clearAllHistory() }
    }

    fun getMostReadBooks(limit: Long = 5): List<MostReadBookStat> {
        return runCatching {
            db.syncQueries.getMostReadBooks(limit).executeAsList().map { row ->
                val bookId = row.book_id.toInt()
                val name = SwordBibleReader.bookDefForId(bookId)?.name ?: "Book $bookId"
                MostReadBookStat(bookId = bookId, bookName = name, readCount = row.read_count)
            }
        }.getOrDefault(emptyList())
    }

    /**
     * Compute consecutive daily reading streak (days) from reading history dates.
     */
    fun getCurrentStreakDays(): Int {
        val history = getRecentHistory(1000)
        if (history.isEmpty()) return 0
        val distinctDays = history
            .mapNotNull { it.visitedAt.take(10).takeIf { d -> d.length == 10 } }
            .distinct()
            .sortedDescending()
        if (distinctDays.isEmpty()) return 0

        val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
        var streak = 0
        var expectedEpochDays = today.toEpochDays()
        for (dateStr in distinctDays) {
            val parts = dateStr.split("-")
            if (parts.size != 3) continue
            val d = runCatching {
                kotlinx.datetime.LocalDate(parts[0].toInt(), parts[1].toInt(), parts[2].toInt())
            }.getOrNull() ?: continue
            val epochDay = d.toEpochDays()
            if (epochDay == expectedEpochDays) {
                streak++
                expectedEpochDays--
            } else if (streak == 0 && epochDay == expectedEpochDays - 1) {
                // Allow streak to still count if user hasn't read yet today
                streak++
                expectedEpochDays = epochDay - 1
            } else {
                break
            }
        }
        return streak
    }

    /**
     * Chapters read on each of the last 7 days (oldest to newest) for ReadingStatsScreen bar chart.
     */
    fun getLast7DaysCounts(): List<Pair<String, Int>> {
        val history = getRecentHistory(1000)
        val countsByDate = history.groupingBy { it.visitedAt.take(10) }.eachCount()
        val todayEpoch = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date.toEpochDays()
        return (6 downTo 0).map { offset ->
            val date = kotlinx.datetime.LocalDate.fromEpochDays(todayEpoch - offset)
            val key = date.toString()
            val label = date.dayOfWeek.name.take(3)
            label to (countsByDate[key] ?: 0)
        }
    }
}
