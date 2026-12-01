<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\HasMany;

class SongBook extends Model
{
    use HasFactory;

    protected $fillable = [
        'slug',
        'title',
        'description',
        'language',
        'publisher',
        'sort_order',
        'is_active',
    ];

    protected $casts = [
        'is_active' => 'boolean',
        'sort_order' => 'integer',
    ];

    public function songs(): HasMany
    {
        return $this->hasMany(Song::class)->orderBy('number');
    }
}
