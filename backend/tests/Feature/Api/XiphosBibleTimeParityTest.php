<?php

namespace Tests\Feature\Api;

use App\Http\Middleware\SetLocale;
use App\Models\User;
use App\Services\Sword\Readers\RawGenBookReader;
use App\Services\Xiphos\PrayerJournalService;
use App\Services\Xiphos\SwordBookmarkXmlService;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Tests\TestCase;
use ZipArchive;

class XiphosBibleTimeParityTest extends TestCase
{
    use RefreshDatabase;

    public function test_xiphos_prayer_templates_and_portable_sword_rawgenbook_zip_roundtrip(): void
    {
        $user = User::factory()->create();

        $res = $this->actingAs($user, 'sanctum')->getJson('/api/v1/xiphos/prayer-templates');
        $res->assertOk();
        $this->assertCount(6, $res->json('templates'));

        $daily = $this->actingAs($user, 'sanctum')->getJson('/api/v1/xiphos/prayer-templates?template=daily_journal');
        $daily->assertOk();
        $this->assertGreaterThan(365, count($daily->json('nodes')));

        // Export portable SWORD RawGenBook .zip & verify our JS.3 RawGenBookReader reads it back cleanly!
        $svc = new PrayerJournalService();
        $nodes = $svc->generateTemplate('outlined_topic', 'SermonNotes');
        $tmpDir = sys_get_temp_dir() . DIRECTORY_SEPARATOR . 'hisword_xi1_' . uniqid();
        mkdir($tmpDir, 0775, true);
        $zipPath = $tmpDir . DIRECTORY_SEPARATOR . 'sermonnotes.zip';

        $svc->exportAsSwordGenBookZip('SermonNotes', 'My Sermon Notes', $nodes, $zipPath);
        $this->assertFileExists($zipPath);

        $zip = new ZipArchive();
        $this->assertTrue($zip->open($zipPath) === true);
        $zip->extractTo($tmpDir . DIRECTORY_SEPARATOR . 'extracted');
        $zip->close();

        $reader = new RawGenBookReader($tmpDir . '/extracted/modules/genbook/rawgenbook/sermonnotes/sermonnotes', 'sermonnotes', encoding: 'UTF-8');
        $keys = $reader->getKeys();
        $this->assertContains('/I. Introduction', $keys);
        $this->assertContains('/I. Introduction/A. Historical Setting', $keys);
        $this->assertStringContainsString('Opening Scripture', (string) $reader->readEntry('/I. Introduction'));
    }

    public function test_xiphos_verse_list_and_passage_exporter_including_latex_and_parallel(): void
    {
        $user = User::factory()->create();

        $vl = $this->actingAs($user, 'sanctum')->postJson('/api/v1/verse-lists/parse', [
            'references' => 'John 3:16; Rom 8:28-30; Ps 23:1-ff',
            'module' => 'KJV',
            'format' => 'xml',
        ]);
        $vl->assertOk();
        $this->assertSame(10, count($vl->json('entries')));
        $this->assertStringContainsString('<SwordBookmarks', (string) $vl->json('exported'));

        $latex = $this->actingAs($user, 'sanctum')->postJson('/api/v1/export/passage', [
            'reference' => 'John 3:16-17',
            'modules' => ['KJV', 'ASV'],
            'format' => 'latex',
            'verse_numbers' => true,
        ]);
        $latex->assertOk();
        $this->assertSame(2, $latex->json('verse_count'));
        $this->assertStringContainsString('\\subsection*{', (string) $latex->json('content'));
        $this->assertStringContainsString('[KJV]', (string) $latex->json('content'));
    }

    public function test_crosswire_swordbookmarks_xml_import_export_and_rawfiles_personal_commentary(): void
    {
        $user = User::factory()->create();

        $xmlSvc = new SwordBookmarkXmlService();
        $sampleXml = $xmlSvc->exportXml([
            [
                'caption' => 'Gospel Promises',
                'bookmarks' => [
                    ['key' => 'John.3.16', 'modulename' => 'KJV', 'description' => 'God so loved the world'],
                    ['key' => 'Rom.8.28', 'modulename' => 'KJV', 'description' => 'All things work together'],
                ],
                'folders' => [],
            ],
        ]);
        $this->assertStringContainsString('syntaxVersion="1.0"', $sampleXml);

        $imp = $this->actingAs($user, 'sanctum')->postJson('/api/v1/bookmarks/import/xml', ['xml' => $sampleXml]);
        $imp->assertOk()->assertJson(['imported' => 2, 'folders_parsed' => 1]);

        $exp = $this->actingAs($user, 'sanctum')->get('/api/v1/bookmarks/export/xml');
        $exp->assertOk();
        $this->assertStringContainsString('Gospel Promises', $exp->getContent());
        $this->assertStringContainsString('John.3.16', $exp->getContent());

        // Writable SWORD RawFiles Personal Commentary (BT.7)
        $create = $this->actingAs($user, 'sanctum')->postJson('/api/v1/modules/create-personal', ['key' => 'MyPersonal']);
        $create->assertCreated()->assertJson(['writable' => true]);

        $write = $this->actingAs($user, 'sanctum')->putJson('/api/v1/commentaries/MyPersonal/John/3/16', [
            'content' => '<p>Personal study note on John 3:16</p>',
        ]);
        $write->assertOk()->assertJson(['saved' => true]);
    }

    public function test_40_locales_including_xiphos_and_bibletime_with_rtl_support(): void
    {
        $this->assertCount(40, SetLocale::SUPPORTED_LOCALES);
        foreach (['cy', 'da', 'en-GB', 'fa', 'fi', 'he', 'lv', 'nb', 'tr', 'br', 'et'] as $loc) {
            $this->assertContains($loc, SetLocale::SUPPORTED_LOCALES);
            $this->assertFileExists(lang_path("{$loc}.json"));
        }
        $this->assertContains('ar', SetLocale::RTL_LOCALES);
        $this->assertContains('fa', SetLocale::RTL_LOCALES);
        $this->assertContains('he', SetLocale::RTL_LOCALES);
    }
}
