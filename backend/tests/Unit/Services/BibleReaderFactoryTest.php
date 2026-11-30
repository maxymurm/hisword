<?php

declare(strict_types=1);

namespace Tests\Unit\Services;

use App\Models\Module;
use App\Services\BibleReaderFactory;
use App\Services\Sword\SwordManager;
use PHPUnit\Framework\TestCase;

class BibleReaderFactoryTest extends TestCase
{
    private BibleReaderFactory $factory;
    private SwordManager $swordManager;

    protected function setUp(): void
    {
        parent::setUp();
        $this->swordManager = $this->createMock(SwordManager::class);
        $this->factory = new BibleReaderFactory($this->swordManager);
    }

    public function test_read_verse_delegates_to_sword_manager(): void
    {
        $module = $this->makeModule();

        $this->swordManager->expects($this->once())
            ->method('readVerse')
            ->with($module, 'Gen', 1, 1)
            ->willReturn(['raw' => 'In the beginning', 'html' => 'In the beginning', 'plain' => 'In the beginning']);

        $result = $this->factory->readVerse($module, 'Gen', 1, 1);

        $this->assertSame('In the beginning', $result['raw']);
    }

    public function test_read_chapter_delegates_to_sword_manager(): void
    {
        $module = $this->makeModule();

        $this->swordManager->expects($this->once())
            ->method('readChapter')
            ->with($module, 'John', 3)
            ->willReturn([
                1 => ['raw' => 'v1', 'html' => 'v1', 'plain' => 'v1', 'strongs_data' => []],
                2 => ['raw' => 'v2', 'html' => 'v2', 'plain' => 'v2', 'strongs_data' => []],
            ]);

        $result = $this->factory->readChapter($module, 'John', 3);

        $this->assertCount(2, $result);
        $this->assertSame('v1', $result[1]['raw']);
    }

    public function test_has_data_files_delegates_to_sword_manager(): void
    {
        $module = $this->makeModule();

        $this->swordManager->expects($this->once())
            ->method('hasDataFiles')
            ->with($module)
            ->willReturn(true);

        $this->assertTrue($this->factory->hasDataFiles($module));
    }

    private function makeModule(): Module
    {
        $module = new Module();
        $module->key = 'KJV';
        $module->name = 'King James Version';
        return $module;
    }
}
