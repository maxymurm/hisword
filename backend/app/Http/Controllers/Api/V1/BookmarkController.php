<?php

namespace App\Http\Controllers\Api\V1;

use App\Enums\SyncOperation;
use App\Models\Tag;
use App\Services\SyncService;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class BookmarkController extends BaseApiController
{
    public function __construct(
        protected SyncService $syncService,
    ) {}

    public function index(Request $request): JsonResponse
    {
        $query = $request->user()->bookmarks()->with(['folder', 'tags']);

        if ($folder = $request->query('folder_id')) {
            $query->where('folder_id', $folder);
        }
        if ($book = $request->query('book_osis_id')) {
            $query->where('book_osis_id', $book);
        }
        if ($module = $request->query('module_key') ?? $request->query('version')) {
            $query->where('module_key', $module);
        }

        return $this->paginated($query->orderBy('sort_order')->orderBy('created_at', 'desc'));
    }

    public function store(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'folder_id' => ['nullable', 'uuid', 'exists:bookmark_folders,id'],
            'book_osis_id' => ['required', 'string', 'max:20'],
            'chapter_number' => ['required', 'integer', 'min:1'],
            'verse_start' => ['required', 'integer', 'min:1'],
            'verse_end' => ['nullable', 'integer', 'min:1'],
            'module_key' => ['nullable', 'string', 'max:50'],
            'label' => ['nullable', 'string', 'max:500'],
            'description' => ['nullable', 'string'],
            'sort_order' => ['sometimes', 'integer'],
            'tag_ids' => ['sometimes', 'array'],
            'tag_ids.*' => ['uuid'],
            'label_ids' => ['sometimes', 'array'],
            'label_ids.*' => ['uuid'],
        ]);

        $tagIds = $validated['tag_ids'] ?? $validated['label_ids'] ?? null;
        unset($validated['tag_ids'], $validated['label_ids']);

        $bookmark = $request->user()->bookmarks()->create($validated);
        if (is_array($tagIds)) {
            $owned = Tag::where('user_id', $request->user()->id)->whereIn('id', $tagIds)->pluck('id')->all();
            $bookmark->tags()->sync($owned);
        }

        $this->syncService->recordCrudEvent(
            $request->user(),
            'bookmark',
            $bookmark->id,
            SyncOperation::Create,
            $bookmark->toArray(),
            (string) $request->header('X-Device-Id', 'web-api'),
        );

        return $this->success($bookmark->load(['folder', 'tags']), 'Bookmark created', 201);
    }

    public function show(Request $request, string $bookmark): JsonResponse
    {
        $bm = $request->user()->bookmarks()->with(['folder', 'tags'])->findOrFail($bookmark);

        return $this->success($bm);
    }

    public function update(Request $request, string $bookmark): JsonResponse
    {
        $bm = $request->user()->bookmarks()->findOrFail($bookmark);

        $validated = $request->validate([
            'folder_id' => ['nullable', 'uuid', 'exists:bookmark_folders,id'],
            'book_osis_id' => ['sometimes', 'string', 'max:20'],
            'chapter_number' => ['sometimes', 'integer', 'min:1'],
            'verse_start' => ['sometimes', 'integer', 'min:1'],
            'verse_end' => ['nullable', 'integer'],
            'module_key' => ['nullable', 'string', 'max:50'],
            'label' => ['nullable', 'string', 'max:500'],
            'description' => ['nullable', 'string'],
            'sort_order' => ['sometimes', 'integer'],
            'tag_ids' => ['sometimes', 'array'],
            'tag_ids.*' => ['uuid'],
            'label_ids' => ['sometimes', 'array'],
            'label_ids.*' => ['uuid'],
        ]);

        $tagIds = $validated['tag_ids'] ?? $validated['label_ids'] ?? null;
        unset($validated['tag_ids'], $validated['label_ids']);

        $bm->update($validated);
        if (is_array($tagIds)) {
            $owned = Tag::where('user_id', $request->user()->id)->whereIn('id', $tagIds)->pluck('id')->all();
            $bm->tags()->sync($owned);
        }

        $this->syncService->recordCrudEvent(
            $request->user(),
            'bookmark',
            $bm->id,
            SyncOperation::Update,
            $bm->fresh()->toArray(),
            (string) $request->header('X-Device-Id', 'web-api'),
        );

        return $this->success($bm->fresh()->load(['folder', 'tags']), 'Bookmark updated');
    }

    public function destroy(Request $request, string $bookmark): JsonResponse
    {
        $bm = $request->user()->bookmarks()->findOrFail($bookmark);
        $bm->syncDelete();
        $this->syncService->recordCrudEvent(
            $request->user(),
            'bookmark',
            $bm->id,
            SyncOperation::Delete,
            [],
            (string) $request->header('X-Device-Id', 'web-api'),
        );

        return $this->success(null, 'Bookmark deleted');
    }
}
