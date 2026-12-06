<?php

namespace App\Services\Xiphos;

use ZipArchive;

/**
 * Xiphos Prayer Lists & Journals Engine (`XI.1`):
 * - All 6 authentic Xiphos templates (`basic`, `subject`, `monthly`, `daily_journal`, `outlined_topic`, `book_chapter`)
 * - Portable SWORD `RawGenBook` (`.idx`/`.dat`/`.bdt` + `mods.d/*.conf` with `GSType=PrayerList`) binary writer & `.zip` packager
 */
final class PrayerJournalService
{
    public const TEMPLATES = [
        'basic' => 'Basic Prayer List',
        'subject' => 'Subject Prayer List',
        'monthly' => 'Monthly Prayer List (12 Months)',
        'daily_journal' => 'Daily Journal (365 Days)',
        'outlined_topic' => 'Outlined Topic / Sermon (I. / A. / 1. / a.)',
        'book_chapter' => 'Bible Book & Chapter Journal (66 Books)',
    ];

    /**
     * Generate an initial hierarchical TreeKey node list for one of the 6 Xiphos templates.
     *
     * @return list<array{id: string, parent_id: ?string, title: string, content: string}>
     */
    public function generateTemplate(string $template, string $title = 'My Journal'): array
    {
        return match (strtolower(trim($template))) {
            'subject' => [
                ['id' => 'n1', 'parent_id' => null, 'title' => 'Praise & Thanksgiving', 'content' => '<p>Give thanks to the LORD, for He is good.</p>'],
                ['id' => 'n2', 'parent_id' => null, 'title' => 'Family & Friends', 'content' => '<p>Intercession requests for family and friends.</p>'],
                ['id' => 'n3', 'parent_id' => null, 'title' => 'Church & Missions', 'content' => '<p>Prayers for local congregation and global missions.</p>'],
                ['id' => 'n4', 'parent_id' => null, 'title' => 'Answered Prayers', 'content' => '<p>Record God\'s faithfulness and answered petitions.</p>'],
            ],
            'monthly' => array_map(fn (int $m) => [
                'id' => 'm' . $m,
                'parent_id' => null,
                'title' => date('F', mktime(0, 0, 0, $m, 1)),
                'content' => '<p>Monthly prayer focus for ' . date('F', mktime(0, 0, 0, $m, 1)) . '.</p>',
            ], range(1, 12)),
            'daily_journal' => $this->buildDailyJournalNodes(),
            'outlined_topic' => [
                ['id' => 'r1', 'parent_id' => null, 'title' => 'I. Introduction', 'content' => '<p>Opening Scripture & context.</p>'],
                ['id' => 'r1a', 'parent_id' => 'r1', 'title' => 'A. Historical Setting', 'content' => ''],
                ['id' => 'r1a1', 'parent_id' => 'r1a', 'title' => '1. Primary Text', 'content' => ''],
                ['id' => 'r1a1a', 'parent_id' => 'r1a1', 'title' => 'a. Key Observation', 'content' => ''],
                ['id' => 'r2', 'parent_id' => null, 'title' => 'II. Main Exposition', 'content' => '<p>Central biblical truth.</p>'],
                ['id' => 'r3', 'parent_id' => null, 'title' => 'III. Application & Prayer', 'content' => '<p>Practical response.</p>'],
            ],
            'book_chapter' => $this->buildBookChapterNodes(),
            default => [
                ['id' => 'b1', 'parent_id' => null, 'title' => $title . ' — Today', 'content' => '<p>Daily prayers and reflections.</p>'],
                ['id' => 'b2', 'parent_id' => null, 'title' => 'Urgent Requests', 'content' => ''],
                ['id' => 'b3', 'parent_id' => null, 'title' => 'Ongoing Intercession', 'content' => ''],
            ],
        };
    }

