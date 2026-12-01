<?php

namespace App\Services\Sword;

use App\Models\Module;
use PDO;

/**
 * Full-text search over SWORD binary modules via SQLite FTS5.
 *
 * Builds a per-module FTS5 index by scanning all verses from binary data,
 * then queries it for fast substring and phrase searches without needing
 * the PostgreSQL verses table.
 */
class SwordSearcher
{
    private SwordManager $manager;

    public function __construct(SwordManager $manager)
    {
        $this->manager = $manager;
    }

    /**
     * Build an FTS5 search index for a module by reading all verses from binary.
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

        // Remove old index
        if (file_exists($dbPath)) {
            unlink($dbPath);
        }

        $pdo = new PDO("sqlite:{$dbPath}");
        $pdo->setAttribute(PDO::ATTR_ERRMODE, PDO::ERRMODE_EXCEPTION);
        $pdo->exec('PRAGMA journal_mode=WAL');
        $pdo->exec('CREATE VIRTUAL TABLE verses USING fts5(osis_id, chapter, verse, text, book_name)');

        $pdo->beginTransaction();
        $stmt = $pdo->prepare('INSERT INTO verses (osis_id, chapter, verse, text, book_name) VALUES (?, ?, ?, ?, ?)');
        $count = 0;

        foreach ($versification->getAllBooks() as $osisId) {
            $chapterCount = $versification->getChapterCount($osisId);
            $bookName = $versification->getBookName($osisId);

            for ($ch = 1; $ch <= $chapterCount; $ch++) {
                try {
                    $chapterVerses = $reader->readChapter($osisId, $ch);
                } catch (\Throwable) {
                    continue;
                }

                foreach ($chapterVerses as $verseNum => $raw) {
                    $plain = $filter->toPlainText($raw);
                    if ($plain === '') {
                        continue;
                    }

                    $stmt->execute([$osisId, $ch, $verseNum, $plain, $bookName]);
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
     * Search the FTS5 index for a module with optional pre-pagination book filter
     * and canonical per-book distribution statistics.
     *
     * @param  string[]|null  $booksFilter  Restrict matches to specific OSIS book IDs before COUNT/LIMIT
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
    ): array {
        if (!$this->hasIndex($module)) {
            return ['hits' => [], 'total' => 0, 'book_stats' => []];
        }

        $pdo = new PDO("sqlite:{$this->indexPath($module)}");
        $pdo->setAttribute(PDO::ATTR_ERRMODE, PDO::ERRMODE_EXCEPTION);

        $ftsQuery = $this->buildFtsQuery($query, $searchType, $wholeWord);

        $whereParts = ['verses MATCH ?'];
        $params = [$ftsQuery];

        if ($booksFilter !== null && count($booksFilter) > 0) {
            $placeholders = implode(',', array_fill(0, count($booksFilter), '?'));
            $whereParts[] = "osis_id IN ({$placeholders})";
            foreach ($booksFilter as $b) {
                $params[] = $b;
            }
        }

        $whereSql = implode(' AND ', $whereParts);

        // If case-sensitive or whole-word post-validation is needed, filter precisely in PHP
        if ($caseSensitive || $wholeWord) {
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
                ? [trim($query, "\"' ")]
                : array_values(array_filter(preg_split('/\s+/', trim($query)) ?: []));

            while ($row = $allStmt->fetch(PDO::FETCH_ASSOC)) {
                $text = (string) $row['text'];
                if (!$this->matchesConstraints($text, $terms, $searchType, $caseSensitive, $wholeWord)) {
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
                    'highlight'      => $this->highlightInline($text, $terms, $caseSensitive, $wholeWord),
                ];
            }

            return [
                'hits' => array_slice($matched, $offset, $limit),
                'total' => count($matched),
                'book_stats' => $bookStats,
            ];
        }

        // Exact pre-pagination per-book stats & total count directly from SQLite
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
        $out = htmlspecialchars($text, ENT_QUOTES | ENT_SUBSTITUTE, 'UTF-8');
        $flags = $caseSensitive ? 'u' : 'iu';
        foreach ($terms as $term) {
            if ($term === '') {
                continue;
            }
            $escaped = preg_quote(htmlspecialchars($term, ENT_QUOTES | ENT_SUBSTITUTE, 'UTF-8'), '/');
            $pattern = $wholeWord ? "/\\b({$escaped})\\b/{$flags}" : "/({$escaped})/{$flags}";
            $out = preg_replace($pattern, '<mark>$1</mark>', $out) ?? $out;
        }
        return $out;
    }

    /**
     * Check if an FTS5 index exists for a module.
     */
    public function hasIndex(Module $module): bool
    {
        return file_exists($this->indexPath($module));
    }

    /**
     * Delete the index for a module.
     */
    public function deleteIndex(Module $module): void
    {
        $path = $this->indexPath($module);
        foreach ([$path, "{$path}-wal", "{$path}-shm"] as $f) {
            if (file_exists($f)) {
                unlink($f);
            }
        }
    }

    /**
     * Get the SQLite database path for a module's search index.
     */
    private function indexPath(Module $module): string
    {
        return storage_path('app/sword-search/' . strtolower($module->key) . '.db');
    }

    /**
     * Build an FTS5-compatible query string supporting:
     * - Exact phrases: "living water"
     * - Boolean operators: AND, OR, NOT
     * - Exclusion prefix: -word -> NOT word
     * - Prefix wildcards: faith*
     * - Proximity: NEAR/n
     */
    private function buildFtsQuery(string $query, string $searchType = 'multi_word', bool $wholeWord = false): string
    {
        $query = trim($query);
        if ($query === '') {
            return '""';
        }

        if ($searchType === 'phrase') {
            $clean = str_replace('"', '', $query);
            return 'text : "' . $clean . '"';
        }

        // Convert leading `-word` exclusions to FTS5 `NOT word`
        $normalized = preg_replace('/(?<=^|\s)-([A-Za-z0-9_"\*]+)/', 'NOT $1', $query) ?? $query;

        // If user explicitly used quotes, Boolean operators, NEAR, or wildcard *, preserve FTS5 syntax
        if (
            (str_starts_with($normalized, '"') && str_ends_with($normalized, '"')) ||
            preg_match('/\b(AND|OR|NOT|NEAR(\/\d+)?)\b/', $normalized) ||
            str_contains($normalized, '*') ||
            str_contains($normalized, '"')
        ) {
            return $normalized;
        }

        // Multi-word default: match all terms (implicit AND)
        if (str_contains($normalized, ' ')) {
            $terms = preg_split('/\s+/', $normalized) ?: [];
            $safe = array_filter(array_map(fn ($t) => preg_replace('/[^A-Za-z0-9_\'\-]/', '', $t), $terms));
            return $safe ? implode(' AND ', array_map(fn ($t) => "text : {$t}", $safe)) : 'text : "' . str_replace('"', '', $normalized) . '"';
        }

        // Single word — exact token when wholeWord, otherwise prefix match
        $clean = str_replace('"', '', $normalized);
        return $wholeWord ? "text : {$clean}" : "text : {$clean}*";
    }
}
