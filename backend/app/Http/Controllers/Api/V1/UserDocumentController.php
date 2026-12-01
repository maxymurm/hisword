<?php

namespace App\Http\Controllers\Api\V1;

use App\Models\UserDocument;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Str;

class UserDocumentController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $docs = UserDocument::where('user_id', $request->user()->id)
            ->where('is_deleted', false)
            ->orderByDesc('updated_at')
            ->get();

        return $this->success($docs);
    }

    public function store(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'title' => ['required', 'string', 'max:200'],
            'slug' => ['sometimes', 'string', 'max:120'],
            'description' => ['sometimes', 'nullable', 'string'],
            'format' => ['sometimes', 'string', 'in:markdown,html,osis'],
            'pages_json' => ['sometimes', 'nullable', 'array'],
        ]);

        $slug = $validated['slug'] ?? (Str::slug($validated['title']) . '-' . Str::lower(Str::random(4)));

        $doc = UserDocument::create([
            'user_id' => $request->user()->id,
            'slug' => $slug,
            'title' => $validated['title'],
            'description' => $validated['description'] ?? null,
            'format' => $validated['format'] ?? 'markdown',
            'pages_json' => $validated['pages_json'] ?? [],
        ]);

        return $this->success($doc, 'User document created', 201);
    }

    public function update(Request $request, string $id): JsonResponse
    {
        $doc = UserDocument::where('user_id', $request->user()->id)
            ->where('id', $id)
            ->firstOrFail();

        $validated = $request->validate([
            'title' => ['sometimes', 'string', 'max:200'],
            'description' => ['sometimes', 'nullable', 'string'],
            'format' => ['sometimes', 'string', 'in:markdown,html,osis'],
            'pages_json' => ['sometimes', 'nullable', 'array'],
        ]);

        $doc->update($validated);

        return $this->success($doc->fresh(), 'User document updated');
    }

    public function destroy(Request $request, string $id): JsonResponse
    {
        $doc = UserDocument::where('user_id', $request->user()->id)
            ->where('id', $id)
            ->firstOrFail();

        $doc->update(['is_deleted' => true]);

        return $this->success(null, 'User document deleted');
    }
}
