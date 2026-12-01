<?php

namespace App\Http\Controllers\Api\V1;

use App\Enums\SyncOperation;
use App\Models\ProgressMarkHistory;
use App\Services\SyncService;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class PinController extends BaseApiController
{
    public function __construct(
        protected SyncService $syncService,
    ) {}

    public function index(Request $request): JsonResponse
    {
        $pins = $request->user()->pins()
            ->orderBy('sort_order')
            ->orderBy('created_at', 'desc')
            ->get();

        return $this->success($pins);
    }

    public function store(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'preset_id' => ['nullable', 'integer', 'min:0', 'max:4'],
            'book_osis_id' => ['required', 'string', 'max:20'],
            'chapter_number' => ['required', 'integer', 'min:1'],
            'verse_number' => ['required', 'integer', 'min:1'],
            'module_key' => ['required', 'string', 'max:50'],
            'label' => ['nullable', 'string', 'max:255'],
            'sort_order' => ['sometimes', 'integer'],
        ]);

        $user = $request->user();
        $deviceId = (string) $request->header('X-Device-Id', 'web-api');

        if (isset($validated['preset_id'])) {
            $existing = $user->pins()->where('preset_id', $validated['preset_id'])->first();
            if ($existing) {
                ProgressMarkHistory::create([
                    'user_id' => $user->id,
                    'pin_id' => $existing->id,
                    'book_osis_id' => $existing->book_osis_id,
                    'chapter_number' => $existing->chapter_number,
                    'verse_number' => $existing->verse_number,
                    'module_key' => $existing->module_key,
                    'recorded_at' => now(),
                ]);
                $existing->update($validated);
                $this->syncService->recordCrudEvent($user, 'pin', $existing->id, SyncOperation::Update, $existing->fresh()->toArray(), $deviceId);

                return $this->success($existing->fresh(), 'Pin updated');
            }
        }

        $pin = $user->pins()->create($validated);
        $this->syncService->recordCrudEvent($user, 'pin', $pin->id, SyncOperation::Create, $pin->toArray(), $deviceId);

        return $this->success($pin, 'Pin created', 201);
    }

    public function show(Request $request, string $pin): JsonResponse
    {
        return $this->success($request->user()->pins()->with('history')->findOrFail($pin));
    }

    public function history(Request $request, string $pin): JsonResponse
    {
        $p = $request->user()->pins()->findOrFail($pin);

        return $this->success($p->history()->limit(50)->get());
    }

    public function update(Request $request, string $pin): JsonResponse
    {
        $p = $request->user()->pins()->findOrFail($pin);

        $validated = $request->validate([
            'preset_id' => ['sometimes', 'nullable', 'integer', 'min:0', 'max:4'],
            'book_osis_id' => ['sometimes', 'string', 'max:20'],
            'chapter_number' => ['sometimes', 'integer', 'min:1'],
            'verse_number' => ['sometimes', 'integer', 'min:1'],
            'module_key' => ['sometimes', 'string', 'max:50'],
            'label' => ['nullable', 'string', 'max:255'],
            'sort_order' => ['sometimes', 'integer'],
        ]);

        $moved = isset($validated['book_osis_id']) || isset($validated['chapter_number']) || isset($validated['verse_number']);
        if ($moved) {
            ProgressMarkHistory::create([
                'user_id' => $request->user()->id,
                'pin_id' => $p->id,
                'book_osis_id' => $p->book_osis_id,
                'chapter_number' => $p->chapter_number,
                'verse_number' => $p->verse_number,
                'module_key' => $p->module_key,
                'recorded_at' => now(),
            ]);
        }

        $p->update($validated);
        $this->syncService->recordCrudEvent(
            $request->user(),
            'pin',
            $p->id,
            SyncOperation::Update,
            $p->fresh()->toArray(),
            (string) $request->header('X-Device-Id', 'web-api'),
        );

        return $this->success($p->fresh(), 'Pin updated');
    }

    public function destroy(Request $request, string $pin): JsonResponse
    {
        $p = $request->user()->pins()->findOrFail($pin);
        $p->syncDelete();
        $this->syncService->recordCrudEvent(
            $request->user(),
            'pin',
            $p->id,
            SyncOperation::Delete,
            [],
            (string) $request->header('X-Device-Id', 'web-api'),
        );

        return $this->success(null, 'Pin deleted');
    }
}
