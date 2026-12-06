<?php

namespace App\Services\Sword\Versification;

/**
 * Cross-versification verse mapper implementing CrossWire JSword's
 * `VersificationsMapper` / `VersificationToKJVMapper` semantics across all 12
 * JSword `.properties` mapping tables (single-verse shifts, range expansion,
 * split verses `!a`/`!b`, absent verses `?=...`, verse-0 Psalm superscriptions,
 * and transitive `source -> KJVA -> target` translation).
 */
final class VersificationMapper
{
    /** @var array<string, array{zerosUnmapped: bool, rules: list<array{0: string, 1: string}>}>|null */
    private static ?array $rawMappings = null;

    /** @var array<string, array{toKjv: array<string, list<string>>, fromKjv: array<string, list<string>>, zerosUnmapped: bool}> */
    private static array $compiled = [];

    private VersificationRegistry $registry;

    public function __construct(?VersificationRegistry $registry = null)
    {
        $this->registry = $registry ?? new VersificationRegistry();
    }

    /**
     * Map a verse reference (e.g. `Ps.51.1` or `3John.1.15`) from $sourceV11n to $targetV11n.
     *
     * @return list<array{book: string, chapter: int, verse: int, part: ?string, osis: string, absent: bool}>
     */
    public function map(string $osisId, int $chapter, int $verse, string $sourceV11n, string $targetV11n): array
    {
        $src = $this->registry->resolveCanonicalName($sourceV11n) ?? 'KJV';
        $tgt = $this->registry->resolveCanonicalName($targetV11n) ?? 'KJV';

        $ref = "{$osisId}.{$chapter}.{$verse}";
        if ($src === $tgt) {
            return [$this->parseQualifiedRef($ref)];
        }

        // Step 1: source -> KJVA (pivot)
        $kjvKeys = $this->mapToKjv($ref, $src);

        // Step 2: KJVA -> target
        if ($tgt === 'KJV' || $tgt === 'KJVA') {
            return array_values(array_map(fn (string $k) => $this->parseQualifiedRef($k), $kjvKeys));
        }

        $results = [];
        $seen = [];
        foreach ($kjvKeys as $kjvKey) {
            foreach ($this->mapFromKjv($kjvKey, $tgt) as $mapped) {
                if (!isset($seen[$mapped])) {
                    $seen[$mapped] = true;
                    $results[] = $this->parseQualifiedRef($mapped);
                }
            }
        }

        return $results;
    }

    /**
     * Convenience helper returning the primary target `(book, chapter, verse)` for parallel alignment.
     *
     * @return array{book: string, chapter: int, verse: int, part: ?string, osis: string, absent: bool}
     */
    public function mapPrimary(string $osisId, int $chapter, int $verse, string $sourceV11n, string $targetV11n): array
    {
        $all = $this->map($osisId, $chapter, $verse, $sourceV11n, $targetV11n);

        return $all[0] ?? $this->parseQualifiedRef("{$osisId}.{$chapter}.{$verse}");
    }

    /**
     * @return list<string>
     */
    private function mapToKjv(string $ref, string $sourceV11n): array
    {
        if ($sourceV11n === 'KJV' || $sourceV11n === 'KJVA') {
            return [$ref];
        }
        $table = $this->getCompiled($sourceV11n);
        if ($table === null) {
            return [$ref];
        }

        return $table['toKjv'][$ref] ?? [$ref];
    }

    /**
     * @return list<string>
     */
    private function mapFromKjv(string $kjvRef, string $targetV11n): array
    {
        $table = $this->getCompiled($targetV11n);
        if ($table === null) {
            return [$kjvRef];
        }

        if (isset($table['fromKjv'][$kjvRef])) {
            return $table['fromKjv'][$kjvRef];
        }

        // Strip part qualifier (!a/!b) if exact part not listed
        $base = str_contains($kjvRef, '!') ? strstr($kjvRef, '!', true) : $kjvRef;
        if ($base !== $kjvRef && isset($table['fromKjv'][$base])) {
            return $table['fromKjv'][$base];
        }

        return [$base];
    }

