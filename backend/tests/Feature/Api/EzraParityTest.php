<?php

namespace Tests\Feature\Api;

use App\Enums\ModuleType;
use App\Models\Module;
use App\Models\Note;
use App\Models\Tag;
use App\Models\User;
use App\Models\Verse;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

class EzraParityTest extends TestCase
{
    use RefreshDatabase;

    private User $user;

    protected function setUp(): void
    {
        parent::setUp();
        $this->user = User::factory()->create();
        Sanctum::actingAs($this->user);
    }

    public function test_tag_groups_direct_verse_tags_book_statistics_and_matrix(): void
    {
        $tagGrace = Tag::create(['user_id' => $this->user->id, 'name' => 'Grace', 'color' => '#22c55e']);
        $tagLove = Tag::create(['user_id' => $this->user->id, 'name' => 'Love', 'color' => '#ef4444']);

        // Create Tag Group and attach tags
        $groupResp = $this->postJson('/api/v1/tag-groups', [
            'title' => 'Soteriology',
            'tag_ids' => [$tagGrace->id],
        ]);
        $groupResp->assertStatus(201)->assertJsonPath('data.title', 'Soteriology');
        $groupId = $groupResp->json('data.id');

        $this->postJson("/api/v1/tag-groups/{$groupId}/tags", [
            'tag_ids' => [$tagLove->id],
        ])->assertOk()->assertJsonCount(2, 'data.tag_ids');

        // Batch assign direct verse tags across John & Rom
        $this->postJson('/api/v1/verse-tags/batch', [
            'tag_id' => $tagGrace->id,
            'verses' => [
                ['book_osis_id' => 'John', 'chapter_number' => 1, 'verse_number' => 14],
                ['book_osis_id' => 'John', 'chapter_number' => 1, 'verse_number' => 17],
                ['book_osis_id' => 'Rom', 'chapter_number' => 3, 'verse_number' => 24],
            ],
        ])->assertStatus(201)->assertJsonPath('data.assigned_count', 3);

        $this->postJson('/api/v1/verse-tags/batch', [
            'tag_id' => $tagLove->id,
            'verses' => [
                ['book_osis_id' => 'John', 'chapter_number' => 3, 'verse_number' => 16],
                ['book_osis_id' => 'Rom', 'chapter_number' => 5, 'verse_number' => 8],
            ],
        ])->assertStatus(201);

        // Book verse tags + tagged chapters bitmap
        $this->getJson("/api/v1/verse-tags/book/John?tag_group_id={$groupId}")
            ->assertOk()
            ->assertJsonPath('data.tagged_chapters', [1, 3]);

        // Book Tag Statistics with high-frequency clustering
        $this->getJson('/api/v1/tags/book-statistics/John')
            ->assertOk()
            ->assertJsonPath('data.overall_tag_count', 3)
            ->assertJsonPath('data.most_frequent.0.name', 'Grace')
            ->assertJsonPath('data.most_frequent.0.count', 2);

        // 2D Tag x Book Distribution Matrix
        $this->getJson('/api/v1/tags/distribution-matrix')
            ->assertOk()
            ->assertJsonCount(2, 'data.books')
            ->assertJsonCount(2, 'data.rows');

        // Tag Intro / Conclusion notes + auto-delete when cleared
        $this->putJson("/api/v1/tags/{$tagGrace->id}/note", [
            'introduction' => 'Intro about grace.',
            'conclusion' => 'Conclusion about grace.',
        ])->assertOk()->assertJsonPath('data.introduction', 'Intro about grace.');

        $this->getJson("/api/v1/verse-lists/tags?tag_ids={$tagGrace->id}")
            ->assertOk()
            ->assertJsonPath('data.total', 3)
            ->assertJsonPath('data.tag_note.introduction', 'Intro about grace.');

        $this->putJson("/api/v1/tags/{$tagGrace->id}/note", [
            'introduction' => '',
            'conclusion' => '',
        ])->assertOk()->assertJsonPath('data.deleted', true);
    }

    public function test_note_files_and_book_level_notes_and_ezra_exports(): void
    {
        $nf = $this->postJson('/api/v1/note-files', ['title' => 'Sermon Prep'])
            ->assertStatus(201);
        $nfId = $nf->json('data.id');

        // Book-level note (chapter 0, verse 0) scoped to NoteFile
        $this->postJson('/api/v1/notes', [
            'book_osis_id' => 'John',
            'chapter_number' => 0,
            'verse_start' => 0,
            'title' => 'Book Overview',
            'content' => '**Theme**: Belief in Jesus as Son of God.',
            'note_file_id' => $nfId,
        ])->assertStatus(201);

        $this->getJson("/api/v1/notes?note_file_id={$nfId}")
            ->assertOk()
            ->assertJsonCount(1, 'data');

        // Export 2-column Book Notes DOCX (valid PKZIP header)
        $docxResp = $this->get("/api/v1/export/docx/book-notes?book=John&note_file_id={$nfId}");
        $docxResp->assertOk();
        $this->assertStringStartsWith('PK', $docxResp->getContent());

        // Export Ezra Unified CSV
        $csvResp = $this->get('/api/v1/export/csv/ezra');
        $csvResp->assertOk();
        $this->assertStringContainsString('Book;Chapter;Verse;Tags;TagGroups;Notes', $csvResp->getContent());
    }

    public function test_locale_post_route_and_search_book_stats_and_multi_commentary(): void
    {
        // POST /locale works (no longer 404) & supports Ezra locales (ro, sk, sl, pt-BR)
        $this->actingAs($this->user)
            ->post('/locale', ['lang' => 'ro'])
            ->assertRedirect();

        $module = Module::create([
            'key' => 'EZRATEST',
            'name' => 'Ezra Test Translation',
            'type' => ModuleType::Bible,
            'language' => 'en',
            'is_installed' => true,
        ]);
        Verse::create([
            'module_id' => $module->id,
            'book_osis_id' => 'Gen',
            'chapter_number' => 1,
            'verse_number' => 1,
            'text_raw' => 'In the beginning God created the heaven and the earth.',
        ]);
        Verse::create([
            'module_id' => $module->id,
            'book_osis_id' => 'John',
            'chapter_number' => 1,
            'verse_number' => 1,
            'text_raw' => 'In the beginning was the Word, and the Word was with God.',
        ]);

        // Search returns canonical book_stats & respects word_boundaries
        $this->getJson('/search/query?q=beginning&module=EZRATEST&word_boundaries=1')
            ->assertOk()
            ->assertJsonPath('meta.total', 2)
            ->assertJsonPath('book_stats.Gen', 1)
            ->assertJsonPath('book_stats.John', 1);

        // Stacked multi-commentary batch endpoint
        $this->getJson('/api/v1/commentaries/verse?book=John&chapter=1&verse=1&bible_module=EZRATEST')
            ->assertOk()
            ->assertJsonPath('data.reference', 'John 1:1');

        // Deep Word Study API v1 endpoint with BLB URL
        $this->getJson('/api/v1/word-study/G26?module=EZRATEST')
            ->assertOk()
            ->assertJsonPath('strongs', 'G26');
    }
}
