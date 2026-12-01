<?php

namespace App\Http\Controllers\Api\V1;

use App\Models\EditorialDevotional;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class EditorialDevotionalController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $query = EditorialDevotional::where('is_published', true);
        if ($lang = $request->query('language')) {
            $query->where('language', $lang);
        }

        return $this->paginated($query->orderByDesc('publish_date'));
    }

    public function today(Request $request): JsonResponse
    {
        $lang = (string) $request->query('language', 'en');
        $entry = EditorialDevotional::where('is_published', true)
            ->where('language', $lang)
            ->whereDate('publish_date', now()->toDateString())
            ->first()
            ?? EditorialDevotional::where('is_published', true)
                ->where('language', $lang)
                ->orderByDesc('publish_date')
                ->first();

        return $this->success($entry);
    }

    public function show(string $slug): JsonResponse
    {
        $entry = EditorialDevotional::where('slug', $slug)
            ->where('is_published', true)
            ->firstOrFail();

        return $this->success($entry);
    }
}
