<?php

namespace App\Http\Controllers\Api\V1;

use App\Models\Song;
use App\Models\SongBook;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class SongController extends BaseApiController
{
    public function index(): JsonResponse
    {
        $books = SongBook::where('is_active', true)
            ->withCount('songs')
            ->orderBy('sort_order')
            ->orderBy('title')
            ->get();

        return $this->success($books);
    }

    public function showBook(SongBook $songBook): JsonResponse
    {
        return $this->success($songBook->load('songs'));
    }

    public function showSong(Song $song): JsonResponse
    {
        return $this->success($this->formatSong($song->load('songBook'), true));
    }

    public function songs(SongBook $songBook): JsonResponse
    {
        $songs = $songBook->songs()
            ->orderBy('number')
            ->get()
            ->map(fn (Song $s) => $this->formatSong($s));

        return $this->success($songs);
    }

    public function search(Request $request): JsonResponse
    {
        $q = trim((string) $request->query('q', ''));
        if ($q === '') {
            return $this->success([]);
        }

        $query = Song::with('songBook')
            ->where(function ($sub) use ($q) {
                $sub->where('title', 'like', "%{$q}%")
                    ->orWhere('title_original', 'like', "%{$q}%")
                    ->orWhere('lyrics', 'like', "%{$q}%")
                    ->orWhere('author', 'like', "%{$q}%")
                    ->orWhere('tune', 'like', "%{$q}%")
                    ->orWhere('number', is_numeric($q) ? (int) $q : -1);
            });

        if ($request->filled('songbook_id')) {
            $query->where('song_book_id', (int) $request->query('songbook_id'));
        }

        $perPage = min(max((int) $request->query('per_page', 100), 1), 200);
        $songs = $query->orderBy('song_book_id')
            ->orderBy('number')
            ->limit($perPage)
            ->get()
            ->map(fn (Song $s) => $this->formatSong($s, true));

        return $this->success($songs);
    }

    private function formatSong(Song $s, bool $includeBook = false): array
    {
        $data = [
            'id'               => $s->id,
            'songBookId'       => $s->song_book_id,
            'song_book_id'     => $s->song_book_id,
            'number'           => $s->number,
            'title'            => $s->title,
            'title_original'   => $s->title_original,
            'lyrics'           => $s->lyrics,
            'lyrics_formatted' => $s->lyrics_formatted,
            'author'           => $s->author,
            'tune'             => $s->tune,
            'key'              => $s->key,
            'meter'            => $s->meter,
            'scripture_ref'    => $s->scripture_ref,
            'ari_references'   => $s->ari_references,
            'audio_url'        => $s->audio_url,
            'createdAt'        => $s->created_at?->toIso8601String(),
        ];

        if ($includeBook && $s->relationLoaded('songBook') && $s->songBook) {
            $data['song_book'] = [
                'id' => $s->songBook->id,
                'slug' => $s->songBook->slug,
                'title' => $s->songBook->title,
                'publisher' => $s->songBook->publisher,
            ];
        }

        return $data;
    }
}
