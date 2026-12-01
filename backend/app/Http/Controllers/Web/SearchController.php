<?php

namespace App\Http\Controllers\Web;

use App\Http\Controllers\Controller;
use App\Models\Module;
use App\Models\Verse;
use App\Services\CacheService;
use App\Services\Sword\SwordManager;
use App\Services\Sword\SwordSearcher;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Inertia\Inertia;
use Inertia\Response;

class SearchController extends Controller
{
    public function __construct(
        protected CacheService $cache,
        protected SwordSearcher $searcher,
    ) {}

    /**
     * Render the search page with initial results if `q` is present.
     */
    public function index(Request $request): Response
    {
        $modules = $this->cache->installedModules('bible_search', fn () =>
            Module::where('is_installed', true)
                ->where('type', 'bible')
                ->orderBy('name')
                ->get(['id', 'key', 'name', 'language'])
        );

        $commentaryModules = $this->cache->installedModules('commentary_search', fn () =>
            Module::where('is_installed', true)
                ->where('type', 'commentary')
                ->orderBy('name')
                ->get(['id', 'key', 'name', 'language'])
        );

        $books = collect(config('bible.osis_to_name', []))
            ->map(fn($name, $osis) => [
                'osis_id' => $osis,
                'name' => $name,
                'testament' => in_array($osis, config('bible.ot_books', [])) ? 'OT' : 'NT',
            ])
            ->values();

        $query = $request->query('q', '');
        $results = null;

        if ($query && strlen($query) >= 2) {
            $results = $this->performSearch(
                $query,
                $request->query('module'),
                $request->query('scope', 'all'),
                $request->query('book'),
                (int) $request->query('page', 1),
                25,
                $request->query('search_type', 'multi_word'),
                $request->boolean('case_sensitive'),
                $request->boolean('word_boundaries'),
                $request->boolean('extended_verse_boundaries'),
            );
        }

        return Inertia::render('Search', [
            'modules' => $modules,
            'commentaryModules' => $commentaryModules,
            'books' => $books,
            'initialQuery' => $query,
            'initialResults' => $results,
        ]);
    }

