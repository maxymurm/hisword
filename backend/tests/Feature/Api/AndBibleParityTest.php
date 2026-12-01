<?php

namespace Tests\Feature\Api;

use App\Models\Bookmark;
use App\Models\History;
use App\Models\Tag;
use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

class AndBibleParityTest extends TestCase
{
    use RefreshDatabase;

    public function test_rich_label_styles_and_orphan_deletion(): void
    {
        $user = User::factory()->create();
        Sanctum::actingAs($user);

        $create = $this->postJson('/api/v1/labels', [
            'name' => 'Promises',
            'color' => '#2E7D32',
            'favourite' => true,
            'custom_icon' => 'star',
            'underline_style' => true,
            'marker_style_whole_verse' => true,
        ]);

        $create->assertStatus(201)
            ->assertJsonPath('data.favourite', true)
            ->assertJsonPath('data.custom_icon', 'star')
            ->assertJsonPath('data.underline_style', true);

        $tagId = $create->json('data.id');

        $bm = Bookmark::create([
            'user_id' => $user->id,
            'book_osis_id' => 'John',
            'chapter_number' => 3,
            'verse_start' => 16,
            'verse_end' => 16,
            'module_key' => 'KJV',
            'label' => 'John 3:16',
        ]);
        $bm->tags()->attach($tagId);

        $delete = $this->deleteJson("/api/v1/labels/{$tagId}?delete_orphaned=1");
        $delete->assertOk()->assertJsonPath('data.orphaned_deleted', 1);
        $this->assertTrue((bool) $bm->fresh()->is_deleted);
    }

    public function test_generic_bookmarks_and_18_column_csv_round_trip(): void
    {
        $user = User::factory()->create();
        Sanctum::actingAs($user);

        // Generic bookmark on Commentary / GenBook
        $gb = $this->postJson('/api/v1/generic-bookmarks', [
            'module_key' => 'MHCC',
            'entry_key' => 'Gen.1.1',
            'caption' => 'Creation commentary note',
            'notes' => 'Key insight on In the beginning',
            'custom_icon' => 'lightbulb',
        ]);
        $gb->assertStatus(201)->assertJsonPath('data.module_key', 'MHCC');

        $this->getJson('/api/v1/generic-bookmarks?module_key=MHCC')
            ->assertOk()
            ->assertJsonCount(1, 'data');

        // 18-Column CSV Export & Import
        $bm = Bookmark::create([
            'user_id' => $user->id,
            'book_osis_id' => 'Ps',
            'chapter_number' => 23,
            'verse_start' => 1,
            'verse_end' => 3,
            'module_key' => 'KJV',
            'label' => 'Ps 23:1-3',
            'description' => 'The Lord is my shepherd',
        ]);
        $tag = Tag::create(['user_id' => $user->id, 'name' => 'Shepherd', 'color' => '#4F46E5']);
        $bm->tags()->attach($tag->id);

        $csvResp = $this->postJson('/api/v1/export/csv');
        $csvResp->assertOk()->assertJsonPath('data.count', 1);
        $csvText = $csvResp->json('data.csv');
        $this->assertStringContainsString('osisRef;bibleRef;document', $csvText);
        $this->assertStringContainsString('Shepherd', $csvText);

        // Import into a second user (verifies auto-label creation)
        $user2 = User::factory()->create();
        Sanctum::actingAs($user2);
        $importResp = $this->postJson('/api/v1/import/csv', ['csv' => $csvText]);
        $importResp->assertOk()
            ->assertJsonPath('data.created', 1)
            ->assertJsonPath('data.labels_created', 1)
            ->assertJsonPath('data.errors', 0);
    }

    public function test_workspaces_clone_studypad_entries_mydocuments_and_ai_cache(): void
    {
        $user = User::factory()->create();
        Sanctum::actingAs($user);

        // Workspaces CRUD + Clone
        $ws = $this->postJson('/api/v1/workspaces', [
            'name' => 'Greek Exegesis',
            'workspace_color' => '#0F766E',
            'windows_json' => [['id' => 'w1', 'docType' => 'BIBLE', 'moduleKey' => 'KJV', 'syncGroup' => 1]],
        ]);
        $ws->assertStatus(201);
        $wsId = $ws->json('data.id');

        $cloned = $this->postJson("/api/v1/workspaces/{$wsId}/clone");
        $cloned->assertStatus(201)->assertJsonPath('data.name', 'Greek Exegesis (Copy)');

        // Label-backed StudyPad entries + search
        $tag = Tag::create(['user_id' => $user->id, 'name' => 'Grace', 'color' => '#4F46E5']);
        $entry = $this->postJson("/api/v1/studypads/{$tag->id}/entries", [
            'entry_type' => 'text',
            'content' => 'Grace upon grace in John 1:16',
            'indent_level' => 1,
        ]);
        $entry->assertStatus(201)->assertJsonPath('data.indent_level', 1);

        $this->getJson('/api/v1/studypads/search?q=Grace')
            ->assertOk()
            ->assertJsonCount(1, 'data');

        // MyDocuments
        $doc = $this->postJson('/api/v1/my-documents', [
            'title' => 'Romans Study Guide',
            'format' => 'markdown',
            'pages_json' => [['id' => 'p1', 'title' => 'Chapter 8', 'content' => 'No condemnation in Rom 8:1']],
        ]);
        $doc->assertStatus(201)->assertJsonPath('data.title', 'Romans Study Guide');

        // AI Study Prompts & Offline Cache
        $prompt = $this->postJson('/api/v1/ai-study/prompts', [
            'name' => 'Context Brief',
            'user_prompt_template' => 'Explain {{reference}}',
        ]);
        $prompt->assertStatus(201);

        $cache = $this->postJson('/api/v1/ai-study/cache', [
            'prompt_id' => $prompt->json('data.id'),
            'passage_ref' => 'John 3:16',
            'provider' => 'Gemini',
            'model' => 'gemini-2.0-flash',
            'response_markdown' => 'Nicodemus dialogue context...',
        ]);
        $cache->assertStatus(201);

        $this->getJson('/api/v1/ai-study/cache?passage_ref=John+3:16')
            ->assertOk()
            ->assertJsonCount(1, 'data');
    }

    public function test_web_statistics_queries_live_database_and_memorize_route_loads(): void
    {
        $user = User::factory()->create();
        History::create([
            'user_id' => $user->id,
            'book_osis_id' => 'John',
            'chapter_number' => 3,
            'verse_number' => 16,
            'module_key' => 'KJV',
            'duration_seconds' => 180,
            'is_deleted' => false,
            'created_at' => now(),
        ]);

        $this->actingAs($user)
            ->get('/statistics')
            ->assertOk();

        $this->get('/memorize')->assertOk();
    }
}
