<?php

namespace App\Providers;

use App\Events\Desktop\OpenParallelWindow;
use App\Events\Desktop\OpenQuickSearch;
use App\Events\Desktop\OpenStudyStudio;
use App\Events\Desktop\OpenVerseOfDay;
use App\Services\Desktop\DesktopBootstrapService;
use Native\Desktop\Contracts\ProvidesPhpIni;
use Native\Desktop\Facades\GlobalShortcut;
use Native\Desktop\Facades\Menu;
use Native\Desktop\Facades\MenuBar;
use Native\Desktop\Facades\Window;

class NativeAppServiceProvider implements ProvidesPhpIni
{
    /**
     * Executed once the NativePHP desktop runtime has booted.
     * Configures offline SQLite/SWORD bootstrap, native OS menus,
     * system-wide shortcuts, menu bar tray popover, and main window.
     */
    public function boot(): void
    {
        app(DesktopBootstrapService::class)->ensureReady();

        $this->registerMenus();
        $this->registerGlobalShortcuts();
        $this->registerMenuBar();
        $this->openMainWindow();
    }

    /**
     * Return php.ini directives tuned for offline SWORD ZIP extraction & FTS5 indexing.
     */
    public function phpIni(): array
    {
        return [
            'memory_limit' => '512M',
            'max_execution_time' => '300',
            'upload_max_filesize' => '256M',
            'post_max_size' => '256M',
        ];
    }

    protected function registerMenus(): void
    {
        Menu::create(
            Menu::app(),
            Menu::make(
                Menu::label('New Parallel Window', 'CmdOrCtrl+Shift+P')->event(OpenParallelWindow::class),
                Menu::route('modules', 'Module Library & Importer', 'CmdOrCtrl+M'),
                Menu::route('data-transfer', 'Import / Export Data...'),
                Menu::separator(),
                Menu::route('settings', 'Preferences...', 'CmdOrCtrl+,'),
                Menu::separator(),
                Menu::quit('Quit HisWord'),
            )->label('File'),
            Menu::edit(),
            Menu::make(
                Menu::route('reader', 'Bible Reader', 'CmdOrCtrl+1'),
                Menu::route('search', 'Search Scripture', 'CmdOrCtrl+2'),
                Menu::route('bookmarks', 'Bookmarks', 'CmdOrCtrl+3'),
                Menu::route('highlights', 'Highlights', 'CmdOrCtrl+4'),
                Menu::route('notes', 'Notes', 'CmdOrCtrl+5'),
                Menu::route('study-pad', 'StudyPad', 'CmdOrCtrl+6'),
                Menu::separator(),
                Menu::label('Study Studio Drawer', 'Alt+X')->event(OpenStudyStudio::class),
                Menu::route('books', 'GenBooks & Classics'),
                Menu::route('dictionaries', 'Dictionaries & Lexicons'),
                Menu::route('devotionals', 'Daily Devotionals'),
                Menu::route('plans', 'Reading Plans'),
                Menu::route('songs', 'Songs & Hymns'),
                Menu::route('parallel-passages', 'Parallel Passages'),
            )->label('Study'),
            Menu::view(),
            Menu::window(),
            Menu::make(
                Menu::label('Daily Devotional & VOTD')->event(OpenVerseOfDay::class),
                Menu::route('about', 'About HisWord'),
            )->label('Help'),
        );
    }

    protected function registerGlobalShortcuts(): void
    {
        GlobalShortcut::key('CmdOrCtrl+Shift+B')
            ->event(OpenQuickSearch::class)
            ->register();

        GlobalShortcut::key('CmdOrCtrl+Shift+P')
            ->event(OpenParallelWindow::class)
            ->register();
    }

    protected function registerMenuBar(): void
    {
        MenuBar::create()
            ->route('desktop.tray')
            ->width(360)
            ->height(440)
            ->showDockIcon()
            ->tooltip('HisWord — Offline Bible Study');
    }

    protected function openMainWindow(): void
    {
        Window::open('main')
            ->title('HisWord — Bible Study')
            ->route('reader')
            ->width(1360)
            ->height(860)
            ->minWidth(900)
            ->minHeight(640)
            ->rememberState();
    }
}
