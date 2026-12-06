<?php

namespace App\Listeners\Desktop;

use App\Services\Desktop\DesktopBootstrapService;
use Native\Desktop\Events\App\OpenedFromURL;
use Native\Desktop\Facades\Window;

class HandleDesktopDeepLink
{
    public function __construct(private DesktopBootstrapService $bootstrap) {}

    public function handle(OpenedFromURL $event): void
    {
        $path = $this->bootstrap->parseDeepLink((string) $event->url);
        if ($path === null) {
            return;
        }

        Window::open('main')
            ->url(url($path))
            ->showDevTools(false);
    }
}
