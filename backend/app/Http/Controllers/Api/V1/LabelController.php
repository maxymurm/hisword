<?php

namespace App\Http\Controllers\Api\V1;

use App\Models\Tag;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

/**
 * REST API for Labels / Topics (backed by the Tag model so Mobile labels
 * and Web tags share the exact same synced records).
 */
class LabelController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $userId = $request->user()->id;
        $bookOsis = $request->query('book_osis_id');
        $filter = (string) $request->query('filter', 'all');
        $tagGroupId = $request->query('tag_group_id');

        $query = Tag::where('user_id', $userId)
            ->where('is_deleted', false)
            ->withCount(['bookmarks', 'notes', 'highlights', 'verseTags' => fn ($q) => $q->where('is_deleted', false)])
            ->with(['tagGroups' => fn ($q) => $q->where('is_deleted', false)->select('tag_groups.id', 'tag_groups.title')]);

        if (is_string($tagGroupId) && $tagGroupId !== '' && $tagGroupId !== '-1') {
            $query->whereHas('tagGroups', fn ($q) => $q->where('tag_groups.id', $tagGroupId)->where('tag_groups.is_deleted', false));
        }

        $labels = $query->orderBy('sort_order')->orderBy('name')->get();

        $bookCounts = [];
        if (is_string($bookOsis) && $bookOsis !== '') {
            $bookCounts = \App\Models\VerseTag::where('user_id', $userId)
                ->where('is_deleted', false)
                ->where('book_osis_id', $bookOsis)
                ->selectRaw('tag_id, COUNT(*) as cnt')
                ->groupBy('tag_id')
                ->pluck('cnt', 'tag_id')
                ->map(fn ($c) => (int) $c)
                ->toArray();
        }

        $enriched = $labels->map(function (Tag $tag) use ($bookCounts) {
            $arr = $tag->toArray();
            $arr['global_count'] = (int) ($tag->verse_tags_count ?? 0) + (int) ($tag->bookmarks_count ?? 0);
            $arr['book_count'] = (int) ($bookCounts[$tag->id] ?? 0);
            $arr['tag_group_ids'] = $tag->tagGroups->pluck('id')->values()->toArray();
            return $arr;
        });

        if ($filter === 'assigned') {
            $enriched = $enriched->filter(fn ($t) => $t['book_count'] > 0 || $t['global_count'] > 0)->values();
        } elseif ($filter === 'unassigned') {
            $enriched = $enriched->filter(fn ($t) => $t['book_count'] === 0)->values();
        } elseif ($filter === 'recently_used') {
            $enriched = $enriched
                ->filter(fn ($t) => !empty($t['last_used_at']))
                ->sortByDesc('last_used_at')
                ->take(15)
                ->values();
        }

        return $this->success($enriched);
    }

    public function store(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'name'                       => ['required_without:title', 'string', 'max:100'],
            'title'                      => ['required_without:name', 'string', 'max:100'],
            'color'                      => ['nullable', 'string', 'max:32'],
            'background_color'           => ['nullable'],
            'description'                => ['nullable', 'string', 'max:500'],
            'sort_order'                 => ['sometimes', 'integer'],
            'favourite'                  => ['sometimes', 'boolean'],
            'custom_icon'                => ['sometimes', 'nullable', 'string', 'max:64'],
            'marker_style'               => ['sometimes', 'boolean'],
            'marker_style_whole_verse'   => ['sometimes', 'boolean'],
            'underline_style'            => ['sometimes', 'boolean'],
            'underline_style_whole_verse'=> ['sometimes', 'boolean'],
            'hide_style'                 => ['sometimes', 'boolean'],
            'hide_style_whole_verse'     => ['sometimes', 'boolean'],
        ]);

        $name = $validated['name'] ?? $validated['title'];
        $color = $validated['color'] ?? (isset($validated['background_color']) ? (string) $validated['background_color'] : '#6366f1');

        $tag = Tag::create([
            'user_id'                     => $request->user()->id,
            'name'                        => $name,
            'color'                       => $color,
            'description'                 => $validated['description'] ?? null,
            'sort_order'                  => $validated['sort_order'] ?? 0,
            'favourite'                   => $validated['favourite'] ?? false,
            'custom_icon'                 => $validated['custom_icon'] ?? null,
            'marker_style'                => $validated['marker_style'] ?? false,
            'marker_style_whole_verse'    => $validated['marker_style_whole_verse'] ?? false,
            'underline_style'             => $validated['underline_style'] ?? false,
            'underline_style_whole_verse' => $validated['underline_style_whole_verse'] ?? false,
            'hide_style'                  => $validated['hide_style'] ?? false,
            'hide_style_whole_verse'      => $validated['hide_style_whole_verse'] ?? false,
        ]);

        app(\App\Services\SyncService::class)->recordCrudEvent(
            $request->user(),
            'tag',
            $tag->id,
            \App\Enums\SyncOperation::Create,
            $tag->toArray(),
            (string) $request->header('X-Device-Id', 'web-api'),
        );

        return $this->success($tag, 'Label created', 201);
    }

    public function show(Request $request, Tag $label): JsonResponse
    {
        if ($label->user_id !== $request->user()->id || $label->is_deleted) {
            return $this->error('Label not found', 404);
        }

        return $this->success($label->load(['bookmarks', 'notes', 'highlights']));
    }

    public function update(Request $request, Tag $label): JsonResponse
    {
        if ($label->user_id !== $request->user()->id || $label->is_deleted) {
            return $this->error('Label not found', 404);
        }

        $validated = $request->validate([
            'name'                       => ['sometimes', 'string', 'max:100'],
            'title'                      => ['sometimes', 'string', 'max:100'],
            'color'                      => ['sometimes', 'nullable', 'string', 'max:32'],
            'background_color'           => ['sometimes', 'nullable'],
            'description'                => ['sometimes', 'nullable', 'string', 'max:500'],
            'sort_order'                 => ['sometimes', 'integer'],
            'favourite'                  => ['sometimes', 'boolean'],
            'custom_icon'                => ['sometimes', 'nullable', 'string', 'max:64'],
            'marker_style'               => ['sometimes', 'boolean'],
            'marker_style_whole_verse'   => ['sometimes', 'boolean'],
            'underline_style'            => ['sometimes', 'boolean'],
            'underline_style_whole_verse'=> ['sometimes', 'boolean'],
            'hide_style'                 => ['sometimes', 'boolean'],
            'hide_style_whole_verse'     => ['sometimes', 'boolean'],
        ]);

        $updates = [];
        if (isset($validated['name'])) {
            $updates['name'] = $validated['name'];
        } elseif (isset($validated['title'])) {
            $updates['name'] = $validated['title'];
        }
        if (array_key_exists('color', $validated)) {
            $updates['color'] = $validated['color'];
        } elseif (array_key_exists('background_color', $validated)) {
            $updates['color'] = $validated['background_color'] !== null ? (string) $validated['background_color'] : null;
        }
        foreach ([
            'description', 'sort_order', 'favourite', 'custom_icon',
            'marker_style', 'marker_style_whole_verse',
            'underline_style', 'underline_style_whole_verse',
            'hide_style', 'hide_style_whole_verse',
        ] as $field) {
            if (array_key_exists($field, $validated)) {
                $updates[$field] = $validated[$field];
            }
        }

        $label->update($updates);

        return $this->success($label->fresh(), 'Label updated');
    }

    public function destroy(Request $request, Tag $label): JsonResponse
    {
        if ($label->user_id !== $request->user()->id) {
            return $this->error('Label not found', 404);
        }

        $deleteOrphaned = $request->boolean('delete_orphaned', false);
        $orphanedDeleted = 0;
        if ($deleteOrphaned) {
            foreach ($label->bookmarks()->get() as $bookmark) {
                if ($bookmark->tags()->where('tags.id', '!=', $label->id)->count() === 0) {
                    $bookmark->update(['is_deleted' => true]);
                    $orphanedDeleted++;
                }
            }
        }

        $label->update(['is_deleted' => true]);

        return $this->success(['orphaned_deleted' => $orphanedDeleted], 'Label deleted');
    }
}
