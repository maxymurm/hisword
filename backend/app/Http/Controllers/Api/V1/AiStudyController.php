<?php

namespace App\Http\Controllers\Api\V1;

use App\Models\AiStudyCache;
use App\Models\AiStudyPrompt;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class AiStudyController extends BaseApiController
{
    public function prompts(Request $request): JsonResponse
    {
        $prompts = AiStudyPrompt::where('user_id', $request->user()->id)
            ->orderBy('order_number')
            ->get();

        return $this->success($prompts);
    }

    public function storePrompt(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'name' => ['required', 'string', 'max:120'],
            'system_prompt' => ['sometimes', 'nullable', 'string'],
            'user_prompt_template' => ['required', 'string'],
            'order_number' => ['sometimes', 'integer', 'min:0'],
        ]);

        $prompt = AiStudyPrompt::create([
            'user_id' => $request->user()->id,
            'name' => $validated['name'],
            'system_prompt' => $validated['system_prompt'] ?? 'You are a careful biblical study assistant.',
            'user_prompt_template' => $validated['user_prompt_template'],
            'order_number' => $validated['order_number'] ?? 0,
        ]);

        return $this->success($prompt, 'AI prompt saved', 201);
    }

    public function destroyPrompt(Request $request, string $id): JsonResponse
    {
        AiStudyPrompt::where('user_id', $request->user()->id)->where('id', $id)->delete();

        return $this->success(null, 'AI prompt deleted');
    }

    public function cacheIndex(Request $request): JsonResponse
    {
        $query = AiStudyCache::where('user_id', $request->user()->id)
            ->orderByDesc('created_at');

        if ($request->filled('passage_ref')) {
            $query->where('passage_ref', $request->string('passage_ref'));
        }

        return $this->success($query->limit(100)->get());
    }

    public function storeCache(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'prompt_id' => ['sometimes', 'nullable', 'uuid'],
            'passage_ref' => ['required', 'string', 'max:120'],
            'module_key' => ['sometimes', 'string', 'max:64'],
            'provider' => ['sometimes', 'string', 'max:40'],
            'model' => ['sometimes', 'string', 'max:100'],
            'response_markdown' => ['required', 'string'],
        ]);

        $cached = AiStudyCache::create([
            'user_id' => $request->user()->id,
            'prompt_id' => $validated['prompt_id'] ?? null,
            'passage_ref' => $validated['passage_ref'],
            'module_key' => $validated['module_key'] ?? 'KJV',
            'provider' => $validated['provider'] ?? 'custom',
            'model' => $validated['model'] ?? '',
            'response_markdown' => $validated['response_markdown'],
        ]);

        return $this->success($cached, 'AI study response cached', 201);
    }
}
