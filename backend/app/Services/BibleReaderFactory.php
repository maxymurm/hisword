<?php

declare(strict_types=1);

namespace App\Services;

use App\Models\Module;
use App\Services\Sword\SwordManager;

/**
 * Factory/facade for reading Bible content via the SWORD engine.
 */
class BibleReaderFactory
{
    public function __construct(
        private SwordManager $swordManager,
    ) {}

    /**
     * Read a single verse from a SWORD module.
     *
     * @return array{raw: string|null, html: string|null, plain: string|null}
     */
    public function readVerse(Module $module, string $bookRef, int $chapter, int $verse): array
    {
        return $this->swordManager->readVerse($module, $bookRef, $chapter, $verse);
    }

    /**
     * Read an entire chapter from a SWORD module.
     *
     * @return array<int, array{raw: string, html: string, plain: string}>
     */
    public function readChapter(Module $module, string $bookRef, int $chapter): array
    {
        return $this->swordManager->readChapter($module, $bookRef, $chapter);
    }

    /**
     * Check if a module's SWORD data files are accessible.
     */
    public function hasDataFiles(Module $module): bool
    {
        return $this->swordManager->hasDataFiles($module);
    }
}
