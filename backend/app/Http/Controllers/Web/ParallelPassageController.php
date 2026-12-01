<?php

namespace App\Http\Controllers\Web;

use App\Http\Controllers\Controller;
use App\Models\Module;
use App\Services\BibleReaderFactory;
use App\Services\ParallelPassageRegistry;
use Illuminate\Http\Request;
use Inertia\Inertia;
use Inertia\Response;

class ParallelPassageController extends Controller
{
    public function __construct(protected BibleReaderFactory $readerFactory) {}

    public function index(Request $request): Response
    {
        $category = (string) $request->query('category', 'all');
        $selectedId = (string) $request->query('id', 'baptism-of-jesus');
        $moduleKey = (string) $request->query('module', 'KJV');

        $modules = Module::where('type', 'bible')
            ->where('is_installed', true)
            ->orderBy('name')
            ->get(['key', 'name']);

        $activeModule = Module::where('key', $moduleKey)->where('type', 'bible')->first()
            ?? Module::where('type', 'bible')->where('is_installed', true)->first();

        $allSets = ParallelPassageRegistry::all($category === 'all' ? null : $category);
        $activeSet = ParallelPassageRegistry::find($selectedId) ?? ($allSets[0] ?? null);

        $hydratedPassages = [];
        if ($activeSet) {
            foreach ($activeSet['passages'] as $p) {
                $verses = [];
                if ($activeModule && $this->readerFactory->hasDataFiles($activeModule)) {
                    $rawChapter = $this->readerFactory->readChapter($activeModule, $p['book'], $p['chapter']) ?? [];
                    for ($v = $p['verse_start']; $v <= $p['verse_end']; $v++) {
                        if (isset($rawChapter[$v])) {
                            $vData = $rawChapter[$v];
                            $verses[] = [
                                'number' => $v,
                                'html'   => is_array($vData) ? ($vData['html'] ?? $vData['raw'] ?? '') : (string) $vData,
                            ];
                        }
                    }
                }
                $hydratedPassages[] = array_merge($p, ['verses' => $verses]);
            }
        }

        return Inertia::render('ParallelPassages', [
            'category'     => $category,
            'sets'         => $allSets,
            'activeSet'    => $activeSet ? array_merge($activeSet, ['passages' => $hydratedPassages]) : null,
            'modules'      => $modules,
            'activeModule' => $activeModule?->key ?? $moduleKey,
        ]);
    }
}
