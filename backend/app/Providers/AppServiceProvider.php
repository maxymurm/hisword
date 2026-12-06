<?php

namespace App\Providers;

use App\Events\Desktop\OpenParallelWindow;
use App\Events\Desktop\OpenQuickSearch;
use App\Events\Desktop\OpenStudyStudio;
use App\Events\Desktop\OpenVerseOfDay;
use App\Listeners\Desktop\HandleDesktopDeepLink;
use App\Listeners\Desktop\HandleDesktopEvents;
use App\Services\CacheService;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Event;
use Illuminate\Support\Facades\Log;
use Illuminate\Support\ServiceProvider;
use Native\Desktop\Events\App\OpenedFromURL;

class AppServiceProvider extends ServiceProvider
{
    /**
     * Register any application services.
     */
    public function register(): void
    {
        $this->app->singleton(CacheService::class);
    }

    /**
     * Bootstrap any application services.
     */
    public function boot(): void
    {
        // Prevent lazy loading in non-production to catch N+1 queries early
        Model::preventLazyLoading(! $this->app->isProduction());

        // Prevent silently discarding attributes not in $fillable (dev only)
        Model::preventSilentlyDiscardingAttributes($this->app->environment('local'));

        // Register NativePHP Desktop deep-link and shortcut event listeners
        Event::listen(OpenedFromURL::class, HandleDesktopDeepLink::class);
        Event::listen(OpenQuickSearch::class, [HandleDesktopEvents::class, 'handleQuickSearch']);
        Event::listen(OpenParallelWindow::class, [HandleDesktopEvents::class, 'handleParallelWindow']);
        Event::listen(OpenStudyStudio::class, [HandleDesktopEvents::class, 'handleStudyStudio']);
        Event::listen(OpenVerseOfDay::class, [HandleDesktopEvents::class, 'handleVerseOfDay']);

        // Log slow queries in production (> 100ms)
        if ($this->app->isProduction()) {
            DB::listen(function ($query) {
                if ($query->time > 100) {
                    Log::warning('Slow query detected', [
                        'sql' => $query->sql,
                        'time_ms' => $query->time,
                        'bindings' => $query->bindings,
                    ]);
                }
            });
        }
    }
}
