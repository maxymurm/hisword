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
        $labels = Tag::where('user_id', $request->user()->id)
            ->where('is_deleted', false)
            ->withCount(['bookmarks', 'notes', 'highlights'])
            ->orderBy('sort_order')
            ->orderBy('name')
            ->get();

        return $this->success($labels);
    }

    public function store(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'name'             => ['required_without:title', 'string', 'max:100'],
            'title'            => ['required_without:name', 'string', 'max:100'],
            'color'            => ['nullable', 'string', 'max:32'],
            'background_color' => ['nullable'],
            'description'      => ['nullable', 'string', 'max:500'],
            'sort_order'       => ['sometimes', 'integer'],
        ]);

        $name = $validated['name'] ?? $validated['title'];
        $color = $validated['color'] ?? (isset($validated['background_color']) ? (string) $validated['background_color'] : '#6366f1');

        $tag = Tag::create([
            'user_id'     => $request->user()->id,
            'name'        => $name,
            'color'       => $color,
            'description' => $validated['description'] ?? null,
            'sort_order'  => $validated['sort_order'] ?? 0,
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
            'name'             => ['sometimes', 'string', 'max:100'],
            'title'            => ['sometimes', 'string', 'max:100'],
            'color'            => ['sometimes', 'nullable', 'string', 'max:32'],
            'background_color' => ['sometimes', 'nullable'],
            'description'      => ['sometimes', 'nullable', 'string', 'max:500'],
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
        if (array_key_exists('description', $validated)) {
            $updates['description'] = $validated['description'];
        }

        $label->update($updates);

        return $this->success($label->fresh(), 'Label updated');
    }

    public function destroy(Request $request, Tag $label): JsonResponse
    {
        if ($label->user_id !== $request->user()->id) {
            return $this->error('Label not found', 404);
        }

        $label->update(['is_deleted' => true]);

        return $this->success(null, 'Label deleted');
    }
}
