<?php

namespace App\Http\Controllers\Api\V1;

use App\Enums\SyncOperation;
use App\Models\Tag;
use App\Services\SyncService;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class NoteController extends BaseApiController
{
    public function __construct(
        protected SyncService $syncService,
    ) {}

    public function index(Request $request): JsonResponse
    {
        $query = $request->user()->notes()->with('tags');

        if ($book = $request->query('book_osis_id')) {
            $query->where('book_osis_id', $book);
        }
        if ($module = $request->query('module_key') ?? $request->query('version')) {
            $query->where('module_key', $module);
        }
        if ($request->has('note_file_id')) {
            $nf = $request->query('note_file_id');
            if ($nf === '' || $nf === 'null' || $nf === null) {
                $query->whereNull('note_file_id');
            } else {
                $query->where('note_file_id', $nf);
            }
        }

        return $this->paginated($query->orderBy('created_at', 'desc'));
    }

    public function store(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'book_osis_id' => ['required', 'string', 'max:20'],
            'chapter_number' => ['required', 'integer', 'min:0'],
            'verse_start' => ['required', 'integer', 'min:0'],
            'verse_end' => ['nullable', 'integer', 'min:0'],
            'module_key' => ['nullable', 'string', 'max:50'],
            'title' => ['nullable', 'string', 'max:500'],
            'content' => ['required', 'string'],
            'content_format' => ['sometimes', 'string', 'in:markdown,html'],
            'is_public' => ['sometimes', 'boolean'],
            'note_file_id' => ['sometimes', 'nullable', 'uuid'],
            'tag_ids' => ['sometimes', 'array'],
            'tag_ids.*' => ['uuid'],
        ]);

        $tagIds = $validated['tag_ids'] ?? null;
        unset($validated['tag_ids']);

        $note = $request->user()->notes()->create($validated);
        if (is_array($tagIds)) {
            $owned = Tag::where('user_id', $request->user()->id)->whereIn('id', $tagIds)->pluck('id')->all();
            $note->tags()->sync($owned);
        }

        $this->syncService->recordCrudEvent(
            $request->user(),
            'note',
            $note->id,
            SyncOperation::Create,
            $note->toArray(),
            (string) $request->header('X-Device-Id', 'web-api'),
        );

        return $this->success($note->fresh()->load('tags'), 'Note created', 201);
    }

    public function show(Request $request, string $note): JsonResponse
    {
        return $this->success($request->user()->notes()->with('tags')->findOrFail($note));
    }

    public function update(Request $request, string $note): JsonResponse
    {
        $n = $request->user()->notes()->findOrFail($note);

        $validated = $request->validate([
            'title' => ['nullable', 'string', 'max:500'],
            'content' => ['sometimes', 'string'],
            'content_format' => ['sometimes', 'string', 'in:markdown,html'],
            'is_public' => ['sometimes', 'boolean'],
            'tag_ids' => ['sometimes', 'array'],
            'tag_ids.*' => ['uuid'],
        ]);

        $tagIds = $validated['tag_ids'] ?? null;
        unset($validated['tag_ids']);

        $n->update($validated);
        if (is_array($tagIds)) {
            $owned = Tag::where('user_id', $request->user()->id)->whereIn('id', $tagIds)->pluck('id')->all();
            $n->tags()->sync($owned);
        }

        $this->syncService->recordCrudEvent(
            $request->user(),
            'note',
            $n->id,
            SyncOperation::Update,
            $n->fresh()->toArray(),
            (string) $request->header('X-Device-Id', 'web-api'),
        );

        return $this->success($n->fresh()->load('tags'), 'Note updated');
    }

    public function destroy(Request $request, string $note): JsonResponse
    {
        $n = $request->user()->notes()->findOrFail($note);
        $n->syncDelete();
        $this->syncService->recordCrudEvent(
            $request->user(),
            'note',
            $n->id,
            SyncOperation::Delete,
            [],
            (string) $request->header('X-Device-Id', 'web-api'),
        );

        return $this->success(null, 'Note deleted');
    }
}
