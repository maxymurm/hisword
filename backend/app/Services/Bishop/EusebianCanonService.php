<?php

namespace App\Services\Bishop;

use App\Enums\ModuleType;
use App\Models\Module;
use App\Models\Verse;
use App\Services\Sword\SwordManager;

/**
 * CrossWire Bishop Eusebian Canons I–X Engine (`BS.3`).
 *
 * Reads CrossWire's `Eusebian_vs` & `Eusebian_num` SWORD utility modules if installed
 * (handling the historical `assocates` XML attribute typo in CrossWire's dataset) AND
 * ships a built-in canonical Eusebian Tables I–X registry so Gospel margin badges &
 * side-by-side parallel popups work out-of-the-box with zero downloads.
 */
class EusebianCanonService
{
    public const CANON_DESCRIPTIONS = [
        'I'    => 'All Four Gospels (Matthew, Mark, Luke, John)',
        'II'   => 'Three Synoptic Gospels (Matthew, Mark, Luke)',
        'III'  => 'Three Gospels (Matthew, Luke, John)',
        'IV'   => 'Three Gospels (Matthew, Mark, John)',
        'V'    => 'Two Gospels (Matthew, Luke)',
        'VI'   => 'Two Gospels (Matthew, Mark)',
        'VII'  => 'Two Gospels (Matthew, John)',
        'VIII' => 'Two Gospels (Luke, Mark)',
        'IX'   => 'Two Gospels (Luke, John)',
        'X'    => 'Unique to a Single Gospel',
    ];

