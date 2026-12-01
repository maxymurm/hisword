<?php

namespace App\Http\Controllers\Api\V1;

use App\Models\Tag;
use App\Models\TagGroup;
use App\Models\VerseTag;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class TagGroupController extends BaseApiController
{
    /**
     * List all Tag Groups for the authenticated user, with total & optional book-scoped tag counts.
     * GET /api/v1/tag-groups?book_osis_id=John
     */
    public function index(Request $request): JsonResponse
    {
        $userId = $request->user()->id;
        $bookOsis = $request->query('book_osis_id');

        $groups = TagGroup::where('user_id', $userId)
            ->where('is_deleted', false)
            ->with(['tags' => fn ($q) => $q->where('is_deleted', false)->select('tags.id', 'tags.name', 'tags.color')])
            ->orderBy('sort_order')
            ->orderBy('title')
            ->get();

        $bookTagIds = [];
        if (is_string($bookOsis) && $bookOsis !== '') {
            $bookTagIds = VerseTag::where('user_id', $userId)
                ->where('is_deleted', false)
                ->where('book_osis_id', $bookOsis)
                ->distinct()
                ->pluck('tag_id')
                ->flip()
                ->toArray();
        }

        $data = $groups->map(function (TagGroup $g) use ($bookOsis, $bookTagIds) {
            $tagIds = $g->tags->pluck('id')->values()->toArray();
            $bookCount = $bookOsis
                ? count(array_filter($tagIds, fn ($tid) => isset($bookTagIds[$tid])))
                : count($tagIds);

            return [
                'id' => $g->id,
                'title' => $g->title,
                'sort_order' => $g->sort_order,
                'tag_ids' => $tagIds,
                'tag_count' => count($tagIds),
                'book_tag_count' => $bookCount,
                'used_in_book' => $bookCount > 0,
            ];
        });

        return $this->success($data);
    }

    /**
     * Create a new Tag Group.
     * POST /api/v1/tag-groups
     */
    public function store(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'title' => ['required', 'string', 'max:160'],
            'sort_order' => ['sometimes', 'integer'],
            'tag_ids' => ['sometimes', 'array'],
            'tag_ids.*' => ['uuid'],
        ]);

        $userId = $request->user()->id;
        $duplicate = TagGroup::where('user_id', $userId)
            ->where('is_deleted', false)
            ->whereRaw('LOWER(title) = ?', [mb_strtolower(trim($validated['title']))])
            ->exists();

        if ($duplicate) {
            return $this->error('A tag group with this title already exists.', 422);
        }

        $group = TagGroup::create([
            'user_id' => $userId,
            'title' => trim($validated['title']),
            'sort_order' => $validated['sort_order'] ?? 0,
        ]);

        if (!empty($validated['tag_ids'])) {
            $validIds = Tag::where('user_id', $userId)
                ->whereIn('id', $validated['tag_ids'])
                ->pluck('id')
                ->toArray();
            $group->tags()->syncWithoutDetaching($validIds);
        }

        return $this->success([
            'id' => $group->id,
            'title' => $group->title,
            'sort_order' => $group->sort_order,
            'tag_ids' => $group->tags()->pluck('tags.id')->toArray(),
        ], 'Tag group created', 201);
    }

    /**
     * Rename or reorder a Tag Group.
     * PUT /api/v1/tag-groups/{tagGroup}
     */
    public function update(Request $request, TagGroup $tagGroup): JsonResponse
    {
        if ($tagGroup->user_id !== $request->user()->id) {
            return $this->error('Forbidden', 403);
        }

        $validated = $request->validate([
            'title' => ['sometimes', 'string', 'max:160'],
            'sort_order' => ['sometimes', 'integer'],
            'tag_ids' => ['sometimes', 'array'],
            'tag_ids.*' => ['uuid'],
        ]);

        if (isset($validated['title'])) {
            $tagGroup->title = trim($validated['title']);
        }
        if (isset($validated['sort_order'])) {
            $tagGroup->sort_order = $validated['sort_order'];
        }
        $tagGroup->save();

        if (array_key_exists('tag_ids', $validated)) {
            $validIds = Tag::where('user_id', $request->user()->id)
                ->whereIn('id', $validated['tag_ids'])
                ->pluck('id')
                ->toArray();
            $tagGroup->tags()->sync($validIds);
        }

        return $this->success([
            'id' => $tagGroup->id,
            'title' => $tagGroup->title,
            'sort_order' => $tagGroup->sort_order,
            'tag_ids' => $tagGroup->tags()->pluck('tags.id')->toArray(),
        ]);
    }

    /**
     * Delete a Tag Group (keeps member tags intact).
     * DELETE /api/v1/tag-groups/{tagGroup}
     */
    public function destroy(Request $request, TagGroup $tagGroup): JsonResponse
    {
        if ($tagGroup->user_id !== $request->user()->id) {
            return $this->error('Forbidden', 403);
        }

        $tagGroup->update(['is_deleted' => true]);

        return $this->success(['deleted' => true]);
    }

    /**
     * Bulk add existing tags to a Tag Group.
     * POST /api/v1/tag-groups/{tagGroup}/tags
     */
    public function addTags(Request $request, TagGroup $tagGroup): JsonResponse
    {
        if ($tagGroup->user_id !== $request->user()->id) {
            return $this->error('Forbidden', 403);
        }

        $validated = $request->validate([
            'tag_ids' => ['required', 'array', 'min:1'],
            'tag_ids.*' => ['uuid'],
        ]);

        $validIds = Tag::where('user_id', $request->user()->id)
            ->where('is_deleted', false)
            ->whereIn('id', $validated['tag_ids'])
            ->pluck('id')
            ->toArray();

        $tagGroup->tags()->syncWithoutDetaching($validIds);

        return $this->success([
            'tag_group_id' => $tagGroup->id,
            'tag_ids' => $tagGroup->tags()->pluck('tags.id')->toArray(),
        ]);
    }

    /**
     * Remove a single tag from a Tag Group (without permanently deleting the tag).
     * DELETE /api/v1/tag-groups/{tagGroup}/tags/{tag}
     */
    public function removeTag(Request $request, TagGroup $tagGroup, Tag $tag): JsonResponse
    {
        if ($tagGroup->user_id !== $request->user()->id) {
            return $this->error('Forbidden', 403);
        }

        $tagGroup->tags()->detach($tag->id);

        return $this->success([
            'tag_group_id' => $tagGroup->id,
            'removed_tag_id' => $tag->id,
        ]);
    }
}
