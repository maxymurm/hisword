<?php

namespace App\Http\Controllers\Api\V1;

use App\Enums\ModuleType;
use App\Models\Module;
use App\Models\Verse;
use App\Services\Sword\SwordManager;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class CommentaryController extends BaseApiController
{
    public function __construct(
        protected SwordManager $swordManager,
    ) {}

    /**
     * List all commentary modules.
     *
     * GET /api/v1/commentaries
     */
    public function index(): JsonResponse
    {
        $commentaries = Module::where('type', ModuleType::Commentary)
            ->select(['id', 'key', 'name', 'description', 'language', 'version', 'is_installed'])
            ->orderBy('name')
            ->get();

        return $this->success($commentaries);
    }

    /**
     * Show a single commentary module.
     *
     * GET /api/v1/commentaries/{module}
     */
    public function show(Module $module): JsonResponse
    {
        if ($module->type !== ModuleType::Commentary) {
            return $this->error('Module is not a commentary', 404);
        }

        return $this->success($module);
    }

    /**
     * Get commentary entry for a specific verse or passage (SWORD binary primary, DB fallback).
     *
     * GET /api/v1/commentaries/{module}/entry?book={osis}&chapter={n}&verse={n}
     */
    public function entry(Module $module, Request $request): JsonResponse
    {
        if ($module->type !== ModuleType::Commentary) {
            return $this->error('Module is not a commentary', 404);
        }

        $validated = $request->validate([
            'book' => ['required', 'string', 'max:20'],
            'chapter' => ['required', 'integer', 'min:1'],
            'verse' => ['sometimes', 'integer', 'min:1'],
        ]);

        $entries = $this->readCommentaryEntries(
            $module,
            $validated['book'],
            (int) $validated['chapter'],
            isset($validated['verse']) ? (int) $validated['verse'] : null
        );

        return $this->success([
            'module' => [
                'id' => $module->id,
                'key' => $module->key,
                'name' => $module->name,
            ],
            'entries' => $entries,
        ]);
    }

    /**
     * Ezra-style stacked multi-commentary batch lookup for a verse (or range) + active Bible footnotes.
     *
     * GET /api/v1/commentaries/verse?book=John&chapter=3&verse=16&bible_module=KJV&modules[]=MHCC
     */
    public function verseBatch(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'book' => ['required', 'string', 'max:20'],
            'chapter' => ['required', 'integer', 'min:1'],
            'verse' => ['required', 'integer', 'min:1'],
            'verse_end' => ['sometimes', 'integer', 'min:1'],
            'bible_module' => ['sometimes', 'nullable', 'string', 'max:50'],
            'modules' => ['sometimes', 'array'],
            'modules.*' => ['string', 'max:50'],
        ]);

        $query = Module::where('type', ModuleType::Commentary)
            ->where('is_installed', true)
            ->orderBy('name');

        if (!empty($validated['modules'])) {
            $query->whereIn('key', $validated['modules']);
        }

        $commentaries = [];
        $verseStart = (int) $validated['verse'];
        $verseEnd = max($verseStart, (int) ($validated['verse_end'] ?? $verseStart));

        foreach ($query->get() as $mod) {
            $modEntries = [];
            for ($v = $verseStart; $v <= $verseEnd; $v++) {
                foreach ($this->readCommentaryEntries($mod, $validated['book'], (int) $validated['chapter'], $v) as $e) {
                    $modEntries[] = $e;
                }
            }
            $commentaries[] = [
                'module' => [
                    'id' => $mod->id,
                    'key' => $mod->key,
                    'name' => $mod->name,
                    'description' => $mod->description,
                    'language' => $mod->language,
                ],
                'entries' => $modEntries,
                'has_content' => count($modEntries) > 0,
            ];
        }

        // Auto-appended verse footnotes from active Bible translation
        $footnotes = [];
        $bibleKey = $validated['bible_module'] ?? null;
        $bibleMod = $bibleKey
            ? Module::where('key', $bibleKey)->where('is_installed', true)->first()
            : Module::where('type', ModuleType::Bible)->where('is_installed', true)->first();

        if ($bibleMod && $this->swordManager->hasDataFiles($bibleMod)) {
            try {
                $chapterData = $this->swordManager->readChapter($bibleMod, $validated['book'], (int) $validated['chapter']);
                for ($v = $verseStart; $v <= $verseEnd; $v++) {
                    $vData = $chapterData[$v] ?? null;
                    if (is_array($vData) && !empty($vData['footnotes'])) {
                        foreach ($vData['footnotes'] as $fn) {
                            $footnotes[] = [
                                'verse' => $v,
                                'text' => is_array($fn) ? ($fn['text'] ?? $fn['body'] ?? '') : (string) $fn,
                            ];
                        }
                    }
                }
            } catch (\Throwable) {
                // ignore
            }
        }

        return $this->success([
            'reference' => sprintf(
                '%s %d:%d%s',
                config('bible.osis_to_name.' . $validated['book'], $validated['book']),
                $validated['chapter'],
                $verseStart,
                $verseEnd > $verseStart ? "-{$verseEnd}" : ''
            ),
            'commentaries' => $commentaries,
            'footnotes' => $footnotes,
        ]);
    }

    private function readCommentaryEntries(Module $module, string $book, int $chapter, ?int $verse): array
    {
        $bookName = config('bible.osis_to_name.' . $book, $book);

        if ($this->swordManager->hasDataFiles($module)) {
            try {
                $swordEntries = [];
                if ($verse !== null) {
                    $res = $this->swordManager->readVerse($module, $book, $chapter, $verse);
                    $html = is_array($res) ? ($res['html'] ?? $res['text'] ?? $res['raw'] ?? '') : (string) $res;
                    if (trim(strip_tags($html)) !== '') {
                        $swordEntries[] = [
                            'id' => "{$module->key}:{$book}.{$chapter}.{$verse}",
                            'book_osis_id' => $book,
                            'chapter' => $chapter,
                            'verse' => $verse,
                            'text' => $html,
                            'reference' => "{$bookName} {$chapter}:{$verse}",
                        ];
                    }
                } else {
                    $chapterData = $this->swordManager->readChapter($module, $book, $chapter);
                    foreach ($chapterData as $vNum => $vData) {
                        $html = is_array($vData) ? ($vData['html'] ?? $vData['text'] ?? $vData['raw'] ?? '') : (string) $vData;
                        if (trim(strip_tags($html)) === '') {
                            continue;
                        }
                        $swordEntries[] = [
                            'id' => "{$module->key}:{$book}.{$chapter}.{$vNum}",
                            'book_osis_id' => $book,
                            'chapter' => $chapter,
                            'verse' => (int) $vNum,
                            'text' => $html,
                            'reference' => "{$bookName} {$chapter}:{$vNum}",
                        ];
                    }
                }
                if (!empty($swordEntries)) {
                    return $swordEntries;
                }
            } catch (\Throwable) {
                // Fall back to DB verses table
            }
        }

        $query = Verse::where('module_id', $module->id)
            ->where('book_osis_id', $book)
            ->where('chapter_number', $chapter);

        if ($verse !== null) {
            $query->where('verse_number', $verse);
        }

        return $query
            ->select(['id', 'book_osis_id', 'chapter_number', 'verse_number', 'text_raw', 'text_rendered'])
            ->orderBy('verse_number')
            ->get()
            ->map(fn ($entry) => [
                'id' => $entry->id,
                'book_osis_id' => $entry->book_osis_id,
                'chapter' => $entry->chapter_number,
                'verse' => $entry->verse_number,
                'text' => $entry->text_rendered ?? $entry->text_raw,
                'reference' => sprintf('%s %d:%d', $bookName, $entry->chapter_number, $entry->verse_number),
            ])
            ->values()
            ->toArray();
    }
}
