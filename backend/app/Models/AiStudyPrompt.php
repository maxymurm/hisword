<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Concerns\HasUuids;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class AiStudyPrompt extends Model
{
    use HasUuids;

    protected $fillable = [
        'user_id',
        'name',
        'system_prompt',
        'user_prompt_template',
        'is_built_in',
        'order_number',
    ];

    protected function casts(): array
    {
        return [
            'is_built_in' => 'boolean',
            'order_number' => 'integer',
        ];
    }

    public function user(): BelongsTo
    {
        return $this->belongsTo(User::class);
    }
}
