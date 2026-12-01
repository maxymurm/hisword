<?php

namespace App\Http\Controllers\Api\V1;

use App\Models\Note;
use App\Models\NoteFile;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class NoteFileController extends BaseApiController
{
    /**
     * List all Note Files (plus Standard Note File count).
     * GET /api/v1/note-files
     */
    public function index(Request $request): JsonResponse
    {
        $userId = $request->user()->id;

        $files = NoteFile::where('user_id', $userId)
            ->where('is_deleted', false)
            ->withCount(['notes' => fn ($q) => $q->where('is_deleted', false)])
            ->orderBy('title')
            ->get();

        $standardCount = Note::where('user_id', $userId)
            ->where('is_deleted', false)
            ->whereNull('note_file_id')
            ->count();

        return $this->success([
            'standard_notes_count' => $standardCount,
            'note_files' => $files,
        ]);
    }

    /**
     * Create a new named Note File.
     * POST /api/v1/note-files
     */
    public function store(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'title' => ['required', 'string', 'max:160'],
        ]);

        $userId = $request->user()->id;
        $exists = NoteFile::where('user_id', $userId)
            ->where('is_deleted', false)
            ->whereRaw('LOWER(title) = ?', [mb_strtolower(trim($validated['title']))])
            ->exists();

        if ($exists) {
            return $this->error('A note file with this title already exists.', 422);
        }

        $file = NoteFile::create([
            'user_id' => $userId,
            'title' => trim($validated['title']),
        ]);

        return $this->success($file, 'Note file created', 201);
    }

    /**
     * Rename a Note File.
     * PUT /api/v1/note-files/{noteFile}
     */
    public function update(Request $request, NoteFile $noteFile): JsonResponse
    {
        if ($noteFile->user_id !== $request->user()->id) {
            return $this->error('Forbidden', 403);
        }

        $validated = $request->validate([
            'title' => ['required', 'string', 'max:160'],
        ]);

        $noteFile->update(['title' => trim($validated['title'])]);

        return $this->success($noteFile);
    }

    /**
     * Soft-delete a Note File and cascade soft-delete its notes.
     * DELETE /api/v1/note-files/{noteFile}
     */
    public function destroy(Request $request, NoteFile $noteFile): JsonResponse
    {
        if ($noteFile->user_id !== $request->user()->id) {
            return $this->error('Forbidden', 403);
        }

        Note::where('user_id', $request->user()->id)
            ->where('note_file_id', $noteFile->id)
            ->update(['is_deleted' => true]);

        $noteFile->update(['is_deleted' => true]);

        return $this->success(['deleted' => true]);
    }
}
