<?php

namespace App\Models;

use App\Models\Concerns\Syncable;
use Illuminate\Database\Eloquent\Concerns\HasUuids;
use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class VerseTag extends Model
{
    use HasFactory, HasUuids, Syncable;

    protected $fillable = [
        'user_id',
        'tag_id',
        'book_osis_id',
        'chapter_number',
        'verse_number',
        'abs_verse_eng',
        'abs_verse_heb',
        'is_deleted',
        'vector_clock',
    ];

    protected $casts = [
        'chapter_number' => 'integer',
        'verse_number' => 'integer',
        'abs_verse_eng' => 'integer',
        'abs_verse_heb' => 'integer',
        'is_deleted' => 'boolean',
        'vector_clock' => 'array',
    ];

    public function user(): BelongsTo
    {
        return $this->belongsTo(User::class);
    }

    public function tag(): BelongsTo
    {
        return $this->belongsTo(Tag::class);
    }
}
