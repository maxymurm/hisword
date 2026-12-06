package com.adventdigital.hisword.data.sword.versification

/**
 * Exact binary slot & book/chapter/verse table for any of the 18 canonical CrossWire JSword
 * versifications (`KJV`, `KJVA`, `NRSV`, `NRSVA`, `MT`, `Leningrad`, `LXX`, `Catholic`,
 * `Catholic2`, `German`, `Luther`, `Orthodox`, `Synodal`, `SynodalProt`, `Vulg`, `Calvin`,
 * `DarbyFr`, `Segond`), plus cross-versification verse mapping (`VersificationMapper`).
 */
class VersificationSystem(
    val name: String,
    val otBooks: List<String>,
    val ntBooks: List<String>,
    private val chapterVerseCounts: Map<String, IntArray>,
) {
    private val otIndex: Map<String, Int> = otBooks.withIndex().associate { (i, b) -> b to i }
    private val ntIndex: Map<String, Int> = ntBooks.withIndex().associate { (i, b) -> b to i }
    private val otBookOffsets: IntArray = computeBookOffsets(otBooks)
    private val ntBookOffsets: IntArray = computeBookOffsets(ntBooks)

    val allBooks: List<String> get() = otBooks + ntBooks

    fun hasBook(osisId: String): Boolean = osisId in chapterVerseCounts

    fun testamentFor(osisId: String): String? = when {
        osisId in otIndex -> "ot"
        osisId in ntIndex -> "nt"
        else -> null
    }

    fun chapterCount(osisId: String): Int = chapterVerseCounts[osisId]?.size ?: 0

    fun verseCount(osisId: String, chapter: Int): Int {
        val chapters = chapterVerseCounts[osisId] ?: return 0
        return if (chapter in 1..chapters.size) chapters[chapter - 1] else 0
    }

    fun totalVersesInTestament(testament: String): Int {
        val books = if (testament == "ot") otBooks else ntBooks
        return books.sumOf { chapterVerseCounts[it]?.sum() ?: 0 }
    }

    /**
     * Exact SWORD binary linear index for `(osisId, chapter, verse)` in this versification.
     * Supports chapter=0, verse=0 (book intro) and chapter>=1, verse=0 (chapter heading).
     * Returns -1 if the book or chapter is invalid for this versification.
     */
    fun flatIndex(osisId: String, chapter: Int, verse: Int): Int {
        val isOt = osisId in otIndex
        val isNt = !isOt && osisId in ntIndex
        if (!isOt && !isNt) return -1

        val bookIdx = if (isOt) otIndex[osisId]!! else ntIndex[osisId]!!
        val baseOffset = if (isOt) otBookOffsets[bookIdx] else ntBookOffsets[bookIdx]
        if (chapter == 0) return baseOffset + verse.coerceAtLeast(0)

        val chapters = chapterVerseCounts[osisId] ?: return -1
        if (chapter < 1 || chapter > chapters.size) return -1

        var idx = baseOffset + 1 // skip chapter 0 (book intro)
        for (c in 1 until chapter) {
            idx += 1 + chapters[c - 1] // verse 0 + 1..maxVerse
        }
        return idx + verse.coerceAtLeast(0)
    }

    private fun computeBookOffsets(books: List<String>): IntArray {
        val offsets = IntArray(books.size)
        var cumulative = 2 // SWORD reserves 2 header slots per testament
        for (i in books.indices) {
            offsets[i] = cumulative
            val chapters = chapterVerseCounts[books[i]] ?: IntArray(0)
            var slots = 1 // book intro (ch 0, v 0)
            for (maxV in chapters) {
                slots += 1 + maxV
            }
            cumulative += slots
        }
        return offsets
    }

    companion object {
        private val aliases = mapOf(
            "kjv" to "KJV",
            "kjva" to "KJVA",
            "nrsv" to "NRSV",
            "nrsva" to "NRSVA",
            "mt" to "MT",
            "leningrad" to "Leningrad",
            "lxx" to "LXX",
            "catholic" to "Catholic",
            "catholic2" to "Catholic2",
            "german" to "German",
            "luther" to "Luther",
            "orthodox" to "Orthodox",
            "synodal" to "Synodal",
            "synodalp" to "SynodalProt",
            "synodalprot" to "SynodalProt",
            "vulg" to "Vulg",
            "vulgate" to "Vulg",
            "calvin" to "Calvin",
            "darbyfr" to "DarbyFr",
            "segond" to "Segond",
        )

        private val cache = mutableMapOf<String, VersificationSystem>()

        val supportedNames: List<String> get() = GeneratedVersificationData.all.keys.sorted()

        fun resolveCanonicalName(name: String?): String? =
            name?.trim()?.lowercase()?.let { aliases[it] }

        fun get(name: String?): VersificationSystem {
            val canonical = resolveCanonicalName(name) ?: "KJV"
            return cache.getOrPut(canonical) {
                val raw = GeneratedVersificationData.all[canonical]
                    ?: GeneratedVersificationData.all["KJV"]!!
                decodeSpec(raw)
            }
        }

        private fun decodeSpec(raw: GeneratedVersificationData.RawV11nSpec): VersificationSystem {
            val otBooks = mutableListOf<String>()
            val ntBooks = mutableListOf<String>()
            val counts = mutableMapOf<String, IntArray>()

            fun parseSection(encoded: String, target: MutableList<String>) {
                if (encoded.isBlank()) return
                for (entry in encoded.split('|')) {
                    val colon = entry.indexOf(':')
                    if (colon <= 0) continue
                    val book = entry.substring(0, colon)
                    val nums = entry.substring(colon + 1).split(',').mapNotNull { it.toIntOrNull() }.toIntArray()
                    target.add(book)
                    counts[book] = nums
                }
            }

            parseSection(raw.otEncoded, otBooks)
            parseSection(raw.ntEncoded, ntBooks)
            return VersificationSystem(raw.name, otBooks, ntBooks, counts)
        }
    }
}

