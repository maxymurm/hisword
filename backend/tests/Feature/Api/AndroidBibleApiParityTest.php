<?php

namespace Tests\Feature\Api;

use App\Enums\ModuleType;
use App\Models\EditorialDevotional;
use App\Models\Module;
use App\Models\ReadingPlan;
use App\Models\Song;
use App\Models\SongBook;
use App\Models\Tag;
use App\Models\User;
use App\Support\AriHelper;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

class AndroidBibleApiParityTest extends TestCase
{
    use RefreshDatabase;

    public function test_health_and_public_share_and_image_endpoints(): void
    {
        $this->getJson('/api/v1/health')
            ->assertOk()
            ->assertJsonPath('status', 'ok')
            ->assertJsonPath('app', 'HisWord');

        $ari = AriHelper::encode(43, 3, 16);
        $this->getJson("/api/v1/share/verse/{$ari}")
            ->assertOk()
            ->assertJsonPath('data.reference', 'John 3:16');

        $this->get("/api/v1/share/verse/{$ari}/image?theme=sepia")
            ->assertOk()
            ->assertHeader('Content-Type', 'image/svg+xml; charset=utf-8');
    }

    public function test_batch_markers_label_attach_detach_and_sync_logs(): void
    {
        $user = User::factory()->create();
        Sanctum::actingAs($user);

        $tag = Tag::create(['user_id' => $user->id, 'name' => 'Faith', 'color' => '#22c55e', 'sort_order' => 1]);

        $batchRes = $this->postJson('/api/v1/markers/batch', [
            'items' => [
                [
                    'type' => 'bookmark',
                    'book_osis_id' => 'John',
                    'chapter_number' => 3,
                    'verse_start' => 16,
                    'label' => 'Gospel in a nutshell',
                    'tag_ids' => [$tag->id],
                ],
                [
                    'type' => 'highlight',
                    'book_osis_id' => 'Ps',
                    'chapter_number' => 23,
                    'verse_number' => 1,
                    'verse_end' => 3,
                    'color' => 'yellow',
                ],
            ],
        ])->assertCreated()
            ->assertJsonPath('data.count', 2);

        $bookmarkId = $batchRes->json('data.created.0.item.id');
        $highlightId = $batchRes->json('data.created.1.item.id');

        $this->postJson("/api/v1/markers/highlight/{$highlightId}/labels/{$tag->id}")
            ->assertOk()
            ->assertJsonCount(1, 'data.tags');

        $this->deleteJson("/api/v1/markers/highlight/{$highlightId}/labels/{$tag->id}")
            ->assertOk()
            ->assertJsonCount(0, 'data.tags');

        $this->getJson('/api/v1/sync/status')
            ->assertOk()
            ->assertJsonPath('data.total_events', 2);

        $this->deleteJson('/api/v1/markers/batch', [
            'items' => [
                ['type' => 'bookmark', 'id' => $bookmarkId],
                ['type' => 'highlight', 'id' => $highlightId],
            ],
        ])->assertOk()->assertJsonPath('data.deleted', 2);
    }

    public function test_pin_preset_upsert_position_update_and_progress_mark_history(): void
    {
        $user = User::factory()->create();
        Sanctum::actingAs($user);

        $create = $this->postJson('/api/v1/pins', [
            'preset_id' => 0,
            'book_osis_id' => 'Gen',
            'chapter_number' => 1,
            'verse_number' => 1,
            'module_key' => 'KJV',
            'label' => 'OT Reading',
        ])->assertCreated();

        $pinId = $create->json('data.id');

        $this->putJson("/api/v1/pins/{$pinId}", [
            'book_osis_id' => 'Gen',
            'chapter_number' => 2,
            'verse_number' => 7,
        ])->assertOk()->assertJsonPath('data.chapter_number', 2);

        $this->getJson("/api/v1/pins/{$pinId}/history")
            ->assertOk()
            ->assertJsonCount(1, 'data')
            ->assertJsonPath('data.0.chapter_number', 1);
    }

