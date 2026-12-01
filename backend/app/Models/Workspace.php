<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Concerns\HasUuids;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class Workspace extends Model
{
    use HasUuids;

    protected $fillable = [
        'user_id',
        'name',
        'order_number',
        'workspace_color',
        'contents_summary',
        'settings_json',
        'windows_json',
        'label_overrides_json',
        'is_deleted',
    ];

    protected function casts(): array
    {
        return [
            'order_number' => 'integer',
            'settings_json' => 'array',
            'windows_json' => 'array',
            'label_overrides_json' => 'array',
            'is_deleted' => 'boolean',
        ];
    }

    public function user(): BelongsTo
    {
        return $this->belongsTo(User::class);
    }
}