    /**
     * Built-in Eusebian Canon sections (Matt=1, Mark=2, Luke=3, John=4) spanning Tables I–X.
     */
    private const BUILTIN_SECTIONS = [
        // Table I (All 4 Gospels)
        '1.8'   => ['table' => 'I',   'book' => 'Matt', 'chapter' => 3,  'start' => 3,  'end' => 6,  'associates' => ['2.2', '3.7', '4.10']],
        '2.2'   => ['table' => 'I',   'book' => 'Mark', 'chapter' => 1,  'start' => 3,  'end' => 6,  'associates' => ['1.8', '3.7', '4.10']],
        '3.7'   => ['table' => 'I',   'book' => 'Luke', 'chapter' => 3,  'start' => 4,  'end' => 6,  'associates' => ['1.8', '2.2', '4.10']],
        '4.10'  => ['table' => 'I',   'book' => 'John', 'chapter' => 1,  'start' => 23, 'end' => 23, 'associates' => ['1.8', '2.2', '3.7']],

        '1.11'  => ['table' => 'I',   'book' => 'Matt', 'chapter' => 3,  'start' => 11, 'end' => 12, 'associates' => ['2.4', '3.10', '4.12']],
        '2.4'   => ['table' => 'I',   'book' => 'Mark', 'chapter' => 1,  'start' => 7,  'end' => 8,  'associates' => ['1.11', '3.10', '4.12']],
        '3.10'  => ['table' => 'I',   'book' => 'Luke', 'chapter' => 3,  'start' => 16, 'end' => 17, 'associates' => ['1.11', '2.4', '4.12']],
        '4.12'  => ['table' => 'I',   'book' => 'John', 'chapter' => 1,  'start' => 26, 'end' => 27, 'associates' => ['1.11', '2.4', '3.10']],

        '1.14'  => ['table' => 'I',   'book' => 'Matt', 'chapter' => 3,  'start' => 16, 'end' => 17, 'associates' => ['2.5', '3.13', '4.15']],
        '2.5'   => ['table' => 'I',   'book' => 'Mark', 'chapter' => 1,  'start' => 9,  'end' => 11, 'associates' => ['1.14', '3.13', '4.15']],
        '3.13'  => ['table' => 'I',   'book' => 'Luke', 'chapter' => 3,  'start' => 21, 'end' => 22, 'associates' => ['1.14', '2.5', '4.15']],
        '4.15'  => ['table' => 'I',   'book' => 'John', 'chapter' => 1,  'start' => 32, 'end' => 34, 'associates' => ['1.14', '2.5', '3.13']],

        '1.147' => ['table' => 'I',   'book' => 'Matt', 'chapter' => 14, 'start' => 15, 'end' => 21, 'associates' => ['2.64', '3.93', '4.49']],
        '2.64'  => ['table' => 'I',   'book' => 'Mark', 'chapter' => 6,  'start' => 35, 'end' => 44, 'associates' => ['1.147', '3.93', '4.49']],
        '3.93'  => ['table' => 'I',   'book' => 'Luke', 'chapter' => 9,  'start' => 12, 'end' => 17, 'associates' => ['1.147', '2.64', '4.49']],
        '4.49'  => ['table' => 'I',   'book' => 'John', 'chapter' => 6,  'start' => 5,  'end' => 13, 'associates' => ['1.147', '2.64', '3.93']],

        '1.211' => ['table' => 'I',   'book' => 'Matt', 'chapter' => 21, 'start' => 7,  'end' => 9,  'associates' => ['2.119', '3.234', '4.102']],
        '2.119' => ['table' => 'I',   'book' => 'Mark', 'chapter' => 11, 'start' => 7,  'end' => 10, 'associates' => ['1.211', '3.234', '4.102']],
        '3.234' => ['table' => 'I',   'book' => 'Luke', 'chapter' => 19, 'start' => 35, 'end' => 38, 'associates' => ['1.211', '2.119', '4.102']],
        '4.102' => ['table' => 'I',   'book' => 'John', 'chapter' => 12, 'start' => 12, 'end' => 15, 'associates' => ['1.211', '2.119', '3.234']],

        '1.331' => ['table' => 'I',   'book' => 'Matt', 'chapter' => 27, 'start' => 35, 'end' => 38, 'associates' => ['2.209', '3.318', '4.197']],
        '2.209' => ['table' => 'I',   'book' => 'Mark', 'chapter' => 15, 'start' => 24, 'end' => 27, 'associates' => ['1.331', '3.318', '4.197']],
        '3.318' => ['table' => 'I',   'book' => 'Luke', 'chapter' => 23, 'start' => 33, 'end' => 34, 'associates' => ['1.331', '2.209', '4.197']],
        '4.197' => ['table' => 'I',   'book' => 'John', 'chapter' => 19, 'start' => 18, 'end' => 24, 'associates' => ['1.331', '2.209', '3.318']],

        '1.352' => ['table' => 'I',   'book' => 'Matt', 'chapter' => 28, 'start' => 1,  'end' => 6,  'associates' => ['2.231', '3.336', '4.211']],
        '2.231' => ['table' => 'I',   'book' => 'Mark', 'chapter' => 16, 'start' => 1,  'end' => 6,  'associates' => ['1.352', '3.336', '4.211']],
        '3.336' => ['table' => 'I',   'book' => 'Luke', 'chapter' => 24, 'start' => 1,  'end' => 6,  'associates' => ['1.352', '2.231', '4.211']],
        '4.211' => ['table' => 'I',   'book' => 'John', 'chapter' => 20, 'start' => 1,  'end' => 2,  'associates' => ['1.352', '2.231', '3.336']],

        // Table II (Synoptics: Matt, Mark, Luke)
        '1.103' => ['table' => 'II',  'book' => 'Matt', 'chapter' => 11, 'start' => 10, 'end' => 10, 'associates' => ['2.1', '3.70']],
        '2.1'   => ['table' => 'II',  'book' => 'Mark', 'chapter' => 1,  'start' => 1,  'end' => 2,  'associates' => ['1.103', '3.70']],
        '3.70'  => ['table' => 'II',  'book' => 'Luke', 'chapter' => 7,  'start' => 27, 'end' => 27, 'associates' => ['1.103', '2.1']],

        '1.131' => ['table' => 'II',  'book' => 'Matt', 'chapter' => 13, 'start' => 3,  'end' => 9,  'associates' => ['2.36', '3.77']],
        '2.36'  => ['table' => 'II',  'book' => 'Mark', 'chapter' => 4,  'start' => 3,  'end' => 9,  'associates' => ['1.131', '3.77']],
        '3.77'  => ['table' => 'II',  'book' => 'Luke', 'chapter' => 8,  'start' => 5,  'end' => 8,  'associates' => ['1.131', '2.36']],

        '1.173' => ['table' => 'II',  'book' => 'Matt', 'chapter' => 17, 'start' => 1,  'end' => 8,  'associates' => ['2.88', '3.98']],
        '2.88'  => ['table' => 'II',  'book' => 'Mark', 'chapter' => 9,  'start' => 2,  'end' => 8,  'associates' => ['1.173', '3.98']],
        '3.98'  => ['table' => 'II',  'book' => 'Luke', 'chapter' => 9,  'start' => 28, 'end' => 36, 'associates' => ['1.173', '2.88']],

        // Table III (Matt, Luke, John)
        '1.112' => ['table' => 'III', 'book' => 'Matt', 'chapter' => 11, 'start' => 27, 'end' => 27, 'associates' => ['3.119', '4.30']],
        '3.119' => ['table' => 'III', 'book' => 'Luke', 'chapter' => 10, 'start' => 22, 'end' => 22, 'associates' => ['1.112', '4.30']],
        '4.30'  => ['table' => 'III', 'book' => 'John', 'chapter' => 3,  'start' => 35, 'end' => 35, 'associates' => ['1.112', '3.119']],

        // Table IV (Matt, Mark, John)
        '1.149' => ['table' => 'IV',  'book' => 'Matt', 'chapter' => 14, 'start' => 22, 'end' => 27, 'associates' => ['2.65', '4.50']],
        '2.65'  => ['table' => 'IV',  'book' => 'Mark', 'chapter' => 6,  'start' => 45, 'end' => 51, 'associates' => ['1.149', '4.50']],
        '4.50'  => ['table' => 'IV',  'book' => 'John', 'chapter' => 6,  'start' => 16, 'end' => 21, 'associates' => ['1.149', '2.65']],

        // Table V (Matt, Luke — Q material)
        '1.25'  => ['table' => 'V',   'book' => 'Matt', 'chapter' => 5,  'start' => 3,  'end' => 12, 'associates' => ['3.47']],
        '3.47'  => ['table' => 'V',   'book' => 'Luke', 'chapter' => 6,  'start' => 20, 'end' => 23, 'associates' => ['1.25']],

        '1.43'  => ['table' => 'V',   'book' => 'Matt', 'chapter' => 6,  'start' => 9,  'end' => 13, 'associates' => ['3.124']],
        '3.124' => ['table' => 'V',   'book' => 'Luke', 'chapter' => 11, 'start' => 2,  'end' => 4,  'associates' => ['1.43']],

        // Table VI (Matt, Mark)
        '1.158' => ['table' => 'VI',  'book' => 'Matt', 'chapter' => 15, 'start' => 21, 'end' => 28, 'associates' => ['2.74']],
        '2.74'  => ['table' => 'VI',  'book' => 'Mark', 'chapter' => 7,  'start' => 24, 'end' => 30, 'associates' => ['1.158']],

        // Table VII (Matt, John)
        '1.23'  => ['table' => 'VII', 'book' => 'Matt', 'chapter' => 4,  'start' => 12, 'end' => 12, 'associates' => ['4.27']],
        '4.27'  => ['table' => 'VII', 'book' => 'John', 'chapter' => 3,  'start' => 24, 'end' => 24, 'associates' => ['1.23']],

        // Table VIII (Luke, Mark)
        '2.13'  => ['table' => 'VIII','book' => 'Mark', 'chapter' => 1,  'start' => 23, 'end' => 28, 'associates' => ['3.23']],
        '3.23'  => ['table' => 'VIII','book' => 'Luke', 'chapter' => 4,  'start' => 33, 'end' => 37, 'associates' => ['2.13']],

        // Table IX (Luke, John)
        '3.340' => ['table' => 'IX',  'book' => 'Luke', 'chapter' => 24, 'start' => 36, 'end' => 40, 'associates' => ['4.219']],
        '4.219' => ['table' => 'IX',  'book' => 'John', 'chapter' => 20, 'start' => 19, 'end' => 20, 'associates' => ['3.340']],

        // Table X (Unique to 1 Gospel)
        '4.1'   => ['table' => 'X',   'book' => 'John', 'chapter' => 1,  'start' => 1,  'end' => 5,  'associates' => []],
        '4.25'  => ['table' => 'X',   'book' => 'John', 'chapter' => 3,  'start' => 16, 'end' => 18, 'associates' => []],
        '3.120' => ['table' => 'X',   'book' => 'Luke', 'chapter' => 10, 'start' => 29, 'end' => 37, 'associates' => []],
        '3.188' => ['table' => 'X',   'book' => 'Luke', 'chapter' => 15, 'start' => 11, 'end' => 32, 'associates' => []],
    ];

