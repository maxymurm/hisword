<?php

namespace App\Http\Controllers\Api\V1;

use App\Models\Workspace;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class WorkspaceController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $workspaces = Workspace::where('user_id', $request->user()->id)
            ->where('is_deleted', false)
            ->orderBy('order_number')
            ->orderBy('created_at')
            ->get();

        return $this->success($workspaces);
    }

    public function store(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'name' => ['required', 'string', 'max:120'],
            'workspace_color' => ['sometimes', 'nullable', 'string', 'max:20'],
            'contents_summary' => ['sometimes', 'nullable', 'string', 'max:500'],
            'settings_json' => ['sometimes', 'nullable', 'array'],
            'windows_json' => ['sometimes', 'nullable', 'array'],
            'label_overrides_json' => ['sometimes', 'nullable', 'array'],
        ]);

        $maxOrder = Workspace::where('user_id', $request->user()->id)->max('order_number') ?? -1;

        $workspace = Workspace::create([
            'user_id' => $request->user()->id,
            'name' => $validated['name'],
            'order_number' => $maxOrder + 1,
            'workspace_color' => $validated['workspace_color'] ?? '#4F46E5',
            'contents_summary' => $validated['contents_summary'] ?? null,
            'settings_json' => $validated['settings_json'] ?? [],
            'windows_json' => $validated['windows_json'] ?? [],
            'label_overrides_json' => $validated['label_overrides_json'] ?? [],
        ]);

        return $this->success($workspace, 'Workspace created', 201);
    }

    public function update(Request $request, string $id): JsonResponse
    {
        $workspace = Workspace::where('user_id', $request->user()->id)
            ->where('id', $id)
            ->firstOrFail();

        $validated = $request->validate([
            'name' => ['sometimes', 'string', 'max:120'],
            'order_number' => ['sometimes', 'integer', 'min:0'],
            'workspace_color' => ['sometimes', 'nullable', 'string', 'max:20'],
            'contents_summary' => ['sometimes', 'nullable', 'string', 'max:500'],
            'settings_json' => ['sometimes', 'nullable', 'array'],
            'windows_json' => ['sometimes', 'nullable', 'array'],
            'label_overrides_json' => ['sometimes', 'nullable', 'array'],
        ]);

        $workspace->update($validated);

        return $this->success($workspace->fresh(), 'Workspace updated');
    }

    public function clone(Request $request, string $id): JsonResponse
    {
        $source = Workspace::where('user_id', $request->user()->id)
            ->where('id', $id)
            ->where('is_deleted', false)
            ->firstOrFail();

        $maxOrder = Workspace::where('user_id', $request->user()->id)->max('order_number') ?? 0;

        $cloned = Workspace::create([
            'user_id' => $request->user()->id,
            'name' => $request->input('name', $source->name . ' (Copy)'),
            'order_number' => $maxOrder + 1,
            'workspace_color' => $source->workspace_color,
            'contents_summary' => $source->contents_summary,
            'settings_json' => $source->settings_json,
            'windows_json' => $source->windows_json,
            'label_overrides_json' => $source->label_overrides_json,
        ]);

        return $this->success($cloned, 'Workspace cloned', 201);
    }

    public function reorder(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'ids' => ['required', 'array'],
            'ids.*' => ['required', 'uuid'],
        ]);

        foreach ($validated['ids'] as $idx => $wsId) {
            Workspace::where('user_id', $request->user()->id)
                ->where('id', $wsId)
                ->update(['order_number' => $idx]);
        }

        return $this->success(null, 'Workspaces reordered');
    }

    public function destroy(Request $request, string $id): JsonResponse
    {
        $workspace = Workspace::where('user_id', $request->user()->id)
            ->where('id', $id)
            ->firstOrFail();

        $workspace->update(['is_deleted' => true]);

        return $this->success(null, 'Workspace deleted');
    }
}
