<?php

namespace Tests\Feature\Desktop;

use App\Events\Desktop\OpenParallelWindow;
use App\Events\Desktop\OpenQuickSearch;
use App\Events\Desktop\OpenStudyStudio;
use App\Events\Desktop\OpenVerseOfDay;
use App\Listeners\Desktop\HandleDesktopDeepLink;
use App\Listeners\Desktop\HandleDesktopEvents;
use App\Providers\NativeAppServiceProvider;
use App\Services\Desktop\DesktopBootstrapService;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Native\Desktop\Client\Client;
use Native\Desktop\Contracts\GlobalShortcut as GlobalShortcutContract;
use Native\Desktop\Contracts\WindowManager as WindowManagerContract;
use Native\Desktop\Events\App\OpenedFromURL;
use Native\Desktop\GlobalShortcut;
use Native\Desktop\Menu\MenuBuilder;
use Native\Desktop\MenuBar\MenuBarManager;
use Native\Desktop\Windows\WindowManager;
use Tests\TestCase;

class NativePhpDesktopTest extends TestCase
{
    use RefreshDatabase;

    private function fakeNativeClient(): object
    {
        $fakeClient = new class extends Client {
            /** @var array<int, array{0: string, 1: array<string, mixed>}> */
            public array $posts = [];

            public function __construct() {}

            public function post(string $endpoint, array $data = []): \Illuminate\Http\Client\Response
            {
                $this->posts[] = [$endpoint, $data];
                return new \Illuminate\Http\Client\Response(new \GuzzleHttp\Psr7\Response(200, [], '{}'));
            }
        };

        $this->app->instance(Client::class, $fakeClient);
        $this->app->instance(WindowManagerContract::class, new WindowManager($fakeClient));
        $this->app->instance(GlobalShortcutContract::class, new GlobalShortcut($fakeClient));
        $this->app->instance(MenuBuilder::class, new MenuBuilder($fakeClient));
        $this->app->instance(MenuBarManager::class, new MenuBarManager($fakeClient));

        return $fakeClient;
    }

    public function test_nativephp_config_is_configured_for_hisword(): void
    {
        $this->assertSame('com.adventdigital.hisword', config('nativephp.app_id'));
        $this->assertSame('hisword', config('nativephp.deeplink_scheme'));
        $this->assertSame(NativeAppServiceProvider::class, config('nativephp.provider'));
        $this->assertSame('github', config('nativephp.updater.default'));
        $this->assertSame('hisword', config('nativephp.updater.providers.github.repo'));
        $this->assertContains('npm run build', config('nativephp.prebuild'));
        $this->assertContains('FIREBASE_*', config('nativephp.cleanup_env_keys'));
        $this->assertFileExists(public_path('icon.png'));
    }

    public function test_native_app_service_provider_php_ini_and_boot(): void
    {
        $provider = new NativeAppServiceProvider();
        $ini = $provider->phpIni();

        $this->assertSame('512M', $ini['memory_limit']);
        $this->assertSame('300', $ini['max_execution_time']);
        $this->assertSame('256M', $ini['upload_max_filesize']);

        $client = $this->fakeNativeClient();

        $provider->boot();

        $endpoints = array_column($client->posts, 0);
        $this->assertContains('menu', $endpoints);
        $this->assertContains('menu-bar/create', $endpoints);
        $this->assertContains('global-shortcuts', $endpoints);
        $this->assertContains('window/open', $endpoints);

        $windowPosts = array_values(array_filter($client->posts, fn ($p) => $p[0] === 'window/open'));
        $this->assertSame('main', $windowPosts[0][1]['id'] ?? null);
        $this->assertSame('HisWord — Bible Study', $windowPosts[0][1]['title'] ?? null);

        $shortcutPosts = array_values(array_filter($client->posts, fn ($p) => $p[0] === 'global-shortcuts'));
        $keys = array_map(fn ($p) => $p[1]['key'] ?? '', $shortcutPosts);
        $this->assertContains('CmdOrCtrl+Shift+B', $keys);
        $this->assertContains('CmdOrCtrl+Shift+P', $keys);
    }

