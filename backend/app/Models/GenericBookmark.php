<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Concerns\HasUuids;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class GenericBookmark extends Model
{
    use HasUuids;

    protected $fillable = [
        'user_id',
        'module_key',
        'entry_key',
        'ordinal_start',
        'ordinal_end',
        'start_offset',
        'end_offset',
        'caption',
        'notes',
        'primary_label_id',
        'custom_icon',
        'is_deleted',
        'vector_clock',
    ];

    protected function casts(): array
    {
        return [
            'ordinal_start' => 'integer',
            'ordinal_end' => 'integer',
            'start_offset' => 'integer',
            'end_offset' => 'integer',
            'is_deleted' => 'boolean',
            'vector_clock' => 'array',
        ];
    }

    public function user(): BelongsTo
    {
        return $this->belongsTo(User::class);
    }
}
