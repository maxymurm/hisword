<?php

namespace App\Http\Controllers\Api\V1;

use App\Enums\HighlightColor;
use App\Enums\SyncOperation;
use App\Models\Bookmark;
use App\Models\Highlight;
use App\Models\Note;
use App\Models\Tag;
use App\Services\SyncService;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Validation\Rule;

class MarkerBatchController extends BaseApiController
{
    public function __construct(
        protected SyncService $syncService,
    ) {}

    /**
     * POST /api/v1/markers/batch
     */
    public function batchStore(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'items' => ['required', 'array', 'min:1', 'max:100'],
            'items.*.type' => ['required', 'string', 'in:bookmark,highlight,note'],
            'items.*.book_osis_id' => ['required', 'string', 'max:20'],
            'items.*.chapter_number' => ['required', 'integer', 'min:1'],
            'items.*.verse_start' => ['sometimes', 'integer', 'min:1'],
            'items.*.verse_number' => ['sometimes', 'integer', 'min:1'],
            'items.*.verse_end' => ['nullable', 'integer', 'min:1'],
            'items.*.module_key' => ['nullable', 'string', 'max:50'],
            'items.*.label' => ['nullable', 'string', 'max:255'],
            'items.*.title' => ['nullable', 'string', 'max:255'],
            'items.*.content' => ['nullable', 'string'],
            'items.*.color' => ['nullable', Rule::enum(HighlightColor::class)],
            'items.*.tag_ids' => ['sometimes', 'array'],
            'items.*.tag_ids.*' => ['uuid'],
        ]);

        $user = $request->user();
        $deviceId = (string) $request->header('X-Device-Id', 'web-api');
        $created = [];

        foreach ($validated['items'] as $item) {
            $verse = $item['verse_start'] ?? $item['verse_number'] ?? 1;
            $moduleKey = $item['module_key'] ?? 'KJV';

            $model = match ($item['type']) {
                'bookmark' => $user->bookmarks()->create([
                    'book_osis_id' => $item['book_osis_id'],
                    'chapter_number' => $item['chapter_number'],
                    'verse_start' => $verse,
                    'verse_end' => $item['verse_end'] ?? $verse,
                    'module_key' => $moduleKey,
                    'label' => $item['label'] ?? '',
                ]),
                'highlight' => $user->highlights()->create([
                    'book_osis_id' => $item['book_osis_id'],
                    'chapter_number' => $item['chapter_number'],
                    'verse_number' => $verse,
                    'verse_end' => $item['verse_end'] ?? null,
                    'color' => $item['color'] ?? HighlightColor::Yellow->value,
                    'module_key' => $moduleKey,
                ]),
                'note' => $user->notes()->create([
                    'book_osis_id' => $item['book_osis_id'],
                    'chapter_number' => $item['chapter_number'],
                    'verse_start' => $verse,
                    'verse_end' => $item['verse_end'] ?? $verse,
                    'module_key' => $moduleKey,
                    'title' => $item['title'] ?? '',
                    'content' => $item['content'] ?? '',
                ]),
            };

            if (!empty($item['tag_ids'])) {
                $validTagIds = Tag::where('user_id', $user->id)
                    ->whereIn('id', $item['tag_ids'])
                    ->pluck('id')
                    ->all();
                $model->tags()->syncWithoutDetaching($validTagIds);
            }

            $this->syncService->recordCrudEvent(
                $user,
                $item['type'],
                $model->id,
                SyncOperation::Create,
                $model->toArray(),
                $deviceId,
            );

            $created[] = [
                'type' => $item['type'],
                'item' => $model->load('tags'),
            ];
        }

        return $this->success(['created' => $created, 'count' => count($created)], 'Batch markers created', 201);
    }

    /**
     * DELETE /api/v1/markers/batch
     */
    public function batchDestroy(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'items' => ['required', 'array', 'min:1', 'max:100'],
            'items.*.type' => ['required', 'string', 'in:bookmark,highlight,note'],
            'items.*.id' => ['required', 'uuid'],
        ]);

        $user = $request->user();
        $deviceId = (string) $request->header('X-Device-Id', 'web-api');
        $deleted = 0;

        foreach ($validated['items'] as $entry) {
            $model = $this->findOwnedMarker($user->id, $entry['type'], $entry['id']);
            if ($model) {
                $model->syncDelete();
                $this->syncService->recordCrudEvent(
                    $user,
                    $entry['type'],
                    $model->id,
                    SyncOperation::Delete,
                    [],
                    $deviceId,
                );
                $deleted++;
            }
        }

        return $this->success(['deleted' => $deleted], 'Batch markers deleted');
    }

    /**
     * POST /api/v1/markers/{type}/{id}/labels/{label}
     */
    public function attachLabel(Request $request, string $type, string $id, Tag $label): JsonResponse
    {
        $user = $request->user();
        if ($label->user_id !== $user->id || $label->is_deleted) {
            return $this->error('Label not found', 404);
        }

        $model = $this->findOwnedMarker($user->id, $type, $id);
        if (!$model) {
            return $this->error('Marker not found', 404);
        }

        $model->tags()->syncWithoutDetaching([$label->id]);

        return $this->success($model->load('tags'), 'Label attached');
    }

    /**
     * DELETE /api/v1/markers/{type}/{id}/labels/{label}
     */
    public function detachLabel(Request $request, string $type, string $id, Tag $label): JsonResponse
    {
        $user = $request->user();
        if ($label->user_id !== $user->id) {
            return $this->error('Label not found', 404);
        }

        $model = $this->findOwnedMarker($user->id, $type, $id);
        if (!$model) {
            return $this->error('Marker not found', 404);
        }

        $model->tags()->detach($label->id);

        return $this->success($model->load('tags'), 'Label detached');
    }

    private function findOwnedMarker(string $userId, string $type, string $id): Bookmark|Highlight|Note|null
    {
        return match ($type) {
            'bookmark' => Bookmark::where('user_id', $userId)->find($id),
            'highlight' => Highlight::where('user_id', $userId)->find($id),
            'note' => Note::where('user_id', $userId)->find($id),
            default => null,
        };
    }
}
