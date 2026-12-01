<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Concerns\HasUuids;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class ProgressMarkHistory extends Model
{
    use HasUuids;

    protected $table = 'progress_mark_history';

    protected $fillable = [
        'user_id',
        'pin_id',
        'book_osis_id',
        'chapter_number',
        'verse_number',
        'module_key',
        'recorded_at',
    ];

    protected function casts(): array
    {
        return [
            'chapter_number' => 'integer',
            'verse_number' => 'integer',
            'recorded_at' => 'datetime',
        ];
    }

    public function pin(): BelongsTo
    {
        return $this->belongsTo(Pin::class);
    }
}
