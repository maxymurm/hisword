<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Concerns\HasUuids;
use Illuminate\Database\Eloquent\Model;

class EditorialDevotional extends Model
{
    use HasUuids;

    protected $fillable = [
        'slug',
        'title',
        'body',
        'publish_date',
        'author',
        'ari_references',
        'language',
        'thumbnail',
        'is_published',
    ];

    protected function casts(): array
    {
        return [
            'publish_date' => 'date',
            'ari_references' => 'array',
            'is_published' => 'boolean',
        ];
    }
}