    public function __construct(
        protected SwordManager $swordManager,
    ) {}

    public function isGospel(string $bookOsis): bool
    {
        return in_array($bookOsis, ['Matt', 'Mark', 'Luke', 'John'], true);
    }

    /**
     * Get deduplicated margin badges for a Gospel chapter (`{ verseNum => { section_id, section_num, table, has_parallels } }`).
     */
    public function chapterMarkers(string $bookOsis, int $chapter): array
    {
        if (!$this->isGospel($bookOsis)) {
            return [];
        }

        $markers = [];
        foreach (self::BUILTIN_SECTIONS as $id => $sec) {
            if ($sec['book'] === $bookOsis && $sec['chapter'] === $chapter) {
                $parts = explode('.', $id);
                $markers[$sec['start']] = [
                    'section_id' => $id,
                    'section_num' => (int) ($parts[1] ?? 0),
                    'table' => $sec['table'],
                    'has_parallels' => $sec['table'] !== 'X' && count($sec['associates']) > 0,
                    'verse_end' => $sec['end'],
                ];
            }
        }
        ksort($markers);

        return $markers;
    }

    /**
     * Resolve parallel Gospel passages for any Gospel verse (in the active translation).
     */
    public function parallelsForVerse(
        string $bookOsis,
        int $chapter,
        int $verse,
        string $moduleKey = 'KJV',
        int $context = 0,
    ): array {
        if (!$this->isGospel($bookOsis)) {
            return [
                'found' => false,
                'message' => 'Eusebian Canons apply to the four Gospels (Matthew, Mark, Luke, John).',
                'columns' => [],
            ];
        }

        // First check installed SWORD Eusebian_vs / Eusebian_num modules if available
        $swordMatch = $this->lookupInstalledSwordEusebian($bookOsis, $chapter, $verse);
        if ($swordMatch !== null) {
            return $this->hydrateColumns($swordMatch['section_id'], $swordMatch['table'], $swordMatch['refs'], $moduleKey, $context);
        }

        // Fallback to built-in Eusebian Canons I–X dataset
        $matchedId = null;
        foreach (self::BUILTIN_SECTIONS as $id => $sec) {
            if ($sec['book'] === $bookOsis && $sec['chapter'] === $chapter && $verse >= $sec['start'] && $verse <= $sec['end']) {
                $matchedId = $id;
                break;
            }
        }

        if ($matchedId === null) {
            return ['found' => false, 'table' => null, 'columns' => []];
        }

        $primary = self::BUILTIN_SECTIONS[$matchedId];
        $allIds = array_merge([$matchedId], $primary['associates']);
        usort($allIds, fn ($a, $b) => version_compare($a, $b));

        $refs = [];
        foreach ($allIds as $sid) {
            if (!isset(self::BUILTIN_SECTIONS[$sid])) {
                continue;
            }
            $s = self::BUILTIN_SECTIONS[$sid];
            $refs[] = [
                'section_id' => $sid,
                'book' => $s['book'],
                'chapter' => $s['chapter'],
                'start' => $s['start'],
                'end' => $s['end'],
                'is_primary' => $sid === $matchedId,
            ];
        }

        return $this->hydrateColumns($matchedId, $primary['table'], $refs, $moduleKey, $context);
    }

