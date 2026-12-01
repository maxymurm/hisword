<?php

namespace App\Http\Controllers\Api\V1;

use App\Models\GenericBookmark;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class GenericBookmarkController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $query = GenericBookmark::where('user_id', $request->user()->id)
            ->where('is_deleted', false);

        if ($request->filled('module_key')) {
            $query->where('module_key', $request->string('module_key'));
        }
        if ($request->filled('entry_key')) {
            $query->where('entry_key', $request->string('entry_key'));
        }

        return $this->success($query->orderByDesc('updated_at')->get());
    }

    public function store(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'module_key' => ['required', 'string', 'max:64'],
            'entry_key' => ['required', 'string', 'max:255'],
            'ordinal_start' => ['sometimes', 'integer', 'min:0'],
            'ordinal_end' => ['sometimes', 'integer', 'min:0'],
            'start_offset' => ['sometimes', 'nullable', 'integer', 'min:0'],
            'end_offset' => ['sometimes', 'nullable', 'integer', 'min:0'],
            'caption' => ['sometimes', 'string', 'max:500'],
            'notes' => ['sometimes', 'nullable', 'string'],
            'primary_label_id' => ['sometimes', 'nullable', 'uuid'],
            'custom_icon' => ['sometimes', 'nullable', 'string', 'max:64'],
        ]);

        $bookmark = GenericBookmark::create([
            'user_id' => $request->user()->id,
            'module_key' => $validated['module_key'],
            'entry_key' => $validated['entry_key'],
            'ordinal_start' => $validated['ordinal_start'] ?? 0,
            'ordinal_end' => $validated['ordinal_end'] ?? ($validated['ordinal_start'] ?? 0),
            'start_offset' => $validated['start_offset'] ?? null,
            'end_offset' => $validated['end_offset'] ?? null,
            'caption' => $validated['caption'] ?? '',
            'notes' => $validated['notes'] ?? null,
            'primary_label_id' => $validated['primary_label_id'] ?? null,
            'custom_icon' => $validated['custom_icon'] ?? null,
        ]);

        return $this->success($bookmark, 'Generic bookmark created', 201);
    }

    public function update(Request $request, string $id): JsonResponse
    {
        $bookmark = GenericBookmark::where('user_id', $request->user()->id)
            ->where('id', $id)
            ->firstOrFail();

        $validated = $request->validate([
            'caption' => ['sometimes', 'string', 'max:500'],
            'notes' => ['sometimes', 'nullable', 'string'],
            'primary_label_id' => ['sometimes', 'nullable', 'uuid'],
            'custom_icon' => ['sometimes', 'nullable', 'string', 'max:64'],
            'ordinal_start' => ['sometimes', 'integer', 'min:0'],
            'ordinal_end' => ['sometimes', 'integer', 'min:0'],
        ]);

        $bookmark->update($validated);

        return $this->success($bookmark->fresh(), 'Generic bookmark updated');
    }

    public function destroy(Request $request, string $id): JsonResponse
    {
        $bookmark = GenericBookmark::where('user_id', $request->user()->id)
            ->where('id', $id)
            ->firstOrFail();

        $bookmark->update(['is_deleted' => true]);

        return $this->success(null, 'Generic bookmark deleted');
    }
}
