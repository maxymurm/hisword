<?php

namespace App\Events\Desktop;

use Illuminate\Foundation\Events\Dispatchable;

class OpenParallelWindow
{
    use Dispatchable;

    public function __construct(
        public ?string $module = null,
        public ?string $book = null,
        public ?int $chapter = null,
    ) {}
}
