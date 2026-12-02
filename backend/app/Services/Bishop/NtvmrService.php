<?php

namespace App\Services\Bishop;

use Illuminate\Support\Facades\Cache;
use Illuminate\Support\Facades\Http;

/**
 * CrossWire Bishop INTF / NTVMR (New Testament Virtual Manuscript Room) integration (`BS.2`).
 * Proxies and caches Münster NTVMR XML/SVG/HTML responses cleanly without browser CORS issues.
 */
class NtvmrService
{
    private const BASE_URL = 'https://ntvmr.uni-muenster.de/community/vmr/api';

    private const NT_BOOKS = [
        'Matt', 'Mark', 'Luke', 'John', 'Acts', 'Rom', '1Cor', '2Cor', 'Gal', 'Eph',
        'Phil', 'Col', '1Thess', '2Thess', '1Tim', '2Tim', 'Titus', 'Phlm', 'Heb',
        'Jas', '1Pet', '2Pet', '1John', '2John', '3John', 'Jude', 'Rev',
    ];

    public function isNewTestamentOsis(string $osis): bool
    {
        $book = explode('.', trim($osis))[0] ?? '';
        return in_array($book, self::NT_BOOKS, true);
    }

    /**
     * Fetch list of NT manuscripts witnessing a given OSIS verse (e.g. `John.3.16`).
     */
    public function fetchWitnesses(string $osis, int $limit = 40): array
    {
        if (!$this->isNewTestamentOsis($osis)) {
            return [
                'osis' => $osis,
                'nt_only' => true,
                'message' => 'INTF NTVMR Witness Study covers New Testament manuscripts only (Matthew–Revelation).',
                'manuscripts' => [],
                'attribution' => 'Courtesy of Institut für Neutestamentliche Textforschung (INTF)',
            ];
        }

        $cacheKey = 'ntvmr_witnesses_' . md5("{$osis}:{$limit}");

        return Cache::remember($cacheKey, now()->addHours(24), function () use ($osis, $limit) {
            try {
                $response = Http::asForm()
                    ->timeout(15)
                    ->post(self::BASE_URL . '/metadata/liste/search/', [
                        'biblicalContent' => $osis,
                        'detail' => 'page',
                        'limit' => min(60, max(1, $limit)),
                    ]);

                if (!$response->successful()) {
                    return [
                        'osis' => $osis,
                        'error' => 'NTVMR service returned HTTP ' . $response->status(),
                        'manuscripts' => [],
                        'attribution' => 'Courtesy of Institut für Neutestamentliche Textforschung (INTF)',
                    ];
                }

                return [
                    'osis' => $osis,
                    'manuscripts' => $this->parseWitnessXml($response->body()),
                    'attribution' => 'Courtesy of Institut für Neutestamentliche Textforschung (INTF)',
                ];
            } catch (\Throwable $e) {
                return [
                    'osis' => $osis,
                    'error' => 'Unable to reach NTVMR: ' . $e->getMessage(),
                    'manuscripts' => [],
                    'attribution' => 'Courtesy of Institut für Neutestamentliche Textforschung (INTF)',
                ];
            }
        });
    }

    /**
     * Parse NTVMR `<manuscript>` XML payload into structured JSON (unit-testable offline).
     */
    public function parseWitnessXml(string $xmlString): array
    {
        $trimmed = trim($xmlString);
        if ($trimmed === '') {
            return [];
        }

        $prev = libxml_use_internal_errors(true);
        $xml = simplexml_load_string($trimmed);
        libxml_clear_errors();
        libxml_use_internal_errors($prev);

        if ($xml === false) {
            return [];
        }

        $nodes = $xml->xpath('//manuscript') ?: [];
        $manuscripts = [];

        foreach ($nodes as $ms) {
            $docId = (string) ($ms['docID'] ?? '');
            $gaRaw = (string) ($ms['gaNum'] ?? '');
            $gaShort = trim((string) preg_replace('/\([^)]*\)/', '', $gaRaw));
            $century = trim((string) ($ms->originYear ?? ''));

            $pages = [];
            foreach ($ms->page as $page) {
                $pageId = (string) ($page['pageID'] ?? '');
                $folio = (string) ($page['folio'] ?? '');
                $content = (string) ($page['biblicalContent'] ?? '');
                $thumbUrl = isset($page->image['thumbURL']) ? (string) $page->image['thumbURL'] : null;
                $viewUrl = isset($page->image['viewURL']) ? (string) $page->image['viewURL'] : null;
                $transUrl = isset($page->transcription['uri']) ? (string) $page->transcription['uri'] : null;

                $pages[] = [
                    'page_id' => $pageId,
                    'folio' => $folio,
                    'biblical_content' => $content,
                    'thumb_url' => $thumbUrl,
                    'view_url' => $viewUrl,
                    'transcription_url' => $transUrl,
                    'workspace_url' => ($docId && $pageId)
                        ? "https://ntvmr.uni-muenster.de/manuscript-workspace?docID={$docId}&pageID={$pageId}"
                        : null,
                ];
            }

            $manuscripts[] = [
                'doc_id' => $docId,
                'ga_num' => $gaShort ?: $gaRaw,
                'ga_full' => $gaRaw,
                'century' => $century,
                'pages' => $pages,
            ];
        }

        return $manuscripts;
    }

