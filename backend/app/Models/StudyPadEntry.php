<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Concerns\HasUuids;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class StudyPadEntry extends Model
{
    use HasUuids;

    protected $fillable = [
        'user_id',
        'tag_id',
        'entry_type',
        'reference_id',
        'content',
        'order_number',
        'indent_level',
        'expand_content',
        'is_deleted',
    ];

    protected function casts(): array
    {
        return [
            'order_number' => 'integer',
            'indent_level' => 'integer',
            'expand_content' => 'boolean',
            'is_deleted' => 'boolean',
        ];
    }

    public function user(): BelongsTo
    {
        return $this->belongsTo(User::class);
    }
}
