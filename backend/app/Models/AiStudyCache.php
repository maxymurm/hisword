<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Concerns\HasUuids;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class AiStudyCache extends Model
{
    use HasUuids;

    protected $table = 'ai_study_cache';

    protected $fillable = [
        'user_id',
        'prompt_id',
        'passage_ref',
        'module_key',
        'provider',
        'model',
        'response_markdown',
    ];

    public function user(): BelongsTo
    {
        return $this->belongsTo(User::class);
    }
}
