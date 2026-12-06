<?php

namespace App\Services\Sword;

use App\Models\Module;
use App\Services\Sword\Passage\PassageParser;
use PDO;

/**
 * Full-text & fielded scholarly search over SWORD binary modules via SQLite FTS5.
 *
 * CrossWire JSword (`JS.10`), Xiphos (`XI.4`), and BibleTime (`BT.4`) capabilities:
 * - Multi-column FTS5 (`text` note-free, `heading`, `note`, `strong` 4-digit normalized,
 *   `morph`, `xref`, `intro`) with `porter unicode61 remove_diacritics 2` tokenizer
 * - Script normalizers (Hebrew niqqud/cantillation, Greek polytonic accents, Arabic/Persian Alef/Teh/Yeh/harakat)
 * - Leading inline passage ranges (`+[Gen-Deut]`, `-[Ps]`, `[Matt-John]`) via `PassageParser`
 * - Field prefixes (`strong:G26`, `morph:V-AAI-3S`, `heading:`, `note:`, `xref:`, `intro:`)
 * - Operators: `+required`, `-excluded`, `AND`/`OR`/`NOT`, `"phrase"`, `prefix*`, `?` wildcard,
 *   `"a b"~5` phrase proximity (`NEAR`), `left ~N right` verse-window blur, `word~` fuzzy matching
 * - PCRE Regex search (`searchType='regex'`) and SWORD Attribute search (`searchType='attribute'`)
 * - Index inspection metadata (`getIndexInfo`) for Module Maintenance (`XI.10` / `BT.1`)
 */
class SwordSearcher
{
    private SwordManager $manager;

    public function __construct(SwordManager $manager)
    {
        $this->manager = $manager;
    }

    /**
     * Normalize Hebrew/Greek/Arabic diacritics & orthographic variants for search indexing/querying.
     */
    public static function normalizeScript(string $text): string
    {
        if ($text === '') {
            return '';
        }
        // Hebrew cantillation (U+0591-05AF) + vowel points (U+05B0-05C7)
        $text = preg_replace('/[\x{0591}-\x{05C7}]/u', '', $text) ?? $text;
        // Arabic harakat + tatweel
        $text = preg_replace('/[\x{064B}-\x{065F}\x{0670}\x{0640}]/u', '', $text) ?? $text;
        // Arabic Alef / Teh Marbuta / Yeh / Kaf normalization
        $text = strtr($text, [
            'أ' => 'ا', 'إ' => 'ا', 'آ' => 'ا', 'ٱ' => 'ا',
            'ة' => 'ه', 'ى' => 'ي', 'ی' => 'ي', 'ک' => 'ك',
        ]);
        // Greek polytonic accent folding via NFD decomposition if intl is available
        if (class_exists(\Normalizer::class) && preg_match('/[\x{0370}-\x{03FF}\x{1F00}-\x{1FFF}]/u', $text)) {
            $nfd = \Normalizer::normalize($text, \Normalizer::FORM_D);
            if ($nfd !== false) {
                $text = preg_replace('/[\x{0300}-\x{036F}\x{1DC0}-\x{1DFF}]/u', '', $nfd) ?? $text;
            }
        }

        return $text;
    }

    /**
     * Normalize Strong's token (`H26` / `H00026` -> `H0026 H26` for 4-digit & stripped matching).
     */
    public static function normalizeStrongsToken(string $raw): string
    {
        $raw = strtoupper(trim($raw));
        if (preg_match('/^([HG])0*(\d+)(![A-Z])?$/', $raw, $m)) {
            $prefix = $m[1];
            $num = $m[2];
            $suffix = $m[3] ?? '';
            $padded = $prefix . str_pad($num, 4, '0', STR_PAD_LEFT);
            $stripped = $prefix . $num;

            return trim($padded . ' ' . $stripped . ($suffix !== '' ? ' ' . $padded . $suffix : ''));
        }

        return $raw;
    }