    /**
     * Fetch CollateX SVG Variant Graph (`format=graph`) or Word Alignment Table (`format=atable`).
     */
    public function fetchCollation(string $osis, string $format = 'graph'): array
    {
        if (!$this->isNewTestamentOsis($osis)) {
            return [
                'osis' => $osis,
                'format' => $format,
                'nt_only' => true,
                'html' => '<p>Variant Study is available for New Testament verses only (Matthew–Revelation).</p>',
            ];
        }

        $isTable = $format === 'atable';
        $cacheKey = 'ntvmr_collate_' . md5("{$osis}:{$format}");

        return Cache::remember($cacheKey, now()->addHours(24), function () use ($osis, $format, $isTable) {
            $payload = [
                'baseText' => $isTable ? 'NA28' : 'ECM',
                'indexContent' => $osis,
                'extraVerses' => 0,
                'documentGroupID' => 22,
                'ignorePunctuation' => 'true',
                'ignoreSupplied' => 'true',
                'ignoreUnclear' => 'true',
                'ignoreAccents' => 'true',
                'lang' => 'grc',
                'preferUser' => '',
                'regUserID' => 'intfadmin',
                'format' => $isTable ? 'atable' : 'graph',
            ];
            if ($isTable) {
                $payload['loadModule'] = 'ECM';
            }

            try {
                $response = Http::asForm()->timeout(20)->post(self::BASE_URL . '/collate/', $payload);
                return [
                    'osis' => $osis,
                    'format' => $format,
                    'html' => $response->successful()
                        ? $this->sanitizeExternalHtml($response->body())
                        : '<p>NTVMR collation unavailable (HTTP ' . $response->status() . ').</p>',
                ];
            } catch (\Throwable $e) {
                return [
                    'osis' => $osis,
                    'format' => $format,
                    'error' => $e->getMessage(),
                    'html' => '<p>Unable to load NTVMR collation right now.</p>',
                ];
            }
        });
    }

    /**
     * Build Bishop's exact Digital ECM apparatus URL.
     */
    public function digitalEcmUrl(string $osis): string
    {
        return self::BASE_URL
            . '/variant/apparatus/get/?segmentGroupID=-5&collapseByz=false&collapseA=false'
            . '&format=html&witnessDelimiter=.%20&includeBaseline=1010100&cleanHands=true'
            . '&indexContent=' . urlencode($osis);
    }

    /**
     * Strictly allowlisted proxy for NTVMR diplomatic transcriptions.
     */
    public function fetchTranscription(string $uri): array
    {
        $parsed = parse_url($uri);
        $host = strtolower((string) ($parsed['host'] ?? ''));
        if ($host !== 'ntvmr.uni-muenster.de') {
            return ['error' => 'Only ntvmr.uni-muenster.de URIs are allowed.', 'html' => ''];
        }

        return Cache::remember('ntvmr_trans_' . md5($uri), now()->addHours(24), function () use ($uri) {
            try {
                $resp = Http::timeout(15)->get($uri);
                return [
                    'uri' => $uri,
                    'html' => $resp->successful() ? $this->sanitizeExternalHtml($resp->body()) : '',
                ];
            } catch (\Throwable $e) {
                return ['uri' => $uri, 'error' => $e->getMessage(), 'html' => ''];
            }
        });
    }

    private function sanitizeExternalHtml(string $html): string
    {
        return (string) preg_replace('/<script\b[^>]*>.*?<\/script>/is', '', $html);
    }
}
