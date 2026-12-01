<?php

namespace App\Http\Controllers\Api\V1;

use App\Enums\ModuleType;
use App\Models\Module;
use App\Models\Note;
use App\Models\Tag;
use App\Models\TagGroup;
use App\Models\TagNote;
use App\Models\Verse;
use App\Models\VerseTag;
use App\Services\Sword\SwordManager;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class VerseTagController extends BaseApiController
{
    public function __construct(
        protected SwordManager $swordManager,
    ) {}

    /**
     * Batch assign a tag directly to one or more verses (updates tag.last_used_at).
     * POST /api/v1/verse-tags/batch
     */
    public function batchAssign(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'tag_id' => ['required', 'uuid'],
            'verses' => ['required', 'array', 'min:1'],
            'verses.*.book_osis_id' => ['required', 'string', 'max:20'],
            'verses.*.chapter_number' => ['required', 'integer', 'min:1'],
            'verses.*.verse_number' => ['required', 'integer', 'min:1'],
        ]);

        $userId = $request->user()->id;
        $tag = Tag::where('id', $validated['tag_id'])->where('user_id', $userId)->firstOrFail();

        $assigned = [];
        foreach ($validated['verses'] as $v) {
            $vt = VerseTag::updateOrCreate(
                [
                    'user_id' => $userId,
                    'tag_id' => $tag->id,
                    'book_osis_id' => $v['book_osis_id'],
                    'chapter_number' => (int) $v['chapter_number'],
                    'verse_number' => (int) $v['verse_number'],
                ],
                ['is_deleted' => false]
            );
            $assigned[] = $vt->id;
        }

        $tag->update(['last_used_at' => now()]);

        return $this->success([
            'tag_id' => $tag->id,
            'assigned_count' => count($assigned),
            'global_count' => VerseTag::where('user_id', $userId)->where('tag_id', $tag->id)->where('is_deleted', false)->count(),
        ], 'Verse tags assigned', 201);
    }

    /**
     * Batch remove a tag directly from one or more verses.
     * DELETE /api/v1/verse-tags/batch
     */
    public function batchRemove(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'tag_id' => ['required', 'uuid'],
            'verses' => ['required', 'array', 'min:1'],
            'verses.*.book_osis_id' => ['required', 'string', 'max:20'],
            'verses.*.chapter_number' => ['required', 'integer', 'min:1'],
            'verses.*.verse_number' => ['required', 'integer', 'min:1'],
        ]);

        $userId = $request->user()->id;
        $removed = 0;

        foreach ($validated['verses'] as $v) {
            $removed += VerseTag::where('user_id', $userId)
                ->where('tag_id', $validated['tag_id'])
                ->where('book_osis_id', $v['book_osis_id'])
                ->where('chapter_number', (int) $v['chapter_number'])
                ->where('verse_number', (int) $v['verse_number'])
                ->update(['is_deleted' => true]);
        }

        return $this->success([
            'tag_id' => $validated['tag_id'],
            'removed_count' => $removed,
        ]);
    }

    /**
     * Get all verse tags for a Bible book, grouped by chapter:verse + chapter-has-tags list.
     * GET /api/v1/verse-tags/book/{book}?tag_group_id=...
     */
    public function forBook(Request $request, string $book): JsonResponse
    {
        $userId = $request->user()->id;
        $tagGroupId = $request->query('tag_group_id');

        $query = VerseTag::where('user_id', $userId)
            ->where('is_deleted', false)
            ->where('book_osis_id', $book)
            ->with('tag:id,name,color,custom_icon,favourite');

        if (is_string($tagGroupId) && $tagGroupId !== '' && $tagGroupId !== '-1') {
            $memberTagIds = TagGroup::where('id', $tagGroupId)
                ->where('user_id', $userId)
                ->first()
                ?->tags()
                ->pluck('tags.id')
                ->toArray() ?? [];
            $query->whereIn('tag_id', $memberTagIds);
        }

        $rows = $query->orderBy('chapter_number')->orderBy('verse_number')->get();

        $byVerse = [];
        $taggedChapters = [];

        foreach ($rows as $row) {
            if (!$row->tag) {
                continue;
            }
            $key = "{$row->chapter_number}:{$row->verse_number}";
            $taggedChapters[$row->chapter_number] = true;
            $byVerse[$key][] = [
                'id' => $row->tag->id,
                'name' => $row->tag->name,
                'color' => $row->tag->color,
                'custom_icon' => $row->tag->custom_icon,
            ];
        }

        $chapters = array_map('intval', array_keys($taggedChapters));
        sort($chapters);

        return $this->success([
            'book_osis_id' => $book,
            'tagged_chapters' => $chapters,
            'by_verse' => $byVerse,
        ]);
    }

    /**
     * Ezra Book Tag Statistics Panel:
     * Per-book tag counts, %, high-frequency clustering (top 4 distinct percentage clusters >= 2%),
     * and tagged chapters list.
     * GET /api/v1/tags/book-statistics/{book}?tag_group_id=...
     */
    public function bookStatistics(Request $request, string $book): JsonResponse
    {
        $userId = $request->user()->id;
        $tagGroupId = $request->query('tag_group_id');

        $query = VerseTag::where('user_id', $userId)
            ->where('is_deleted', false)
            ->where('book_osis_id', $book)
            ->with('tag:id,name,color');

        if (is_string($tagGroupId) && $tagGroupId !== '' && $tagGroupId !== '-1') {
            $memberTagIds = TagGroup::where('id', $tagGroupId)
                ->where('user_id', $userId)
                ->first()
                ?->tags()
                ->pluck('tags.id')
                ->toArray() ?? [];
            $query->whereIn('tag_id', $memberTagIds);
        }

        $rows = $query->get();
        $overallCount = $rows->count();

        $byTag = [];
        $taggedChapters = [];
        foreach ($rows as $row) {
            if (!$row->tag) {
                continue;
            }
            $taggedChapters[$row->chapter_number] = true;
            $tid = $row->tag->id;
            if (!isset($byTag[$tid])) {
                $byTag[$tid] = [
                    'tag_id' => $tid,
                    'name' => $row->tag->name,
                    'color' => $row->tag->color,
                    'count' => 0,
                ];
            }
            $byTag[$tid]['count']++;
        }

        usort($byTag, fn ($a, $b) => $b['count'] <=> $a['count']);

        // Compute percentage & Ezra high-frequency clusters (top 4 distinct pct >= 2%, or >= 1% if max <= 2%)
        $distinctPcts = [];
        foreach ($byTag as &$entry) {
            $pct = $overallCount > 0 ? (int) round(($entry['count'] / $overallCount) * 100) : 0;
            $entry['percentage'] = $pct;
            $distinctPcts[$pct] = true;
        }
        unset($entry);

        $sortedPcts = array_keys($distinctPcts);
        rsort($sortedPcts);
        $maxPct = $sortedPcts[0] ?? 0;
        $minThreshold = $maxPct <= 2 ? 1 : 2;
        $frequentClusters = array_slice(
            array_values(array_filter($sortedPcts, fn ($p) => $p >= $minThreshold)),
            0,
            4
        );

        $mostFrequent = [];
        $lessFrequent = [];
        $highFrequencyTagIds = [];

        foreach ($byTag as $entry) {
            $isHigh = in_array($entry['percentage'], $frequentClusters, true);
            $entry['is_high_frequency'] = $isHigh;
            if ($isHigh) {
                $mostFrequent[] = $entry;
                $highFrequencyTagIds[] = $entry['tag_id'];
            } else {
                $lessFrequent[] = $entry;
            }
        }

        $chapters = array_map('intval', array_keys($taggedChapters));
        sort($chapters);

        return $this->success([
            'book_osis_id' => $book,
            'book_name' => config("bible.osis_to_name.{$book}", $book),
            'overall_tag_count' => $overallCount,
            'tagged_chapters' => $chapters,
            'high_frequency_tag_ids' => $highFrequencyTagIds,
            'most_frequent' => $mostFrequent,
            'less_frequent' => $lessFrequent,
        ]);
    }

    /**
     * Ezra 2D Tag x Bible Book Distribution Matrix (5-step heatmap scale 0..4).
     * GET /api/v1/tags/distribution-matrix?tag_ids=uuid1,uuid2
     */
    public function distributionMatrix(Request $request): JsonResponse
    {
        $userId = $request->user()->id;
        $tagIdsParam = $request->query('tag_ids');

        $query = VerseTag::where('user_id', $userId)
            ->where('is_deleted', false)
            ->with('tag:id,name,color');

        if (is_string($tagIdsParam) && trim($tagIdsParam) !== '') {
            $ids = array_filter(array_map('trim', explode(',', $tagIdsParam)));
            if (!empty($ids)) {
                $query->whereIn('tag_id', $ids);
            }
        }

        $rows = $query->get();
        $canonicalOrder = array_keys(config('bible.osis_to_name', []));
        $bookNames = config('bible.osis_to_name', []);

        $booksPresent = [];
        $tagsPresent = [];
        $counts = [];
        $maxValue = 0;

        foreach ($rows as $row) {
            if (!$row->tag) {
                continue;
            }
            $tid = $row->tag->id;
            $book = $row->book_osis_id;
            $booksPresent[$book] = true;
            $tagsPresent[$tid] = [
                'id' => $tid,
                'name' => $row->tag->name,
                'color' => $row->tag->color,
            ];
            $counts[$tid][$book] = ($counts[$tid][$book] ?? 0) + 1;
            $maxValue = max($maxValue, $counts[$tid][$book]);
        }

        $orderedBooks = array_values(array_filter($canonicalOrder, fn ($b) => isset($booksPresent[$b])));
        foreach (array_keys($booksPresent) as $b) {
            if (!in_array($b, $orderedBooks, true)) {
                $orderedBooks[] = $b;
            }
        }

        $matrixRows = [];
        foreach ($tagsPresent as $tid => $tagMeta) {
            $cells = [];
            $rowTotal = 0;
            foreach ($orderedBooks as $book) {
                $val = $counts[$tid][$book] ?? 0;
                $rowTotal += $val;
                $level = 0;
                if ($val > 0 && $maxValue > 0) {
                    $ratio = $val / $maxValue;
                    $level = $ratio <= 0.2 ? 1 : ($ratio <= 0.4 ? 2 : ($ratio <= 0.6 ? 3 : ($ratio <= 0.8 ? 4 : 5)));
                }
                $cells[] = [
                    'book_osis_id' => $book,
                    'count' => $val,
                    'intensity' => $level,
                ];
            }
            $matrixRows[] = [
                'tag' => $tagMeta,
                'total' => $rowTotal,
                'cells' => $cells,
            ];
        }

        return $this->success([
            'books' => array_map(fn ($b) => ['osis_id' => $b, 'name' => $bookNames[$b] ?? $b], $orderedBooks),
            'max_value' => $maxValue,
            'rows' => $matrixRows,
        ]);
    }

    /**
     * Multi-Tag Verse List (OR union or AND intersection) with resolved SWORD verse text,
     * canonical book grouping, book_stats histogram, Tag Intro/Conclusion note & linked NoteFile.
     * GET /api/v1/verse-lists/tags?tag_ids=uuid1,uuid2&mode=or&module=KJV&book_osis_id=
     */
    public function multiTagVerseList(Request $request): JsonResponse
    {
        $userId = $request->user()->id;
        $tagIdsRaw = (string) $request->query('tag_ids', '');
        $tagIds = array_values(array_filter(array_map('trim', explode(',', $tagIdsRaw))));
        if (empty($tagIds)) {
            return $this->error('tag_ids is required', 422);
        }

        $mode = strtolower((string) $request->query('mode', 'or'));
        $bookFilter = $request->query('book_osis_id');
        $moduleKey = (string) $request->query('module', 'KJV');

        $query = VerseTag::where('user_id', $userId)
            ->where('is_deleted', false)
            ->whereIn('tag_id', $tagIds)
            ->with('tag:id,name,color,note_file_id');

        if (is_string($bookFilter) && $bookFilter !== '') {
            $query->where('book_osis_id', $bookFilter);
        }

        $rows = $query->get();

        // Deduplicate by verse ref and collect tags per verse
        $byRef = [];
        foreach ($rows as $row) {
            $refKey = "{$row->book_osis_id}.{$row->chapter_number}.{$row->verse_number}";
            if (!isset($byRef[$refKey])) {
                $byRef[$refKey] = [
                    'book_osis_id' => $row->book_osis_id,
                    'chapter_number' => $row->chapter_number,
                    'verse_number' => $row->verse_number,
                    'tag_ids' => [],
                    'tags' => [],
                ];
            }
            if (!in_array($row->tag_id, $byRef[$refKey]['tag_ids'], true)) {
                $byRef[$refKey]['tag_ids'][] = $row->tag_id;
                if ($row->tag) {
                    $byRef[$refKey]['tags'][] = [
                        'id' => $row->tag->id,
                        'name' => $row->tag->name,
                        'color' => $row->tag->color,
                    ];
                }
            }
        }

        if ($mode === 'and' && count($tagIds) > 1) {
            $byRef = array_filter($byRef, fn ($item) => count($item['tag_ids']) >= count($tagIds));
        }

        // Canonical sort
        $canonicalOrder = array_flip(array_keys(config('bible.osis_to_name', [])));
        usort($byRef, function ($a, $b) use ($canonicalOrder) {
            $ba = $canonicalOrder[$a['book_osis_id']] ?? 999;
            $bb = $canonicalOrder[$b['book_osis_id']] ?? 999;
            return $ba <=> $bb ?: ($a['chapter_number'] <=> $b['chapter_number'] ?: $a['verse_number'] <=> $b['verse_number']);
        });

        $module = Module::where('key', $moduleKey)->where('is_installed', true)->first()
            ?? Module::where('type', ModuleType::Bible)->where('is_installed', true)->first();

        $bookNames = config('bible.osis_to_name', []);
        $bookStats = [];
        $versesOut = [];

        // If single tag, check for tag_note & linked note_file_id
        $tagNote = null;
        $linkedNoteFileId = null;
        if (count($tagIds) === 1) {
            $singleTag = Tag::where('id', $tagIds[0])->where('user_id', $userId)->first();
            $linkedNoteFileId = $singleTag?->note_file_id;
            $tn = TagNote::where('user_id', $userId)->where('tag_id', $tagIds[0])->where('is_deleted', false)->first();
            if ($tn) {
                $tagNote = [
                    'introduction' => $tn->introduction,
                    'conclusion' => $tn->conclusion,
                    'introduction_updated_at' => $tn->introduction_updated_at?->toIso8601String(),
                    'conclusion_updated_at' => $tn->conclusion_updated_at?->toIso8601String(),
                ];
            }
        }

        // Load user notes for matching verses (scoped to linked note file if any)
        $notesQuery = Note::where('user_id', $userId)->where('is_deleted', false);
        if ($linkedNoteFileId) {
            $notesQuery->where('note_file_id', $linkedNoteFileId);
        } else {
            $notesQuery->whereNull('note_file_id');
        }
        $notesByRef = [];
        foreach ($notesQuery->get() as $n) {
            $notesByRef["{$n->book_osis_id}.{$n->chapter_number}.{$n->verse_start}"] = $n->content;
        }

        foreach ($byRef as $item) {
            $book = $item['book_osis_id'];
            $ch = $item['chapter_number'];
            $v = $item['verse_number'];
            $bookStats[$book] = ($bookStats[$book] ?? 0) + 1;

            $text = $this->resolveVerseText($module, $book, $ch, $v);
            $versesOut[] = [
                'book_osis_id' => $book,
                'book_name' => $bookNames[$book] ?? $book,
                'chapter_number' => $ch,
                'verse_number' => $v,
                'reference' => ($bookNames[$book] ?? $book) . " {$ch}:{$v}",
                'text' => $text,
                'tags' => $item['tags'],
                'note' => $notesByRef["{$book}.{$ch}.{$v}"] ?? null,
            ];
        }

        return $this->success([
            'tag_ids' => $tagIds,
            'mode' => $mode,
            'module_key' => $module?->key ?? $moduleKey,
            'total' => count($versesOut),
            'book_stats' => $bookStats,
            'tag_note' => $tagNote,
            'linked_note_file_id' => $linkedNoteFileId,
            'verses' => $versesOut,
        ]);
    }

    /**
     * Resolve a list of OSIS/human scripture references into full SWORD verse texts (for VerseListPopup).
     * GET /api/v1/verse-lists/xrefs?refs=Gen.1.1,John.3.16&module=KJV
     */
    public function xrefVerseList(Request $request): JsonResponse
    {
        $refsRaw = (string) $request->query('refs', '');
        $refs = array_values(array_filter(array_map('trim', explode(',', $refsRaw))));
        $moduleKey = (string) $request->query('module', 'KJV');

        $module = Module::where('key', $moduleKey)->where('is_installed', true)->first()
            ?? Module::where('type', ModuleType::Bible)->where('is_installed', true)->first();

        $bookNames = config('bible.osis_to_name', []);
        $versesOut = [];
        $bookStats = [];

        foreach ($refs as $ref) {
            if (preg_match('/^([1-3]?[A-Za-z]+)[\.\s]+(\d+)[\.:](\d+)(?:-(\d+))?$/', $ref, $m)) {
                $book = $m[1];
                $ch = (int) $m[2];
                $vStart = (int) $m[3];
                $vEnd = isset($m[4]) ? (int) $m[4] : $vStart;
                for ($v = $vStart; $v <= min($vEnd, $vStart + 25); $v++) {
                    $bookStats[$book] = ($bookStats[$book] ?? 0) + 1;
                    $versesOut[] = [
                        'book_osis_id' => $book,
                        'book_name' => $bookNames[$book] ?? $book,
                        'chapter_number' => $ch,
                        'verse_number' => $v,
                        'reference' => ($bookNames[$book] ?? $book) . " {$ch}:{$v}",
                        'text' => $this->resolveVerseText($module, $book, $ch, $v),
                    ];
                }
            }
        }

        return $this->success([
            'module_key' => $module?->key ?? $moduleKey,
            'total' => count($versesOut),
            'book_stats' => $bookStats,
            'verses' => $versesOut,
        ]);
    }

    /**
     * Get or update a Tag's Introduction & Conclusion Markdown notes (auto-deletes if both blank).
     * GET/PUT /api/v1/tags/{tag}/note
     */
    public function showTagNote(Request $request, Tag $tag): JsonResponse
    {
        if ($tag->user_id !== $request->user()->id) {
            return $this->error('Forbidden', 403);
        }

        $tn = TagNote::where('user_id', $request->user()->id)
            ->where('tag_id', $tag->id)
            ->where('is_deleted', false)
            ->first();

        return $this->success([
            'tag_id' => $tag->id,
            'introduction' => $tn?->introduction ?? '',
            'conclusion' => $tn?->conclusion ?? '',
            'introduction_updated_at' => $tn?->introduction_updated_at?->toIso8601String(),
            'conclusion_updated_at' => $tn?->conclusion_updated_at?->toIso8601String(),
        ]);
    }

    public function upsertTagNote(Request $request, Tag $tag): JsonResponse
    {
        if ($tag->user_id !== $request->user()->id) {
            return $this->error('Forbidden', 403);
        }

        $validated = $request->validate([
            'introduction' => ['sometimes', 'nullable', 'string', 'max:50000'],
            'conclusion' => ['sometimes', 'nullable', 'string', 'max:50000'],
        ]);

        $userId = $request->user()->id;
        $tn = TagNote::firstOrNew(['user_id' => $userId, 'tag_id' => $tag->id]);

        if (array_key_exists('introduction', $validated)) {
            $tn->introduction = trim((string) ($validated['introduction'] ?? '')) ?: null;
            $tn->introduction_updated_at = now();
        }
        if (array_key_exists('conclusion', $validated)) {
            $tn->conclusion = trim((string) ($validated['conclusion'] ?? '')) ?: null;
            $tn->conclusion_updated_at = now();
        }

        // Ezra auto-delete behavior when both intro & conclusion are empty
        if (empty($tn->introduction) && empty($tn->conclusion)) {
            if ($tn->exists) {
                $tn->update(['is_deleted' => true, 'introduction' => null, 'conclusion' => null]);
            }
            return $this->success(['tag_id' => $tag->id, 'introduction' => '', 'conclusion' => '', 'deleted' => true]);
        }

        $tn->is_deleted = false;
        $tn->save();

        return $this->success([
            'tag_id' => $tag->id,
            'introduction' => $tn->introduction ?? '',
            'conclusion' => $tn->conclusion ?? '',
            'introduction_updated_at' => $tn->introduction_updated_at?->toIso8601String(),
            'conclusion_updated_at' => $tn->conclusion_updated_at?->toIso8601String(),
        ]);
    }

    private function resolveVerseText(?Module $module, string $book, int $chapter, int $verse): string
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

        $dbVerse = Verse::when($module, fn ($q) => $q->where('module_id', $module->id))
            ->where('book_osis_id', $book)
            ->where('chapter_number', $chapter)
            ->where('verse_number', $verse)
            ->value('text_raw');

        return trim(strip_tags((string) ($dbVerse ?? '')));
    }
}
