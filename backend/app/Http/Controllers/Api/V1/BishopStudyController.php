<?php

namespace App\Http\Controllers\Api\V1;

use App\Enums\ModuleType;
use App\Models\Module;
use App\Models\Verse;
use App\Services\Bishop\EusebianCanonService;
use App\Services\Bishop\NtvmrService;
use App\Services\Sword\SwordManager;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Cache;

/**
 * CrossWire Bishop Scholarly Study & BibleSync API Controller (`BS.1`–`BS.3`, `BS.5`).
 */
class BishopStudyController extends BaseApiController
{
    public function __construct(
        protected SwordManager $swordManager,
        protected NtvmrService $ntvmr,
        protected EusebianCanonService $eusebian,
    ) {}

    /**
     * BS.1 — Word-by-word Interlinear breakdown for a single verse (Language Assist).
     * GET /api/v1/verse-study/words?module=KJV&book=John&chapter=3&verse=16
     */
    public function verseWords(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'module' => ['sometimes', 'nullable', 'string', 'max:50'],
            'book' => ['required', 'string', 'max:20'],
            'chapter' => ['required', 'integer', 'min:1'],
            'verse' => ['required', 'integer', 'min:1'],
        ]);

        $moduleKey = $validated['module'] ?? 'KJV';
        $module = Module::where('key', $moduleKey)->where('is_installed', true)->first()
            ?? Module::where('type', ModuleType::Bible)->where('is_installed', true)->first();

        $rawXml = '';
        $plainText = '';

        if ($module && $this->swordManager->hasDataFiles($module)) {
            try {
                $res = $this->swordManager->readVerse($module, $validated['book'], (int) $validated['chapter'], (int) $validated['verse']);
                $rawXml = (string) ($res['raw'] ?? '');
                $plainText = trim((string) ($res['plain'] ?? strip_tags($res['html'] ?? '')));
            } catch (\Throwable) {
                // fallback
            }
        }

        if ($rawXml === '' && $plainText === '') {
            $dbVerse = Verse::when($module, fn ($q) => $q->where('module_id', $module->id))
                ->where('book_osis_id', $validated['book'])
                ->where('chapter_number', (int) $validated['chapter'])
                ->where('verse_number', (int) $validated['verse'])
                ->first();
            $rawXml = (string) ($dbVerse?->text_raw ?? '');
            $plainText = trim(strip_tags($rawXml));
        }

        $words = $this->extractInterlinearWords($rawXml, $plainText);

        return $this->success([
            'module_key' => $module?->key ?? $moduleKey,
            'book_osis_id' => $validated['book'],
            'chapter' => (int) $validated['chapter'],
            'verse' => (int) $validated['verse'],
            'reference' => config("bible.osis_to_name.{$validated['book']}", $validated['book'])
                . " {$validated['chapter']}:{$validated['verse']}",
            'plain_text' => $plainText,
            'words' => $words,
        ]);
    }

    /**
     * BS.2 — INTF NTVMR Witness Study (NT manuscripts list).
     * GET /api/v1/manuscripts/witnesses?osis=John.3.16&limit=40
     */
    public function witnesses(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'osis' => ['required', 'string', 'max:40'],
            'limit' => ['sometimes', 'integer', 'min:1', 'max:60'],
        ]);

        return $this->success($this->ntvmr->fetchWitnesses($validated['osis'], (int) ($validated['limit'] ?? 40)));
    }

    /**
     * BS.2 — INTF NTVMR CollateX SVG Variant Graph.
     * GET /api/v1/manuscripts/variant-graph?osis=John.3.16
     */
    public function variantGraph(Request $request): JsonResponse
    {
        $validated = $request->validate(['osis' => ['required', 'string', 'max:40']]);
        return $this->success($this->ntvmr->fetchCollation($validated['osis'], 'graph'));
    }

    /**
     * BS.2 — INTF NTVMR NA28/ECM Alignment Table.
     * GET /api/v1/manuscripts/alignment-table?osis=John.3.16
     */
    public function alignmentTable(Request $request): JsonResponse
    {
        $validated = $request->validate(['osis' => ['required', 'string', 'max:40']]);
        return $this->success($this->ntvmr->fetchCollation($validated['osis'], 'atable'));
    }

    /**
     * BS.2 — INTF NTVMR Digital ECM Apparatus URL.
     * GET /api/v1/manuscripts/decm?osis=John.3.16
     */
    public function digitalEcm(Request $request): JsonResponse
    {
        $validated = $request->validate(['osis' => ['required', 'string', 'max:40']]);
        return $this->success([
            'osis' => $validated['osis'],
            'nt_only' => !$this->ntvmr->isNewTestamentOsis($validated['osis']),
            'url' => $this->ntvmr->digitalEcmUrl($validated['osis']),
        ]);
    }

    /**
     * BS.2 — Allowlisted NTVMR diplomatic transcription proxy.
     * GET /api/v1/manuscripts/transcription?uri=https://ntvmr.uni-muenster.de/...
     */
    public function transcription(Request $request): JsonResponse
    {
        $validated = $request->validate(['uri' => ['required', 'url', 'max:1000']]);
        return $this->success($this->ntvmr->fetchTranscription($validated['uri']));
    }

    /**
     * BS.3 — Eusebian Canons chapter margin badges.
     * GET /api/v1/eusebian/chapter?book=Mark&chapter=1
     */
    public function eusebianChapter(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'book' => ['required', 'string', 'max:20'],
            'chapter' => ['required', 'integer', 'min:1'],
        ]);

        return $this->success([
            'book_osis_id' => $validated['book'],
            'chapter' => (int) $validated['chapter'],
            'markers' => $this->eusebian->chapterMarkers($validated['book'], (int) $validated['chapter']),
        ]);
    }

    /**
     * BS.3 — Eusebian Canons parallel Gospel passages for a verse.
     * GET /api/v1/eusebian/parallels?book=Mark&chapter=1&verse=1&module=KJV&context=0
     */
    public function eusebianParallels(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'book' => ['required', 'string', 'max:20'],
            'chapter' => ['required', 'integer', 'min:1'],
            'verse' => ['required', 'integer', 'min:1'],
            'module' => ['sometimes', 'nullable', 'string', 'max:50'],
            'context' => ['sometimes', 'integer', 'min:0', 'max:5'],
        ]);

        return $this->success($this->eusebian->parallelsForVerse(
            $validated['book'],
            (int) $validated['chapter'],
            (int) $validated['verse'],
            $validated['module'] ?? 'KJV',
            (int) ($validated['context'] ?? 0),
        ));
    }

    /**
     * BS.3 — Browse full Eusebian Canon Table I..X.
     * GET /api/v1/eusebian/tables/{roman}
     */
    public function eusebianTable(string $roman): JsonResponse
    {
        return $this->success($this->eusebian->tableEntries($roman));
    }

    /**
     * BS.5 — Room-based BibleSync Speaker Broadcast (navigation or chat).
     * POST /api/v1/biblesync/broadcast
     */
    public function bibleSyncBroadcast(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'passphrase' => ['required', 'string', 'min:1', 'max:100'],
            'user_name' => ['required', 'string', 'min:1', 'max:80'],
            'cmd' => ['required', 'string', 'in:nav,chat'],
            'osis_ref' => ['sometimes', 'nullable', 'string', 'max:60'],
            'module_key' => ['sometimes', 'nullable', 'string', 'max:50'],
            'message' => ['sometimes', 'nullable', 'string', 'max:500'],
        ]);

        $roomKey = 'biblesync_room_' . hash('sha256', trim($validated['passphrase']));
        $events = Cache::get($roomKey, []);

        $event = [
            'id' => uniqid('bsp_', true),
            'cmd' => $validated['cmd'],
            'user_name' => trim($validated['user_name']),
            'osis_ref' => $validated['osis_ref'] ?? null,
            'module_key' => $validated['module_key'] ?? 'KJV',
            'message' => $validated['message'] ?? null,
            'sent_at' => now()->toIso8601String(),
        ];

        // Deduplicate nav messages to top (Bishop bubble-to-top semantics)
        if ($event['cmd'] === 'nav' && $event['osis_ref']) {
            $events = array_values(array_filter(
                $events,
                fn ($e) => !($e['cmd'] === 'nav' && ($e['osis_ref'] ?? '') === $event['osis_ref'])
            ));
        }

        array_unshift($events, $event);
        $events = array_slice($events, 0, 50);
        Cache::put($roomKey, $events, now()->addMinutes(30));

        return $this->success($event, 'Broadcast sent', 201);
    }

    /**
     * BS.5 — Room-based BibleSync Audience Poll.
     * GET /api/v1/biblesync/poll?passphrase=BibleSync
     */
    public function bibleSyncPoll(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'passphrase' => ['required', 'string', 'min:1', 'max:100'],
        ]);

        $roomKey = 'biblesync_room_' . hash('sha256', trim($validated['passphrase']));
        $events = Cache::get($roomKey, []);

        return $this->success([
            'count' => count($events),
            'events' => $events,
        ]);
    }

    /**
     * Extract ordered word-by-word interlinear tokens from OSIS `<w>` tags (or plain text fallback).
     */
    private function extractInterlinearWords(string $rawXml, string $plainText): array
    {
        $words = [];
        if (preg_match_all('/<w\b([^>]*)>(.*?)<\/w>/is', $rawXml, $matches, PREG_SET_ORDER)) {
            $idx = 0;
            foreach ($matches as $m) {
                $attrs = $m[1];
                $surface = trim(strip_tags($m[2]));
                if ($surface === '') {
                    continue;
                }
                $strongs = [];
                if (preg_match('/lemma="([^"]+)"/i', $attrs, $lm)) {
                    if (preg_match_all('/strong:([HG]0?\d+)/i', $lm[1], $sm)) {
                        foreach ($sm[1] as $s) {
                            $u = strtoupper($s);
                            $strongs[] = $u[0] . (ltrim(substr($u, 1), '0') ?: '0');
                        }
                    }
                }
                $morph = preg_match('/morph="([^"]+)"/i', $attrs, $mm) ? trim($mm[1]) : null;
                $gloss = preg_match('/gloss="([^"]+)"/i', $attrs, $gm) ? trim($gm[1]) : null;

                $words[] = [
                    'index' => $idx++,
                    'text' => $surface,
                    'strongs' => array_values(array_unique($strongs)),
                    'morph' => $morph,
                    'gloss' => $gloss,
                ];
            }
        }

        if (empty($words) && $plainText !== '') {
            $idx = 0;
            foreach (preg_split('/\s+/', $plainText) ?: [] as $tok) {
                if ($tok !== '') {
                    $words[] = [
                        'index' => $idx++,
                        'text' => $tok,
                        'strongs' => [],
                        'morph' => null,
                        'gloss' => null,
                    ];
                }
            }
        }

        return $words;
    }
}
