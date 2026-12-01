<?php

namespace App\Http\Controllers\Api\V1;

use App\Enums\ModuleType;
use App\Models\Module;
use App\Models\Verse;
use App\Services\Sword\SwordManager;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class DictionaryController extends BaseApiController
{
    public function __construct(
        protected SwordManager $swordManager,
    ) {}

    /**
     * List all dictionary/lexicon modules (optional ?non_strongs=1 filter for Ezra Dictionary Panel).
     *
     * GET /api/v1/dictionaries
     */
    public function index(Request $request): JsonResponse
    {
        $dictionaries = Module::where('type', ModuleType::Dictionary)
            ->select(['id', 'key', 'name', 'description', 'language', 'version', 'is_installed', 'features'])
            ->orderBy('name')
            ->get();

        if ($request->boolean('non_strongs')) {
            $dictionaries = $dictionaries->filter(function (Module $m) {
                $k = strtolower($m->key);
                $features = is_array($m->features) ? implode(' ', $m->features) : '';
                return !str_contains($k, 'strongs')
                    && !str_contains(strtolower($features), 'greekdef')
                    && !str_contains(strtolower($features), 'hebrewdef');
            })->values();
        }

        return $this->success($dictionaries);
    }

    /**
     * Show a single dictionary module.
     *
     * GET /api/v1/dictionaries/{module}
     */
    public function show(Module $module): JsonResponse
    {
        if ($module->type !== ModuleType::Dictionary) {
            return $this->error('Module is not a dictionary', 404);
        }

        return $this->success($module);
    }

    /**
     * Lookup a dictionary entry by key (SWORD binary primary, DB fallback)
     * with normalized cross-entry / sword:// links.
     *
     * GET /api/v1/dictionaries/{module}/entry/{key}
     */
    public function entry(Module $module, string $key): JsonResponse
    {
        if ($module->type !== ModuleType::Dictionary) {
            return $this->error('Module is not a dictionary', 404);
        }

        if ($this->swordManager->hasDataFiles($module)) {
            try {
                $res = $this->swordManager->readDictionaryEntry($module, $key);
                $html = (string) ($res['html'] ?? $res['raw'] ?? '');
                if (trim(strip_tags($html)) !== '') {
                    return $this->success([
                        'key' => $key,
                        'text' => $this->normalizeDictionaryLinks($html, $module->key),
                        'module' => [
                            'id' => $module->id,
                            'key' => $module->key,
                            'name' => $module->name,
                        ],
                    ]);
                }
            } catch (\Throwable) {
                // Fall back to DB
            }
        }

        $entry = Verse::where('module_id', $module->id)
            ->where('book_osis_id', $key)
            ->first();

        if (!$entry) {
            return $this->error('Entry not found', 404);
        }

        return $this->success([
            'key' => $key,
            'text' => $this->normalizeDictionaryLinks((string) ($entry->text_rendered ?? $entry->text_raw), $module->key),
            'module' => [
                'id' => $module->id,
                'key' => $module->key,
                'name' => $module->name,
            ],
        ]);
    }

    /**
     * Alphabetical letter index for Ezra collapsible Dictionary letter accordions.
     *
     * GET /api/v1/dictionaries/{module}/letters?q=...
     */
    public function letters(Module $module, Request $request): JsonResponse
    {
        if ($module->type !== ModuleType::Dictionary) {
            return $this->error('Module is not a dictionary', 404);
        }

        $q = trim((string) $request->query('q', ''));
        $keys = [];

        if ($this->swordManager->hasDataFiles($module)) {
            try {
                $keys = $this->swordManager->getDictionaryKeys($module);
            } catch (\Throwable) {
                $keys = [];
            }
        }

        if (empty($keys)) {
            $keys = Verse::where('module_id', $module->id)
                ->orderBy('book_osis_id')
                ->pluck('book_osis_id')
                ->toArray();
        }

        if ($q !== '') {
            $needle = mb_strtolower($q);
            $keys = array_values(array_filter($keys, fn ($k) => str_contains(mb_strtolower((string) $k), $needle)));
        }

        $grouped = [];
        foreach ($keys as $k) {
            $kStr = trim((string) $k);
            if ($kStr === '') {
                continue;
            }
            $first = mb_strtoupper(mb_substr($kStr, 0, 1));
            $letter = preg_match('/^\p{L}$/u', $first) ? $first : '#';
            $grouped[$letter][] = $kStr;
        }
        ksort($grouped);

        $letters = [];
        foreach ($grouped as $letter => $items) {
            $letters[] = [
                'letter' => $letter,
                'count' => count($items),
                'keys' => array_slice($items, 0, 250),
            ];
        }

        return $this->success([
            'module' => ['id' => $module->id, 'key' => $module->key, 'name' => $module->name],
            'total_keys' => count($keys),
            'letters' => $letters,
        ]);
    }

    /**
     * Browse all entries in a dictionary (SWORD binary or DB paginated).
     *
     * GET /api/v1/dictionaries/{module}/entries
     */
    public function entries(Module $module, Request $request): JsonResponse
    {
        if ($module->type !== ModuleType::Dictionary) {
            return $this->error('Module is not a dictionary', 404);
        }

        $validated = $request->validate([
            'q' => ['sometimes', 'string', 'max:100'],
            'letter' => ['sometimes', 'string', 'max:2'],
            'per_page' => ['sometimes', 'integer', 'min:1', 'max:200'],
        ]);

        if ($this->swordManager->hasDataFiles($module)) {
            try {
                $allKeys = $this->swordManager->getDictionaryKeys($module);
                if (!empty($allKeys)) {
                    $filtered = $allKeys;
                    if (!empty($validated['q'])) {
                        $needle = mb_strtolower($validated['q']);
                        $filtered = array_values(array_filter($filtered, fn ($k) => str_contains(mb_strtolower((string) $k), $needle)));
                    }
                    if (!empty($validated['letter'])) {
                        $l = mb_strtoupper($validated['letter']);
                        $filtered = array_values(array_filter($filtered, fn ($k) => mb_strtoupper(mb_substr(trim((string) $k), 0, 1)) === $l));
                    }
                    $perPage = (int) ($validated['per_page'] ?? 50);
                    $page = max(1, (int) $request->query('page', 1));
                    $slice = array_slice($filtered, ($page - 1) * $perPage, $perPage);

                    return $this->success([
                        'data' => array_map(fn ($k) => ['book_osis_id' => $k, 'key' => $k], $slice),
                        'meta' => [
                            'current_page' => $page,
                            'per_page' => $perPage,
                            'total' => count($filtered),
                            'last_page' => max(1, (int) ceil(count($filtered) / $perPage)),
                        ],
                    ]);
                }
            } catch (\Throwable) {
                // Fall back to DB
            }
        }

        $query = Verse::where('module_id', $module->id)
            ->orderBy('book_osis_id');

        if (isset($validated['q'])) {
            $likeOp = config('database.default') === 'pgsql' ? 'ILIKE' : 'LIKE';
            $query->where('book_osis_id', $likeOp, '%' . $validated['q'] . '%');
        }

        return $this->paginated(
            $query->select(['id', 'book_osis_id', 'text_raw']),
            $validated['per_page'] ?? 50,
        );
    }

    /**
     * Rewrite SWORD dictionary cross-references (<ref>, <term>, <sync>, <scripRef>) into sword:// links.
     */
    private function normalizeDictionaryLinks(string $html, string $moduleKey): string
    {
        $html = preg_replace_callback(
            '/<ref\s+[^>]*target="([^"]+)"[^>]*>(.*?)<\/ref>/is',
            function (array $m) use ($moduleKey) {
                $target = trim($m[1]);
                $href = str_contains($target, ':')
                    ? 'sword://' . str_replace(':', '/', $target)
                    : "sword://{$moduleKey}/{$target}";
                return '<a class="sword-link" href="' . e($href) . '">' . $m[2] . '</a>';
            },
            $html
        ) ?? $html;

        $html = preg_replace(
            '/<scripRef[^>]*passage="([^"]+)"[^>]*>(.*?)<\/scripRef>/is',
            '<a class="sword-scripref" href="sword:///$1">$2</a>',
            $html
        ) ?? $html;

        return $html;
    }
}
