<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Controllers\Controller;
use App\Models\Module;
use App\Services\Sword\SwordManager;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class GenBookController extends Controller
{
    public function __construct(protected SwordManager $sword) {}

    /**
     * List installed SWORD General Book modules.
     */
    public function index(): JsonResponse
    {
        $books = Module::where('type', 'genbook')
            ->where('is_installed', true)
            ->orderBy('name')
            ->get(['id', 'key', 'name', 'description', 'language', 'mod_drv']);

        return response()->json(['data' => $books]);
    }

    /**
     * Get the flat keys and hierarchical Table of Contents tree for a GenBook module.
     */
    public function tree(string $module): JsonResponse
    {
        $mod = Module::where('key', $module)
            ->where('type', 'genbook')
            ->firstOrFail();

        $keys = [];
        try {
            if ($this->sword->hasDataFiles($mod)) {
                $keys = $this->sword->getDictionaryKeys($mod);
            }
        } catch (\Throwable) {
            $keys = [];
        }

        return response()->json([
            'module' => $mod->only(['key', 'name', 'description', 'language']),
            'keys'   => $keys,
            'tree'   => self::buildTree($keys),
        ]);
    }

    /**
     * Read a single section/entry from a GenBook module by key path.
     */
    public function entry(Request $request, string $module): JsonResponse
    {
        $key = (string) $request->query('key', '');
        if ($key === '') {
            return response()->json(['message' => 'Missing required query parameter: key'], 422);
        }

        $mod = Module::where('key', $module)
            ->where('type', 'genbook')
            ->firstOrFail();

        $result = ['raw' => null, 'html' => null];
        try {
            if ($this->sword->hasDataFiles($mod)) {
                $result = $this->sword->readDictionaryEntry($mod, $key);
            }
        } catch (\Throwable) {
            // Leave empty result
        }

        return response()->json([
            'module' => $mod->key,
            'key'    => $key,
            'html'   => $result['html'],
            'raw'    => $result['raw'],
        ]);
    }

    /**
     * Convert flat SWORD GenBook path keys ("/Part 1/Chapter 1") into a nested tree.
     *
     * @param  array<int, string>  $keys
     * @return array<int, array<string, mixed>>
     */
    public static function buildTree(array $keys): array
    {
        $root = [];

        foreach ($keys as $fullKey) {
            $trimmed = trim($fullKey, '/');
            if ($trimmed === '') {
                continue;
            }
            $segments = explode('/', $trimmed);
            $cursor = &$root;
            $pathSoFar = '';

            foreach ($segments as $idx => $segment) {
                $pathSoFar .= '/' . $segment;
                $isLeaf = ($idx === count($segments) - 1);

                $existingIndex = null;
                foreach ($cursor as $i => $node) {
                    if ($node['label'] === $segment) {
                        $existingIndex = $i;
                        break;
                    }
                }

                if ($existingIndex === null) {
                    $cursor[] = [
                        'label'    => $segment,
                        'key'      => $isLeaf ? $fullKey : $pathSoFar,
                        'hasEntry' => $isLeaf,
                        'children' => [],
                    ];
                    $existingIndex = count($cursor) - 1;
                } elseif ($isLeaf) {
                    $cursor[$existingIndex]['key'] = $fullKey;
                    $cursor[$existingIndex]['hasEntry'] = true;
                }

                $cursor = &$cursor[$existingIndex]['children'];
            }
        }

        return $root;
    }
}
