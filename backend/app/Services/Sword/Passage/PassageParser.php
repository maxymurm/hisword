<?php

namespace App\Services\Sword\Passage;

use App\Services\Sword\Versification\VersificationInterface;
use App\Services\Sword\Versification\VersificationRegistry;

/**
 * CrossWire JSword-grade Passage & OSIS Key Parser (`JS.9`):
 * - Strict `parseOsis()` (`Gen.1.1`, `Gen.1.1-Gen.2.3`, `Gen.1-Gen.3`, `Gen`)
 * - Multi-range human parser (`Gen 1:1-5, 10, 2:1-3:4; Exod 2; Jn 3.16; Ps 23:1-ff; 3Jn 1:14!a`)
 * - Non-Latin digit shaping (`NumberShaper`: Arabic-Indic, Persian, Devanagari)
 * - Multilingual book name resolution (EN, DE, FR, ES, PT, RU, AR, HE, EL, ZH, KO, JA, ID, NL, IT, PL, SW + Apocrypha)
 * - Set operations (`union`, `intersect`, `subtract`, `blur`)
 */
final class PassageParser
{
    private VersificationRegistry $registry;

    /** @var array<string, string>|null normalized alias -> canonical OSIS ID */
    private static ?array $aliasMap = null;

    private const SINGLE_CHAPTER_BOOKS = ['Obad', 'Phlm', '2John', '3John', 'Jude', 'EpJer', 'PrMan', 'AddPs'];

    public function __construct(?VersificationRegistry $registry = null)
    {
        $this->registry = $registry ?? new VersificationRegistry();
    }

    /**
     * Normalize non-Latin Unicode digits (Arabic-Indic, Eastern Arabic/Persian, Devanagari) to ASCII 0-9.
     */
    public static function normalizeDigits(string $input): string
    {
        static $map = [
            '٠' => '0', '١' => '1', '٢' => '2', '٣' => '3', '٤' => '4',
            '٥' => '5', '٦' => '6', '٧' => '7', '٨' => '8', '٩' => '9',
            '۰' => '0', '۱' => '1', '۲' => '2', '۳' => '3', '۴' => '4',
            '۵' => '5', '۶' => '6', '۷' => '7', '۸' => '8', '۹' => '9',
            '०' => '0', '१' => '1', '२' => '2', '३' => '3', '४' => '4',
            '५' => '5', '६' => '6', '७' => '7', '८' => '8', '९' => '9',
        ];

        return strtr($input, $map);
    }

    /**
     * Strict OSIS reference parser (`Gen.1.1`, `Gen.1.1-Gen.2.3`, `Ps.23`, `Matt`).
     *
     * @return array{start: array{book: string, chapter: int, verse: int, part: ?string}, end: array{book: string, chapter: int, verse: int, part: ?string}, osis: string}|null
     */
    public function parseOsis(string $osisRef, string $v11nName = 'KJV'): ?array
    {
        $osisRef = trim($osisRef);
        if ($osisRef === '') {
            return null;
        }
        $v11n = $this->registry->get($v11nName);

        $parts = explode('-', $osisRef, 2);
        $start = $this->parseOsisAtom(trim($parts[0]), $v11n, isEnd: false);
        if ($start === null) {
            return null;
        }

        if (count($parts) === 2) {
            $end = $this->parseOsisAtom(trim($parts[1]), $v11n, isEnd: true);
            if ($end === null) {
                $end = $start;
            }
        } else {
            // Single book or chapter expands to full range end
            $segs = explode('.', explode('!', trim($parts[0]))[0]);
            if (count($segs) === 1) {
                $lastCh = $v11n->getChapterCount($start['book']);
                $end = ['book' => $start['book'], 'chapter' => $lastCh, 'verse' => $v11n->getVerseCount($start['book'], $lastCh), 'part' => null];
            } elseif (count($segs) === 2) {
                $end = ['book' => $start['book'], 'chapter' => $start['chapter'], 'verse' => $v11n->getVerseCount($start['book'], $start['chapter']), 'part' => null];
            } else {
                $end = $start;
            }
        }

        return [
            'start' => $start,
            'end' => $end,
            'osis' => $this->formatOsisRange($start, $end),
        ];
    }