    /**
     * Browse all built-in entries for a Canon Table (`I`..`X`).
     */
    public function tableEntries(string $roman): array
    {
        $table = strtoupper(trim($roman));
        $seenGroups = [];
        $entries = [];

        foreach (self::BUILTIN_SECTIONS as $id => $sec) {
            if ($sec['table'] !== $table) {
                continue;
            }
            $groupIds = array_merge([$id], $sec['associates']);
            sort($groupIds);
            $sig = implode('|', $groupIds);
            if (isset($seenGroups[$sig])) {
                continue;
            }
            $seenGroups[$sig] = true;

            $passages = [];
            foreach ($groupIds as $gid) {
                if (!isset(self::BUILTIN_SECTIONS[$gid])) {
                    continue;
                }
                $s = self::BUILTIN_SECTIONS[$gid];
                $passages[] = [
                    'section_id' => $gid,
                    'book_osis_id' => $s['book'],
                    'book_name' => config("bible.osis_to_name.{$s['book']}", $s['book']),
                    'chapter' => $s['chapter'],
                    'verse_start' => $s['start'],
                    'verse_end' => $s['end'],
                    'reference' => config("bible.osis_to_name.{$s['book']}", $s['book'])
                        . " {$s['chapter']}:{$s['start']}" . ($s['end'] > $s['start'] ? "-{$s['end']}" : ''),
                ];
            }
            $entries[] = ['passages' => $passages];
        }

        return [
            'table' => $table,
            'description' => self::CANON_DESCRIPTIONS[$table] ?? 'Eusebian Canon Table',
            'all_tables' => self::CANON_DESCRIPTIONS,
            'entries' => $entries,
        ];
    }

