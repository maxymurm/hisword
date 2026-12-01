<?php

namespace App\Http\Controllers\Web;

use App\Http\Controllers\Controller;
use App\Models\Module;
use App\Models\Song;
use App\Models\SongBook;
use Illuminate\Http\Request;
use Inertia\Inertia;
use Inertia\Response;

class SongController extends Controller
{
    public function index(Request $request): Response
    {
        $q = trim((string) $request->query('q', ''));
        $songBooks = SongBook::where('is_active', true)
            ->withCount('songs')
            ->orderBy('title')
            ->get();

        // Also surface any installed SWORD GenBook hymnals
        $swordHymnals = Module::where('type', 'genbook')
            ->where('is_installed', true)
            ->where(function ($query) {
                $query->where('name', 'like', '%hymn%')
                    ->orWhere('name', 'like', '%song%')
                    ->orWhere('description', 'like', '%hymn%');
            })
            ->get(['key', 'name', 'description', 'language']);

        $searchResults = $q !== ''
            ? Song::with('songBook:id,slug,title')
                ->where('title', 'like', "%{$q}%")
                ->orWhere('lyrics', 'like', "%{$q}%")
                ->orWhere('author', 'like', "%{$q}%")
                ->orWhere('number', is_numeric($q) ? (int) $q : -1)
                ->orderBy('number')
                ->limit(50)
                ->get()
            : [];

        return Inertia::render('Songs/Index', [
            'songBooks'     => $songBooks,
            'swordHymnals'  => $swordHymnals,
            'query'         => $q,
            'searchResults' => $searchResults,
        ]);
    }

    public function show(Request $request, string $slug): Response
    {
        $book = SongBook::where('slug', $slug)
            ->orWhere('id', is_numeric($slug) ? (int) $slug : 0)
            ->firstOrFail();

        $songs = $book->songs()->orderBy('number')->get();
        $selectedNumber = (int) $request->query('number', $songs->first()?->number ?? 1);
        $activeSong = $songs->firstWhere('number', $selectedNumber) ?? $songs->first();

        return Inertia::render('Songs/Show', [
            'songBook'   => $book,
            'songs'      => $songs,
            'activeSong' => $activeSong,
        ]);
    }
}