    /**
     * Parse arbitrary human-readable multi-range citations (`Gen 1:1-5, 10, 2:1-3:4; Exod 2; Ps 23:1-ff; 3Jn 1:14!a`).
     *
     * @return list<array{start: array{book: string, chapter: int, verse: int, part: ?string}, end: array{book: string, chapter: int, verse: int, part: ?string}, osis: string}>
     */
    public function parse(string $input, string $v11nName = 'KJV'): array
    {
        $input = self::normalizeDigits(trim($input));
        if ($input === '') {
            return [];
        }

        $v11n = $this->registry->get($v11nName);
        $ranges = [];
        $currentBook = null;
        $currentChapter = null;

        // Split on semicolons and commas
        $segments = preg_split('/[;,]+/', $input) ?: [];
        foreach ($segments as $seg) {
            $seg = trim($seg);
            if ($seg === '') {
                continue;
            }

            // Handle book-to-book range like "Gen-Deut" or "Matthew - John"
            if (preg_match('/^([^\d:.\-]+?)\s*[-–—]\s*([^\d:.\-]+?)$/u', $seg, $bm)) {
                $b1 = $this->resolveBook($bm[1], $v11n);
                $b2 = $this->resolveBook($bm[2], $v11n);
                if ($b1 !== null && $b2 !== null) {
                    $lastCh = $v11n->getChapterCount($b2);
                    $s = ['book' => $b1, 'chapter' => 1, 'verse' => 1, 'part' => null];
                    $e = ['book' => $b2, 'chapter' => $lastCh, 'verse' => $v11n->getVerseCount($b2, $lastCh), 'part' => null];
                    $ranges[] = ['start' => $s, 'end' => $e, 'osis' => $this->formatOsisRange($s, $e)];
                    $currentBook = $b2;
                    $currentChapter = $lastCh;
                    continue;
                }
            }

            // Split start / end on dash (not inside book name like "1-John")
            $dashParts = preg_split('/\s*[-–—]\s*/u', $seg, 2) ?: [$seg];
            $startSpec = $this->parseHumanAtom(trim($dashParts[0]), $v11n, $currentBook, $currentChapter);
            if ($startSpec === null) {
                continue;
            }

            $currentBook = $startSpec['book'];
            $currentChapter = $startSpec['chapter'];

            $startPoint = [
                'book' => $startSpec['book'],
                'chapter' => $startSpec['chapter'],
                'verse' => $startSpec['verse'],
                'part' => $startSpec['part'],
            ];

            if (count($dashParts) === 2) {
                $endRaw = trim($dashParts[1]);
                if (strtolower($endRaw) === 'ff' || $endRaw === '$') {
                    if ($startSpec['accuracy'] === 'BOOK_CHAPTER') {
                        $lastCh = $v11n->getChapterCount($currentBook);
                        $endPoint = ['book' => $currentBook, 'chapter' => $lastCh, 'verse' => $v11n->getVerseCount($currentBook, $lastCh), 'part' => null];
                    } else {
                        $endPoint = ['book' => $currentBook, 'chapter' => $currentChapter, 'verse' => $v11n->getVerseCount($currentBook, $currentChapter), 'part' => null];
                    }
                } else {
                    $endSpec = $this->parseHumanAtom($endRaw, $v11n, $currentBook, $currentChapter, isRangeEnd: true, startAccuracy: $startSpec['accuracy']);
                    if ($endSpec !== null) {
                        $currentBook = $endSpec['book'];
                        $currentChapter = $endSpec['chapter'];
                        $endPoint = [
                            'book' => $endSpec['book'],
                            'chapter' => $endSpec['chapter'],
                            'verse' => $endSpec['accuracy'] === 'BOOK_CHAPTER'
                                ? $v11n->getVerseCount($endSpec['book'], $endSpec['chapter'])
                                : $endSpec['verse'],
                            'part' => $endSpec['part'],
                        ];
                    } else {
                        $endPoint = $startPoint;
                    }
                }
            } else {
                if ($startSpec['accuracy'] === 'BOOK_ONLY') {
                    $lastCh = $v11n->getChapterCount($currentBook);
                    $endPoint = ['book' => $currentBook, 'chapter' => $lastCh, 'verse' => $v11n->getVerseCount($currentBook, $lastCh), 'part' => null];
                } elseif ($startSpec['accuracy'] === 'BOOK_CHAPTER') {
                    $endPoint = ['book' => $currentBook, 'chapter' => $currentChapter, 'verse' => $v11n->getVerseCount($currentBook, $currentChapter), 'part' => null];
                } else {
                    $endPoint = $startPoint;
                }
            }

            $ranges[] = [
                'start' => $startPoint,
                'end' => $endPoint,
                'osis' => $this->formatOsisRange($startPoint, $endPoint),
            ];
        }

        return $ranges;
    }

