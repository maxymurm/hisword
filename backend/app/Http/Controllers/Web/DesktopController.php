<?php

namespace App\Http\Controllers\Web;

use App\Http\Controllers\Controller;
use App\Models\Module;
use App\Services\Desktop\DesktopBootstrapService;
use App\Services\Sword\ModuleInstaller;
use App\Services\Xiphos\SwordBookmarkXmlService;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Inertia\Inertia;
use Inertia\Response;
use Native\Desktop\Dialog;
use Native\Desktop\Facades\Window;

class DesktopController extends Controller
{
    public function __construct(
        private DesktopBootstrapService $bootstrap,
        private ModuleInstaller $installer,
        private SwordBookmarkXmlService $bookmarkXml,
    ) {}

    /**
     * Compact System Tray / macOS MenuBar popover.
     */
    public function tray(): Response
    {
        $installedBibles = Module::where('is_installed', true)
            ->where('type', 'bible')
            ->count();

        $installedTotal = Module::where('is_installed', true)->count();

        return Inertia::render('DesktopTray', [
            'appVersion' => config('nativephp.version', '1.0.0'),
            'isDesktop' => $this->bootstrap->isRunningInNativePhp(),
            'installedBibles' => $installedBibles,
            'installedTotal' => $installedTotal,
            'verseOfDay' => [
                'reference' => 'Psalm 119:105',
                'text' => 'Thy word is a lamp unto my feet, and a light unto my path.',
                'module' => 'KJV',
                'book' => 'Ps',
                'chapter' => 119,
            ],
        ]);
    }

    /**
     * Desktop runtime status endpoint consumed by React UI to enable native actions.
     */
    public function status(): JsonResponse
    {
        return response()->json([
            'is_desktop' => $this->bootstrap->isRunningInNativePhp(),
            'app_id' => config('nativephp.app_id'),
            'version' => config('nativephp.version'),
            'deeplink_scheme' => config('nativephp.deeplink_scheme'),
            'platform' => PHP_OS_FAMILY,
            'installed_modules' => Module::where('is_installed', true)->count(),
        ]);
    }

    /**
     * Open a detached synced Parallel Reader window (native OS window in NativePHP, web URL fallback in browser).
     */
    public function openParallelWindow(Request $request): JsonResponse
    {
        $query = array_filter([
            'detached' => 1,
            'module' => $request->input('module'),
            'book' => $request->input('book'),
            'chapter' => $request->input('chapter'),
        ], fn ($v) => $v !== null && $v !== '');

        $targetUrl = url('/read') . '?' . http_build_query($query);

        if ($this->bootstrap->isRunningInNativePhp()) {
            Window::open('parallel')
                ->title('HisWord — Parallel Reader')
                ->url($targetUrl)
                ->width(960)
                ->height(780)
                ->minWidth(600)
                ->minHeight(480)
                ->rememberState();

            return response()->json([
                'mode' => 'desktop',
                'window_id' => 'parallel',
                'url' => $targetUrl,
            ]);
        }

        return response()->json([
            'mode' => 'web',
            'url' => $targetUrl,
        ]);
    }

    /**
     * Native OS file picker to install a local SWORD .zip archive directly from disk.
     */
    public function importSwordDialog(): JsonResponse
    {
        if (! $this->bootstrap->isRunningInNativePhp()) {
            return response()->json([
                'error' => 'Native file dialogs are only available in HisWord Desktop. Use web ZIP upload instead.',
            ], 400);
        }

        $selected = Dialog::new()
            ->title('Import Local SWORD Module (.zip)')
            ->button('Install Module')
            ->filter('SWORD Module Archive', ['zip'])
            ->files()
            ->open();

        if (! $selected) {
            return response()->json(['cancelled' => true]);
        }

        $path = is_array($selected) ? ($selected[0] ?? null) : $selected;
        if (! $path || ! is_file($path)) {
            return response()->json(['error' => 'Selected file not found.'], 404);
        }

        $installed = $this->installer->installFromZip($path);

        return response()->json([
            'installed' => true,
            'module' => $installed->only(['id', 'key', 'name', 'type', 'is_installed']),
        ]);
    }

    /**
     * Native OS file picker to import Xiphos/BibleTime <SwordBookmarks> XML (.xml / .btb).
     */
    public function importBookmarksDialog(Request $request): JsonResponse
    {
        if (! $this->bootstrap->isRunningInNativePhp()) {
            return response()->json([
                'error' => 'Native file dialogs are only available in HisWord Desktop. Use Data Transfer page on Web.',
            ], 400);
        }

        $selected = Dialog::new()
            ->title('Import CrossWire SwordBookmarks XML')
            ->button('Import Bookmarks')
            ->filter('SwordBookmarks XML', ['xml', 'btb'])
            ->files()
            ->open();

        if (! $selected) {
            return response()->json(['cancelled' => true]);
        }

        $path = is_array($selected) ? ($selected[0] ?? null) : $selected;
        if (! $path || ! is_file($path)) {
            return response()->json(['error' => 'Selected file not found.'], 404);
        }

        $xml = file_get_contents($path) ?: '';
        $parsed = $this->bookmarkXml->importXml($xml);

        return response()->json([
            'imported' => true,
            'count' => count($parsed['bookmarks'] ?? []),
            'folders' => count($parsed['folders'] ?? []),
        ]);
    }
}
