<?php

namespace App\Http\Controllers\Api\V1;

use App\Enums\ModuleType;
use App\Models\Module;
use App\Services\Sword\SwordManager;
use App\Support\AriHelper;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Response;

class ShareController extends BaseApiController
{
    public function __construct(
        protected SwordManager $swordManager,
    ) {}

    /**
     * GET /api/v1/share/verse/{ari}?version=KJV&ari_end=...
     */
    public function verse(Request $request, int $ari): JsonResponse
    {
        $start = AriHelper::decode($ari);
        $endAri = $request->query('ari_end') ? (int) $request->query('ari_end') : $ari;
        $end = AriHelper::decode($endAri);

        $startVerse = max(1, $start['verse']);
        $endVerse = ($end['book_id'] === $start['book_id'] && $end['chapter'] === $start['chapter'])
            ? max($startVerse, $end['verse'])
            : $startVerse;

        $module = $this->resolveModule($request->query('version') ?? $request->query('module'));
        $moduleKey = $module?->key ?? 'KJV';

        $lines = [];
        if ($module && $this->swordManager->hasDataFiles($module)) {
            try {
                $chapterData = $this->swordManager->readChapter($module, $start['osis'], $start['chapter']);
                for ($v = $startVerse; $v <= $endVerse; $v++) {
                    if (isset($chapterData[$v])) {
                        $plain = trim($chapterData[$v]['plain'] ?? strip_tags($chapterData[$v]['html'] ?? ''));
                        if ($plain !== '') {
                            $lines[] = ($endVerse > $startVerse ? "({$v}) " : '') . $plain;
                        }
                    }
                }
            } catch (\Throwable) {
                // Fallback below
            }
        }

        $text = implode(' ', $lines);
        $reference = $endVerse > $startVerse
            ? "{$start['name']} {$start['chapter']}:{$startVerse}-{$endVerse}"
            : "{$start['name']} {$start['chapter']}:{$startVerse}";

        $appUrl = rtrim((string) config('app.url', 'https://hisword.app'), '/');
        $shareUrl = "{$appUrl}/read/{$moduleKey}/{$start['osis']}/{$start['chapter']}#v{$startVerse}";
        $imageUrl = "{$appUrl}/api/v1/share/verse/{$ari}/image?version={$moduleKey}" . ($endAri !== $ari ? "&ari_end={$endAri}" : '');
        $shareText = $text !== ''
            ? "\"{$text}\" — {$reference} ({$moduleKey})\n{$shareUrl}"
            : "{$reference} ({$moduleKey})\n{$shareUrl}";

        return $this->success([
            'ari' => $ari,
            'ari_end' => $endAri,
            'version' => $moduleKey,
            'reference' => $reference,
            'text' => $text,
            'share_text' => $shareText,
            'share_url' => $shareUrl,
            'image_url' => $imageUrl,
        ]);
    }

    /**
     * GET /api/v1/share/verse/{ari}/image?version=KJV&theme=navy
     * Cacheable public SVG verse card suitable for OG tags and direct sharing.
     */
    public function verseImage(Request $request, int $ari): Response
    {
        $payload = $this->verse($request, $ari)->getData(true)['data'] ?? [];
        $reference = htmlspecialchars((string) ($payload['reference'] ?? 'Scripture'), ENT_XML1 | ENT_QUOTES, 'UTF-8');
        $version = htmlspecialchars((string) ($payload['version'] ?? 'KJV'), ENT_XML1 | ENT_QUOTES, 'UTF-8');
        $rawText = (string) ($payload['text'] ?? 'Thy word is a lamp unto my feet, and a light unto my path.');
        $wrapped = explode("\n", wordwrap($rawText, 48, "\n"));
        $wrapped = array_slice($wrapped, 0, 7);

        $theme = (string) $request->query('theme', 'navy');
        [$bgStart, $bgEnd, $fg, $accent] = match ($theme) {
            'sepia' => ['#f6efe2', '#e8dcc6', '#2f2419', '#8a5a2b'],
            'forest' => ['#112b22', '#1c4637', '#f0f7f4', '#86efac'],
            'sunset' => ['#431407', '#7c2d12', '#fff7ed', '#fdba74'],
            default => ['#0f172a', '#1e3a5f', '#f8fafc', '#93c5fd'],
        };

        $tspans = '';
        $y = 220;
        foreach ($wrapped as $line) {
            $escaped = htmlspecialchars($line, ENT_XML1 | ENT_QUOTES, 'UTF-8');
            $tspans .= "<text x=\"600\" y=\"{$y}\" text-anchor=\"middle\" font-family=\"Georgia, serif\" font-size=\"34\" fill=\"{$fg}\">{$escaped}</text>\n";
            $y += 50;
        }

        $svg = <<<SVG
<svg xmlns="http://www.w3.org/2000/svg" width="1200" height="630" viewBox="0 0 1200 630">
  <defs>
    <linearGradient id="bg" x1="0" y1="0" x2="1" y2="1">
      <stop offset="0%" stop-color="{$bgStart}"/>
      <stop offset="100%" stop-color="{$bgEnd}"/>
    </linearGradient>
  </defs>
  <rect width="1200" height="630" fill="url(#bg)"/>
  <rect x="44" y="44" width="1112" height="542" rx="24" fill="none" stroke="{$accent}" stroke-opacity="0.35" stroke-width="2"/>
  <text x="600" y="120" text-anchor="middle" font-family="system-ui, sans-serif" font-size="20" font-weight="700" letter-spacing="4" fill="{$accent}">HISWORD</text>
  {$tspans}
  <text x="600" y="540" text-anchor="middle" font-family="system-ui, sans-serif" font-size="24" font-weight="700" fill="{$accent}">— {$reference} ({$version})</text>
</svg>
SVG;

        return response($svg, 200, [
            'Content-Type' => 'image/svg+xml; charset=utf-8',
            'Cache-Control' => 'public, max-age=86400',
        ]);
    }

    private function resolveModule(?string $key): ?Module
    {
        if ($key) {
            $found = Module::where('key', $key)->where('is_installed', true)->first();
            if ($found) {
                return $found;
            }
        }
        return Module::where('type', ModuleType::Bible)->where('is_installed', true)->first();
    }
}
