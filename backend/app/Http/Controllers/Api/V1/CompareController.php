<?php

namespace App\Http\Controllers\Api\V1;

use App\Enums\ModuleType;
use App\Models\Module;
use App\Services\Sword\SwordManager;
use App\Support\AriHelper;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class CompareController extends BaseApiController
{
    public function __construct(
        protected SwordManager $swordManager,
    ) {}

    /**
     * GET /api/v1/compare/verse/{ari}?versions=KJV,ASV
     */
    public function verse(Request $request, int $ari): JsonResponse
    {
        $decoded = AriHelper::decode($ari);
        $modules = $this->resolveModules($request);

        $comparisons = [];
        foreach ($modules as $mod) {
            $text = null;
            if ($this->swordManager->hasDataFiles($mod)) {
                try {
                    $result = $this->swordManager->readVerse($mod, $decoded['osis'], $decoded['chapter'], max(1, $decoded['verse']));
                    $text = $result['plain'] ?? strip_tags($result['html'] ?? '');
                } catch (\Throwable) {
                    $text = null;
                }
            }
            $comparisons[] = [
                'module_key' => $mod->key,
                'module_name' => $mod->name,
                'language' => $mod->language,
                'text' => $text ?? '',
            ];
        }

        return $this->success([
            'ari' => $ari,
            'book_osis_id' => $decoded['osis'],
            'book_name' => $decoded['name'],
            'chapter' => $decoded['chapter'],
            'verse' => max(1, $decoded['verse']),
            'reference' => "{$decoded['name']} {$decoded['chapter']}:" . max(1, $decoded['verse']),
            'versions' => $comparisons,
        ]);
    }

    /**
     * GET /api/v1/compare/chapter/{bookId}/{chapter}?versions=KJV,ASV
     */
    public function chapter(Request $request, int $bookId, int $chapter): JsonResponse
    {
        $osis = AriHelper::osisForBookId($bookId);
        $bookName = AriHelper::nameForBookId($bookId);
        $modules = $this->resolveModules($request);

        $columns = [];
        $maxVerse = 0;

        foreach ($modules as $mod) {
            $verses = [];
            if ($this->swordManager->hasDataFiles($mod)) {
                try {
                    $chapterData = $this->swordManager->readChapter($mod, $osis, $chapter);
                    foreach ($chapterData as $num => $entry) {
                        $verses[(int) $num] = $entry['plain'] ?? strip_tags($entry['html'] ?? '');
                        $maxVerse = max($maxVerse, (int) $num);
                    }
                } catch (\Throwable) {
                    $verses = [];
                }
            }

            $columns[] = [
                'module_key' => $mod->key,
                'module_name' => $mod->name,
                'language' => $mod->language,
                'verses' => $verses,
            ];
        }

        return $this->success([
            'book_id' => $bookId,
            'book_osis_id' => $osis,
            'book_name' => $bookName,
            'chapter' => $chapter,
            'verse_count' => $maxVerse,
            'versions' => $columns,
        ]);
    }

    private function resolveModules(Request $request)
    {
        $query = Module::where('type', ModuleType::Bible)
            ->where('is_installed', true);

        $versionsParam = $request->query('versions') ?? $request->query('modules');
        if (is_string($versionsParam) && trim($versionsParam) !== '') {
            $keys = array_filter(array_map('trim', explode(',', $versionsParam)));
            if (!empty($keys)) {
                $query->whereIn('key', $keys);
            }
        } elseif (is_array($versionsParam) && !empty($versionsParam)) {
            $query->whereIn('key', $versionsParam);
        }

        return $query->orderBy('sort_order')->orderBy('key')->limit(6)->get();
    }
}