    public function test_deep_link_parser_handles_sword_hisword_and_bible_schemes(): void
    {
        $svc = app(DesktopBootstrapService::class);

        $this->assertSame('/read/KJV/John/3#v16', $svc->parseDeepLink('sword://KJV/John.3.16'));
        $this->assertSame('/read/ESV/Rom/8#v28', $svc->parseDeepLink('hisword://read/ESV/Rom/8/28'));
        $this->assertSame('/read/KJV/Gen/1', $svc->parseDeepLink('bible://Gen/1'));
        $this->assertSame('/search?q=grace', $svc->parseDeepLink('hisword://search?q=grace'));
        $this->assertSame('/modules', $svc->parseDeepLink('hisword://modules'));
        $this->assertSame('/devotionals', $svc->parseDeepLink('hisword://devotionals'));
        $this->assertSame('/study-pad', $svc->parseDeepLink('hisword://studypad'));
        $this->assertNull($svc->parseDeepLink('https://example.com/not-a-deeplink'));
        $this->assertNull($svc->parseDeepLink(''));
    }

    public function test_desktop_event_listeners_open_expected_windows(): void
    {
        $client = $this->fakeNativeClient();

        $deepLinkListener = app(HandleDesktopDeepLink::class);
        $deepLinkListener->handle(new OpenedFromURL('sword://KJV/John.3.16'));

        $eventListener = app(HandleDesktopEvents::class);
        $eventListener->handleParallelWindow(new OpenParallelWindow('KJV', 'John', 3));
        $eventListener->handleQuickSearch(new OpenQuickSearch());
        $eventListener->handleStudyStudio(new OpenStudyStudio('export'));
        $eventListener->handleVerseOfDay(new OpenVerseOfDay());

        $windowPosts = array_values(array_filter($client->posts, fn ($p) => $p[0] === 'window/open'));
        $this->assertCount(5, $windowPosts);
        $this->assertStringContainsString('/read/KJV/John/3#v16', $windowPosts[0][1]['url'] ?? '');
        $this->assertSame('parallel', $windowPosts[1][1]['id'] ?? null);
        $this->assertStringContainsString('detached=1', $windowPosts[1][1]['url'] ?? '');
        $this->assertStringContainsString('/search', $windowPosts[2][1]['url'] ?? '');
        $this->assertStringContainsString('studio=export', $windowPosts[3][1]['url'] ?? '');
        $this->assertStringContainsString('/devotionals', $windowPosts[4][1]['url'] ?? '');
    }

    public function test_desktop_tray_status_and_parallel_window_endpoints(): void
    {
        $this->withoutVite();

        $tray = $this->get('/desktop/tray');
        $tray->assertOk();

        $status = $this->getJson('/desktop/status');
        $status->assertOk()
            ->assertJsonPath('app_id', 'com.adventdigital.hisword')
            ->assertJsonPath('deeplink_scheme', 'hisword')
            ->assertJsonPath('is_desktop', false);

        // Web fallback mode for parallel window
        $webParallel = $this->postJson('/desktop/window/parallel', [
            'module' => 'KJV',
            'book' => 'John',
            'chapter' => 3,
        ]);
        $webParallel->assertOk()
            ->assertJsonPath('mode', 'web');
        $this->assertStringContainsString('/read?detached=1', $webParallel->json('url'));

        // Native mode for parallel window
        $client = $this->fakeNativeClient();
        config()->set('nativephp-internal.running', true);

        $nativeParallel = $this->postJson('/desktop/window/parallel', [
            'module' => 'KJV',
            'book' => 'Ps',
            'chapter' => 23,
        ]);
        $nativeParallel->assertOk()
            ->assertJsonPath('mode', 'desktop')
            ->assertJsonPath('window_id', 'parallel');

        $windowPosts = array_values(array_filter($client->posts, fn ($p) => $p[0] === 'window/open'));
        $this->assertCount(1, $windowPosts);
        $this->assertSame('parallel', $windowPosts[0][1]['id'] ?? null);

        // Native dialogs safely return 400 when not inside NativePHP
        config()->set('nativephp-internal.running', false);
        $this->postJson('/desktop/dialog/import-sword')->assertStatus(400);
        $this->postJson('/desktop/dialog/import-bookmarks')->assertStatus(400);
    }
}

