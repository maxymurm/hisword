<?php

namespace App\Http\Controllers\Api\V1;

use App\Models\Module;
use App\Services\BibleReaderFactory;
use App\Services\ParallelPassageRegistry;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class ParallelPassageController extends BaseApiController
{
    public function __construct(protected BibleReaderFactory $readerFactory) {}

    public function index(Request $request): JsonResponse
    {
        $category = $request->query('category');
        $items = ParallelPassageRegistry::all($category);

        return $this->success($items);
    }

    public function show(Request $request, string $id): JsonResponse
    {
        $item = ParallelPassageRegistry::find($id);
        if (! $item) {
            return $this->error('Parallel passage set not found', 404);
        }

        $moduleKey = (string) $request->query('module', 'KJV');
        $module = Module::where('key', $moduleKey)->where('type', 'bible')->first()
            ?? Module::where('type', 'bible')->where('is_installed', true)->first();

        $hydrated = [];
        foreach ($item['passages'] as $p) {
            $verses = [];
            if ($module && $this->readerFactory->hasDataFiles($module)) {
                $rawChapter = $this->readerFactory->readChapter($module, $p['book'], $p['chapter']) ?? [];
                for ($v = $p['verse_start']; $v <= $p['verse_end']; $v++) {
                    if (isset($rawChapter[$v])) {
                        $vData = $rawChapter[$v];
                        $verses[] = [
                            'number' => $v,
                            'html'   => is_array($vData) ? ($vData['html'] ?? $vData['raw'] ?? '') : (string) $vData,
                            'plain'  => is_array($vData) ? ($vData['plain'] ?? strip_tags($vData['raw'] ?? '')) : strip_tags((string) $vData),
                        ];
                    }
                }
            }
            $hydrated[] = array_merge($p, ['verses' => $verses]);
        }

        return $this->success([
            'id'       => $item['id'],
            'category' => $item['category'],
            'title'    => $item['title'],
            'module'   => $module?->key ?? $moduleKey,
            'passages' => $hydrated,
        ]);
    }
}
