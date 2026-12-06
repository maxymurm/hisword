package com.adventdigital.hisword.data.sword.passage

import com.adventdigital.hisword.data.sword.versification.VersificationSystem

/**
 * CrossWire JSword-grade Passage & OSIS Key Parser (`JS.9`):
 * - Strict `parseOsis()` (`Gen.1.1`, `Gen.1.1-Gen.2.3`, `Gen.1-Gen.3`, `Gen`)
 * - Multi-range human parser (`Gen 1:1-5, 10, 2:1-3:4; Exod 2; Jn 3.16; Ps 23:1-ff; 3Jn 1:14!a`)
 * - Non-Latin digit normalization (`NumberShaper`: Arabic-Indic, Persian, Devanagari)
 * - Multilingual book name lookup (16+ languages + deuterocanonical books)
 * - Set ops (`union`, `intersect`, `subtract`, `blur`)
 */
object PassageParser {

    data class VersePoint(
        val book: String,
        val chapter: Int,
        val verse: Int,
        val part: String? = null,
    ) {
        val osis: String get() = "$book.$chapter.$verse" + if (part != null) "!$part" else ""
    }

    data class PassageRange(
        val start: VersePoint,
        val end: VersePoint,
    ) {
        val osis: String get() = if (start == end) start.osis else "${start.osis}-${end.osis}"
    }

    private enum class Accuracy { BOOK_ONLY, BOOK_CHAPTER, BOOK_VERSE, CHAPTER_VERSE, VERSE_ONLY }
    private data class AtomResult(val point: VersePoint, val accuracy: Accuracy)

    private val singleChapterBooks = setOf("Obad", "Phlm", "2John", "3John", "Jude", "EpJer", "PrMan", "AddPs")

