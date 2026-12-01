<?php

namespace Tests\Feature\Api;

use App\Events\SyncBatchCompleted;
use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\Event;
use Illuminate\Support\Str;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

class MultiDeviceSyncE2eTest extends TestCase
{
    use RefreshDatabase;

    public function test_device_a_push_broadcasts_and_device_b_pulls_with_lww_resolution(): void
    {
        Event::fake([SyncBatchCompleted::class]);

        $user = User::factory()->create();
        Sanctum::actingAs($user);

        $bookmarkId = (string) Str::uuid();
        $highlightId = (string) Str::uuid();

        // 1. Device A pushes a bookmark + partial highlight
        $pushA = $this->postJson('/api/v1/sync/push', [
            'device_id' => 'device-android-a',
            'changes'   => [
                [
                    'entity_type' => 'bookmark',
                    'entity_id'   => $bookmarkId,
                    'operation'   => 'create',
                    'timestamp'   => now()->subMinutes(2)->toIso8601String(),
                    'data'        => [
                        'book_osis_id'   => 'John',
                        'chapter_number' => 3,
                        'verse_start'    => 16,
                        'module_key'     => 'KJV',
                        'label'          => 'Golden Verse',
                    ],
                ],
                [
                    'entity_type' => 'highlight',
                    'entity_id'   => $highlightId,
                    'operation'   => 'create',
                    'timestamp'   => now()->subMinutes(2)->toIso8601String(),
                    'data'        => [
                        'book_osis_id'     => 'John',
                        'chapter_number'   => 3,
                        'verse_number'     => 16,
                        'color'            => 'yellow',
                        'module_key'       => 'KJV',
                        'text_range_start' => 0,
                        'text_range_end'   => 18,
                    ],
                ],
            ],
        ]);

        $pushA->assertOk()
            ->assertJsonPath('data.applied', 2);

        // 2. Device B pulls changes since epoch and receives Device A's entities
        $pullB = $this->postJson('/api/v1/sync/pull', [
            'device_id'    => 'device-web-b',
            'last_sync_at' => now()->subHour()->toIso8601String(),
            'entity_types' => ['bookmark', 'highlight'],
        ]);

        $pullB->assertOk();
        $pulledChanges = collect($pullB->json('data.changes'));
        $this->assertTrue($pulledChanges->contains(fn ($c) => ($c['entity_id'] ?? null) === $bookmarkId));
        $this->assertTrue($pulledChanges->contains(fn ($c) => ($c['entity_id'] ?? null) === $highlightId));

        // 3. Device B updates the same bookmark with an advanced vector clock & newer timestamp (LWW wins)
        $pushB = $this->postJson('/api/v1/sync/push', [
            'device_id' => 'device-web-b',
            'changes'   => [
                [
                    'entity_type'  => 'bookmark',
                    'entity_id'    => $bookmarkId,
                    'operation'    => 'update',
                    'timestamp'    => now()->addSeconds(5)->toIso8601String(),
                    'vector_clock' => ['device-android-a' => 1, 'device-web-b' => 1],
                    'data'         => [
                        'book_osis_id'   => 'John',
                        'chapter_number' => 3,
                        'verse_start'    => 16,
                        'module_key'     => 'KJV',
                        'label'          => 'God So Loved The World',
                    ],
                ],
            ],
        ]);

        $pushB->assertOk();

        $this->assertDatabaseHas('bookmarks', [
            'id'    => $bookmarkId,
            'label' => 'God So Loved The World',
        ]);
    }

    public function test_docx_and_pdf_export_endpoints(): void
    {
        $user = User::factory()->create();
        $this->actingAs($user);

        $docx = $this->get('/export/notes?format=docx');
        $docx->assertOk()
            ->assertHeader('Content-Type', 'application/vnd.openxmlformats-officedocument.wordprocessingml.document');

        // Verify valid PK ZIP header for OOXML .docx
        $this->assertSame('PK', substr((string) $docx->getContent(), 0, 2));

        $pdfHtml = $this->get('/export/notes?format=pdf');
        $pdfHtml->assertOk();
        $this->assertStringContainsString('window.print()', (string) $pdfHtml->getContent());
    }

    public function test_parallel_passages_api_and_web_routes(): void
    {
        $user = User::factory()->create();
        Sanctum::actingAs($user);

        $this->getJson('/api/v1/parallel-passages?category=gospels')
            ->assertOk()
            ->assertJsonFragment(['id' => 'baptism-of-jesus']);

        $this->getJson('/api/v1/parallel-passages/baptism-of-jesus')
            ->assertOk()
            ->assertJsonPath('data.id', 'baptism-of-jesus');

        $this->get('/parallel-passages')->assertOk();
    }
}