    /**
     * Expand parsed ranges into flat list of `(book, chapter, verse)` tuples (capped for safety).
     *
     * @return list<array{book: string, chapter: int, verse: int}>
     */
    public function expandToVerses(string $input, string $v11nName = 'KJV', int $maxVerses = 2700): array
    {
        $v11n = $this->registry->get($v11nName);
        $ranges = $this->parse($input, $v11nName);
        $allBooks = $v11n->getAllBooks();
        $bookIdxMap = array_flip($allBooks);
        $verses = [];

        foreach ($ranges as $r) {
            $bStart = $bookIdxMap[$r['start']['book']] ?? null;
            $bEnd = $bookIdxMap[$r['end']['book']] ?? null;
            if ($bStart === null || $bEnd === null || $bEnd < $bStart) {
                continue;
            }
            for ($bi = $bStart; $bi <= $bEnd; $bi++) {
                $book = $allBooks[$bi];
                $chStart = ($bi === $bStart) ? $r['start']['chapter'] : 1;
                $chEnd = ($bi === $bEnd) ? $r['end']['chapter'] : $v11n->getChapterCount($book);
                for ($ch = $chStart; $ch <= $chEnd; $ch++) {
                    $vStart = ($bi === $bStart && $ch === $chStart) ? $r['start']['verse'] : 1;
                    $vEnd = ($bi === $bEnd && $ch === $chEnd) ? $r['end']['verse'] : $v11n->getVerseCount($book, $ch);
                    for ($v = $vStart; $v <= $vEnd; $v++) {
                        $verses[] = ['book' => $book, 'chapter' => $ch, 'verse' => $v];
                        if (count($verses) >= $maxVerses) {
                            return $verses;
                        }
                    }
                }
            }
        }

        return $verses;
    }

    /**
     * Extract unique OSIS book IDs covered by a passage range expression (e.g. `Gen-Deut; Ps; Rom 8`).
     *
     * @return list<string>
     */
    public function expandToBooks(string $input, string $v11nName = 'KJV'): array
    {
        $v11n = $this->registry->get($v11nName);
        $ranges = $this->parse($input, $v11nName);
        $allBooks = $v11n->getAllBooks();
        $bookIdxMap = array_flip($allBooks);
        $books = [];

        foreach ($ranges as $r) {
            $bStart = $bookIdxMap[$r['start']['book']] ?? null;
            $bEnd = $bookIdxMap[$r['end']['book']] ?? null;
            if ($bStart === null || $bEnd === null || $bEnd < $bStart) {
                continue;
            }
            for ($bi = $bStart; $bi <= $bEnd; $bi++) {
                $books[$allBooks[$bi]] = true;
            }
        }

        return array_keys($books);
    }

    /**
     * Passage set operations (`union`, `intersect`, `subtract`) & `blur` over OSIS verse keys.
     *
     * @param list<string> $a
     * @param list<string> $b
     * @return list<string>
     */
    public function union(array $a, array $b): array
    {
        return array_values(array_unique(array_merge($a, $b)));
    }

    /** @param list<string> $a @param list<string> $b @return list<string> */
    public function intersect(array $a, array $b): array
    {
        return array_values(array_intersect($a, $b));
    }

    /** @param list<string> $a @param list<string> $b @return list<string> */
    public function subtract(array $a, array $b): array
    {
        return array_values(array_diff($a, $b));
    }

    /**
     * Blur a list of `Book.Ch.V` keys by `±$verses` within `CHAPTER` or `BOOK` restriction.
     *
     * @param list<string> $osisKeys
     * @return list<string>
     */
    public function blur(array $osisKeys, int $verses, string $restriction = 'CHAPTER', string $v11nName = 'KJV'): array
    {
        $v11n = $this->registry->get($v11nName);
        $out = [];
        foreach ($osisKeys as $k) {
            $p = explode('.', $k);
            if (count($p) < 3) {
                continue;
            }
            [$book, $ch, $v] = [$p[0], (int) $p[1], (int) $p[2]];
            try {
                $maxV = $v11n->getVerseCount($book, $ch);
            } catch (\Throwable) {
                continue;
            }
            for ($delta = -$verses; $delta <= $verses; $delta++) {
                $nv = $v + $delta;
                if ($nv >= 1 && $nv <= $maxV) {
                    $out["{$book}.{$ch}.{$nv}"] = true;
                } elseif (strtoupper($restriction) === 'BOOK') {
                    if ($nv < 1 && $ch > 1) {
                        $prevMax = $v11n->getVerseCount($book, $ch - 1);
                        $out["{$book}." . ($ch - 1) . '.' . max(1, $prevMax + $nv)] = true;
                    } elseif ($nv > $maxV && $ch < $v11n->getChapterCount($book)) {
                        $out["{$book}." . ($ch + 1) . '.' . min($v11n->getVerseCount($book, $ch + 1), $nv - $maxV)] = true;
                    }
                }
            }
        }

        return array_keys($out);
    }

