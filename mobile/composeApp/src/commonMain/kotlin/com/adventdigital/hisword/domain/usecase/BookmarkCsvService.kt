package com.adventdigital.hisword.domain.usecase

import com.adventdigital.hisword.data.andbible.AndBibleStore
import com.adventdigital.hisword.data.repository.SwordBibleReader
import com.adventdigital.hisword.domain.model.Label
import com.adventdigital.hisword.domain.model.Marker
import com.adventdigital.hisword.domain.repository.MarkerRepository
import com.adventdigital.hisword.util.Ari
import com.adventdigital.hisword.util.PassageReferenceParser
import kotlinx.coroutines.flow.first

data class CsvImportReport(
    val created: Int,
    val labelsCreated: Int,
    val errors: Int,
)

/**
 * 18-Column Semicolon-Delimited Bookmark CSV Export & Import (AN.4 — AndBible BookmarkCsvUtils parity).
 */
object BookmarkCsvService {

    val ALL_COLUMNS: List<String> = listOf(
        "osisRef",
        "bibleRef",
        "document",
        "book",
        "chapterStart",
        "verseStart",
        "chapterEnd",
        "verseEnd",
        "id",
        "ordinalStart",
        "ordinalEnd",
        "createdAt",
        "lastUpdatedOn",
        "startOffset",
        "endOffset",
        "labels",
        "notes",
        "customIcon",
    )

    suspend fun exportCsv(
        markerRepo: MarkerRepository,
        selectedColumns: List<String> = ALL_COLUMNS,
        moduleKey: String = "KJV",
    ): String {
        val cols = selectedColumns.ifEmpty { ALL_COLUMNS }
        val markers = markerRepo.getAllMarkersSnapshot().sortedBy { it.ari }
        val sb = StringBuilder()
        sb.appendLine(cols.joinToString(";"))

        for (m in markers) {
            val bookId = Ari.decodeBook(m.ari)
            val chapter = Ari.decodeChapter(m.ari)
            val verseStart = Ari.decodeVerse(m.ari)
            val verseEnd = verseStart + (m.verseCount.coerceAtLeast(1) - 1)
            val def = SwordBibleReader.bookDefForId(bookId)
            val osisBook = def?.osisId ?: "Gen"
            val bookName = def?.name ?: "Book $bookId"
            val osisRef = if (verseEnd > verseStart) "$osisBook.$chapter.$verseStart-$osisBook.$chapter.$verseEnd" else "$osisBook.$chapter.$verseStart"
            val bibleRef = if (verseEnd > verseStart) "$bookName $chapter:$verseStart-$verseEnd" else "$bookName $chapter:$verseStart"
            val labels = runCatching { markerRepo.getLabelsForMarker(m.id).first() }
                .getOrDefault(emptyList())
                .joinToString(", ") { it.title }
            val extra = AndBibleStore.markerExtras.value[m.id]

            val values = mapOf(
                "osisRef" to osisRef,
                "bibleRef" to bibleRef,
                "document" to moduleKey,
                "book" to osisBook,
                "chapterStart" to chapter.toString(),
                "verseStart" to verseStart.toString(),
                "chapterEnd" to chapter.toString(),
                "verseEnd" to verseEnd.toString(),
                "id" to m.gid.ifBlank { m.id.toString() },
                "ordinalStart" to m.ari.toString(),
                "ordinalEnd" to Ari.encode(bookId, chapter, verseEnd).toString(),
                "createdAt" to m.createdAt.orEmpty(),
                "lastUpdatedOn" to m.updatedAt.orEmpty(),
                "startOffset" to (m.startOffset?.toString() ?: ""),
                "endOffset" to (m.endOffset?.toString() ?: ""),
                "labels" to labels,
                "notes" to m.caption,
                "customIcon" to (extra?.customIcon ?: ""),
            )
            sb.appendLine(cols.joinToString(";") { col -> escapeCsvField(values[col].orEmpty()) })
        }

        return sb.toString().trimEnd()
    }

    suspend fun importCsv(
        markerRepo: MarkerRepository,
        csvText: String,
    ): CsvImportReport {
        val lines = csvText.replace("\r\n", "\n").split("\n").filter { it.isNotBlank() }
        if (lines.size < 2) return CsvImportReport(0, 0, 0)

        val headers = parseCsvLine(lines.first()).map { it.trim() }
        val existingLabels = runCatching { markerRepo.getLabels().first() }.getOrDefault(emptyList())
        val labelByName = existingLabels.associateBy { it.title.lowercase() }.toMutableMap()

        var created = 0
        var labelsCreated = 0
        var errors = 0

        for (line in lines.drop(1)) {
            val cols = parseCsvLine(line)
            val row = headers.mapIndexed { idx, h -> h to cols.getOrElse(idx) { "" }.trim() }.toMap()

            val bookRaw = row["book"].orEmpty()
            var bookId = PassageReferenceParser.resolveBookId(bookRaw)
            var chapter = row["chapterStart"]?.toIntOrNull()
            var verseStart = row["verseStart"]?.toIntOrNull()
            var verseEnd = row["verseEnd"]?.toIntOrNull()

            if (bookId == null || chapter == null || verseStart == null) {
                val fallback = row["osisRef"].orEmpty().ifBlank { row["bibleRef"].orEmpty() }
                val parsed = PassageReferenceParser.parse(fallback.substringBefore("-").replace('.', ' '))
                if (parsed != null) {
                    bookId = parsed.bookId
                    chapter = parsed.chapter
                    verseStart = parsed.verseStart
                    verseEnd = parsed.verseEnd
                }
            }

            if (bookId == null || chapter == null || verseStart == null || chapter < 1 || verseStart < 1) {
                errors++
                continue
            }

            val vEnd = (verseEnd ?: verseStart).coerceAtLeast(verseStart)
            val marker = markerRepo.createMarker(
                Marker(
                    gid = row["id"].orEmpty(),
                    ari = Ari.encode(bookId, chapter, verseStart),
                    kind = Marker.KIND_BOOKMARK,
                    caption = row["notes"].orEmpty().ifBlank { row["bibleRef"].orEmpty() },
                    verseCount = (vEnd - verseStart + 1).coerceAtLeast(1),
                    startOffset = row["startOffset"]?.toIntOrNull(),
                    endOffset = row["endOffset"]?.toIntOrNull(),
                ),
            )
            created++

            val rawLabels = row["labels"].orEmpty()
            if (rawLabels.isNotBlank()) {
                rawLabels.split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach { labelName ->
                    val key = labelName.lowercase()
                    val lbl = labelByName[key] ?: markerRepo.createLabel(Label(title = labelName)).also {
                        labelByName[key] = it
                        labelsCreated++
                    }
                    runCatching { markerRepo.attachLabel(marker.id, lbl.id) }
                }
            }
        }

        return CsvImportReport(created, labelsCreated, errors)
    }

    private fun escapeCsvField(value: String): String {
        return if (value.contains(';') || value.contains('"') || value.contains('\n')) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                inQuotes && ch == '"' && i + 1 < line.length && line[i + 1] == '"' -> {
                    cur.append('"')
                    i++
                }
                ch == '"' -> inQuotes = !inQuotes
                ch == ';' && !inQuotes -> {
                    result.add(cur.toString())
                    cur.clear()
                }
                else -> cur.append(ch)
            }
            i++
        }
        result.add(cur.toString())
        return result
    }
}