/**
 * Qualified verse reference supporting JSword `!a`/`!b` split-verse qualifiers and absent markers.
 */
data class MappedVerseRef(
    val book: String,
    val chapter: Int,
    val verse: Int,
    val part: String? = null,
    val absent: Boolean = false,
) {
    val osis: String
        get() = if (absent) "" else buildString {
            append(book).append('.').append(chapter).append('.').append(verse)
            if (part != null) append('!').append(part)
        }
}

/**
 * Pure-KMP Cross-Versification Verse Mapper implementing JSword's `VersificationsMapper`
 * across all 12 JSword `.properties` mapping tables via KJVA pivot.
 */
object VersificationMapper {
    private data class CompiledTable(
        val toKjv: Map<String, List<String>>,
        val fromKjv: Map<String, List<String>>,
        val zerosUnmapped: Boolean,
    )

    private val compiled = mutableMapOf<String, CompiledTable?>()

    fun map(
        osisId: String,
        chapter: Int,
        verse: Int,
        sourceV11n: String,
        targetV11n: String,
    ): List<MappedVerseRef> {
        val src = VersificationSystem.resolveCanonicalName(sourceV11n) ?: "KJV"
        val tgt = VersificationSystem.resolveCanonicalName(targetV11n) ?: "KJV"
        val ref = "$osisId.$chapter.$verse"
        if (src == tgt) return listOf(parseQualified(ref))

        val kjvKeys = mapToKjv(ref, src)
        if (tgt == "KJV" || tgt == "KJVA") {
            return kjvKeys.map(::parseQualified)
        }

        val seen = linkedSetOf<String>()
        for (kjvKey in kjvKeys) {
            seen.addAll(mapFromKjv(kjvKey, tgt))
        }
        return seen.map(::parseQualified)
    }

    fun mapPrimary(
        osisId: String,
        chapter: Int,
        verse: Int,
        sourceV11n: String,
        targetV11n: String,
    ): MappedVerseRef = map(osisId, chapter, verse, sourceV11n, targetV11n).firstOrNull()
        ?: parseQualified("$osisId.$chapter.$verse")

    private fun mapToKjv(ref: String, src: String): List<String> {
        if (src == "KJV" || src == "KJVA") return listOf(ref)
        val table = getCompiled(src) ?: return listOf(ref)
        return table.toKjv[ref] ?: listOf(ref)
    }

    private fun mapFromKjv(kjvRef: String, tgt: String): List<String> {
        val table = getCompiled(tgt) ?: return listOf(kjvRef)
        table.fromKjv[kjvRef]?.let { return it }
        val base = kjvRef.substringBefore('!')
        if (base != kjvRef) {
            table.fromKjv[base]?.let { return it }
        }
        return listOf(base)
    }