    /**
     * Parse CrossWire `Eusebian_num` XML (`<EusebianNumber id="2.1" table="II" osisRef="Mark.1.1-2" assocates="1.103 3.70" />`).
     */
    public function parseSwordEusebianXml(string $xml): ?array
    {
        if (!preg_match('/<EusebianNumber\b([^>]+)\/?>/i', $xml, $m)) {
            return null;
        }
        $attrs = $m[1];
        $extract = static function (string $name) use ($attrs): string {
            return preg_match('/\b' . preg_quote($name, '/') . '="([^"]*)"/i', $attrs, $am) ? trim($am[1]) : '';
        };
        $assocRaw = $extract('assocates') ?: $extract('associates');
        return [
            'id' => $extract('id'),
            'table' => $extract('table'),
            'osis_ref' => $extract('osisRef'),
            'associates' => array_values(array_filter(preg_split('/\s+/', $assocRaw) ?: [])),
        ];
    }

    private function lookupInstalledSwordEusebian(string $bookOsis, int $chapter, int $verse): ?array
    {
        $vsMod = Module::where('key', 'Eusebian_vs')->where('is_installed', true)->first();
        $numMod = Module::where('key', 'Eusebian_num')->where('is_installed', true)->first();
        if (!$vsMod || !$numMod || !$this->swordManager->hasDataFiles($vsMod) || !$this->swordManager->hasDataFiles($numMod)) {
            return null;
        }

        try {
            $vsEntry = $this->swordManager->readVerse($vsMod, $bookOsis, $chapter, $verse);
            $sectionId = trim(strip_tags((string) ($vsEntry['raw'] ?? $vsEntry['plain'] ?? '')));
            if ($sectionId === '') {
                return null;
            }
            $numEntry = $this->swordManager->readDictionaryEntry($numMod, $sectionId);
            $parsed = $this->parseSwordEusebianXml((string) ($numEntry['raw'] ?? ''));
            if (!$parsed) {
                return null;
            }
            $allIds = array_merge([$sectionId], $parsed['associates']);
            usort($allIds, fn ($a, $b) => version_compare($a, $b));

            $refs = [];
            foreach ($allIds as $sid) {
                $e = $this->swordManager->readDictionaryEntry($numMod, $sid);
                $p = $this->parseSwordEusebianXml((string) ($e['raw'] ?? ''));
                if ($p && preg_match('/^([A-Za-z]+)\.(\d+)\.(\d+)(?:-(\d+))?/', $p['osis_ref'], $rm)) {
                    $refs[] = [
                        'section_id' => $sid,
                        'book' => $rm[1],
                        'chapter' => (int) $rm[2],
                        'start' => (int) $rm[3],
                        'end' => isset($rm[4]) ? (int) $rm[4] : (int) $rm[3],
                        'is_primary' => $sid === $sectionId,
                    ];
                }
            }

            return ['section_id' => $sectionId, 'table' => $parsed['table'], 'refs' => $refs];
        } catch (\Throwable) {
            return null;
        }
    }

