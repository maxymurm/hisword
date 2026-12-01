<?php

namespace App\Http\Controllers\Api\V1;

use App\Models\Module;
use App\Models\UserModule;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class UserModuleController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $items = UserModule::where('user_id', $request->user()->id)
            ->with('module')
            ->orderByDesc('is_favorite')
            ->orderBy('sort_order')
            ->get();

        return $this->success($items);
    }

    public function download(Request $request, Module $module): JsonResponse
    {
        $record = UserModule::firstOrCreate(
            ['user_id' => $request->user()->id, 'module_id' => $module->id],
            ['sort_order' => UserModule::where('user_id', $request->user()->id)->count()]
        );

        if ($record->wasRecentlyCreated) {
            $module->increment('download_count');
        }

        return $this->success($record->load('module'), 'Version saved to library', 201);
    }

    public function remove(Request $request, Module $module): JsonResponse
    {
        UserModule::where('user_id', $request->user()->id)
            ->where('module_id', $module->id)
            ->delete();

        return $this->success(null, 'Version removed from library');
    }

    public function favorite(Request $request, Module $module): JsonResponse
    {
        $record = UserModule::firstOrCreate(
            ['user_id' => $request->user()->id, 'module_id' => $module->id]
        );
        $record->update(['is_favorite' => !$record->is_favorite]);

        return $this->success($record->fresh()->load('module'), 'Favorite toggled');
    }

    public function reorder(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'module_ids' => ['required', 'array', 'min:1'],
            'module_ids.*' => ['string', 'exists:modules,id'],
        ]);

        foreach ($validated['module_ids'] as $index => $moduleId) {
            UserModule::where('user_id', $request->user()->id)
                ->where('module_id', $moduleId)
                ->update(['sort_order' => $index]);
        }

        return $this->success(null, 'Order updated');
    }

    public function markRead(Request $request, Module $module): JsonResponse
    {
        $record = UserModule::updateOrCreate(
            ['user_id' => $request->user()->id, 'module_id' => $module->id],
            ['last_read_at' => now()]
        );

        return $this->success($record->load('module'), 'Last read updated');
    }
}
