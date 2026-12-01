<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Concerns\HasUuids;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class UserModule extends Model
{
    use HasUuids;

    protected $fillable = [
        'user_id',
        'module_id',
        'is_favorite',
        'sort_order',
        'last_read_at',
    ];

    protected function casts(): array
    {
        return [
            'is_favorite' => 'boolean',
            'sort_order' => 'integer',
            'last_read_at' => 'datetime',
        ];
    }

    public function user(): BelongsTo
    {
        return $this->belongsTo(User::class);
    }

    public function module(): BelongsTo
    {
        return $this->belongsTo(Module::class);
    }
}
