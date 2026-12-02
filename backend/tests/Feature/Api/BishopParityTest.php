<?php

namespace Tests\Feature\Api;

use App\Enums\ModuleType;
use App\Models\Module;
use App\Models\User;
use App\Models\Verse;
use App\Services\Bishop\EusebianCanonService;
use App\Services\Bishop\NtvmrService;
use App\Services\Sword\ConfParser;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

class BishopParityTest extends TestCase
{
    use RefreshDatabase;

    private User $user;

    protected function setUp(): void
    {
        parent::setUp();
        $this->user = User::factory()->create();
        Sanctum::actingAs($this->user);
    }

    public function test_interlinear_verse_words_and_eusebian_canons_and_biblesync(): void
    {
        $module = Module::create([
            'key' => 'BISHOPTEST',
            'name' => 'Bishop Test Strongs Bible',
            'type' => ModuleType::Bible,
            'language' => 'en',
            'is_installed' => true,
        ]);

        Verse::create([
            'module_id' => $module->id,
            'book_osis_id' => 'John',
            'chapter_number' => 3,
            'verse_number' => 16,
            'text_raw' => '<w lemma="strong:G1063">For</w> <w lemma="strong:G2316" morph="robinson:N-NSM">God</w> <w lemma="strong:G25" morph="robinson:V-AAI-3S">loved</w>',
        ]);

        // BS.1: Word-by-word interlinear breakdown
        $this->getJson('/api/v1/verse-study/words?module=BISHOPTEST&book=John&chapter=3&verse=16')
            ->assertOk()
            ->assertJsonPath('data.has_strongs', true)
            ->assertJsonPath('data.words.1.text', 'God')
            ->assertJsonPath('data.words.1.strongs.0', 'G2316')
            ->assertJsonPath('data.words.1.morph', 'N-NSM');

        // BS.3: Eusebian Canons chapter markers, parallels & Canon Table I..X
        $this->getJson('/api/v1/eusebian/chapter?book=Mark&chapter=1')
            ->assertOk()
            ->assertJsonPath('data.markers.1.table', 'II');

        $this->getJson('/api/v1/eusebian/parallels?book=Mark&chapter=1&verse=1&module=BISHOPTEST')
            ->assertOk()
            ->assertJsonPath('data.found', true)
            ->assertJsonPath('data.table', 'II')
            ->assertJsonCount(3, 'data.columns');

        $this->getJson('/api/v1/eusebian/tables/I')
            ->assertOk()
            ->assertJsonPath('data.table', 'I');

        // BS.5: BibleSync speaker broadcast + bubble-to-top deduplication + audience poll
        $this->postJson('/api/v1/biblesync/broadcast', [
            'passphrase' => 'SundaySchool',
            'user_name' => 'Pastor',
            'cmd' => 'nav',
            'osis_ref' => 'John.3.16',
            'module_key' => 'KJV',
        ])->assertStatus(201);

        $this->postJson('/api/v1/biblesync/broadcast', [
            'passphrase' => 'SundaySchool',
            'user_name' => 'Pastor',
            'cmd' => 'chat',
            'message' => 'Turn to John 3:16',
        ])->assertStatus(201);

        $this->getJson('/api/v1/biblesync/poll?passphrase=SundaySchool')
            ->assertOk()
            ->assertJsonPath('data.count', 2);
    }

    public function test_ntvmr_xml_parser_ot_guard_and_conf_parser_bishop_metadata(): void
    {
        $ntvmr = app(NtvmrService::class);
        $xml = '<manuscripts><manuscript docID="20001" gaNum="01 (Sinaiticus)"><originYear>IV</originYear>'
            . '<page pageID="99" folio="247r" biblicalContent="John 3:1-21">'
            . '<image thumbURL="https://ntvmr.uni-muenster.de/t.jpg" viewURL="https://ntvmr.uni-muenster.de/v.jpg" />'
            . '<transcription uri="https://ntvmr.uni-muenster.de/tr.html" />'
            . '</page></manuscript></manuscripts>';

        $parsed = $ntvmr->parseWitnessXml($xml);
        $this->assertCount(1, $parsed);
        $this->assertSame('01', $parsed[0]['ga_num']);
        $this->assertSame('IV', $parsed[0]['century']);
        $this->assertSame('247r', $parsed[0]['pages'][0]['folio']);

        // OT guard returns friendly message without network call
        $this->getJson('/api/v1/manuscripts/witnesses?osis=Gen.1.1')
            ->assertOk()
            ->assertJsonPath('data.nt_only', true);

        // Digital ECM URL builder
        $this->getJson('/api/v1/manuscripts/decm?osis=John.3.16')
            ->assertOk()
            ->assertJsonPath('data.nt_only', false);

        // CrossWire Eusebian XML `assocates` typo parser
        $eus = app(EusebianCanonService::class);
        $entry = $eus->parseSwordEusebianXml('<EusebianNumber id="2.1" table="II" osisRef="Mark.1.1-2" assocates="1.103 3.70" />');
        $this->assertSame('II', $entry['table']);
        $this->assertSame(['1.103', '3.70'], $entry['associates']);

        // ConfParser localized metadata, UnlockInfo & Unorthodox flag + Bishop locales
        $conf = app(ConfParser::class)->extractMetadata(app(ConfParser::class)->parse(
            "[TestCult]\nDescription=Test\nDescription_de=Test DE\nCategory=Cults / Unorthodox / Questionable Material\nUnlockInfo=Buy key at example.org\nShortCopyright=Public Domain\n"
        ));
        $this->assertTrue($conf['is_unorthodox']);
        $this->assertSame('Buy key at example.org', $conf['unlock_info']);
        $this->assertSame('Test DE', $conf['localized_descriptions']['de']);

        // Bishop locales (af, bg, hu, lt, my, pl, tpi, vi) supported on POST /locale
        $this->actingAs($this->user)->post('/locale', ['lang' => 'vi'])->assertRedirect();
        $this->actingAs($this->user)->post('/locale', ['lang' => 'tpi'])->assertRedirect();
    }
}
