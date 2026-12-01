<?php

namespace App\Http\Controllers\Api\V1;

use App\Enums\ModuleType;
use App\Models\Module;
use App\Services\Sword\SwordManager;
use App\Support\AriHelper;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class FootnoteController extends BaseApiController
{
    public function __construct(
        protected SwordManager $swordManager,
    ) {}

    /**
     * GET /api/v1/footnotes?module=KJV&book=Gen&chapter=1&verse=1  OR  ?ari=...
     */
    public function forVerse(Request $request): JsonResponse
    {
        if ($request->filled('ari')) {
            $decoded = AriHelper::decode((int) $request->query('ari'));
            $book = $decoded['osis'];
            $chapter = $decoded['chapter'];
            $verse = max(1, $decoded['verse']);
        } else {
            $book = (string) $request->query('book', 'Gen');
            $chapter = (int) $request->query('chapter', 1);
            $verse = (int) $request->query('verse', 1);
        }

        $module = $this->resolveModule($request->query('module') ?? $request->query('version'));
        $footnotes = [];

        if ($module && $this->swordManager->hasDataFiles($module)) {
            try {
                $verseData = $this->swordManager->readVerse($module, $book, $chapter, $verse);
                $footnotes = $verseData['footnotes'] ?? [];
            } catch (\Throwable) {
                $footnotes = [];
            }
        }

        return $this->success($footnotes);
    }

    /**
     * GET /api/v1/footnotes/chapter?module=KJV&book=Gen&chapter=1
     */
    public function forChapter(Request $request): JsonResponse
    {
        $book = (string) $request->query('book', 'Gen');
        $chapter = (int) $request->query('chapter', 1);
        $module = $this->resolveModule($request->query('module') ?? $request->query('version'));

        $byVerse = [];
        if ($module && $this->swordManager->hasDataFiles($module)) {
            try {
                $chapterData = $this->swordManager->readChapter($module, $book, $chapter);
                foreach ($chapterData as $vNum => $entry) {
                    if (!empty($entry['footnotes'])) {
                        $byVerse[(int) $vNum] = $entry['footnotes'];
                    }
                }
            } catch (\Throwable) {
                $byVerse = [];
            }
        }

        return $this->success($byVerse);
    }

    private function resolveModule(?string $key): ?Module
    {
        if ($key) {
            $found = Module::where('key', $key)->where('is_installed', true)->first();
            if ($found) {
                return $found;
            }
        }
        return Module::where('type', ModuleType::Bible)->where('is_installed', true)->first();
    }
}
