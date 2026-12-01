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
            ->orderBy('title')
            ->get();

        return $this->success($books);
    }

    public function songs(SongBook $songBook): JsonResponse
    {
        $songs = $songBook->songs()
            ->orderBy('number')
            ->get()
            ->map(fn (Song $s) => [
                'id'            => $s->id,
                'songBookId'    => $s->song_book_id,
                'song_book_id'  => $s->song_book_id,
                'number'        => $s->number,
                'title'         => $s->title,
                'lyrics'        => $s->lyrics,
                'author'        => $s->author,
                'tune'          => $s->tune,
                'key'           => $s->key,
                'meter'         => $s->meter,
                'scripture_ref' => $s->scripture_ref,
                'createdAt'     => $s->created_at?->toIso8601String(),
            ]);

        return $this->success($songs);
    }

    public function search(Request $request): JsonResponse
    {
        $q = trim((string) $request->query('q', ''));
        if ($q === '') {
            return $this->success([]);
        }

        $songs = Song::where('title', 'like', "%{$q}%")
            ->orWhere('lyrics', 'like', "%{$q}%")
            ->orWhere('author', 'like', "%{$q}%")
            ->orWhere('number', is_numeric($q) ? (int) $q : -1)
            ->orderBy('song_book_id')
            ->orderBy('number')
            ->limit(100)
            ->get()
            ->map(fn (Song $s) => [
                'id'            => $s->id,
                'songBookId'    => $s->song_book_id,
                'song_book_id'  => $s->song_book_id,
                'number'        => $s->number,
                'title'         => $s->title,
                'lyrics'        => $s->lyrics,
                'author'        => $s->author,
                'tune'          => $s->tune,
                'key'           => $s->key,
                'meter'         => $s->meter,
                'scripture_ref' => $s->scripture_ref,
                'createdAt'     => $s->created_at?->toIso8601String(),
            ]);

        return $this->success($songs);
    }
}
