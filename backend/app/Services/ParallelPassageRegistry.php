<?php

namespace App\Services;

/**
 * Canonical Parallel Passages Registry:
 * - Synoptic Gospels Harmony (Matthew / Mark / Luke / John)
 * - OT Historical Parallels (Samuel & Kings vs Chronicles)
 * - Key Old Testament Quotations in the New Testament
 */
class ParallelPassageRegistry
{
    /**
     * @return list<array{id: string, category: string, title: string, passages: list<array{label: string, book: string, chapter: int, verse_start: int, verse_end: int}>}>
     */
    public static function all(?string $category = null): array
    {
        $items = [
            // ── Synoptic Gospels Harmony ────────────────────────
            [
                'id' => 'baptism-of-jesus',
                'category' => 'gospels',
                'title' => 'The Baptism of Jesus',
                'passages' => [
                    ['label' => 'Matthew 3:13–17', 'book' => 'Matt', 'chapter' => 3, 'verse_start' => 13, 'verse_end' => 17],
                    ['label' => 'Mark 1:9–11', 'book' => 'Mark', 'chapter' => 1, 'verse_start' => 9, 'verse_end' => 11],
                    ['label' => 'Luke 3:21–22', 'book' => 'Luke', 'chapter' => 3, 'verse_start' => 21, 'verse_end' => 22],
                ],
            ],
            [
                'id' => 'temptation-in-wilderness',
                'category' => 'gospels',
                'title' => 'Temptation in the Wilderness',
                'passages' => [
                    ['label' => 'Matthew 4:1–11', 'book' => 'Matt', 'chapter' => 4, 'verse_start' => 1, 'verse_end' => 11],
                    ['label' => 'Mark 1:12–13', 'book' => 'Mark', 'chapter' => 1, 'verse_start' => 12, 'verse_end' => 13],
                    ['label' => 'Luke 4:1–13', 'book' => 'Luke', 'chapter' => 4, 'verse_start' => 1, 'verse_end' => 13],
                ],
            ],
            [
                'id' => 'beatitudes',
                'category' => 'gospels',
                'title' => 'The Beatitudes',
                'passages' => [
                    ['label' => 'Matthew 5:1–12', 'book' => 'Matt', 'chapter' => 5, 'verse_start' => 1, 'verse_end' => 12],
                    ['label' => 'Luke 6:20–26', 'book' => 'Luke', 'chapter' => 6, 'verse_start' => 20, 'verse_end' => 26],
                ],
            ],
            [
                'id' => 'lords-prayer',
                'category' => 'gospels',
                'title' => "The Lord's Prayer",
                'passages' => [
                    ['label' => 'Matthew 6:9–13', 'book' => 'Matt', 'chapter' => 6, 'verse_start' => 9, 'verse_end' => 13],
                    ['label' => 'Luke 11:2–4', 'book' => 'Luke', 'chapter' => 11, 'verse_start' => 2, 'verse_end' => 4],
                ],
            ],
            [
                'id' => 'parable-of-sower',
                'category' => 'gospels',
                'title' => 'Parable of the Sower',
                'passages' => [
                    ['label' => 'Matthew 13:1–9', 'book' => 'Matt', 'chapter' => 13, 'verse_start' => 1, 'verse_end' => 9],
                    ['label' => 'Mark 4:1–9', 'book' => 'Mark', 'chapter' => 4, 'verse_start' => 1, 'verse_end' => 9],
                    ['label' => 'Luke 8:4–8', 'book' => 'Luke', 'chapter' => 8, 'verse_start' => 4, 'verse_end' => 8],
                ],
            ],
            [
                'id' => 'feeding-5000',
                'category' => 'gospels',
                'title' => 'Feeding of the Five Thousand',
                'passages' => [
                    ['label' => 'Matthew 14:13–21', 'book' => 'Matt', 'chapter' => 14, 'verse_start' => 13, 'verse_end' => 21],
                    ['label' => 'Mark 6:30–44', 'book' => 'Mark', 'chapter' => 6, 'verse_start' => 30, 'verse_end' => 44],
                    ['label' => 'Luke 9:10–17', 'book' => 'Luke', 'chapter' => 9, 'verse_start' => 10, 'verse_end' => 17],
                    ['label' => 'John 6:1–14', 'book' => 'John', 'chapter' => 6, 'verse_start' => 1, 'verse_end' => 14],
                ],
            ],
            [
                'id' => 'transfiguration',
                'category' => 'gospels',
                'title' => 'The Transfiguration',
                'passages' => [
                    ['label' => 'Matthew 17:1–8', 'book' => 'Matt', 'chapter' => 17, 'verse_start' => 1, 'verse_end' => 8],
                    ['label' => 'Mark 9:2–8', 'book' => 'Mark', 'chapter' => 9, 'verse_start' => 2, 'verse_end' => 8],
                    ['label' => 'Luke 9:28–36', 'book' => 'Luke', 'chapter' => 9, 'verse_start' => 28, 'verse_end' => 36],
                ],
            ],
            [
                'id' => 'triumphal-entry',
                'category' => 'gospels',
                'title' => 'Triumphal Entry into Jerusalem',
                'passages' => [
                    ['label' => 'Matthew 21:1–11', 'book' => 'Matt', 'chapter' => 21, 'verse_start' => 1, 'verse_end' => 11],
                    ['label' => 'Mark 11:1–10', 'book' => 'Mark', 'chapter' => 11, 'verse_start' => 1, 'verse_end' => 10],
                    ['label' => 'Luke 19:28–40', 'book' => 'Luke', 'chapter' => 19, 'verse_start' => 28, 'verse_end' => 40],
                    ['label' => 'John 12:12–19', 'book' => 'John', 'chapter' => 12, 'verse_start' => 12, 'verse_end' => 19],
                ],
            ],
            [
                'id' => 'last-supper',
                'category' => 'gospels',
                'title' => 'Institution of the Lord\'s Supper',
                'passages' => [
                    ['label' => 'Matthew 26:26–29', 'book' => 'Matt', 'chapter' => 26, 'verse_start' => 26, 'verse_end' => 29],
                    ['label' => 'Mark 14:22–25', 'book' => 'Mark', 'chapter' => 14, 'verse_start' => 22, 'verse_end' => 25],
                    ['label' => 'Luke 22:14–20', 'book' => 'Luke', 'chapter' => 22, 'verse_start' => 14, 'verse_end' => 20],
                    ['label' => '1 Corinthians 11:23–26', 'book' => '1Cor', 'chapter' => 11, 'verse_start' => 23, 'verse_end' => 26],
                ],
            ],
            [
                'id' => 'resurrection-morning',
                'category' => 'gospels',
                'title' => 'The Empty Tomb & Resurrection',
                'passages' => [
                    ['label' => 'Matthew 28:1–10', 'book' => 'Matt', 'chapter' => 28, 'verse_start' => 1, 'verse_end' => 10],
                    ['label' => 'Mark 16:1–8', 'book' => 'Mark', 'chapter' => 16, 'verse_start' => 1, 'verse_end' => 8],
                    ['label' => 'Luke 24:1–12', 'book' => 'Luke', 'chapter' => 24, 'verse_start' => 1, 'verse_end' => 12],
                    ['label' => 'John 20:1–10', 'book' => 'John', 'chapter' => 20, 'verse_start' => 1, 'verse_end' => 10],
                ],
            ],

            // ── OT Historical Parallels ─────────────────────────
            [
                'id' => 'ten-commandments',
                'category' => 'ot_history',
                'title' => 'The Ten Commandments',
                'passages' => [
                    ['label' => 'Exodus 20:1–17', 'book' => 'Exod', 'chapter' => 20, 'verse_start' => 1, 'verse_end' => 17],
                    ['label' => 'Deuteronomy 5:6–21', 'book' => 'Deut', 'chapter' => 5, 'verse_start' => 6, 'verse_end' => 21],
                ],
            ],
            [
                'id' => 'davidic-covenant',
                'category' => 'ot_history',
                'title' => 'The Davidic Covenant',
                'passages' => [
                    ['label' => '2 Samuel 7:8–16', 'book' => '2Sam', 'chapter' => 7, 'verse_start' => 8, 'verse_end' => 16],
                    ['label' => '1 Chronicles 17:7–14', 'book' => '1Chr', 'chapter' => 17, 'verse_start' => 7, 'verse_end' => 14],
                ],
            ],
            [
                'id' => 'solomon-wisdom',
                'category' => 'ot_history',
                'title' => 'Solomon Prays for Wisdom',
                'passages' => [
                    ['label' => '1 Kings 3:5–14', 'book' => '1Kgs', 'chapter' => 3, 'verse_start' => 5, 'verse_end' => 14],
                    ['label' => '2 Chronicles 1:7–12', 'book' => '2Chr', 'chapter' => 1, 'verse_start' => 7, 'verse_end' => 12],
                ],
            ],
            [
                'id' => 'sennacherib-jerusalem',
                'category' => 'ot_history',
                'title' => 'Deliverance of Jerusalem from Sennacherib',
                'passages' => [
                    ['label' => '2 Kings 19:32–37', 'book' => '2Kgs', 'chapter' => 19, 'verse_start' => 32, 'verse_end' => 37],
                    ['label' => 'Isaiah 37:33–38', 'book' => 'Isa', 'chapter' => 37, 'verse_start' => 33, 'verse_end' => 38],
                    ['label' => '2 Chronicles 32:20–22', 'book' => '2Chr', 'chapter' => 32, 'verse_start' => 20, 'verse_end' => 22],
                ],
            ],

            // ── OT Quotes in NT ─────────────────────────────────
            [
                'id' => 'new-covenant',
                'category' => 'ot_in_nt',
                'title' => 'The New Covenant Promise',
                'passages' => [
                    ['label' => 'Jeremiah 31:31–34', 'book' => 'Jer', 'chapter' => 31, 'verse_start' => 31, 'verse_end' => 34],
                    ['label' => 'Hebrews 8:8–12', 'book' => 'Heb', 'chapter' => 8, 'verse_start' => 8, 'verse_end' => 12],
                ],
            ],
            [
                'id' => 'spirit-poured-out',
                'category' => 'ot_in_nt',
                'title' => 'Outpouring of the Spirit',
                'passages' => [
                    ['label' => 'Joel 2:28–32', 'book' => 'Joel', 'chapter' => 2, 'verse_start' => 28, 'verse_end' => 32],
                    ['label' => 'Acts 2:17–21', 'book' => 'Acts', 'chapter' => 2, 'verse_start' => 17, 'verse_end' => 21],
                ],
            ],
            [
                'id' => 'suffering-servant',
                'category' => 'ot_in_nt',
                'title' => 'The Suffering Servant',
                'passages' => [
                    ['label' => 'Isaiah 53:4–7', 'book' => 'Isa', 'chapter' => 53, 'verse_start' => 4, 'verse_end' => 7],
                    ['label' => '1 Peter 2:22–25', 'book' => '1Pet', 'chapter' => 2, 'verse_start' => 22, 'verse_end' => 25],
                ],
            ],
            [
                'id' => 'righteous-by-faith',
                'category' => 'ot_in_nt',
                'title' => 'The Just Shall Live by Faith',
                'passages' => [
                    ['label' => 'Habakkuk 2:4', 'book' => 'Hab', 'chapter' => 2, 'verse_start' => 4, 'verse_end' => 4],
                    ['label' => 'Romans 1:17', 'book' => 'Rom', 'chapter' => 1, 'verse_start' => 17, 'verse_end' => 17],
                    ['label' => 'Galatians 3:11', 'book' => 'Gal', 'chapter' => 3, 'verse_start' => 11, 'verse_end' => 11],
                ],
            ],
        ];

        if ($category && $category !== 'all') {
            return array_values(array_filter($items, fn ($item) => $item['category'] === $category));
        }

        return $items;
    }

    public static function find(string $id): ?array
    {
        foreach (self::all() as $item) {
            if ($item['id'] === $id) {
                return $item;
            }
        }
        return null;
    }
}
