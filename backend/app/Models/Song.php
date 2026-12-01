<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class Song extends Model
{
    use HasFactory;

    protected $fillable = [
        'song_book_id',
        'number',
        'title',
        'title_original',
        'lyrics',
        'lyrics_formatted',
        'author',
        'tune',
        'key',
        'meter',
        'scripture_ref',
        'ari_references',
        'audio_url',
    ];

    protected $casts = [
        'song_book_id'   => 'integer',
        'number'         => 'integer',
        'ari_references' => 'array',
    ];

    public function songBook(): BelongsTo
    {
        return $this->belongsTo(SongBook::class);
    }
}