    /**
     * Write hierarchical nodes into a true CrossWire SWORD `RawGenBook` (`.idx`/`.dat`/`.bdt` + `.conf`)
     * packaged as an installable `.zip` archive readable by HisWord, Xiphos, BibleTime, and AndBible!
     *
     * @param list<array{id: string, parent_id: ?string, title: string, content: string}> $nodes
     */
    public function exportAsSwordGenBookZip(string $moduleKey, string $description, array $nodes, string $outputZipPath): string
    {
        $safeKey = preg_replace('/[^A-Za-z0-9_]/', '', $moduleKey) ?: 'PrayerList';
        $lowerKey = strtolower($safeKey);

        // Build parent -> children adjacency list
        $byId = [];
        $children = [];
        foreach ($nodes as $n) {
            $id = (string) ($n['id'] ?? uniqid('n'));
            $pid = isset($n['parent_id']) && $n['parent_id'] !== '' ? (string) $n['parent_id'] : '__ROOT__';
            $byId[$id] = [
                'id' => $id,
                'title' => (string) ($n['title'] ?? 'Untitled'),
                'content' => (string) ($n['content'] ?? ''),
            ];
            $children[$pid][] = $id;
        }

        // Assign sequential TreeKey index slots (slot 0 = root, each idx slot = 4 bytes)
        $orderedIds = ['__ROOT__'];
        $idToIdxOffset = ['__ROOT__' => 0];
        $flatten = function (string $pid) use (&$flatten, &$children, &$orderedIds, &$idToIdxOffset): void {
            foreach ($children[$pid] ?? [] as $cid) {
                $idToIdxOffset[$cid] = count($orderedIds) * 4;
                $orderedIds[] = $cid;
                $flatten($cid);
            }
        };
        $flatten('__ROOT__');

        $idxBytes = '';
        $datBytes = '';
        $bdtBytes = '';

        foreach ($orderedIds as $nodeId) {
            $datOffset = strlen($datBytes);
            $idxBytes .= pack('V', $datOffset);

            if ($nodeId === '__ROOT__') {
                $firstChild = !empty($children['__ROOT__']) ? $idToIdxOffset[$children['__ROOT__'][0]] : -1;
                $datBytes .= pack('lll', -1, -1, $firstChild) . "\0" . pack('v', 0);
                continue;
            }

            // Locate parent & nextSibling
            $parentId = '__ROOT__';
            $nextSibling = -1;
            foreach ($children as $pid => $sibs) {
                $pos = array_search($nodeId, $sibs, true);
                if ($pos !== false) {
                    $parentId = $pid;
                    $nextSibling = isset($sibs[$pos + 1]) ? $idToIdxOffset[$sibs[$pos + 1]] : -1;
                    break;
                }
            }

            $parentIdx = $idToIdxOffset[$parentId] ?? 0;
            $firstChild = !empty($children[$nodeId]) ? $idToIdxOffset[$children[$nodeId][0]] : -1;
            $title = str_replace("\0", '', $byId[$nodeId]['title']);
            $content = $byId[$nodeId]['content'];

            $bdtStart = strlen($bdtBytes);
            $bdtLen = strlen($content);
            $bdtBytes .= $content;

            $datBytes .= pack('lll', $parentIdx, $nextSibling, $firstChild)
                . $title . "\0"
                . pack('vVV', 8, $bdtStart, $bdtLen);
        }

        $conf = <<<CONF
[{$safeKey}]
DataPath=./modules/genbook/rawgenbook/{$lowerKey}/{$lowerKey}
ModDrv=RawGenBook
SourceType=ThML
Encoding=UTF-8
Lang=en
Category=Prayer Lists
GSType=PrayerList
Description={$description}
Version=1.0
CONF;

        $zip = new ZipArchive();
        if ($zip->open($outputZipPath, ZipArchive::CREATE | ZipArchive::OVERWRITE) !== true) {
            throw new \RuntimeException("Unable to create SWORD GenBook archive: {$outputZipPath}");
        }

        $zip->addFromString("mods.d/{$lowerKey}.conf", $conf);
        $base = "modules/genbook/rawgenbook/{$lowerKey}/{$lowerKey}";
        $zip->addFromString("{$base}.idx", $idxBytes);
        $zip->addFromString("{$base}.dat", $datBytes);
        $zip->addFromString("{$base}.bdt", $bdtBytes);
        $zip->close();

        return $outputZipPath;
    }

    /** @return list<array{id: string, parent_id: ?string, title: string, content: string}> */
    private function buildDailyJournalNodes(): array
    {
        $nodes = [];
        $daysPerMonth = [1 => 31, 2 => 29, 3 => 31, 4 => 30, 5 => 31, 6 => 30, 7 => 31, 8 => 31, 9 => 30, 10 => 31, 11 => 30, 12 => 31];
        foreach ($daysPerMonth as $m => $days) {
            $mId = sprintf('m%02d', $m);
            $mName = date('F', mktime(0, 0, 0, $m, 1));
            $nodes[] = ['id' => $mId, 'parent_id' => null, 'title' => $mName, 'content' => ''];
            for ($d = 1; $d <= $days; $d++) {
                $nodes[] = [
                    'id' => sprintf('d%02d_%02d', $m, $d),
                    'parent_id' => $mId,
                    'title' => sprintf('%s %02d', $mName, $d),
                    'content' => '',
                ];
            }
        }

        return $nodes;
    }

    /** @return list<array{id: string, parent_id: ?string, title: string, content: string}> */
    private function buildBookChapterNodes(): array
    {
        $books = [
            'Genesis', 'Exodus', 'Leviticus', 'Numbers', 'Deuteronomy', 'Joshua', 'Judges', 'Ruth',
            '1 Samuel', '2 Samuel', '1 Kings', '2 Kings', '1 Chronicles', '2 Chronicles', 'Ezra', 'Nehemiah',
            'Esther', 'Job', 'Psalms', 'Proverbs', 'Ecclesiastes', 'Song of Solomon', 'Isaiah', 'Jeremiah',
            'Lamentations', 'Ezekiel', 'Daniel', 'Hosea', 'Joel', 'Amos', 'Obadiah', 'Jonah', 'Micah',
            'Nahum', 'Habakkuk', 'Zephaniah', 'Haggai', 'Zechariah', 'Malachi',
            'Matthew', 'Mark', 'Luke', 'John', 'Acts', 'Romans', '1 Corinthians', '2 Corinthians',
            'Galatians', 'Ephesians', 'Philippians', 'Colossians', '1 Thessalonians', '2 Thessalonians',
            '1 Timothy', '2 Timothy', 'Titus', 'Philemon', 'Hebrews', 'James', '1 Peter', '2 Peter',
            '1 John', '2 John', '3 John', 'Jude', 'Revelation',
        ];

        $nodes = [
            ['id' => 'ot', 'parent_id' => null, 'title' => 'Old Testament', 'content' => ''],
            ['id' => 'nt', 'parent_id' => null, 'title' => 'New Testament', 'content' => ''],
        ];
        foreach ($books as $i => $name) {
            $nodes[] = [
                'id' => 'bk_' . ($i + 1),
                'parent_id' => $i < 39 ? 'ot' : 'nt',
                'title' => $name,
                'content' => '',
            ];
        }

        return $nodes;
    }
}
