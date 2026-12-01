<?php

namespace App\Http\Controllers\Web;

use App\Http\Controllers\Api\V1\GenBookController as ApiGenBookController;
use App\Http\Controllers\Controller;
use App\Models\Module;
use App\Services\Sword\SwordManager;
use Illuminate\Http\Request;
use Inertia\Inertia;
use Inertia\Response;

class GenBookController extends Controller
{
    public function __construct(protected SwordManager $sword) {}

    public function index(): Response
    {
        $books = Module::where('type', 'genbook')
            ->where('is_installed', true)
            ->orderBy('name')
            ->get(['key', 'name', 'description', 'language']);

        return Inertia::render('GenBooks/Index', [
            'books' => $books,
        ]);
    }

    public function show(Request $request, string $module): Response
    {
        $mod = Module::where('key', $module)->firstOrFail();

        $keys = [];
        try {
            if ($this->sword->hasDataFiles($mod)) {
                $keys = $this->sword->getDictionaryKeys($mod);
            }
        } catch (\Throwable) {
            $keys = [];
        }

        $selectedKey = (string) $request->query('key', $keys[0] ?? '');
        $entryHtml = null;

        if ($selectedKey !== '') {
            try {
                if ($this->sword->hasDataFiles($mod)) {
                    $res = $this->sword->readDictionaryEntry($mod, $selectedKey);
                    $entryHtml = $res['html'] ?? $res['raw'];
                }
            } catch (\Throwable) {
                $entryHtml = null;
            }
        }

        return Inertia::render('GenBooks/Show', [
            'module'      => $mod->only(['key', 'name', 'description', 'language']),
            'keys'        => $keys,
            'tree'        => ApiGenBookController::buildTree($keys),
            'selectedKey' => $selectedKey,
            'entryHtml'   => $entryHtml,
        ]);
    }
}