    public function test_user_modules_history_last_search_history_songs_and_editorial_devotionals(): void
    {
        $user = User::factory()->create();
        Sanctum::actingAs($user);

        $mod = Module::create([
            'key' => 'KJV',
            'name' => 'King James Version',
            'type' => ModuleType::Bible,
            'language' => 'en',
            'is_installed' => true,
        ]);

        $this->postJson("/api/v1/my-versions/{$mod->id}/download")->assertCreated();
        $this->postJson("/api/v1/my-versions/{$mod->id}/favorite")->assertOk()->assertJsonPath('data.is_favorite', true);
        $this->postJson("/api/v1/my-versions/{$mod->id}/mark-read")->assertOk();
        $this->putJson('/api/v1/my-versions/reorder', ['module_ids' => [$mod->id]])->assertOk();
        $this->getJson('/api/v1/my-versions')->assertOk()->assertJsonCount(1, 'data');

        $this->postJson('/api/v1/history', [
            'book_osis_id' => 'John',
            'chapter_number' => 3,
            'verse_number' => 16,
            'module_key' => 'KJV',
        ])->assertCreated();
        $this->getJson('/api/v1/history/last')->assertOk()->assertJsonPath('data.book_osis_id', 'John');

        $this->getJson('/api/v1/search?q=shepherd')->assertOk();
        $this->getJson('/api/v1/search/history')->assertOk()->assertJsonCount(1, 'data');
        $this->getJson('/api/v1/search/suggestions?q=shep')->assertOk()->assertJsonCount(1, 'data');
        $this->deleteJson('/api/v1/search/history')->assertOk();

        $book = SongBook::create(['slug' => 'test-hymns', 'title' => 'Test Hymns', 'language' => 'en', 'is_active' => true]);
        $song = Song::create(['song_book_id' => $book->id, 'number' => 1, 'title' => 'Amazing Grace', 'lyrics' => 'Amazing grace how sweet the sound']);
        $this->getJson("/api/v1/song-books/{$book->id}")->assertOk()->assertJsonPath('data.title', 'Test Hymns');
        $this->getJson("/api/v1/songs/{$song->id}")->assertOk()->assertJsonPath('data.title', 'Amazing Grace');

        EditorialDevotional::create([
            'slug' => 'daily-hope',
            'title' => 'Daily Hope',
            'body' => 'Trust in the Lord.',
            'publish_date' => now()->toDateString(),
            'language' => 'en',
            'is_published' => true,
        ]);
        $this->getJson('/api/v1/devotionals/editorial/today')->assertOk()->assertJsonPath('data.slug', 'daily-hope');
        $this->getJson('/api/v1/devotionals/editorial/daily-hope')->assertOk()->assertJsonPath('data.title', 'Daily Hope');

        $this->putJson('/api/v1/notifications/token', [
            'device_id' => 'dev-1',
            'platform' => 'android',
            'token' => 'fcm-token-123',
        ])->assertOk();
        $this->postJson('/api/v1/notifications/sync-nudge')->assertOk();

        $ari = AriHelper::encode(43, 3, 16);
        $this->getJson("/api/v1/compare/verse/{$ari}")->assertOk()->assertJsonPath('data.reference', 'John 3:16');
        $this->getJson('/api/v1/compare/chapter/43/3')->assertOk()->assertJsonPath('data.book_osis_id', 'John');
        $this->getJson('/api/v1/footnotes?module=KJV&book=Gen&chapter=1&verse=1')->assertOk();
    }

    public function test_reading_plan_progress_endpoint_and_profile_bio(): void
    {
        $user = User::factory()->create();
        Sanctum::actingAs($user);

        $this->putJson('/api/v1/auth/user', ['bio' => 'Bible student'])->assertOk()->assertJsonPath('data.bio', 'Bible student');

        $plan = ReadingPlan::create([
            'name' => 'Gospel of John',
            'slug' => 'gospel-of-john',
            'language' => 'en',
            'category' => 'gospels',
            'description' => '21 days through John',
            'duration_days' => 21,
            'plan_data' => [['day' => 1, 'passages' => ['John 1']]],
            'is_system' => true,
        ]);

        $this->postJson("/api/v1/reading-plans/{$plan->id}/subscribe")->assertCreated();
        $this->putJson("/api/v1/reading-plans/{$plan->id}/progress", ['day' => 1, 'bible_version_slug' => 'KJV'])->assertOk();
        $this->getJson("/api/v1/reading-plans/{$plan->id}/progress")
            ->assertOk()
            ->assertJsonPath('data.status', 'active')
            ->assertJsonPath('data.bible_version_slug', 'KJV');
    }
}
