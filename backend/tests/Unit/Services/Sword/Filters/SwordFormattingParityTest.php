<?php

namespace Tests\Unit\Services\Sword\Filters;

use App\Services\Sword\Filters\GbfFilter;
use App\Services\Sword\Filters\OsisFilter;
use App\Services\Sword\Filters\PlainFilter;
use App\Services\Sword\Filters\TeiFilter;
use App\Services\Sword\Filters\ThmlFilter;
use PHPUnit\Framework\TestCase;

class SwordFormattingParityTest extends TestCase
{
    public function test_osis_milestoned_paragraph_divs_preserve_paragraphs(): void
    {
        $osis = '<title>Tractate XI.</title><div sID="g1" type="paragraph"/>Chapter II.<div eID="g1" type="paragraph"/><div sID="g2" type="paragraph"/>1. Opportunely has the Lord.<div eID="g2" type="paragraph"/>';
        $html = (new OsisFilter())->toHtml($osis);

        $this->assertStringContainsString('<p>Chapter II.</p>', $html);
        $this->assertStringContainsString('<p>1. Opportunely has the Lord.</p>', $html);
    }

    public function test_osis_hoists_title_out_of_p_tag(): void
    {
        $osis = '<p><title>Paragraph 1</title> The Holy Scripture is the only sufficient rule.</p>';
        $html = (new OsisFilter())->toHtml($osis);

        $this->assertStringContainsString('<h4 class="section-title">Paragraph 1</h4><p>The Holy Scripture', $html);
    }

    public function test_osis_plain_text_never_glues_paragraphs(): void
    {
        $osis = '<p>First sentence.</p><p>Second sentence.</p>';
        $plain = (new OsisFilter())->toPlainText($osis);

        $this->assertEquals('First sentence. Second sentence.', $plain);
    }

    public function test_thml_plain_text_never_glues_words_across_br_and_p(): void
    {
        $thml = '<p>THE<br>PILGRIM\'S PROGRESS<br>FROM</p><p>JOHN BUNYAN</p>';
        $plain = (new ThmlFilter())->toPlainText($thml);

        $this->assertEquals("THE PILGRIM'S PROGRESS FROM JOHN BUNYAN", $plain);
    }

    public function test_thml_converts_div1_and_poetry_tags(): void
    {
        $thml = '<div1><lg><l>Line one</l><l>Line two</l></lg></div1>';
        $html = (new ThmlFilter())->toHtml($thml);

        $this->assertStringContainsString('<section class="thml-section">', $html);
        $this->assertStringContainsString('<div class="poetry-line">Line one</div>', $html);
    }

    public function test_gbf_preserves_blank_line_paragraphs_in_html(): void
    {
        $gbf = "3:16\n  on (a-16)\n  <FI>Eis<Fi>, as in ver. 36.\n\n  so (b-3)\n  I have hesitated.";
        $html = (new GbfFilter())->toHtml($gbf);

        $this->assertStringContainsString('<p>', $html);
        $this->assertStringContainsString('</p><p>', $html);
        $this->assertStringContainsString('<em>Eis</em>', $html);
    }

    public function test_tei_handles_type_italic_and_no_double_dot_on_sense(): void
    {
        $tei = '<hi type="italic">Part of Speech</hi>: Verb<lb/><hi type="italic">Tense</hi>: Aorist';
        $html = (new TeiFilter())->toHtml($tei);
        $this->assertStringContainsString('<em>Part of Speech</em>: Verb<br /><em>Tense</em>: Aorist', $html);

        $senseTei = '<sense n="1.">First meaning</sense><sense n="(a)">Sub meaning</sense>';
        $senseHtml = (new TeiFilter())->toHtml($senseTei);
        $this->assertStringNotContainsString('1..', $senseHtml);
        $this->assertStringNotContainsString('1. .', $senseHtml);
        $this->assertStringContainsString('>1.<', $senseHtml);
        $this->assertStringContainsString('>(a)<', $senseHtml);
    }

    public function test_plain_filter_wraps_blank_line_paragraphs(): void
    {
        $html = (new PlainFilter())->toHtml("First paragraph.\n\nSecond paragraph.");
        $this->assertEquals('<p>First paragraph.</p><p>Second paragraph.</p>', $html);
    }
}