    /**
     * @return array{toKjv: array<string, list<string>>, fromKjv: array<string, list<string>>, zerosUnmapped: bool}|null
     */
    private function getCompiled(string $v11nName): ?array
    {
        if (array_key_exists($v11nName, self::$compiled)) {
            return self::$compiled[$v11nName];
        }

        $all = self::loadRawMappings();
        if (!isset($all[$v11nName])) {
            return self::$compiled[$v11nName] = null;
        }

        $spec = $all[$v11nName];
        $srcV11n = $this->registry->get($v11nName);
        $kjva = $this->registry->get('KJVA');

        $toKjv = [];
        $fromKjv = [];

        foreach ($spec['rules'] as [$leftRaw, $rightRaw]) {
            if (str_starts_with($leftRaw, '?') && str_starts_with($rightRaw, '?')) {
                continue;
            }

            // Absent in source: ?=KjvRef
            if (str_starts_with($leftRaw, '?')) {
                foreach ($this->expandSide($rightRaw, $kjva) as $rKey) {
                    $fromKjv[$rKey][] = '?ABSENT';
                }
                continue;
            }

            // Absent in KJV: SrcRef=?
            if (str_starts_with($rightRaw, '?')) {
                foreach ($this->expandSide($leftRaw, $srcV11n) as $lKey) {
                    $toKjv[$lKey][] = '?ABSENT';
                }
                continue;
            }

            $leftList = $this->expandSide($leftRaw, $srcV11n);
            $rightList = $this->expandSide($rightRaw, $kjva);

            if (empty($leftList) || empty($rightList)) {
                continue;
            }

            if (count($leftList) === count($rightList)) {
                foreach ($leftList as $i => $lKey) {
                    $rKey = $rightList[$i];
                    $toKjv[$lKey][] = $rKey;
                    $fromKjv[$rKey][] = $lKey;
                }
            } elseif (count($leftList) === 1) {
                $lKey = $leftList[0];
                foreach ($rightList as $rKey) {
                    $toKjv[$lKey][] = $rKey;
                    $fromKjv[$rKey][] = $lKey;
                }
            } elseif (count($rightList) === 1) {
                $rKey = $rightList[0];
                foreach ($leftList as $lKey) {
                    $toKjv[$lKey][] = $rKey;
                    $fromKjv[$rKey][] = $lKey;
                }
            } else {
                // Unequal range lengths (e.g. Psalm split/merge): map index-clamped
                $max = max(count($leftList), count($rightList));
                for ($i = 0; $i < $max; $i++) {
                    $lKey = $leftList[min($i, count($leftList) - 1)];
                    $rKey = $rightList[min($i, count($rightList) - 1)];
                    $toKjv[$lKey][] = $rKey;
                    $fromKjv[$rKey][] = $lKey;
                }
            }
        }

        // Deduplicate entries
        foreach ($toKjv as $k => $vals) {
            $toKjv[$k] = array_values(array_unique($vals));
        }
        foreach ($fromKjv as $k => $vals) {
            $fromKjv[$k] = array_values(array_unique($vals));
        }

        return self::$compiled[$v11nName] = [
            'toKjv' => $toKjv,
            'fromKjv' => $fromKjv,
            'zerosUnmapped' => (bool) $spec['zerosUnmapped'],
        ];
    }

    /**
     * Expand one side of a JSword mapping rule (single verse, verse range, or whole chapter range).
     *
     * @return list<string>
     */
    private function expandSide(string $expr, VersificationInterface $v11n): array
    {
        $expr = trim($expr);
        if ($expr === '' || str_starts_with($expr, '?')) {
            return [];
        }

        if (!str_contains($expr, '-')) {
            return [$expr];
        }

        [$startStr, $endStr] = explode('-', $expr, 2);
        $start = $this->parseQualifiedRef($startStr);
        $end = $this->parseQualifiedRef($endStr);

        if ($start['absent'] || $end['absent'] || $start['book'] !== $end['book']) {
            return [$startStr];
        }

        $book = $start['book'];
        $verses = [];
        try {
            for ($ch = $start['chapter']; $ch <= $end['chapter']; $ch++) {
                $vStart = ($ch === $start['chapter']) ? $start['verse'] : 1;
                $vEnd = ($ch === $end['chapter']) ? $end['verse'] : $v11n->getVerseCount($book, $ch);
                for ($v = $vStart; $v <= $vEnd; $v++) {
                    $suffix = '';
                    if ($ch === $start['chapter'] && $v === $vStart && $start['part'] !== null) {
                        $suffix = '!' . $start['part'];
                    } elseif ($ch === $end['chapter'] && $v === $vEnd && $end['part'] !== null) {
                        $suffix = '!' . $end['part'];
                    }
                    $verses[] = "{$book}.{$ch}.{$v}{$suffix}";
                }
            }
        } catch (\Throwable) {
            return [$startStr];
        }

        return $verses;
    }

    /**
     * @return array{book: string, chapter: int, verse: int, part: ?string, osis: string, absent: bool}
     */
    private function parseQualifiedRef(string $ref): array
    {
        $ref = trim($ref);
        if ($ref === '' || str_starts_with($ref, '?')) {
            return ['book' => '', 'chapter' => 0, 'verse' => 0, 'part' => null, 'osis' => '', 'absent' => true];
        }

        $part = null;
        if (str_contains($ref, '!')) {
            [$ref, $part] = explode('!', $ref, 2);
        }

        $parts = explode('.', $ref);
        $book = $parts[0] ?? '';
        $chapter = isset($parts[1]) ? (int) $parts[1] : 1;
        $verse = isset($parts[2]) ? (int) $parts[2] : 1;

        return [
            'book' => $book,
            'chapter' => $chapter,
            'verse' => $verse,
            'part' => $part,
            'osis' => "{$book}.{$chapter}.{$verse}" . ($part !== null ? "!{$part}" : ''),
            'absent' => false,
        ];
    }

    /**
     * @return array<string, array{zerosUnmapped: bool, rules: list<array{0: string, 1: string}>}>
     */
    private static function loadRawMappings(): array
    {
        if (self::$rawMappings === null) {
            $path = __DIR__ . DIRECTORY_SEPARATOR . 'data' . DIRECTORY_SEPARATOR . 'mappings.json';
            $json = is_file($path) ? file_get_contents($path) : false;
            self::$rawMappings = is_string($json) ? (json_decode($json, true) ?: []) : [];
        }

        return self::$rawMappings;
    }
}
