<?php

namespace App\Http\Controllers\Api\V1;

use App\Models\StudyPadEntry;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class StudyPadEntryController extends BaseApiController
{
    public function index(Request $request, string $tagId): JsonResponse
    {
        $entries = StudyPadEntry::where('user_id', $request->user()->id)
            ->where('tag_id', $tagId)
            ->where('is_deleted', false)
            ->orderBy('order_number')
            ->orderBy('created_at')
            ->get();

        return $this->success($entries);
    }

    public function search(Request $request): JsonResponse
    {
        $q = trim((string) $request->query('q', ''));
        if ($q === '') {
            return $this->success([]);
        }

        $entries = StudyPadEntry::where('user_id', $request->user()->id)
            ->where('is_deleted', false)
            ->where('content', 'like', "%{$q}%")
            ->orderByDesc('updated_at')
            ->limit(50)
            ->get();

        return $this->success($entries);
    }

    public function store(Request $request, string $tagId): JsonResponse
    {
        $validated = $request->validate([
            'entry_type' => ['sometimes', 'string', 'in:text,bible_bookmark,generic_bookmark'],
            'reference_id' => ['sometimes', 'nullable', 'uuid'],
            'content' => ['sometimes', 'nullable', 'string'],
            'order_number' => ['sometimes', 'integer', 'min:0'],
            'indent_level' => ['sometimes', 'integer', 'min:0', 'max:2'],
            'expand_content' => ['sometimes', 'boolean'],
        ]);

        $maxOrder = StudyPadEntry::where('user_id', $request->user()->id)
            ->where('tag_id', $tagId)
            ->max('order_number') ?? -1;

        $entry = StudyPadEntry::create([
            'user_id' => $request->user()->id,
            'tag_id' => $tagId,
            'entry_type' => $validated['entry_type'] ?? 'text',
            'reference_id' => $validated['reference_id'] ?? null,
            'content' => $validated['content'] ?? '',
            'order_number' => $validated['order_number'] ?? ($maxOrder + 1),
            'indent_level' => $validated['indent_level'] ?? 0,
            'expand_content' => $validated['expand_content'] ?? true,
        ]);

        return $this->success($entry, 'StudyPad entry created', 201);
    }

    public function update(Request $request, string $entryId): JsonResponse
    {
        $entry = StudyPadEntry::where('user_id', $request->user()->id)
            ->where('id', $entryId)
            ->firstOrFail();

        $validated = $request->validate([
            'content' => ['sometimes', 'nullable', 'string'],
            'order_number' => ['sometimes', 'integer', 'min:0'],
            'indent_level' => ['sometimes', 'integer', 'min:0', 'max:2'],
            'expand_content' => ['sometimes', 'boolean'],
        ]);

        $entry->update($validated);

        return $this->success($entry->fresh(), 'StudyPad entry updated');
    }

    public function reorder(Request $request, string $tagId): JsonResponse
    {
        $validated = $request->validate([
            'ids' => ['required', 'array'],
            'ids.*' => ['required', 'uuid'],
        ]);

        foreach ($validated['ids'] as $idx => $id) {
            StudyPadEntry::where('user_id', $request->user()->id)
                ->where('tag_id', $tagId)
                ->where('id', $id)
                ->update(['order_number' => $idx]);
        }

        return $this->success(null, 'StudyPad entries reordered');
    }

    public function destroy(Request $request, string $entryId): JsonResponse
    {
        $entry = StudyPadEntry::where('user_id', $request->user()->id)
            ->where('id', $entryId)
            ->firstOrFail();

        $entry->update(['is_deleted' => true]);

        return $this->success(null, 'StudyPad entry deleted');
    }
}
