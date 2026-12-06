<?php

namespace App\Listeners\Desktop;

use App\Events\Desktop\OpenParallelWindow;
use App\Events\Desktop\OpenQuickSearch;
use App\Events\Desktop\OpenStudyStudio;
use App\Events\Desktop\OpenVerseOfDay;
use Native\Desktop\Facades\Window;

class HandleDesktopEvents
{
    public function handleQuickSearch(OpenQuickSearch $event): void
    {
        Window::open('main')
            ->title('HisWord — Scripture Search')
            ->url(url('/search'));
    }

    public function handleParallelWindow(OpenParallelWindow $event): void
    {
        $query = array_filter([
            'detached' => 1,
            'module' => $event->module,
            'book' => $event->book,
            'chapter' => $event->chapter,
        ], fn ($v) => $v !== null);

        $targetUrl = url('/read') . '?' . http_build_query($query);

        Window::open('parallel')
            ->title('HisWord — Parallel Reader')
            ->url($targetUrl)
            ->width(960)
            ->height(780)
            ->minWidth(600)
            ->minHeight(480)
            ->rememberState();
    }

    public function handleStudyStudio(OpenStudyStudio $event): void
    {
        Window::open('main')
            ->title('HisWord — Study Studio')
            ->url(url('/read?studio=' . urlencode($event->tab)));
    }

    public function handleVerseOfDay(OpenVerseOfDay $event): void
    {
        Window::open('main')
            ->title('HisWord — Daily Devotionals')
            ->url(url('/devotionals'));
    }
}