    /**
     * Build a multi-column FTS5 search index for a module by reading all verses from binary.
     */
    public function buildIndex(Module $module, ?\Closure $progress = null): int
    {
        $reader = $this->manager->getTextReader($module);
        $filter = $this->manager->getFilter($module);
        $versification = $this->manager->getVersification($module);

        $dbPath = $this->indexPath($module);
        $dir = dirname($dbPath);
        if (!is_dir($dir)) {
            mkdir($dir, 0755, true);
        }

        if (file_exists($dbPath)) {
            unlink($dbPath);
        }

        $pdo = new PDO("sqlite:{$dbPath}");
        $pdo->setAttribute(PDO::ATTR_ERRMODE, PDO::ERRMODE_EXCEPTION);
        $pdo->exec('PRAGMA journal_mode=WAL');
        $pdo->exec(
            "CREATE VIRTUAL TABLE verses USING fts5(
                osis_id UNINDEXED,
                chapter UNINDEXED,
                verse UNINDEXED,
                text,
                book_name UNINDEXED,
                ordinal UNINDEXED,
                heading,
                note,
                strong,
                morph,
                xref,
                intro,
                tokenize='porter unicode61 remove_diacritics 2'
            )"
        );

        $pdo->beginTransaction();
        $stmt = $pdo->prepare(
            'INSERT INTO verses (osis_id, chapter, verse, text, book_name, ordinal, heading, note, strong, morph, xref, intro)
             VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)'
        );
        $count = 0;
        $ordinal = 0;

        foreach ($versification->getAllBooks() as $osisId) {
            $chapterCount = $versification->getChapterCount($osisId);
            $bookName = $versification->getBookName($osisId);

            for ($ch = 1; $ch <= $chapterCount; $ch++) {
                try {
                    $chapterVerses = $reader->readChapter($osisId, $ch);
                } catch (\Throwable) {
                    continue;
                }

                $introText = '';
                if (isset($chapterVerses[0])) {
                    $introText = self::normalizeScript($filter->toPlainText($chapterVerses[0]));
                    unset($chapterVerses[0]);
                }

                foreach ($chapterVerses as $verseNum => $raw) {
                    $plain = $filter->toPlainText($raw);
                    if ($plain === '') {
                        continue;
                    }
                    $ordinal++;

                    $fields = $this->extractStructuredFields($raw, $filter);
                    $stmt->execute([
                        $osisId,
                        $ch,
                        $verseNum,
                        self::normalizeScript($plain),
                        $bookName,
                        $ordinal,
                        $fields['heading'],
                        $fields['note'],
                        $fields['strong'],
                        $fields['morph'],
                        $fields['xref'],
                        $verseNum === 1 ? $introText : '',
                    ]);
                    $count++;
                }
            }

            if ($progress) {
                $progress($osisId, $count);
            }
        }

        $pdo->commit();

        return $count;
    }

    /**
     * Inspect an existing module index for Maintenance UI (`XI.10` / `BT.1`).
     *
     * @return array{indexed: bool, verse_count: int, file_size_bytes: int, path: string}
     */
    public function getIndexInfo(Module $module): array
    {
        $path = $this->indexPath($module);
        if (!is_file($path)) {
            return ['indexed' => false, 'verse_count' => 0, 'file_size_bytes' => 0, 'path' => $path];
        }

        $count = 0;
        try {
            $pdo = new PDO("sqlite:{$path}");
            $count = (int) $pdo->query('SELECT COUNT(*) FROM verses')->fetchColumn();
        } catch (\Throwable) {
        }

        return [
            'indexed' => true,
            'verse_count' => $count,
            'file_size_bytes' => (int) filesize($path),
            'path' => $path,
        ];
    }

    /**
     * Search the FTS5 index with full JSword/Xiphos/BibleTime query syntax.
     *
     * @param string[]|null $booksFilter
     * @param string[]|null $withinRefs Restrict to specific `Book.Ch.V` refs (Xiphos "Search Within Last Results")
     * @return array{hits: array, total: int, book_stats: array<string, int>}
     */
    public function search(
        Module $module,
        string $query,
        int $limit = 25,
        int $offset = 0,
        ?array $booksFilter = null,
        string $searchType = 'multi_word',
        bool $caseSensitive = false,
        bool $wholeWord = false,
        ?string $rangeExpression = null,
        ?array $withinRefs = null,
        ?string $attributeField = null,
    ): array {
        if (!$this->hasIndex($module)) {
            return ['hits' => [], 'total' => 0, 'book_stats' => []];
        }

        $pdo = new PDO("sqlite:{$this->indexPath($module)}");
        $pdo->setAttribute(PDO::ATTR_ERRMODE, PDO::ERRMODE_EXCEPTION);

        // 1. Extract leading JSword inline range: `+[Gen-Deut]`, `-[Ps]`, `[Matt-John]`
        $excludeBooks = [];
        $parsedRange = $this->extractInlineRange($query);
        $effectiveQuery = $parsedRange['query'];
        if ($parsedRange['range'] !== null) {
            $parser = new PassageParser();
            $rangeBooks = $parser->expandToBooks($parsedRange['range'], $module->versification ?? 'KJV');
            if ($parsedRange['exclude']) {
                $excludeBooks = $rangeBooks;
            } else {
                $booksFilter = $booksFilter !== null
                    ? array_values(array_intersect($booksFilter, $rangeBooks))
                    : $rangeBooks;
            }
        }
        if ($rangeExpression !== null && trim($rangeExpression) !== '') {
            $parser = new PassageParser();
            $rangeBooks = $parser->expandToBooks($rangeExpression, $module->versification ?? 'KJV');
            if (!empty($rangeBooks)) {
                $booksFilter = $booksFilter !== null
                    ? array_values(array_intersect($booksFilter, $rangeBooks))
                    : $rangeBooks;
            }
        }

        // 2. Xiphos Attribute Search (`footnote`, `morph`, `lemma`/`strong`, `heading`, `xref`)
        if ($searchType === 'attribute' && $attributeField !== null) {
            $col = match (strtolower($attributeField)) {
                'footnote', 'note', 'notes' => 'note',
                'morph', 'morphology' => 'morph',
                'lemma', 'strong', 'strongs' => 'strong',
                'heading', 'headings', 'title' => 'heading',
                'xref', 'crossref' => 'xref',
                default => 'text',
            };
            $val = trim($effectiveQuery);
            if ($col === 'strong') {
                $val = self::normalizeStrongsToken($val);
                $val = explode(' ', $val)[0];
            }
            $effectiveQuery = "{$col}:{$val}";
            $searchType = 'multi_word';
        }

        // 3. Xiphos PCRE Regex Search (`search_type=regex`)
        if ($searchType === 'regex') {
            return $this->searchRegex($pdo, $effectiveQuery, $limit, $offset, $booksFilter, $excludeBooks, $withinRefs, $caseSensitive);
        }

        // 4. JSword Verse-Window Blur (`left ~ right` or `left ~N right`)
        if (preg_match('/^(.+?)\s+~(\d*)\s+(.+)$/', $effectiveQuery, $bm)) {
            $blurRadius = $bm[2] !== '' ? max(1, min((int) $bm[2], 25)) : 1;

            return $this->searchBlur($pdo, trim($bm[1]), trim($bm[3]), $blurRadius, $limit, $offset, $booksFilter, $excludeBooks, $withinRefs);
        }

        // 5. Standard / Fielded / Fuzzy / Proximity FTS5 Query
        $ftsQuery = $this->buildFtsQuery($effectiveQuery, $searchType, $wholeWord, $pdo);
        if ($ftsQuery === '') {
            return ['hits' => [], 'total' => 0, 'book_stats' => []];
        }

        $whereParts = ['verses MATCH ?'];
        $params = [$ftsQuery];
        $this->appendScopeWhere($whereParts, $params, $booksFilter, $excludeBooks);

        $whereSql = implode(' AND ', $whereParts);
        $hasWithin = $withinRefs !== null && count($withinRefs) > 0;
        $withinSet = $hasWithin ? array_flip($withinRefs) : [];

        if ($caseSensitive || $wholeWord || $hasWithin) {
            $allStmt = $pdo->prepare(
                "SELECT osis_id, chapter, verse, text, book_name
                 FROM verses
                 WHERE {$whereSql}
                 ORDER BY rowid"
            );
            $allStmt->execute($params);
            $matched = [];
            $bookStats = [];
            $terms = $searchType === 'phrase'
                ? [trim($effectiveQuery, "\"' ")]
                : array_values(array_filter(preg_split('/\s+/', trim($effectiveQuery)) ?: [], fn ($t) => !str_contains($t, ':')));

            while ($row = $allStmt->fetch(PDO::FETCH_ASSOC)) {
                $refKey = "{$row['osis_id']}.{$row['chapter']}.{$row['verse']}";
                if ($hasWithin && !isset($withinSet[$refKey])) {
                    continue;
                }
                $text = (string) $row['text'];
                if (($caseSensitive || $wholeWord) && !empty($terms) && !$this->matchesConstraints($text, $terms, $searchType, $caseSensitive, $wholeWord)) {
                    continue;
                }
                $osis = $row['osis_id'];
                $bookStats[$osis] = ($bookStats[$osis] ?? 0) + 1;
                $matched[] = [
                    'book_osis_id'   => $osis,
                    'book_name'      => $row['book_name'],
                    'chapter_number' => (int) $row['chapter'],
                    'verse_number'   => (int) $row['verse'],
                    'reference'      => $row['book_name'] . ' ' . $row['chapter'] . ':' . $row['verse'],
                    'highlight'      => !empty($terms) ? $this->highlightInline($text, $terms, $caseSensitive, $wholeWord) : $text,
                ];
            }

            return [
                'hits' => array_slice($matched, $offset, $limit),
                'total' => count($matched),
                'book_stats' => $bookStats,
            ];
        }

        $statsStmt = $pdo->prepare(
            "SELECT osis_id, COUNT(*) as cnt FROM verses WHERE {$whereSql} GROUP BY osis_id"
        );
        $statsStmt->execute($params);
        $bookStats = [];
        $total = 0;
        while ($sRow = $statsStmt->fetch(PDO::FETCH_ASSOC)) {
            $cnt = (int) $sRow['cnt'];
            $bookStats[$sRow['osis_id']] = $cnt;
            $total += $cnt;
        }

        $stmt = $pdo->prepare(
            "SELECT osis_id, chapter, verse, snippet(verses, 3, '<mark>', '</mark>', '...', 40) as snippet, book_name
             FROM verses
             WHERE {$whereSql}
             ORDER BY rank
             LIMIT ? OFFSET ?"
        );
        $stmt->execute([...$params, $limit, $offset]);

        $hits = [];
        while ($row = $stmt->fetch(PDO::FETCH_ASSOC)) {
            $hits[] = [
                'book_osis_id'   => $row['osis_id'],
                'book_name'      => $row['book_name'],
                'chapter_number' => (int) $row['chapter'],
                'verse_number'   => (int) $row['verse'],
                'reference'      => $row['book_name'] . ' ' . $row['chapter'] . ':' . $row['verse'],
                'highlight'      => $row['snippet'],
            ];
        }

        return ['hits' => $hits, 'total' => $total, 'book_stats' => $bookStats];
    }

    /**
     * Build an FTS5 query string from JSword / Xiphos / BibleTime query syntax.
     */
    public function buildFtsQuery(string $query, string $searchType = 'multi_word', bool $wholeWord = false, ?PDO $pdo = null): string
    {
        $query = self::normalizeScript(trim($query));
        if ($query === '') {
            return '';
        }

        if ($searchType === 'phrase') {
            $clean = str_replace('"', '', $query);

            return '"' . $clean . '"';
        }

        // Phrase proximity: `"grace truth"~5` -> `NEAR("grace" "truth", 5)`
        $query = preg_replace_callback('/"([^"]+)"~(\d+)/', function ($m) {
            $words = array_values(array_filter(preg_split('/\s+/', trim($m[1])) ?: []));
            if (count($words) < 2) {
                return '"' . $m[1] . '"';
            }
            $quoted = implode(' ', array_map(fn ($w) => '"' . str_replace('"', '', $w) . '"', $words));

            return 'NEAR(' . $quoted . ', ' . max(1, (int) $m[2]) . ')';
        }, $query) ?? $query;

        // If query already contains NEAR(...), return directly after normalizing field prefixes
        if (str_contains($query, 'NEAR(')) {
            return $query;
        }

        preg_match_all('/[+-]?"[^"]+"|\S+/u', $query, $matches);
        $tokens = $matches[0] ?? [];
        $ftsParts = [];
        $validFields = ['heading', 'note', 'strong', 'morph', 'xref', 'intro', 'text'];

        foreach ($tokens as $tok) {
            $upper = strtoupper($tok);
            if (in_array($upper, ['AND', 'OR', 'NOT'], true)) {
                $ftsParts[] = $upper;
                continue;
            }

            $negated = false;
            if (str_starts_with($tok, '-')) {
                $negated = true;
                $tok = substr($tok, 1);
            } elseif (str_starts_with($tok, '+')) {
                $tok = substr($tok, 1);
            }

            if ($tok === '') {
                continue;
            }

            // Field prefix: strong:G26, morph:V-AAI-3S, heading:Sermon, note:Greek, xref:Isa.53.5
            if (preg_match('/^([a-z]+):(.+)$/i', $tok, $fm)) {
                $field = strtolower($fm[1]);
                $val = trim($fm[2], '"');
                if ($field === 'strongs' || $field === 'lemma') {
                    $field = 'strong';
                } elseif ($field === 'footnote') {
                    $field = 'note';
                }
                if (in_array($field, $validFields, true) && $val !== '') {
                    if ($field === 'strong') {
                        $val = explode(' ', self::normalizeStrongsToken($val))[0];
                    }
                    $expr = $field . ' : "' . str_replace('"', '', $val) . '"';
                    $ftsParts[] = $negated ? "NOT ({$expr})" : $expr;
                    continue;
                }
            }

            // Quoted phrase
            if (str_starts_with($tok, '"') && str_ends_with($tok, '"') && strlen($tok) >= 2) {
                $ftsParts[] = $negated ? "NOT {$tok}" : $tok;
                continue;
            }

            // Per-term fuzzy: `word~`
            if (str_ends_with($tok, '~') && strlen($tok) > 2) {
                $base = rtrim($tok, '~');
                $expanded = $this->expandFuzzyToken($base, $pdo);
                $expr = count($expanded) > 1
                    ? '(' . implode(' OR ', array_map(fn ($w) => '"' . str_replace('"', '', $w) . '"', $expanded)) . ')'
                    : '"' . str_replace('"', '', $base) . '"*';
                $ftsParts[] = $negated ? "NOT {$expr}" : $expr;
                continue;
            }

            // Wildcard * or ?
            if (str_contains($tok, '*') || str_contains($tok, '?')) {
                $prefix = rtrim(preg_replace('/[*?].*$/', '', $tok) ?? '', '"');
                if ($prefix !== '') {
                    $expr = '"' . str_replace('"', '', $prefix) . '"*';
                    $ftsParts[] = $negated ? "NOT {$expr}" : $expr;
                }
                continue;
            }

            // Plain word
            $clean = str_replace('"', '', $tok);
            $expr = $wholeWord ? "\"{$clean}\"" : "\"{$clean}\"*";
            $ftsParts[] = $negated ? "NOT {$expr}" : $expr;
        }

        // FTS5 cannot start with bare NOT
        while (!empty($ftsParts) && str_starts_with($ftsParts[0], 'NOT ')) {
            array_shift($ftsParts);
        }

        return implode(' ', $ftsParts);
    }

    public function hasIndex(Module $module): bool
    {
        return file_exists($this->indexPath($module));
    }

    public function deleteIndex(Module $module): void
    {
        $path = $this->indexPath($module);
        if (file_exists($path)) {
            unlink($path);
        }
    }

    public function indexPath(Module $module): string
    {
        return storage_path('app/sword-indexes/' . strtolower($module->key) . '.sqlite');
    }

    /**
     * Extract leading JSword range expression: `+[Gen-Deut] grace`, `-[Ps] love`, `[Matt-John] life`.
     *
     * @return array{range: ?string, exclude: bool, query: string}
     */
    private function extractInlineRange(string $query): array
    {
        $trimmed = trim($query);
        if (preg_match('/^([+-])?\[([^\]]+)\]\s*(.*)$/', $trimmed, $m)) {
            return [
                'range' => trim($m[2]),
                'exclude' => ($m[1] ?? '') === '-',
                'query' => trim($m[3]),
            ];
        }

        return ['range' => null, 'exclude' => false, 'query' => $trimmed];
    }

    /**
     * @param string[] $whereParts
     * @param mixed[] $params
     * @param string[]|null $booksFilter
     * @param string[] $excludeBooks
     */
    private function appendScopeWhere(array &$whereParts, array &$params, ?array $booksFilter, array $excludeBooks): void
    {
        if ($booksFilter !== null && count($booksFilter) > 0) {
            $placeholders = implode(',', array_fill(0, count($booksFilter), '?'));
            $whereParts[] = "osis_id IN ({$placeholders})";
            foreach ($booksFilter as $b) {
                $params[] = $b;
            }
        }
        if (count($excludeBooks) > 0) {
            $placeholders = implode(',', array_fill(0, count($excludeBooks), '?'));
            $whereParts[] = "osis_id NOT IN ({$placeholders})";
            foreach ($excludeBooks as $b) {
                $params[] = $b;
            }
        }
    }

    private function searchRegex(
        PDO $pdo,
        string $pattern,
        int $limit,
        int $offset,
        ?array $booksFilter,
        array $excludeBooks,
        ?array $withinRefs,
        bool $caseSensitive,
    ): array {
        $delimPattern = '/' . str_replace('/', '\/', $pattern) . '/' . ($caseSensitive ? 'u' : 'iu');
        if (@preg_match($delimPattern, '') === false) {
            return ['hits' => [], 'total' => 0, 'book_stats' => []];
        }

        $whereParts = ['1=1'];
        $params = [];
        $this->appendScopeWhere($whereParts, $params, $booksFilter, $excludeBooks);
        $stmt = $pdo->prepare('SELECT osis_id, chapter, verse, text, book_name FROM verses WHERE ' . implode(' AND ', $whereParts));
        $stmt->execute($params);

        $withinSet = ($withinRefs !== null && count($withinRefs) > 0) ? array_flip($withinRefs) : null;
        $matched = [];
        $bookStats = [];

        while ($row = $stmt->fetch(PDO::FETCH_ASSOC)) {
            $refKey = "{$row['osis_id']}.{$row['chapter']}.{$row['verse']}";
            if ($withinSet !== null && !isset($withinSet[$refKey])) {
                continue;
            }
            $text = (string) $row['text'];
            if (!preg_match($delimPattern, $text)) {
                continue;
            }
            $osis = $row['osis_id'];
            $bookStats[$osis] = ($bookStats[$osis] ?? 0) + 1;
            $highlighted = preg_replace($delimPattern, '<mark>$0</mark>', htmlspecialchars($text, ENT_QUOTES, 'UTF-8')) ?? $text;
            $matched[] = [
                'book_osis_id'   => $osis,
                'book_name'      => $row['book_name'],
                'chapter_number' => (int) $row['chapter'],
                'verse_number'   => (int) $row['verse'],
                'reference'      => $row['book_name'] . ' ' . $row['chapter'] . ':' . $row['verse'],
                'highlight'      => $highlighted,
            ];
        }

        return [
            'hits' => array_slice($matched, $offset, $limit),
            'total' => count($matched),
            'book_stats' => $bookStats,
        ];
    }

    private function searchBlur(
        PDO $pdo,
        string $leftQuery,
        string $rightQuery,
        int $radius,
        int $limit,
        int $offset,
        ?array $booksFilter,
        array $excludeBooks,
        ?array $withinRefs,
    ): array {
        $leftFts = $this->buildFtsQuery($leftQuery, 'multi_word', false, $pdo);
        $rightFts = $this->buildFtsQuery($rightQuery, 'multi_word', false, $pdo);
        if ($leftFts === '' || $rightFts === '') {
            return ['hits' => [], 'total' => 0, 'book_stats' => []];
        }

        $leftStmt = $pdo->prepare('SELECT osis_id, chapter, verse FROM verses WHERE verses MATCH ?');
        $leftStmt->execute([$leftFts]);
        $leftCoords = [];
        while ($r = $leftStmt->fetch(PDO::FETCH_ASSOC)) {
            $key = "{$r['osis_id']}.{$r['chapter']}";
            $leftCoords[$key][] = (int) $r['verse'];
        }

        $whereParts = ['verses MATCH ?'];
        $params = [$rightFts];
        $this->appendScopeWhere($whereParts, $params, $booksFilter, $excludeBooks);
        $rightStmt = $pdo->prepare('SELECT osis_id, chapter, verse, text, book_name FROM verses WHERE ' . implode(' AND ', $whereParts));
        $rightStmt->execute($params);

        $withinSet = ($withinRefs !== null && count($withinRefs) > 0) ? array_flip($withinRefs) : null;
        $matched = [];
        $bookStats = [];

        while ($row = $rightStmt->fetch(PDO::FETCH_ASSOC)) {
            $chKey = "{$row['osis_id']}.{$row['chapter']}";
            if (!isset($leftCoords[$chKey])) {
                continue;
            }
            $v = (int) $row['verse'];
            $near = false;
            foreach ($leftCoords[$chKey] as $lv) {
                if (abs($v - $lv) <= $radius) {
                    $near = true;
                    break;
                }
            }
            if (!$near) {
                continue;
            }
            $refKey = "{$row['osis_id']}.{$row['chapter']}.{$v}";
            if ($withinSet !== null && !isset($withinSet[$refKey])) {
                continue;
            }
            $osis = $row['osis_id'];
            $bookStats[$osis] = ($bookStats[$osis] ?? 0) + 1;
            $matched[] = [
                'book_osis_id'   => $osis,
                'book_name'      => $row['book_name'],
                'chapter_number' => (int) $row['chapter'],
                'verse_number'   => $v,
                'reference'      => $row['book_name'] . ' ' . $row['chapter'] . ':' . $v,
                'highlight'      => $this->highlightInline((string) $row['text'], [$leftQuery, $rightQuery], false, false),
            ];
        }

        return [
            'hits' => array_slice($matched, $offset, $limit),
            'total' => count($matched),
            'book_stats' => $bookStats,
        ];
    }

    /**
     * @return list<string>
     */
    private function expandFuzzyToken(string $base, ?PDO $pdo): array
    {
        $baseLower = mb_strtolower($base);
        $candidates = [$baseLower];
        if ($pdo === null || strlen($baseLower) < 3) {
            return $candidates;
        }
        try {
            $prefix = substr($baseLower, 0, 2);
            $stmt = $pdo->prepare('SELECT text FROM verses WHERE verses MATCH ? LIMIT 60');
            $stmt->execute(['"' . str_replace('"', '', $prefix) . '"*']);
            $maxDist = strlen($baseLower) >= 7 ? 2 : 1;
            while ($row = $stmt->fetch(PDO::FETCH_ASSOC)) {
                foreach (preg_split('/[^\p{L}\p{N}]+/u', mb_strtolower((string) $row['text'])) ?: [] as $w) {
                    if ($w !== '' && abs(strlen($w) - strlen($baseLower)) <= $maxDist && levenshtein($baseLower, $w) <= $maxDist) {
                        $candidates[] = $w;
                    }
                }
            }
        } catch (\Throwable) {
        }

        return array_slice(array_values(array_unique($candidates)), 0, 12);
    }

    /**
     * Extract structured headings, notes, Strong's, morphology, and cross-refs from raw markup.
     *
     * @return array{heading: string, note: string, strong: string, morph: string, xref: string}
     */
    private function extractStructuredFields(string $raw, object $filter): array
    {
        $headings = [];
        if (preg_match_all('/<title[^>]*>(.*?)<\/title>/is', $raw, $tm)) {
            foreach ($tm[1] as $h) {
                $headings[] = trim(strip_tags($h));
            }
        }

        $notes = [];
        if (method_exists($filter, 'extractFootnotes')) {
            foreach ($filter->extractFootnotes($raw) as $fn) {
                $notes[] = is_array($fn) ? ($fn['text'] ?? '') : (string) $fn;
            }
        }

        $strongs = [];
        $morphs = [];
        if (method_exists($filter, 'extractStrongs')) {
            foreach ($filter->extractStrongs($raw) as $s) {
                foreach ($s['strongs'] ?? [] as $sn) {
                    $strongs[] = self::normalizeStrongsToken((string) $sn);
                }
                if (!empty($s['morph'])) {
                    $m = (string) $s['morph'];
                    $morphs[] = $m;
                    if (str_contains($m, ':')) {
                        $morphs[] = substr($m, strpos($m, ':') + 1);
                    }
                }
            }
        }

        $xrefs = [];
        if (method_exists($filter, 'extractCrossRefs')) {
            foreach ($filter->extractCrossRefs($raw) as $xr) {
                foreach ($xr['refs'] ?? [] as $ref) {
                    $xrefs[] = (string) $ref;
                }
            }
        }

        return [
            'heading' => self::normalizeScript(implode(' ', $headings)),
            'note' => self::normalizeScript(implode(' ', $notes)),
            'strong' => implode(' ', array_unique($strongs)),
            'morph' => implode(' ', array_unique($morphs)),
            'xref' => implode(' ', array_unique($xrefs)),
        ];
    }

    private function matchesConstraints(
        string $text,
        array $terms,
        string $searchType,
        bool $caseSensitive,
        bool $wholeWord,
    ): bool {
        $flags = $caseSensitive ? 'u' : 'iu';
        foreach ($terms as $term) {
            if ($term === '') {
                continue;
            }
            $escaped = preg_quote($term, '/');
            $pattern = $wholeWord ? "/\\b{$escaped}\\b/{$flags}" : "/{$escaped}/{$flags}";
            if (!preg_match($pattern, $text)) {
                return false;
            }
        }

        return true;
    }

    private function highlightInline(string $text, array $terms, bool $caseSensitive, bool $wholeWord): string
    {
        $escapedHtml = htmlspecialchars($text, ENT_QUOTES | ENT_HTML5, 'UTF-8');
        $flags = $caseSensitive ? 'u' : 'iu';
        foreach ($terms as $term) {
            if ($term === '') {
                continue;
            }
            $escapedTerm = preg_quote(htmlspecialchars($term, ENT_QUOTES | ENT_HTML5, 'UTF-8'), '/');
            $pattern = $wholeWord ? "/\\b({$escapedTerm})\\b/{$flags}" : "/({$escapedTerm})/{$flags}";
            $escapedHtml = preg_replace($pattern, '<mark>$1</mark>', $escapedHtml) ?? $escapedHtml;
        }

        return $escapedHtml;
    }
}