    /**
     * AJAX search endpoint for real-time results.
     */
    public function query(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'q' => ['required', 'string', 'min:2', 'max:200'],
            'module' => ['sometimes', 'nullable', 'string', 'max:50'],
            'scope' => ['sometimes', 'string', 'in:all,ot,nt,book'],
            'book' => ['sometimes', 'nullable', 'string', 'max:20'],
            'page' => ['sometimes', 'integer', 'min:1'],
            'search_type' => ['sometimes', 'string', 'in:phrase,multi_word,strongs'],
            'case_sensitive' => ['sometimes', 'boolean'],
            'word_boundaries' => ['sometimes', 'boolean'],
            'extended_verse_boundaries' => ['sometimes', 'boolean'],
        ]);

        $results = $this->performSearch(
            $validated['q'],
            $validated['module'] ?? null,
            $validated['scope'] ?? 'all',
            $validated['book'] ?? null,
            $validated['page'] ?? 1,
            25,
            $validated['search_type'] ?? 'multi_word',
            (bool) ($validated['case_sensitive'] ?? false),
            (bool) ($validated['word_boundaries'] ?? false),
            (bool) ($validated['extended_verse_boundaries'] ?? false),
        );

        return response()->json($results);
    }

    /**
     * Shared search logic – uses SWORD FTS5 index when available, DB fallback.
     */
    private function performSearch(
        string $q,
        ?string $module,
        string $scope,
        ?string $book,
        int $page,
        int $perPage,
        string $searchType = 'multi_word',
        bool $caseSensitive = false,
        bool $wholeWord = false,
        bool $extendedVerseBoundaries = false,
    ): array {
        // Strong's number query support (e.g. H1254, G26, H0430)
        $trimmed = trim($q);
        if ($searchType === 'strongs' || preg_match('/^[HG]\d{1,5}$/i', $trimmed)) {
            $strongsHits = $this->performStrongsSearch(strtoupper($trimmed), $module, $scope, $book, $page, $perPage);
            if ($strongsHits['meta']['total'] > 0 || $searchType === 'strongs') {
                return $strongsHits;
            }
        }

        // Try SWORD FTS5 search first (supports Bible and Commentary modules)
        if ($module && !$extendedVerseBoundaries) {
            $moduleModel = Module::where('key', $module)->where('is_installed', true)->first();
            if ($moduleModel && $this->searcher->hasIndex($moduleModel)) {
                return $this->performFtsSearch($moduleModel, $q, $scope, $book, $page, $perPage, $searchType, $caseSensitive, $wholeWord);
            }
        }

        // DB fallback (also supports extended verse boundaries across adjacent verses)
        return $this->performDbSearch($q, $module, $scope, $book, $page, $perPage, $searchType, $caseSensitive, $wholeWord, $extendedVerseBoundaries);
    }

    /**
     * Search verses tagged with a Strong's number (H#### / G####).
     */
    private function performStrongsSearch(
        string $strongsNum,
        ?string $module,
        string $scope,
        ?string $book,
        int $page,
        int $perPage,
    ): array {
        $query = Verse::query()->with('module:id,key,name');
        if ($module) {
            $moduleModel = Module::where('key', $module)->first();
            if ($moduleModel) {
                $query->where('module_id', $moduleModel->id);
            }
        }
        match ($scope) {
            'ot' => $query->whereIn('book_osis_id', config('bible.ot_books', [])),
            'nt' => $query->whereIn('book_osis_id', config('bible.nt_books', [])),
            'book' => $book ? $query->where('book_osis_id', $book) : null,
            default => null,
        };

        $likeOp = config('database.default') === 'pgsql' ? 'ILIKE' : 'LIKE';
        $unpadded = substr($strongsNum, 0, 1) . ltrim(substr($strongsNum, 1), '0');
        $query->where(function ($sub) use ($likeOp, $strongsNum, $unpadded) {
            $sub->where('text_raw', $likeOp, "%{$strongsNum}%")
                ->orWhere('text_raw', $likeOp, "%{$unpadded}%")
                ->orWhere('strongs_data', $likeOp, "%{$strongsNum}%")
                ->orWhere('strongs_data', $likeOp, "%{$unpadded}%");
        });

        $bookStats = (clone $query)
            ->selectRaw('book_osis_id, COUNT(*) as cnt')
            ->groupBy('book_osis_id')
            ->pluck('cnt', 'book_osis_id')
            ->map(fn ($c) => (int) $c)
            ->toArray();

        $total = array_sum($bookStats);
        $lastPage = max(1, (int) ceil($total / $perPage));
        $verses = $query->orderBy('book_osis_id')->orderBy('chapter_number')->orderBy('verse_number')
            ->skip(($page - 1) * $perPage)->take($perPage)->get();

        $bookNames = config('bible.osis_to_name', []);
        $hits = $verses->map(fn ($v) => [
            'id' => $v->id,
            'reference' => ($bookNames[$v->book_osis_id] ?? $v->book_osis_id) . ' ' . $v->chapter_number . ':' . $v->verse_number,
            'book_osis_id' => $v->book_osis_id,
            'book_name' => $bookNames[$v->book_osis_id] ?? $v->book_osis_id,
            'chapter_number' => $v->chapter_number,
            'verse_number' => $v->verse_number,
            'text' => strip_tags($v->text_raw),
            'highlight' => $this->highlightText(strip_tags($v->text_raw), $strongsNum),
            'module_key' => $v->module?->key ?? '',
            'module_name' => $v->module?->name ?? '',
        ]);

        return [
            'hits' => $hits,
            'book_stats' => $bookStats,
            'meta' => [
                'query' => $strongsNum,
                'current_page' => $page,
                'per_page' => $perPage,
                'total' => $total,
                'last_page' => $lastPage,
            ],
        ];
    }

    /**
     * Search using SWORD FTS5 index with exact pre-pagination scope/book filtering.
     */
    private function performFtsSearch(
        Module $moduleModel,
        string $q,
        string $scope,
        ?string $book,
        int $page,
        int $perPage,
        string $searchType = 'multi_word',
        bool $caseSensitive = false,
        bool $wholeWord = false,
    ): array {
        $booksFilter = match ($scope) {
            'ot' => config('bible.ot_books', []),
            'nt' => config('bible.nt_books', []),
            'book' => $book ? [$book] : null,
            default => null,
        };

        $result = $this->searcher->search(
            $moduleModel,
            $q,
            $perPage,
            ($page - 1) * $perPage,
            $booksFilter,
            $searchType,
            $caseSensitive,
            $wholeWord,
        );

        $hits = collect($result['hits'])
            ->map(fn ($h) => array_merge($h, [
                'module_key'  => $moduleModel->key,
                'module_name' => $moduleModel->name,
                'text'        => strip_tags($h['highlight']),
            ]))
            ->values();

        $total = $result['total'];
        $lastPage = max(1, (int) ceil($total / $perPage));

        return [
            'hits' => $hits,
            'book_stats' => $result['book_stats'] ?? [],
            'meta' => [
                'query'        => $q,
                'current_page' => $page,
                'per_page'     => $perPage,
                'total'        => $total,
                'last_page'    => $lastPage,
            ],
        ];
    }

    /**
     * Search using database LIKE query with Ezra search_type, case_sensitive, word_boundaries,
     * extended_verse_boundaries, and canonical book_stats.
     */
    private function performDbSearch(
        string $q,
        ?string $module,
        string $scope,
        ?string $book,
        int $page,
        int $perPage,
        string $searchType = 'multi_word',
        bool $caseSensitive = false,
        bool $wholeWord = false,
        bool $extendedVerseBoundaries = false,
    ): array {
        $query = Verse::query()->with('module:id,key,name');

        if ($module) {
            $moduleModel = Module::where('key', $module)->first();
            if ($moduleModel) {
                $query->where('module_id', $moduleModel->id);
            }
        }

        match ($scope) {
            'ot' => $query->whereIn('book_osis_id', config('bible.ot_books', [])),
            'nt' => $query->whereIn('book_osis_id', config('bible.nt_books', [])),
            'book' => $book ? $query->where('book_osis_id', $book) : null,
            default => null,
        };

        $likeOp = config('database.default') === 'pgsql' ? 'ILIKE' : 'LIKE';
        $terms = $searchType === 'phrase'
            ? [trim($q, "\"' ")]
            : array_values(array_filter(preg_split('/\s+/', trim($q)) ?: []));

        if (!$extendedVerseBoundaries) {
            foreach ($terms as $term) {
                $query->where('text_raw', $likeOp, '%' . $term . '%');
            }
        } else {
            // For extended boundaries, match verses containing at least the first term, then verify combined v + v+1
            $firstTerm = $terms[0] ?? $q;
            $query->where('text_raw', $likeOp, '%' . $firstTerm . '%');
        }

        $bookNames = config('bible.osis_to_name', []);

        if ($caseSensitive || $wholeWord || $extendedVerseBoundaries) {
            $candidates = $query
                ->orderBy('book_osis_id')
                ->orderBy('chapter_number')
                ->orderBy('verse_number')
                ->get();

            $flags = $caseSensitive ? 'u' : 'iu';
            $filtered = collect();
            $bookStats = [];

            foreach ($candidates as $v) {
                $haystack = (string) $v->text_raw;
                if ($extendedVerseBoundaries) {
                    $nextVerse = Verse::where('module_id', $v->module_id)
                        ->where('book_osis_id', $v->book_osis_id)
                        ->where('chapter_number', $v->chapter_number)
                        ->where('verse_number', $v->verse_number + 1)
                        ->value('text_raw');
                    if ($nextVerse) {
                        $haystack .= ' ' . $nextVerse;
                    }
                }
                $ok = true;
                foreach ($terms as $term) {
                    $esc = preg_quote($term, '/');
                    $pat = $wholeWord ? "/\\b{$esc}\\b/{$flags}" : "/{$esc}/{$flags}";
                    if (!preg_match($pat, $haystack)) {
                        $ok = false;
                        break;
                    }
                }
                if ($ok) {
                    $bookStats[$v->book_osis_id] = ($bookStats[$v->book_osis_id] ?? 0) + 1;
                    $filtered->push($v);
                }
            }

            $total = $filtered->count();
            $lastPage = max(1, (int) ceil($total / $perPage));
            $verses = $filtered->slice(($page - 1) * $perPage, $perPage)->values();
        } else {
            $bookStats = (clone $query)
                ->selectRaw('book_osis_id, COUNT(*) as cnt')
                ->groupBy('book_osis_id')
                ->pluck('cnt', 'book_osis_id')
                ->map(fn ($c) => (int) $c)
                ->toArray();

            $total = array_sum($bookStats);
            $lastPage = max(1, (int) ceil($total / $perPage));

            $verses = $query
                ->orderBy('book_osis_id')
                ->orderBy('chapter_number')
                ->orderBy('verse_number')
                ->skip(($page - 1) * $perPage)
                ->take($perPage)
                ->get();
        }

        $hits = $verses->map(fn($v) => [
            'id' => $v->id,
            'reference' => ($bookNames[$v->book_osis_id] ?? $v->book_osis_id) . ' ' . $v->chapter_number . ':' . $v->verse_number,
            'book_osis_id' => $v->book_osis_id,
            'book_name' => $bookNames[$v->book_osis_id] ?? $v->book_osis_id,
            'chapter_number' => $v->chapter_number,
            'verse_number' => $v->verse_number,
            'text' => $v->text_raw,
            'highlight' => $this->highlightText($v->text_raw, $q),
            'module_key' => $v->module?->key ?? '',
            'module_name' => $v->module?->name ?? '',
        ]);

        return [
            'hits' => $hits,
            'book_stats' => $bookStats,
            'meta' => [
                'query' => $q,
                'current_page' => $page,
                'per_page' => $perPage,
                'total' => $total,
                'last_page' => $lastPage,
            ],
        ];
    }

    /**
     * Highlight matching text with <mark> tags.
     */
    private function highlightText(string $text, string $query): string
    {
        $escaped = preg_quote($query, '/');
        return preg_replace(
            '/(' . $escaped . ')/i',
            '<mark>$1</mark>',
            e($text)
        ) ?? e($text);
    }
}
