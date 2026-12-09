<?php

namespace App\Http\Controllers\Web;

use App\Http\Controllers\Controller;
use App\Models\Module;
use App\Services\Sword\SwordManager;
use Illuminate\Http\Request;
use Inertia\Inertia;
use Inertia\Response;

class DictionaryController extends Controller
{
    public function __construct(
        protected SwordManager $swordManager,
    ) {}

    public function index(): Response
    {
        $dictionaries = Module::where('is_installed', true)
            ->whereIn('type', ['dictionary', 'lexicon'])
            ->orderBy('name')
            ->get(['id', 'key', 'name', 'description', 'language', 'type']);

        return Inertia::render('Dictionaries/Index', [
            'dictionaries' => $dictionaries,
        ]);
    }

    public function show(Request $request, string $module): Response
    {
        $mod = Module::where('key', $module)
            ->where('is_installed', true)
            ->firstOrFail();

        $search = trim((string) $request->query('q', ''));
        $selectedKey = trim((string) $request->query('key', ''));

        $allKeys = [];
        try {
            $allKeys = $this->swordManager->getDictionaryKeys($mod);
        } catch (\Throwable) {
            $allKeys = [];
        }

        $filteredKeys = $search !== ''
            ? array_values(array_filter($allKeys, fn (string $k) => mb_stripos($k, $search, 0, 'UTF-8') !== false))
            : $allKeys;

        $displayKeys = array_slice($filteredKeys, 0, 200);
        if ($selectedKey === '' && !empty($displayKeys)) {
            $selectedKey = $displayKeys[0];
        }

        $entryHtml = null;
        if ($selectedKey !== '') {
            try {
                $entry = $this->swordManager->readDictionaryEntry($mod, $selectedKey);
                $entryHtml = is_array($entry) ? ($entry['html'] ?? $entry['raw'] ?? null) : $entry;
            } catch (\Throwable) {
                $entryHtml = null;
            }
        }

        return Inertia::render('Dictionaries/Show', [
            'module' => $mod->only(['id', 'key', 'name', 'description', 'language', 'type']),
            'keys' => $displayKeys,
            'totalKeys' => count($allKeys),
            'search' => $search,
            'selectedKey' => $selectedKey,
            'entryHtml' => $entryHtml,
        ]);
    }
}
