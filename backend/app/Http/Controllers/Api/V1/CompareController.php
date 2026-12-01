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
     * GET /api/v1/compare/verse/{ari}?versions=KJV,ASV&verse_end=18
     * Supports single verse or multi-verse range across all installed (or requested) Bibles with RTL metadata.
     */
    public function verse(Request $request, int $ari): JsonResponse
    {
        $decoded = AriHelper::decode($ari);
        $verseStart = max(1, $decoded['verse']);
        $verseEnd = max($verseStart, (int) $request->query('verse_end', $verseStart));
        $modules = $this->resolveModules($request);

        $rtlLanguages = ['ar', 'he', 'hbo', 'fa', 'ur', 'syr', 'yi'];
        $comparisons = [];
        foreach ($modules as $mod) {
            $parts = [];
            if ($this->swordManager->hasDataFiles($mod)) {
                for ($v = $verseStart; $v <= $verseEnd; $v++) {
                    try {
                        $result = $this->swordManager->readVerse($mod, $decoded['osis'], $decoded['chapter'], $v);
                        $t = trim((string) ($result['plain'] ?? strip_tags($result['html'] ?? '')));
                        if ($t !== '') {
                            $parts[] = $verseEnd > $verseStart ? "{$v} {$t}" : $t;
                        }
                    } catch (\Throwable) {
                        // skip missing verse
                    }
                }
            }
            $lang = strtolower((string) ($mod->language ?? 'en'));
            $comparisons[] = [
                'module_key' => $mod->key,
                'module_name' => $mod->name,
                'language' => $mod->language,
                'direction' => in_array(explode('-', $lang)[0], $rtlLanguages, true) ? 'rtl' : 'ltr',
                'text' => implode(' ', $parts),
            ];
        }

        $refSuffix = $verseEnd > $verseStart ? "{$verseStart}-{$verseEnd}" : (string) $verseStart;

        return $this->success([
            'ari' => $ari,
            'book_osis_id' => $decoded['osis'],
            'book_name' => $decoded['name'],
            'chapter' => $decoded['chapter'],
            'verse' => $verseStart,
            'verse_end' => $verseEnd,
            'reference' => "{$decoded['name']} {$decoded['chapter']}:{$refSuffix}",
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

        return $query->orderBy('sort_order')->orderBy('key')->get();
    }
}
