<?php

namespace App\Http\Controllers\Api\V1;

use App\Enums\HighlightColor;
use App\Enums\SyncOperation;
use App\Models\Tag;
use App\Services\SyncService;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Validation\Rule;

class HighlightController extends BaseApiController
{
    public function __construct(
        protected SyncService $syncService,
    ) {}

    public function index(Request $request): JsonResponse
    {
        $query = $request->user()->highlights()->with('tags');

        if ($color = $request->query('color')) {
            $query->where('color', $color);
        }
        if ($book = $request->query('book_osis_id')) {
            $query->where('book_osis_id', $book);
        }
        if ($module = $request->query('module_key') ?? $request->query('version')) {
            $query->where('module_key', $module);
        }

        return $this->paginated($query->orderBy('created_at', 'desc'));
    }

    public function store(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'book_osis_id' => ['required', 'string', 'max:20'],
            'chapter_number' => ['required', 'integer', 'min:1'],
            'verse_number' => ['required', 'integer', 'min:1'],
            'verse_end' => ['nullable', 'integer', 'min:1'],
            'color' => ['required', Rule::enum(HighlightColor::class)],
            'module_key' => ['nullable', 'string', 'max:50'],
            'text_range_start' => ['nullable', 'integer'],
            'text_range_end' => ['nullable', 'integer'],
            'tag_ids' => ['sometimes', 'array'],
            'tag_ids.*' => ['uuid'],
        ]);

        $tagIds = $validated['tag_ids'] ?? null;
        unset($validated['tag_ids']);

        $highlight = $request->user()->highlights()->create($validated);
        if (is_array($tagIds)) {
            $owned = Tag::where('user_id', $request->user()->id)->whereIn('id', $tagIds)->pluck('id')->all();
            $highlight->tags()->sync($owned);
        }

        $this->syncService->recordCrudEvent(
            $request->user(),
            'highlight',
            $highlight->id,
            SyncOperation::Create,
            $highlight->toArray(),
            (string) $request->header('X-Device-Id', 'web-api'),
        );

        return $this->success($highlight->load('tags'), 'Highlight created', 201);
    }

    public function show(Request $request, string $highlight): JsonResponse
    {
        return $this->success($request->user()->highlights()->with('tags')->findOrFail($highlight));
    }

    public function update(Request $request, string $highlight): JsonResponse
    {
        $h = $request->user()->highlights()->findOrFail($highlight);

        $validated = $request->validate([
            'color' => ['sometimes', Rule::enum(HighlightColor::class)],
            'verse_end' => ['nullable', 'integer', 'min:1'],
            'text_range_start' => ['nullable', 'integer'],
            'text_range_end' => ['nullable', 'integer'],
            'tag_ids' => ['sometimes', 'array'],
            'tag_ids.*' => ['uuid'],
        ]);

        $tagIds = $validated['tag_ids'] ?? null;
        unset($validated['tag_ids']);

        $h->update($validated);
        if (is_array($tagIds)) {
            $owned = Tag::where('user_id', $request->user()->id)->whereIn('id', $tagIds)->pluck('id')->all();
            $h->tags()->sync($owned);
        }

        $this->syncService->recordCrudEvent(
            $request->user(),
            'highlight',
            $h->id,
            SyncOperation::Update,
            $h->fresh()->toArray(),
            (string) $request->header('X-Device-Id', 'web-api'),
        );

        return $this->success($h->fresh()->load('tags'), 'Highlight updated');
    }

    public function destroy(Request $request, string $highlight): JsonResponse
    {
        $h = $request->user()->highlights()->findOrFail($highlight);
        $h->syncDelete();
        $this->syncService->recordCrudEvent(
            $request->user(),
            'highlight',
            $h->id,
            SyncOperation::Delete,
            [],
            (string) $request->header('X-Device-Id', 'web-api'),
        );

        return $this->success(null, 'Highlight deleted');
    }
}