    fun normalizeDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val mapped = when (ch) {
                in '\u0660'..'\u0669' -> ('0'.code + (ch.code - 0x0660)).toChar()
                in '\u06F0'..'\u06F9' -> ('0'.code + (ch.code - 0x06F0)).toChar()
                in '\u0966'..'\u096F' -> ('0'.code + (ch.code - 0x0966)).toChar()
                else -> ch
            }
            sb.append(mapped)
        }
        return sb.toString()
    }

    fun parseOsis(osisRef: String, v11nName: String = "KJV"): PassageRange? {
        val trimmed = osisRef.trim()
        if (trimmed.isEmpty()) return null
        val v11n = VersificationSystem.get(v11nName)
        val parts = trimmed.split('-', limit = 2)
        val start = parseOsisAtom(parts[0].trim(), v11n, isEnd = false) ?: return null
        val end = if (parts.size == 2) {
            parseOsisAtom(parts[1].trim(), v11n, isEnd = true) ?: start
        } else {
            val segs = parts[0].trim().substringBefore('!').split('.')
            when (segs.size) {
                1 -> {
                    val lastCh = v11n.chapterCount(start.book).coerceAtLeast(1)
                    VersePoint(start.book, lastCh, v11n.verseCount(start.book, lastCh).coerceAtLeast(1))
                }
                2 -> VersePoint(start.book, start.chapter, v11n.verseCount(start.book, start.chapter).coerceAtLeast(1))
                else -> start
            }
        }
        return PassageRange(start, end)
    }

    fun parse(input: String, v11nName: String = "KJV"): List<PassageRange> {
        val norm = normalizeDigits(input.trim())
        if (norm.isEmpty()) return emptyList()
        val v11n = VersificationSystem.get(v11nName)
        val out = mutableListOf<PassageRange>()
        var currentBook: String? = null
        var currentChapter: Int? = null

        for (rawSeg in norm.split(Regex("[;,]+"))) {
            val seg = rawSeg.trim()
            if (seg.isEmpty()) continue

            // Book-to-book range: "Gen-Deut"
            val bookRange = Regex("""^([^\d:.\-–—]+?)\s*[-–—]\s*([^\d:.\-–—]+?)$""").matchEntire(seg)
            if (bookRange != null) {
                val b1 = resolveBook(bookRange.groupValues[1], v11n)
                val b2 = resolveBook(bookRange.groupValues[2], v11n)
                if (b1 != null && b2 != null) {
                    val lastCh = v11n.chapterCount(b2).coerceAtLeast(1)
                    val s = VersePoint(b1, 1, 1)
                    val e = VersePoint(b2, lastCh, v11n.verseCount(b2, lastCh).coerceAtLeast(1))
                    out.add(PassageRange(s, e))
                    currentBook = b2
                    currentChapter = lastCh
                    continue
                }
            }

            val dashParts = seg.split(Regex("\\s*[-–—]\\s*"), limit = 2)
            val startRes = parseHumanAtom(dashParts[0].trim(), v11n, currentBook, currentChapter) ?: continue
            currentBook = startRes.point.book
            currentChapter = startRes.point.chapter

            val endPoint = if (dashParts.size == 2) {
                val endRaw = dashParts[1].trim()
                if (endRaw.equals("ff", ignoreCase = true) || endRaw == "$") {
                    if (startRes.accuracy == Accuracy.BOOK_CHAPTER) {
                        val lastCh = v11n.chapterCount(currentBook).coerceAtLeast(1)
                        VersePoint(currentBook, lastCh, v11n.verseCount(currentBook, lastCh).coerceAtLeast(1))
                    } else {
                        VersePoint(currentBook, currentChapter, v11n.verseCount(currentBook, currentChapter).coerceAtLeast(1))
                    }
                } else {
                    val endRes = parseHumanAtom(endRaw, v11n, currentBook, currentChapter, isRangeEnd = true, startAccuracy = startRes.accuracy)
                    if (endRes != null) {
                        currentBook = endRes.point.book
                        currentChapter = endRes.point.chapter
                        if (endRes.accuracy == Accuracy.BOOK_CHAPTER) {
                            endRes.point.copy(verse = v11n.verseCount(endRes.point.book, endRes.point.chapter).coerceAtLeast(1))
                        } else {
                            endRes.point
                        }
                    } else {
                        startRes.point
                    }
                }
            } else {
                when (startRes.accuracy) {
                    Accuracy.BOOK_ONLY -> {
                        val lastCh = v11n.chapterCount(currentBook).coerceAtLeast(1)
                        VersePoint(currentBook, lastCh, v11n.verseCount(currentBook, lastCh).coerceAtLeast(1))
                    }
                    Accuracy.BOOK_CHAPTER -> VersePoint(currentBook, currentChapter, v11n.verseCount(currentBook, currentChapter).coerceAtLeast(1))
                    else -> startRes.point
                }
            }

            out.add(PassageRange(startRes.point, endPoint))
        }
        return out
    }

    fun expandToBooks(input: String, v11nName: String = "KJV"): List<String> {
        val v11n = VersificationSystem.get(v11nName)
        val allBooks = v11n.allBooks
        val idxMap = allBooks.withIndex().associate { (i, b) -> b to i }
        val result = linkedSetOf<String>()
        for (r in parse(input, v11nName)) {
            val s = idxMap[r.start.book] ?: continue
            val e = idxMap[r.end.book] ?: continue
            if (e < s) continue
            for (i in s..e) result.add(allBooks[i])
        }
        return result.toList()
    }

    fun union(a: List<String>, b: List<String>): List<String> = (a + b).distinct()
    fun intersect(a: List<String>, b: List<String>): List<String> = a.filter { it in b.toSet() }.distinct()
    fun subtract(a: List<String>, b: List<String>): List<String> = a.filterNot { it in b.toSet() }.distinct()

    fun blur(osisKeys: List<String>, verses: Int, chapterOnly: Boolean = true, v11nName: String = "KJV"): List<String> {
        val v11n = VersificationSystem.get(v11nName)
        val out = linkedSetOf<String>()
        for (k in osisKeys) {
            val segs = k.split('.')
            if (segs.size < 3) continue
            val book = segs[0]
            val ch = segs[1].toIntOrNull() ?: continue
            val v = segs[2].toIntOrNull() ?: continue
            val maxV = v11n.verseCount(book, ch)
            if (maxV <= 0) continue
            for (d in -verses..verses) {
                val nv = v + d
                if (nv in 1..maxV) {
                    out.add("$book.$ch.$nv")
                } else if (!chapterOnly) {
                    if (nv < 1 && ch > 1) {
                        val prevMax = v11n.verseCount(book, ch - 1)
                        if (prevMax > 0) out.add("$book.${ch - 1}.${(prevMax + nv).coerceAtLeast(1)}")
                    } else if (nv > maxV && ch < v11n.chapterCount(book)) {
                        val nextMax = v11n.verseCount(book, ch + 1)
                        if (nextMax > 0) out.add("$book.${ch + 1}.${(nv - maxV).coerceAtMost(nextMax)}")
                    }
                }
            }
        }
        return out.toList()
    }

    fun resolveBook(raw: String, v11n: VersificationSystem): String? {
        val clean = raw.replace(".", "").trim().lowercase()
        val noSpace = clean.replace(Regex("\\s+"), "")
        if (clean.isEmpty()) return null
        val alias = aliasMap[clean] ?: aliasMap[noSpace]
        if (alias != null && v11n.hasBook(alias)) return alias
        return v11n.allBooks.firstOrNull { it.equals(noSpace, ignoreCase = true) }
    }

    private fun parseOsisAtom(atom: String, v11n: VersificationSystem, isEnd: Boolean): VersePoint? {
        val base = atom.substringBefore('!')
        val part = if ('!' in atom) atom.substringAfter('!') else null
        val segs = base.split('.')
        val book = resolveBook(segs.getOrNull(0).orEmpty(), v11n) ?: return null
        if (segs.size == 1) {
            val ch = if (isEnd) v11n.chapterCount(book).coerceAtLeast(1) else 1
            val v = if (isEnd) v11n.verseCount(book, ch).coerceAtLeast(1) else 1
            return VersePoint(book, ch, v, part)
        }
        val ch = (segs[1].toIntOrNull() ?: 1).coerceIn(1, v11n.chapterCount(book).coerceAtLeast(1))
        if (segs.size == 2) {
            val v = if (isEnd) v11n.verseCount(book, ch).coerceAtLeast(1) else 1
            return VersePoint(book, ch, v, part)
        }
        val v = (segs[2].toIntOrNull() ?: 1).coerceIn(0, v11n.verseCount(book, ch).coerceAtLeast(1))
        return VersePoint(book, ch, v, part)
    }

    private fun parseHumanAtom(
        rawAtom: String,
        v11n: VersificationSystem,
        basisBook: String?,
        basisChapter: Int?,
        isRangeEnd: Boolean = false,
        startAccuracy: Accuracy? = null,
    ): AtomResult? {
        val base = rawAtom.substringBefore('!').trim()
        val part = if ('!' in rawAtom) rawAtom.substringAfter('!').trim() else null

        val match = Regex("""^((?:[1-4]|I{1,3})?\s*[^\d:.\s][^:.\d]*?)\s*(\d+(?:[:.]\d+)?)?$""").matchEntire(base)
        if (match != null) {
            val book = resolveBook(match.groupValues[1], v11n)
            if (book != null) {
                val numPart = match.groupValues[2].trim()
                if (numPart.isEmpty()) {
                    return AtomResult(VersePoint(book, 1, 1, part), Accuracy.BOOK_ONLY)
                }
                val cv = Regex("""^(\d+)[:.](\d+)$""").matchEntire(numPart)
                if (cv != null) {
                    val ch = cv.groupValues[1].toInt().coerceIn(1, v11n.chapterCount(book).coerceAtLeast(1))
                    val v = cv.groupValues[2].toInt().coerceIn(0, v11n.verseCount(book, ch).coerceAtLeast(1))
                    return AtomResult(VersePoint(book, ch, v, part), Accuracy.BOOK_VERSE)
                }
                val n = numPart.toIntOrNull() ?: 1
                if (book in singleChapterBooks) {
                    val v = n.coerceIn(1, v11n.verseCount(book, 1).coerceAtLeast(1))
                    return AtomResult(VersePoint(book, 1, v, part), Accuracy.BOOK_VERSE)
                }
                val ch = n.coerceIn(1, v11n.chapterCount(book).coerceAtLeast(1))
                return AtomResult(VersePoint(book, ch, 1, part), Accuracy.BOOK_CHAPTER)
            }
        }

        val book = basisBook ?: return null
        val cv = Regex("""^(\d+)[:.](\d+)$""").matchEntire(base)
        if (cv != null) {
            val ch = cv.groupValues[1].toInt().coerceIn(1, v11n.chapterCount(book).coerceAtLeast(1))
            val v = cv.groupValues[2].toInt().coerceIn(0, v11n.verseCount(book, ch).coerceAtLeast(1))
            return AtomResult(VersePoint(book, ch, v, part), Accuracy.CHAPTER_VERSE)
        }
        val num = base.toIntOrNull()
        if (num != null) {
            if (isRangeEnd && startAccuracy == Accuracy.BOOK_CHAPTER) {
                val ch = num.coerceIn(1, v11n.chapterCount(book).coerceAtLeast(1))
                return AtomResult(VersePoint(book, ch, v11n.verseCount(book, ch).coerceAtLeast(1), part), Accuracy.BOOK_CHAPTER)
            }
            val ch = basisChapter ?: 1
            val v = num.coerceIn(0, v11n.verseCount(book, ch).coerceAtLeast(1))
            return AtomResult(VersePoint(book, ch, v, part), Accuracy.VERSE_ONLY)
        }
        return null
    }

    private val aliasMap: Map<String, String> by lazy {
        val groups = mapOf(
            "Gen" to listOf("gen", "ge", "gn", "genesis", "1mose", "genese", "genèse", "génesis", "быт", "تكوين", "בראשית", "创世记", "창세기", "kejadian", "mwanzo"),
            "Exod" to listOf("exod", "ex", "exo", "exodus", "2mose", "exode", "éxodo", "исх", "خروج", "שמות", "出埃及记", "출애굽기", "keluaran", "kutoka"),
            "Lev" to listOf("lev", "le", "lv", "leviticus", "3mose", "lévitique", "levítico", "лев", "لاويين", "ויקרא", "利未记", "레위기", "imamat"),
            "Num" to listOf("num", "nu", "nm", "numbers", "4mose", "nombres", "números", "чис", "العدد", "במדבר", "民数记", "민수기", "bilangan"),
            "Deut" to listOf("deut", "dt", "de", "deuteronomy", "5mose", "deutéronome", "deuteronomio", "втор", "التثنية", "דברים", "申命记", "신명기", "ulangan"),
            "Josh" to listOf("josh", "jos", "joshua", "josua", "josué", "нав", "يشوع", "יהושע", "约书亚记", "여호수아", "yosua"),
            "Judg" to listOf("judg", "jdg", "jg", "judges", "richter", "juges", "jueces", "суд", "القضاة", "שופטים", "士师记", "사사기"),
            "Ruth" to listOf("ruth", "ru", "rut", "руф", "راعوث", "רות", "路得记", "룻기"),
            "1Sam" to listOf("1sam", "1sa", "1s", "1samuel", "1цар", "1صموئيل", "撒母耳记上", "사무엘상"),
            "2Sam" to listOf("2sam", "2sa", "2s", "2samuel", "2цар", "2صموئيل", "撒母耳记下", "사무엘하"),
            "1Kgs" to listOf("1kgs", "1ki", "1k", "1kings", "1könige", "1rois", "1reyes", "3цар", "1ملوك", "列王纪上", "열왕기상"),
            "2Kgs" to listOf("2kgs", "2ki", "2k", "2kings", "2könige", "2rois", "2reyes", "4цар", "2ملوك", "列王纪下", "열왕기하"),
            "1Chr" to listOf("1chr", "1ch", "1chronicles", "1chronik", "1chroniques", "1пар", "1أخبار", "历代志上", "역대상"),
            "2Chr" to listOf("2chr", "2ch", "2chronicles", "2chronik", "2chroniques", "2пар", "2أخبار", "历代志下", "역대하"),
            "Ezra" to listOf("ezra", "ezr", "esra", "esdras", "1езд", "عزرا", "עזרא", "以斯拉记", "에스라"),
            "Neh" to listOf("neh", "ne", "nehemiah", "nehemia", "néhémie", "неем", "نحميا", "נחמיה", "尼希米记", "느헤미야"),
            "Esth" to listOf("esth", "est", "esther", "ester", "есф", "أستير", "אסתר", "以斯帖记", "에스더"),
            "Job" to listOf("job", "jb", "hiob", "иов", "أيوب", "איוב", "约伯记", "욥기", "ayub"),
            "Ps" to listOf("ps", "psa", "psalm", "psalms", "psalmen", "psaumes", "salmos", "пс", "مزامير", "תהלים", "诗篇", "시편", "mazmur", "zaburi"),
            "Prov" to listOf("prov", "pr", "pro", "proverbs", "sprüche", "proverbes", "proverbios", "притч", "الأمثال", "משלי", "箴言", "잠언", "amsal"),
            "Eccl" to listOf("eccl", "ecc", "ec", "ecclesiastes", "prediger", "ecclésiaste", "еккл", "الجامعة", "קהלת", "传道书", "전도서"),
            "Song" to listOf("song", "sos", "so", "cant", "songofsolomon", "songofsongs", "hohelied", "cantique", "песн", "نشيد", "雅歌", "아가"),
            "Isa" to listOf("isa", "is", "isaiah", "jesaja", "ésaïe", "isaías", "ис", "إشعياء", "ישעיהו", "以赛亚书", "이사야", "yesaya"),
            "Jer" to listOf("jer", "je", "jr", "jeremiah", "jeremia", "jérémie", "иер", "إرميا", "ירמיהו", "耶利米书", "예레미야"),
            "Lam" to listOf("lam", "la", "lamentations", "klagelieder", "плач", "مراثي", "איכה", "耶利米哀歌", "예레미야애가"),
            "Ezek" to listOf("ezek", "eze", "ezk", "ezekiel", "hesekiel", "ézéchiel", "иез", "حزقيال", "יחזקאל", "以西结书", "에스겔"),
            "Dan" to listOf("dan", "da", "dn", "daniel", "дан", "دانيال", "דניאל", "但以理书", "다니엘"),
            "Hos" to listOf("hos", "ho", "hosea", "osée", "ос", "هوشع", "הושע", "何西阿书", "호세아"),
            "Joel" to listOf("joel", "joe", "jl", "joël", "иоиль", "يوئيل", "יואל", "约珥书", "요엘"),
            "Amos" to listOf("amos", "am", "amós", "ам", "عاموس", "עמוס", "阿摩司书", "아모스"),
            "Obad" to listOf("obad", "ob", "obadiah", "obadja", "abdias", "авд", "عوبديا", "俄巴底亚书", "오바댜"),
            "Jonah" to listOf("jonah", "jon", "jnh", "jona", "jonas", "ион", "يونان", "约拿书", "요나"),
            "Mic" to listOf("mic", "mi", "micah", "micha", "michée", "мих", "ميخا", "弥迦书", "미가"),
            "Nah" to listOf("nah", "na", "nahum", "наум", "ناحوم", "那鸿书", "나훔"),
            "Hab" to listOf("hab", "hb", "habakkuk", "habakuk", "авв", "حبقوق", "哈巴谷书", "하박국"),
            "Zeph" to listOf("zeph", "zep", "zp", "zephaniah", "zefanja", "sophonie", "соф", "صفنيا", "西番雅书", "스바냐"),
            "Hag" to listOf("hag", "hg", "haggai", "aggée", "агг", "حجي", "哈该书", "학개"),
            "Zech" to listOf("zech", "zec", "zc", "zechariah", "sacharja", "zacharie", "зах", "زكريا", "撒迦利亚书", "스가랴"),
            "Mal" to listOf("mal", "ml", "malachi", "maleachi", "malachie", "мал", "ملاخي", "玛拉基书", "말라기"),
            "Matt" to listOf("matt", "mt", "mat", "matthew", "matthäus", "matthieu", "mateo", "mateus", "мф", "متى", "马太福音", "마태복음", "matius", "mathayo"),
            "Mark" to listOf("mark", "mk", "mr", "mrk", "markus", "marc", "marcos", "мк", "مرقس", "马可福音", "마가복음", "marko"),
            "Luke" to listOf("luke", "lk", "lu", "luk", "lukas", "luc", "lucas", "лк", "لوقا", "路加福音", "누가복음", "luka"),
            "John" to listOf("john", "jn", "jhn", "joh", "johannes", "jean", "juan", "joão", "ин", "يوحنا", "约翰福音", "요한복음", "yohanes", "yohana"),
            "Acts" to listOf("acts", "ac", "act", "apostelgeschichte", "actes", "hechos", "atos", "деян", "أعمال", "使徒行传", "사도행전", "matendo"),
            "Rom" to listOf("rom", "ro", "rm", "romans", "römer", "romains", "romanos", "рим", "رومية", "罗马书", "로마서", "roma", "warumi"),
            "1Cor" to listOf("1cor", "1co", "1corinthians", "1korinther", "1kor", "1corinthiens", "1corintios", "1кор", "1كورنثوس", "哥林多前书", "고린도전서"),
            "2Cor" to listOf("2cor", "2co", "2corinthians", "2korinther", "2kor", "2corinthiens", "2corintios", "2кор", "2كورنثوس", "哥林多后书", "고린도후서"),
            "Gal" to listOf("gal", "ga", "galatians", "galater", "galates", "gálatas", "гал", "غلاطية", "加拉太书", "갈라디아서"),
            "Eph" to listOf("eph", "ep", "ephesians", "epheser", "éphésiens", "efesios", "еф", "أفسس", "以弗所书", "에베소서"),
            "Phil" to listOf("phil", "php", "pp", "philippians", "philipper", "philippiens", "filipenses", "флп", "فيلبي", "腓立比书", "빌립보서"),
            "Col" to listOf("col", "co", "colossians", "kolosser", "colossiens", "colosenses", "кол", "كولوسي", "歌罗西书", "골로새서"),
            "1Thess" to listOf("1thess", "1th", "1thessalonians", "1thessalonicher", "1фес", "1تسالونيكي", "帖撒罗尼迦前书", "데살로니가전서"),
            "2Thess" to listOf("2thess", "2th", "2thessalonians", "2thessalonicher", "2фес", "2تسالونيكي", "帖撒罗尼迦后书", "데살로니가후서"),
            "1Tim" to listOf("1tim", "1ti", "1timothy", "1timotheus", "1timothée", "1тим", "1تيموثاوس", "提摩太前书", "디모데전서"),
            "2Tim" to listOf("2tim", "2ti", "2timothy", "2timotheus", "2timothée", "2тим", "2تيموثاوس", "提摩太后书", "디모데후서"),
            "Titus" to listOf("titus", "tit", "ti", "tite", "tito", "тит", "تيطس", "提多书", "디도서"),
            "Phlm" to listOf("phlm", "phm", "philemon", "philémon", "флм", "فليمون", "腓利门书", "빌레몬서"),
            "Heb" to listOf("heb", "he", "hebrews", "hebräer", "hébreux", "hebreos", "евр", "العبرانيين", "希伯来书", "히브리서"),
            "Jas" to listOf("jas", "jm", "jam", "james", "jakobus", "jacques", "santiago", "иак", "يعقوب", "雅各书", "야고보서"),
            "1Pet" to listOf("1pet", "1pe", "1pt", "1peter", "1petrus", "1pierre", "1pedro", "1пет", "1بطرس", "彼得前书", "베드로전서"),
            "2Pet" to listOf("2pet", "2pe", "2pt", "2peter", "2petrus", "2pierre", "2pedro", "2пет", "2بطرس", "彼得后书", "베드로후서"),
            "1John" to listOf("1john", "1jn", "1jo", "1joh", "1jean", "1juan", "1ин", "1يوحنا", "约翰一书", "요한일서"),
            "2John" to listOf("2john", "2jn", "2jo", "2joh", "2jean", "2juan", "2ин", "2يوحنا", "约翰二书", "요한이서"),
            "3John" to listOf("3john", "3jn", "3jo", "3joh", "3jean", "3juan", "3ин", "3يوحنا", "约翰三书", "요한삼서"),
            "Jude" to listOf("jude", "jud", "jd", "judas", "иуд", "يهوذا", "犹大书", "유다서"),
            "Rev" to listOf("rev", "re", "rv", "apoc", "revelation", "offenbarung", "apocalypse", "apocalipsis", "откр", "رؤيا", "启示录", "요한계시록", "wahyu", "ufunuo"),
            "Tob" to listOf("tob", "tobit", "tobias"),
            "Jdt" to listOf("jdt", "judith", "judit"),
            "Wis" to listOf("wis", "wisdom", "weisheit", "sagesse"),
            "Sir" to listOf("sir", "sirach", "ecclesiasticus"),
            "Bar" to listOf("bar", "baruch"),
            "1Macc" to listOf("1macc", "1mac", "1maccabees"),
            "2Macc" to listOf("2macc", "2mac", "2maccabees"),
            "1Esd" to listOf("1esd", "1esdras"),
            "2Esd" to listOf("2esd", "2esdras"),
            "PrMan" to listOf("prman", "prayerofmanasseh"),
            "AddPs" to listOf("addps", "psalm151", "ps151"),
        )
        buildMap {
            for ((osis, list) in groups) {
                put(osis.lowercase(), osis)
                for (a in list) {
                    val norm = a.trim().lowercase()
                    put(norm, osis)
                    put(norm.replace(" ", ""), osis)
                }
            }
        }
    }
}