    private function hydrateColumns(string $sectionId, string $table, array $refs, string $moduleKey, int $context): array
    {
        $module = Module::where('key', $moduleKey)->where('is_installed', true)->first()
            ?? Module::where('type', ModuleType::Bible)->where('is_installed', true)->first();
        $bookNames = config('bible.osis_to_name', []);
        $columns = [];

        foreach ($refs as $r) {
            $start = max(1, $r['start'] - max(0, $context));
            $end = $r['end'] + max(0, $context);
            $verses = [];
            for ($v = $start; $v <= $end; $v++) {
                $text = $this->readVerseText($module, $r['book'], $r['chapter'], $v);
                if ($text !== '') {
                    $verses[] = ['verse' => $v, 'text' => $text];
                }
            }
            $bName = $bookNames[$r['book']] ?? $r['book'];
            $columns[] = [
                'section_id' => $r['section_id'],
                'book_osis_id' => $r['book'],
                'book_name' => $bName,
                'chapter' => $r['chapter'],
                'verse_start' => $r['start'],
                'verse_end' => $r['end'],
                'reference' => "{$bName} {$r['chapter']}:{$r['start']}" . ($r['end'] > $r['start'] ? "-{$r['end']}" : ''),
                'is_primary' => $r['is_primary'],
                'verses' => $verses,
            ];
        }

        return [
            'found' => true,
            'section_id' => $sectionId,
            'table' => $table,
            'table_description' => self::CANON_DESCRIPTIONS[$table] ?? '',
            'module_key' => $module?->key ?? $moduleKey,
            'columns' => $columns,
        ];
    }

    private function readVerseText(?Module $module, string $book, int $chapter, int $verse): string
    {
        if ($module && $this->swordManager->hasDataFiles($module)) {
            try {
                $res = $this->swordManager->readVerse($module, $book, $chapter, $verse);
                $text = trim((string) ($res['plain'] ?? strip_tags($res['html'] ?? '')));
                if ($text !== '') {
                    return $text;
                }
            } catch (\Throwable) {
                // fallback to DB
            }
        }

        $dbText = Verse::when($module, fn ($q) => $q->where('module_id', $module->id))
            ->where('book_osis_id', $book)
            ->where('chapter_number', $chapter)
            ->where('verse_number', $verse)
            ->value('text_raw');

        return trim(strip_tags((string) ($dbText ?? '')));
    }
}
