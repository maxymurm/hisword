<?php

namespace App\Models;

use App\Models\Concerns\Syncable;
use Illuminate\Database\Eloquent\Concerns\HasUuids;
use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class Tag extends Model
{
    use HasFactory, HasUuids, Syncable;

    protected $fillable = [
        'user_id',
        'name',
        'color',
        'description',
        'sort_order',
        'favourite',
        'custom_icon',
        'note_file_id',
        'last_used_at',
        'marker_style',
        'marker_style_whole_verse',
        'underline_style',
        'underline_style_whole_verse',
        'hide_style',
        'hide_style_whole_verse',
        'is_deleted',
        'vector_clock',
    ];

    protected $casts = [
        'sort_order' => 'integer',
        'favourite' => 'boolean',
        'last_used_at' => 'datetime',
        'marker_style' => 'boolean',
        'marker_style_whole_verse' => 'boolean',
        'underline_style' => 'boolean',
        'underline_style_whole_verse' => 'boolean',
        'hide_style' => 'boolean',
        'hide_style_whole_verse' => 'boolean',
        'is_deleted' => 'boolean',
        'vector_clock' => 'array',
    ];

    public function user(): BelongsTo
    {
        return $this->belongsTo(User::class);
    }

    /**
     * Get all verses tagged with this tag via the taggables pivot.
     */
    public function bookmarks()
    {
        return $this->morphedByMany(Bookmark::class, 'taggable');
    }

    public function notes()
    {
        return $this->morphedByMany(Note::class, 'taggable');
    }

    public function highlights()
    {
        return $this->morphedByMany(Highlight::class, 'taggable');
    }

    public function verseTags()
    {
        return $this->hasMany(VerseTag::class);
    }

    public function tagGroups()
    {
        return $this->belongsToMany(TagGroup::class, 'tag_group_members', 'tag_id', 'tag_group_id')
            ->withTimestamps();
    }

    public function tagNote()
    {
        return $this->hasOne(TagNote::class);
    }

    public function noteFile(): BelongsTo
    {
        return $this->belongsTo(NoteFile::class, 'note_file_id');
    }
}