    /**
     * Resolve a localized or abbreviated Bible book name to its canonical OSIS ID.
     */
    public function resolveBook(string $raw, VersificationInterface $v11n): ?string
    {
        $clean = mb_strtolower(trim(preg_replace('/\./u', '', $raw) ?? $raw));
        $cleanNoSpace = preg_replace('/\s+/u', '', $clean) ?? $clean;
        if ($clean === '') {
            return null;
        }

        $aliases = self::getAliasMap();
        $candidate = $aliases[$clean] ?? $aliases[$cleanNoSpace] ?? null;

        if ($candidate !== null && in_array($candidate, $v11n->getAllBooks(), true)) {
            return $candidate;
        }

        // Exact OSIS match
        foreach ($v11n->getAllBooks() as $osis) {
            if (strtolower($osis) === $cleanNoSpace) {
                return $osis;
            }
        }

        // Prefix match against v11n display names
        if (mb_strlen($clean) >= 2) {
            foreach ($v11n->getAllBooks() as $osis) {
                $name = mb_strtolower($v11n->getBookName($osis));
                if (str_starts_with($name, $clean) || str_starts_with(str_replace(' ', '', $name), $cleanNoSpace)) {
                    return $osis;
                }
            }
        }

        return null;
    }

    private function parseOsisAtom(string $atom, VersificationInterface $v11n, bool $isEnd): ?array
    {
        $part = null;
        if (str_contains($atom, '!')) {
            [$atom, $part] = explode('!', $atom, 2);
        }
        $segs = explode('.', $atom);
        $book = $this->resolveBook($segs[0] ?? '', $v11n);
        if ($book === null) {
            return null;
        }

        if (count($segs) === 1) {
            $ch = $isEnd ? $v11n->getChapterCount($book) : 1;
            $v = $isEnd ? $v11n->getVerseCount($book, $ch) : 1;
            return ['book' => $book, 'chapter' => $ch, 'verse' => $v, 'part' => $part];
        }

        $ch = max(1, min((int) $segs[1], $v11n->getChapterCount($book)));
        if (count($segs) === 2) {
            $v = $isEnd ? $v11n->getVerseCount($book, $ch) : 1;
            return ['book' => $book, 'chapter' => $ch, 'verse' => $v, 'part' => $part];
        }

        $maxV = $v11n->getVerseCount($book, $ch);
        $v = max(0, min((int) $segs[2], $maxV));

        return ['book' => $book, 'chapter' => $ch, 'verse' => $v, 'part' => $part];
    }

