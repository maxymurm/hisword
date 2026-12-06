<?php

namespace App\Services\Desktop;

use App\Models\Module;
use Illuminate\Support\Facades\Artisan;
use Illuminate\Support\Facades\Log;
use Illuminate\Support\Facades\Schema;

class DesktopBootstrapService
{
    /**
     * Detect whether the application is currently executing inside NativePHP Desktop.
     */
    public function isRunningInNativePhp(): bool
    {
        return (bool) (config('nativephp-internal.running') || env('NATIVEPHP_RUNNING', false));
    }

    /**
     * Idempotently prepare the offline desktop environment on startup:
     * ensures SQLite tables exist and bundled starter SWORD modules are installed.
     *
     * @return array{migrated: bool, bundled_installed: bool, installed_modules: int}
     */
    public function ensureReady(): array
    {
        $migrated = false;
        $bundledInstalled = false;
        $installedModules = 0;

        try {
            if (! Schema::hasTable('modules')) {
                Artisan::call('migrate', ['--force' => true]);
                $migrated = true;
            }

            $installedModules = Module::where('is_installed', true)->count();

            if ($installedModules === 0 && array_key_exists('sword:install-bundled', Artisan::all())) {
                Artisan::call('sword:install-bundled');
                $bundledInstalled = true;
                $installedModules = Module::where('is_installed', true)->count();
            }
        } catch (\Throwable $e) {
            Log::warning('HisWord Desktop bootstrap skipped non-fatal step', [
                'error' => $e->getMessage(),
            ]);
        }

        return [
            'migrated' => $migrated,
            'bundled_installed' => $bundledInstalled,
            'installed_modules' => $installedModules,
        ];
    }

    /**
     * Resolve desktop deep links (hisword://, bible://, sword://) to an internal Laravel path.
     */
    public function parseDeepLink(string $url): ?string
    {
        $trimmed = trim($url);
        if ($trimmed === '') {
            return null;
        }

        $parsed = parse_url($trimmed);
        if (! is_array($parsed) || empty($parsed['scheme'])) {
            return null;
        }

        $scheme = strtolower($parsed['scheme']);
        if (! in_array($scheme, ['hisword', 'bible', 'sword'], true)) {
            return null;
        }

        $host = trim((string) ($parsed['host'] ?? ''), '/');
        $path = trim((string) ($parsed['path'] ?? ''), '/');
        parse_str((string) ($parsed['query'] ?? ''), $query);

        // sword://KJV/John.3.16 or sword://KJV/Gen.1.1
        if ($scheme === 'sword') {
            $module = $host !== '' ? $host : 'KJV';
            $ref = $path !== '' ? $path : 'Gen.1.1';
            $parts = preg_split('/[.:\/]/', $ref) ?: [];
            $book = $parts[0] ?? 'Gen';
            $chapter = max(1, (int) ($parts[1] ?? 1));
            $verse = isset($parts[2]) ? max(1, (int) $parts[2]) : null;

            return "/read/{$module}/{$book}/{$chapter}" . ($verse ? "#v{$verse}" : '');
        }

        // hisword:// or bible:// named sections
        $segments = array_values(array_filter(explode('/', trim("{$host}/{$path}", '/'))));
        $section = strtolower($segments[0] ?? '');

        return match ($section) {
            '', 'home' => '/',
            'search' => '/search' . (! empty($query['q']) ? '?q=' . urlencode((string) $query['q']) : ''),
            'modules', 'library' => '/modules',
            'bookmarks' => '/bookmarks',
            'highlights' => '/highlights',
            'notes' => '/notes',
            'studypad' => '/study-pad',
            'devotionals' => '/devotionals',
            'plans' => '/plans',
            'dictionaries' => '/dictionaries',
            'books', 'genbooks' => '/books',
            'songs', 'hymns' => '/songs',
            'settings' => '/settings',
            'read', 'reader', 'verse' => $this->buildReaderUrl(array_slice($segments, 1), $query),
            default => $this->buildReaderUrl($segments, $query),
        };
    }

    /**
     * @param array<int, string> $segments
     * @param array<string, mixed> $query
     */
    private function buildReaderUrl(array $segments, array $query): string
    {
        if (! empty($query['module']) || ! empty($query['book'])) {
            $module = (string) ($query['module'] ?? 'KJV');
            $book = (string) ($query['book'] ?? 'Gen');
            $chapter = max(1, (int) ($query['chapter'] ?? 1));
            $verse = isset($query['verse']) ? max(1, (int) $query['verse']) : null;

            return "/read/{$module}/{$book}/{$chapter}" . ($verse ? "#v{$verse}" : '');
        }

        if (count($segments) >= 3) {
            $module = $segments[0];
            $book = $segments[1];
            $chapter = max(1, (int) $segments[2]);
            $verse = isset($segments[3]) ? max(1, (int) $segments[3]) : null;

            return "/read/{$module}/{$book}/{$chapter}" . ($verse ? "#v{$verse}" : '');
        }

        if (count($segments) === 2) {
            // Could be KJV/John.3.16 or John/3
            if (str_contains($segments[1], '.')) {
                $parts = explode('.', $segments[1]);
                $book = $parts[0] ?: 'Gen';
                $chapter = max(1, (int) ($parts[1] ?? 1));
                $verse = isset($parts[2]) ? max(1, (int) $parts[2]) : null;

                return "/read/{$segments[0]}/{$book}/{$chapter}" . ($verse ? "#v{$verse}" : '');
            }

            return '/read/KJV/' . $segments[0] . '/' . max(1, (int) $segments[1]);
        }

        return '/read';
    }
}
