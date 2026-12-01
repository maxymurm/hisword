<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Concerns\HasUuids;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class UserDocument extends Model
{
    use HasUuids;

    protected $fillable = [
        'user_id',
        'slug',
        'title',
        'description',
        'format',
        'pages_json',
        'is_deleted',
    ];

    protected function casts(): array
    {
        return [
            'pages_json' => 'array',
            'is_deleted' => 'boolean',
        ];
    }

    public function user(): BelongsTo
    {
        return $this->belongsTo(User::class);
    }
}