    private function parseHumanAtom(
        string $atom,
        VersificationInterface $v11n,
        ?string $basisBook,
        ?int $basisChapter,
        bool $isRangeEnd = false,
        ?string $startAccuracy = null,
    ): ?array {
        $part = null;
        if (str_contains($atom, '!')) {
            [$atom, $part] = explode('!', $atom, 2);
        }
        $atom = trim($atom);

        // 1. Optional book prefix + chapter/verse numbers: e.g. "1 Cor 13:4", "Jn 3.16", "Jude 9", "Gen"
        if (preg_match('/^((?:[1-4]|I{1,3})?\s*[A-Za-z\p{L}][A-Za-z\p{L}\.\s]*?)\s*(\d+(?:[:\.]\d+)?)?$/u', $atom, $m)) {
            $maybeBook = trim($m[1]);
            $numPart = trim($m[2] ?? '');
            $book = $this->resolveBook($maybeBook, $v11n);
            if ($book !== null) {
                if ($numPart === '') {
                    return ['book' => $book, 'chapter' => 1, 'verse' => 1, 'part' => $part, 'accuracy' => 'BOOK_ONLY'];
                }
                if (preg_match('/^(\d+)[:\.](\d+)$/', $numPart, $cv)) {
                    $ch = max(1, min((int) $cv[1], $v11n->getChapterCount($book)));
                    $v = max(0, min((int) $cv[2], $v11n->getVerseCount($book, $ch)));
                    return ['book' => $book, 'chapter' => $ch, 'verse' => $v, 'part' => $part, 'accuracy' => 'BOOK_VERSE'];
                }
                $n = (int) $numPart;
                if (in_array($book, self::SINGLE_CHAPTER_BOOKS, true)) {
                    $v = max(1, min($n, $v11n->getVerseCount($book, 1)));
                    return ['book' => $book, 'chapter' => 1, 'verse' => $v, 'part' => $part, 'accuracy' => 'BOOK_VERSE'];
                }
                $ch = max(1, min($n, $v11n->getChapterCount($book)));
                return ['book' => $book, 'chapter' => $ch, 'verse' => 1, 'part' => $part, 'accuracy' => 'BOOK_CHAPTER'];
            }
        }

        // 2. Numeric continuation using basisBook / basisChapter
        if ($basisBook === null) {
            return null;
        }
        if (preg_match('/^(\d+)[:\.](\d+)$/', $atom, $cv)) {
            $ch = max(1, min((int) $cv[1], $v11n->getChapterCount($basisBook)));
            $v = max(0, min((int) $cv[2], $v11n->getVerseCount($basisBook, $ch)));
            return ['book' => $basisBook, 'chapter' => $ch, 'verse' => $v, 'part' => $part, 'accuracy' => 'CHAPTER_VERSE'];
        }
        if (preg_match('/^(\d+)$/', $atom, $nm)) {
            $n = (int) $nm[1];
            if ($isRangeEnd && $startAccuracy === 'BOOK_CHAPTER') {
                $ch = max(1, min($n, $v11n->getChapterCount($basisBook)));
                return ['book' => $basisBook, 'chapter' => $ch, 'verse' => $v11n->getVerseCount($basisBook, $ch), 'part' => $part, 'accuracy' => 'BOOK_CHAPTER'];
            }
            $ch = $basisChapter ?? 1;
            $v = max(0, min($n, $v11n->getVerseCount($basisBook, $ch)));
            return ['book' => $basisBook, 'chapter' => $ch, 'verse' => $v, 'part' => $part, 'accuracy' => 'VERSE_ONLY'];
        }

        return null;
    }

    private function formatOsisRange(array $start, array $end): string
    {
        $s = "{$start['book']}.{$start['chapter']}.{$start['verse']}" . ($start['part'] !== null ? "!{$start['part']}" : '');
        $e = "{$end['book']}.{$end['chapter']}.{$end['verse']}" . ($end['part'] !== null ? "!{$end['part']}" : '');

        return $s === $e ? $s : "{$s}-{$e}";
    }

