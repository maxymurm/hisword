<?php

namespace App\Support;

/**
 * Canonical 66-book ARI (Absolute Reference Index) encoder/decoder:
 *   ari = (bookId << 16) | (chapter << 8) | verse
 *   bookId: 1..66 (Genesis=1, Revelation=66)
 */
class AriHelper
{
    public const BOOKS = [
        1 => ['osis' => 'Gen', 'name' => 'Genesis'],
        2 => ['osis' => 'Exod', 'name' => 'Exodus'],
        3 => ['osis' => 'Lev', 'name' => 'Leviticus'],
        4 => ['osis' => 'Num', 'name' => 'Numbers'],
        5 => ['osis' => 'Deut', 'name' => 'Deuteronomy'],
        6 => ['osis' => 'Josh', 'name' => 'Joshua'],
        7 => ['osis' => 'Judg', 'name' => 'Judges'],
        8 => ['osis' => 'Ruth', 'name' => 'Ruth'],
        9 => ['osis' => '1Sam', 'name' => '1 Samuel'],
        10 => ['osis' => '2Sam', 'name' => '2 Samuel'],
        11 => ['osis' => '1Kgs', 'name' => '1 Kings'],
        12 => ['osis' => '2Kgs', 'name' => '2 Kings'],
        13 => ['osis' => '1Chr', 'name' => '1 Chronicles'],
        14 => ['osis' => '2Chr', 'name' => '2 Chronicles'],
        15 => ['osis' => 'Ezra', 'name' => 'Ezra'],
        16 => ['osis' => 'Neh', 'name' => 'Nehemiah'],
        17 => ['osis' => 'Esth', 'name' => 'Esther'],
        18 => ['osis' => 'Job', 'name' => 'Job'],
        19 => ['osis' => 'Ps', 'name' => 'Psalms'],
        20 => ['osis' => 'Prov', 'name' => 'Proverbs'],
        21 => ['osis' => 'Eccl', 'name' => 'Ecclesiastes'],
        22 => ['osis' => 'Song', 'name' => 'Song of Solomon'],
        23 => ['osis' => 'Isa', 'name' => 'Isaiah'],
        24 => ['osis' => 'Jer', 'name' => 'Jeremiah'],
        25 => ['osis' => 'Lam', 'name' => 'Lamentations'],
        26 => ['osis' => 'Ezek', 'name' => 'Ezekiel'],
        27 => ['osis' => 'Dan', 'name' => 'Daniel'],
        28 => ['osis' => 'Hos', 'name' => 'Hosea'],
        29 => ['osis' => 'Joel', 'name' => 'Joel'],
        30 => ['osis' => 'Amos', 'name' => 'Amos'],
        31 => ['osis' => 'Obad', 'name' => 'Obadiah'],
        32 => ['osis' => 'Jonah', 'name' => 'Jonah'],
        33 => ['osis' => 'Mic', 'name' => 'Micah'],
        34 => ['osis' => 'Nah', 'name' => 'Nahum'],
        35 => ['osis' => 'Hab', 'name' => 'Habakkuk'],
        36 => ['osis' => 'Zeph', 'name' => 'Zephaniah'],
        37 => ['osis' => 'Hag', 'name' => 'Haggai'],
        38 => ['osis' => 'Zech', 'name' => 'Zechariah'],
        39 => ['osis' => 'Mal', 'name' => 'Malachi'],
        40 => ['osis' => 'Matt', 'name' => 'Matthew'],
        41 => ['osis' => 'Mark', 'name' => 'Mark'],
        42 => ['osis' => 'Luke', 'name' => 'Luke'],
        43 => ['osis' => 'John', 'name' => 'John'],
        44 => ['osis' => 'Acts', 'name' => 'Acts'],
        45 => ['osis' => 'Rom', 'name' => 'Romans'],
        46 => ['osis' => '1Cor', 'name' => '1 Corinthians'],
        47 => ['osis' => '2Cor', 'name' => '2 Corinthians'],
        48 => ['osis' => 'Gal', 'name' => 'Galatians'],
        49 => ['osis' => 'Eph', 'name' => 'Ephesians'],
        50 => ['osis' => 'Phil', 'name' => 'Philippians'],
        51 => ['osis' => 'Col', 'name' => 'Colossians'],
        52 => ['osis' => '1Thess', 'name' => '1 Thessalonians'],
        53 => ['osis' => '2Thess', 'name' => '2 Thessalonians'],
        54 => ['osis' => '1Tim', 'name' => '1 Timothy'],
        55 => ['osis' => '2Tim', 'name' => '2 Timothy'],
        56 => ['osis' => 'Titus', 'name' => 'Titus'],
        57 => ['osis' => 'Phlm', 'name' => 'Philemon'],
        58 => ['osis' => 'Heb', 'name' => 'Hebrews'],
        59 => ['osis' => 'Jas', 'name' => 'James'],
        60 => ['osis' => '1Pet', 'name' => '1 Peter'],
        61 => ['osis' => '2Pet', 'name' => '2 Peter'],
        62 => ['osis' => '1John', 'name' => '1 John'],
        63 => ['osis' => '2John', 'name' => '2 John'],
        64 => ['osis' => '3John', 'name' => '3 John'],
        65 => ['osis' => 'Jude', 'name' => 'Jude'],
        66 => ['osis' => 'Rev', 'name' => 'Revelation'],
    ];

    public static function encode(int $bookId, int $chapter, int $verse = 0): int
    {
        return ($bookId << 16) | ($chapter << 8) | $verse;
    }

    /**
     * @return array{book_id: int, osis: string, name: string, chapter: int, verse: int}
     */
    public static function decode(int $ari): array
    {
        $bookId = ($ari >> 16) & 0xFF;
        // Support 0-indexed legacy AndroidBible ARIs (0..65) when bookId == 0
        if ($bookId === 0) {
            $bookId = 1;
        }
        $chapter = ($ari >> 8) & 0xFF;
        $verse = $ari & 0xFF;
        $meta = self::BOOKS[$bookId] ?? ['osis' => 'Gen', 'name' => 'Genesis'];

        return [
            'book_id' => $bookId,
            'osis' => $meta['osis'],
            'name' => $meta['name'],
            'chapter' => max(1, $chapter),
            'verse' => max(0, $verse),
        ];
    }

    public static function osisForBookId(int $bookId): string
    {
        return self::BOOKS[$bookId]['osis'] ?? 'Gen';
    }

    public static function nameForBookId(int $bookId): string
    {
        return self::BOOKS[$bookId]['name'] ?? 'Genesis';
    }

    public static function bookIdForOsis(string $osis): int
    {
        $lower = strtolower($osis);
        foreach (self::BOOKS as $id => $meta) {
            if (strtolower($meta['osis']) === $lower || strtolower($meta['name']) === $lower) {
                return $id;
            }
        }
        return 1;
    }
}
