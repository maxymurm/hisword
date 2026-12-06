<?php

namespace App\Events\Desktop;

use Illuminate\Foundation\Events\Dispatchable;

class OpenStudyStudio
{
    use Dispatchable;

    public function __construct(public string $tab = 'previewer') {}
}