    private fun getCompiled(v11nName: String): CompiledTable? {
        if (compiled.containsKey(v11nName)) return compiled[v11nName]
        val spec = GeneratedVersificationMappings.all[v11nName] ?: run {
            compiled[v11nName] = null
            return null
        }

        val srcSys = VersificationSystem.get(v11nName)
        val kjva = VersificationSystem.get("KJVA")
        val toKjv = mutableMapOf<String, MutableList<String>>()
        val fromKjv = mutableMapOf<String, MutableList<String>>()

        for (line in spec.rulesText.split('\n')) {
            val eq = line.indexOf('=')
            if (eq <= 0) continue
            val leftRaw = line.substring(0, eq).trim()
            val rightRaw = line.substring(eq + 1).trim()
            if (leftRaw.startsWith("?") && rightRaw.startsWith("?")) continue

            if (leftRaw.startsWith("?")) {
                for (rKey in expandSide(rightRaw, kjva)) {
                    fromKjv.getOrPut(rKey) { mutableListOf() }.add("?ABSENT")
                }
                continue
            }
            if (rightRaw.startsWith("?")) {
                for (lKey in expandSide(leftRaw, srcSys)) {
                    toKjv.getOrPut(lKey) { mutableListOf() }.add("?ABSENT")
                }
                continue
            }

            val leftList = expandSide(leftRaw, srcSys)
            val rightList = expandSide(rightRaw, kjva)
            if (leftList.isEmpty() || rightList.isEmpty()) continue

            when {
                leftList.size == rightList.size -> {
                    for (i in leftList.indices) {
                        toKjv.getOrPut(leftList[i]) { mutableListOf() }.add(rightList[i])
                        fromKjv.getOrPut(rightList[i]) { mutableListOf() }.add(leftList[i])
                    }
                }
                leftList.size == 1 -> {
                    val lKey = leftList[0]
                    for (rKey in rightList) {
                        toKjv.getOrPut(lKey) { mutableListOf() }.add(rKey)
                        fromKjv.getOrPut(rKey) { mutableListOf() }.add(lKey)
                    }
                }
                rightList.size == 1 -> {
                    val rKey = rightList[0]
                    for (lKey in leftList) {
                        toKjv.getOrPut(lKey) { mutableListOf() }.add(rKey)
                        fromKjv.getOrPut(rKey) { mutableListOf() }.add(lKey)
                    }
                }
                else -> {
                    val maxLen = maxOf(leftList.size, rightList.size)
                    for (i in 0 until maxLen) {
                        val lKey = leftList[minOf(i, leftList.lastIndex)]
                        val rKey = rightList[minOf(i, rightList.lastIndex)]
                        toKjv.getOrPut(lKey) { mutableListOf() }.add(rKey)
                        fromKjv.getOrPut(rKey) { mutableListOf() }.add(lKey)
                    }
                }
            }
        }

        val table = CompiledTable(
            toKjv = toKjv.mapValues { it.value.distinct() },
            fromKjv = fromKjv.mapValues { it.value.distinct() },
            zerosUnmapped = spec.zerosUnmapped,
        )
        compiled[v11nName] = table
        return table
    }

    private fun expandSide(expr: String, sys: VersificationSystem): List<String> {
        val trimmed = expr.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("?")) return emptyList()
        if ('-' !in trimmed) return listOf(trimmed)

        val dash = trimmed.indexOf('-')
        val startStr = trimmed.substring(0, dash)
        val endStr = trimmed.substring(dash + 1)
        val start = parseQualified(startStr)
        val end = parseQualified(endStr)
        if (start.absent || end.absent || start.book != end.book) return listOf(startStr)

        val out = mutableListOf<String>()
        for (ch in start.chapter..end.chapter) {
            val vStart = if (ch == start.chapter) start.verse else 1
            val vEnd = if (ch == end.chapter) end.verse else sys.verseCount(start.book, ch)
            if (vEnd < vStart) continue
            for (v in vStart..vEnd) {
                val suffix = when {
                    ch == start.chapter && v == vStart && start.part != null -> "!${start.part}"
                    ch == end.chapter && v == vEnd && end.part != null -> "!${end.part}"
                    else -> ""
                }
                out.add("${start.book}.$ch.$v$suffix")
            }
        }
        return out
    }

    private fun parseQualified(ref: String): MappedVerseRef {
        val trimmed = ref.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("?")) {
            return MappedVerseRef("", 0, 0, null, absent = true)
        }
        val base = trimmed.substringBefore('!')
        val part = if ('!' in trimmed) trimmed.substringAfter('!') else null
        val segs = base.split('.')
        val book = segs.getOrNull(0).orEmpty()
        val ch = segs.getOrNull(1)?.toIntOrNull() ?: 1
        val v = segs.getOrNull(2)?.toIntOrNull() ?: 1
        return MappedVerseRef(book, ch, v, part, absent = false)
    }
}