    /**
     * Compact multilingual BibleNames alias map (EN + DE + FR + ES + PT + RU + AR + HE + EL + ZH + KO + JA + ID + SW + Apocrypha).
     *
     * @return array<string, string>
     */
    private static function getAliasMap(): array
    {
        if (self::$aliasMap !== null) {
            return self::$aliasMap;
        }

        $groups = [
            'Gen' => ['gen', 'ge', 'gn', 'genesis', '1mose', 'genese', 'genèse', 'génesis', 'gênesis', 'быт', 'бытие', 'تكوين', 'التكوين', 'בראשית', '创世记', '創世記', '창세기', 'kejadian', 'mwanzo'],
            'Exod' => ['exod', 'ex', 'exo', 'exodus', '2mose', 'exode', 'éxodo', 'êxodo', 'исх', 'исход', 'خروج', 'الخروج', 'שמות', '出埃及记', '출애굽기', 'keluaran', 'kutoka'],
            'Lev' => ['lev', 'le', 'lv', 'leviticus', '3mose', 'lévitique', 'levítico', 'лев', 'لاويين', 'ויקרא', '利未记', '레위기', 'imamat', 'walawi'],
            'Num' => ['num', 'nu', 'nm', 'nb', 'numbers', '4mose', 'nombres', 'números', 'чис', 'العدد', 'במדבר', '民数记', '민수기', 'bilangan', 'hesabu'],
            'Deut' => ['deut', 'dt', 'de', 'deuteronomy', '5mose', 'deutéronome', 'deuteronomio', 'втор', 'التثنية', 'דברים', '申命记', '신명기', 'ulangan', 'kumbukumbu'],
            'Josh' => ['josh', 'jos', 'joshua', 'josua', 'josué', 'нав', 'يشوع', 'יהושע', '约书亚记', '여호수아', 'yosua'],
            'Judg' => ['judg', 'jdg', 'jg', 'judges', 'richter', 'juges', 'jueces', 'juízes', 'суд', 'القضاة', 'שופטים', '士师记', '사사기', 'hakim-hakim'],
            'Ruth' => ['ruth', 'ru', 'rut', 'руф', 'راعوث', 'רות', '路得记', '룻기'],
            '1Sam' => ['1sam', '1sa', '1s', '1samuel', 'i samuel', '1цар', '1صموئيل', 'שמואל א', '撒母耳记上', '사무엘상'],
            '2Sam' => ['2sam', '2sa', '2s', '2samuel', 'ii samuel', '2цар', '2صموئيل', 'שמואל ב', '撒母耳记下', '사무엘하'],
            '1Kgs' => ['1kgs', '1ki', '1k', '1kings', '1könige', '1rois', '1reyes', '1reis', '3цар', '1ملوك', 'ملכים א', '列王纪上', '열왕기상'],
            '2Kgs' => ['2kgs', '2ki', '2k', '2kings', '2könige', '2rois', '2reyes', '2reis', '4цар', '2ملوك', 'מלכים ב', '列王纪下', '열왕기하'],
            '1Chr' => ['1chr', '1ch', '1chronicles', '1chronik', '1chroniques', '1crónicas', '1пар', '1أخبار', '历代志上', '역대상'],
            '2Chr' => ['2chr', '2ch', '2chronicles', '2chronik', '2chroniques', '2crónicas', '2пар', '2أخبار', '历代志下', '역대하'],
            'Ezra' => ['ezra', 'ezr', 'esra', 'esdras', '1езд', 'عزرا', 'עזרא', '以斯拉记', '에스라'],
            'Neh' => ['neh', 'ne', 'nehemiah', 'nehemia', 'néhémie', 'nehemías', 'неем', 'نحميا', 'נחמיה', '尼希米记', '느헤미야'],
            'Esth' => ['esth', 'est', 'esther', 'ester', 'есф', 'أستير', 'אסתר', '以斯帖记', '에스더'],
            'Job' => ['job', 'jb', 'hiob', 'hi', 'иов', 'أيوب', 'איוב', '约伯记', '욥기', 'ayub'],
            'Ps' => ['ps', 'psa', 'psalm', 'psalms', 'psalmen', 'psaumes', 'salmos', 'sal', 'пс', 'псалтирь', 'مزامير', 'المزامير', 'תהלים', '诗篇', '詩篇', '시편', 'mazmur', 'zaburi'],
            'Prov' => ['prov', 'pr', 'pro', 'proverbs', 'sprüche', 'proverbes', 'proverbios', 'притч', 'الأمثال', 'משלי', '箴言', '잠언', 'amsal', 'mithali'],
            'Eccl' => ['eccl', 'ecc', 'ec', 'qoh', 'ecclesiastes', 'prediger', 'ecclésiaste', 'eclesiastés', 'еккл', 'الجامعة', 'קהלת', '传道书', '전도서', 'pengkhotbah'],
            'Song' => ['song', 'sos', 'so', 'cant', 'canticles', 'songofsolomon', 'songofsongs', 'hohelied', 'cantique', 'cantares', 'песн', 'نشيد', 'שיר השירים', '雅歌', '아가', 'kidungagung'],
            'Isa' => ['isa', 'is', 'isaiah', 'jesaja', 'jes', 'ésaïe', 'isaías', 'ис', 'إشعياء', 'ישעיהו', '以赛亚书', '이사야', 'yesaya'],
            'Jer' => ['jer', 'je', 'jr', 'jeremiah', 'jeremia', 'jérémie', 'jeremías', 'иер', 'إرميا', 'ירמיהו', '耶利米书', '예레미야', 'yeremia'],
            'Lam' => ['lam', 'la', 'lamentations', 'klagelieder', 'lamentaciones', 'плач', 'مراثي', 'איכה', '耶利米哀歌', '예레미야애가', 'ratapan'],
            'Ezek' => ['ezek', 'eze', 'ezk', 'ezekiel', 'hesekiel', 'ézéchiel', 'ezequiel', 'иез', 'حزقيال', 'יחזקאל', '以西结书', '에스겔', 'yehezkiel'],
            'Dan' => ['dan', 'da', 'dn', 'daniel', 'дан', 'دانيال', 'דניאל', '但以理书', '다니엘'],
            'Hos' => ['hos', 'ho', 'hosea', 'osée', 'oseas', 'ос', 'هوشع', 'הושע', '何西阿书', '호세아'],
            'Joel' => ['joel', 'joe', 'jl', 'joël', 'иоиль', 'يوئيل', 'יואל', '约珥书', '요엘', 'yoel'],
            'Amos' => ['amos', 'am', 'amós', 'ам', 'عاموس', 'עמוס', '阿摩司书', '아모스'],
            'Obad' => ['obad', 'ob', 'obadiah', 'obadja', 'abdias', 'abdías', 'авд', 'عوبديا', 'עבדיה', '俄巴底亚书', '오바댜'],
            'Jonah' => ['jonah', 'jon', 'jnh', 'jona', 'jonas', 'jonás', 'ион', 'يونان', 'יונה', '约拿书', '요나', 'yunus'],
            'Mic' => ['mic', 'mi', 'micah', 'micha', 'michée', 'miqueas', 'мих', 'ميخا', 'מיכה', '弥迦书', '미가', 'mikha'],
            'Nah' => ['nah', 'na', 'nahum', 'nahúm', 'наум', 'ناحوم', 'נחום', '那鸿书', '나훔'],
            'Hab' => ['hab', 'hb', 'habakkuk', 'habakuk', 'habacuc', 'авв', 'حبقوق', 'חבקוק', '哈巴谷书', '하박국'],
            'Zeph' => ['zeph', 'zep', 'zp', 'zephaniah', 'zefanja', 'sophonie', 'sofonías', 'соф', 'صفنيا', 'צפניה', '西番雅书', '스바냐'],
            'Hag' => ['hag', 'hg', 'haggai', 'aggée', 'hageo', 'агг', 'حجي', 'חגי', '哈该书', '학개'],
            'Zech' => ['zech', 'zec', 'zc', 'zechariah', 'sacharja', 'zacharie', 'zacarías', 'зах', 'زكريا', 'זכריה', '撒迦利亚书', '스가랴'],
            'Mal' => ['mal', 'ml', 'malachi', 'maleachi', 'malachie', 'malaquías', 'мал', 'ملاخي', 'מלאכי', '玛拉基书', '말라기', 'maleakhi'],
            'Matt' => ['matt', 'mt', 'mat', 'matthew', 'matthäus', 'matthieu', 'mateo', 'mateus', 'мф', 'матф', 'متى', 'ματθαῖος', '马太福音', '馬太福音', '마태복음', 'matius', 'mathayo'],
            'Mark' => ['mark', 'mk', 'mr', 'mrk', 'markus', 'marc', 'marcos', 'мк', 'марк', 'مرقس', '马可福音', '마가복음', 'markus', 'marko'],
            'Luke' => ['luke', 'lk', 'lu', 'luk', 'lukas', 'luc', 'lucas', 'лк', 'лук', 'لوقا', '路加福音', '누가복음', 'lukas', 'luka'],
            'John' => ['john', 'jn', 'jhn', 'joh', 'johannes', 'jean', 'juan', 'joão', 'ин', 'иоан', 'يوحنا', 'ιωάννης', '约翰福音', '約翰福音', '요한복음', 'yohanes', 'yohana'],
            'Acts' => ['acts', 'ac', 'act', 'apostelgeschichte', 'actes', 'hechos', 'atos', 'деян', 'أعمال', '使徒行传', '사도행전', 'kisah', 'matendo'],
            'Rom' => ['rom', 'ro', 'rm', 'romans', 'römer', 'romains', 'romanos', 'рим', 'رومية', '罗马书', '로마서', 'roma', 'warumi'],
            '1Cor' => ['1cor', '1co', '1corinthians', '1korinther', '1kor', '1corinthiens', '1corintios', '1кор', '1كورنثوس', '哥林多前书', '고린도전서', '1korintus'],
            '2Cor' => ['2cor', '2co', '2corinthians', '2korinther', '2kor', '2corinthiens', '2corintios', '2кор', '2كورنثوس', '哥林多后书', '고린도후서', '2korintus'],
            'Gal' => ['gal', 'ga', 'galatians', 'galater', 'galates', 'gálatas', 'гал', 'غلاطية', '加拉太书', '갈라디아서', 'galatia'],
            'Eph' => ['eph', 'ep', 'ephesians', 'epheser', 'éphésiens', 'efesios', 'efésios', 'еф', 'أفسس', '以弗所书', '에베소서', 'efesus'],
            'Phil' => ['phil', 'php', 'pp', 'philippians', 'philipper', 'philippiens', 'filipenses', 'флп', 'فيلبي', '腓立比书', '빌립보서', 'filipi'],
            'Col' => ['col', 'co', 'colossians', 'kolosser', 'colossiens', 'colosenses', 'кол', 'كولوسي', '歌罗西书', '골로새서', 'kolose'],
            '1Thess' => ['1thess', '1th', '1thessalonians', '1thessalonicher', '1tesalonicenses', '1фес', '1تسالونيكي', '帖撒罗尼迦前书', '데살로니가전서'],
            '2Thess' => ['2thess', '2th', '2thessalonians', '2thessalonicher', '2tesalonicenses', '2фес', '2تسالونيكي', '帖撒罗尼迦后书', '데살로니가후서'],
            '1Tim' => ['1tim', '1ti', '1timothy', '1timotheus', '1timothée', '1timoteo', '1тим', '1تيموثاوس', '提摩太前书', '디모데전서'],
            '2Tim' => ['2tim', '2ti', '2timothy', '2timotheus', '2timothée', '2timoteo', '2тим', '2تيموثاوس', '提摩太后书', '디모데후서'],
            'Titus' => ['titus', 'tit', 'ti', 'tite', 'tito', 'тит', 'تيطس', '提多书', '디도서'],
            'Phlm' => ['phlm', 'phm', 'philemon', 'philémon', 'filemón', 'флм', 'فليمون', '腓利门书', '빌레몬서'],
            'Heb' => ['heb', 'he', 'hebrews', 'hebräer', 'hébreux', 'hebreos', 'hebreus', 'евр', 'العبرانيين', '希伯来书', '히브리서', 'ibrani'],
            'Jas' => ['jas', 'jm', 'jam', 'james', 'jakobus', 'jacques', 'santiago', 'tiago', 'иак', 'يعقوب', '雅各书', '야고보서', 'yakobus'],
            '1Pet' => ['1pet', '1pe', '1pt', '1peter', '1petrus', '1pierre', '1pedro', '1пет', '1بطرس', '彼得前书', '베드로전서'],
            '2Pet' => ['2pet', '2pe', '2pt', '2peter', '2petrus', '2pierre', '2pedro', '2пет', '2بطرس', '彼得后书', '베드로후서'],
            '1John' => ['1john', '1jn', '1jo', '1joh', '1jean', '1juan', '1joão', '1ин', '1يوحنا', '约翰一书', '요한일서'],
            '2John' => ['2john', '2jn', '2jo', '2joh', '2jean', '2juan', '2joão', '2ин', '2يوحنا', '约翰二书', '요한이서'],
            '3John' => ['3john', '3jn', '3jo', '3joh', '3jean', '3juan', '3joão', '3ин', '3يوحنا', '约翰三书', '요한삼서'],
            'Jude' => ['jude', 'jud', 'jd', 'judas', 'иуд', 'يهوذا', '犹大书', '유다서'],
            'Rev' => ['rev', 're', 'rv', 'apoc', 'revelation', 'offenbarung', 'offb', 'apocalypse', 'apocalipsis', 'apocalipse', 'откр', 'رؤيا', 'الرؤيا', '启示录', '啟示錄', '요한계시록', 'wahyu', 'ufunuo'],
            // Deuterocanonical
            'Tob' => ['tob', 'tobit', 'tobias'],
            'Jdt' => ['jdt', 'judith', 'judit'],
            'AddEsth' => ['addesth', 'additions to esther'],
            'EsthGr' => ['esthgr', 'greek esther'],
            'Wis' => ['wis', 'wisdom', 'weisheit', 'sagesse', 'sabiduría'],
            'Sir' => ['sir', 'sirach', 'ecclesiasticus', 'ecclus', 'ben sira'],
            'Bar' => ['bar', 'baruch', 'baruc'],
            'EpJer' => ['epjer', 'letter of jeremiah'],
            'PrAzar' => ['prazar', 'prayer of azariah'],
            'Sus' => ['sus', 'susanna'],
            'Bel' => ['bel', 'bel and the dragon'],
            '1Macc' => ['1macc', '1mac', '1 maccabees'],
            '2Macc' => ['2macc', '2mac', '2 maccabees'],
            '3Macc' => ['3macc', '3mac', '3 maccabees'],
            '4Macc' => ['4macc', '4mac', '4 maccabees'],
            'PrMan' => ['prman', 'prayer of manasseh'],
            '1Esd' => ['1esd', '1 esdras'],
            '2Esd' => ['2esd', '2 esdras'],
            'AddPs' => ['addps', 'psalm 151', 'ps151'],
        ];

        $map = [];
        foreach ($groups as $osis => $aliases) {
            $map[strtolower($osis)] = $osis;
            foreach ($aliases as $a) {
                $norm = mb_strtolower(trim($a));
                $map[$norm] = $osis;
                $map[str_replace(' ', '', $norm)] = $osis;
            }
        }

        return self::$aliasMap = $map;
    }
}
