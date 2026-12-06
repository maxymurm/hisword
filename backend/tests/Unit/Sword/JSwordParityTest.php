<?php

namespace Tests\Unit\Sword;

use App\Services\Sword\Compression\SwordDecompressor;
use App\Services\Sword\ConfParser;
use App\Services\Sword\Crypto\SapphireCipher;
use App\Services\Sword\Encoding\SwordEncoding;
use App\Services\Sword\Filters\GbfFilter;
use App\Services\Sword\Filters\OsisFilter;
use App\Services\Sword\Filters\TeiFilter;
use App\Services\Sword\Filters\ThmlFilter;
use App\Services\Sword\Passage\PassageParser;
use App\Services\Sword\Readers\RawFilesReader;
use App\Services\Sword\Readers\RawGenBookReader;
use App\Services\Sword\Readers\RawLDReader;
use App\Services\Sword\Readers\ZLDReader;
use App\Services\Sword\Readers\ZTextReader;
use App\Services\Sword\SwordManager;
use App\Services\Sword\SwordSearcher;
use App\Services\Sword\Versification\VersificationMapper;
use App\Services\Sword\Versification\VersificationRegistry;
use PHPUnit\Framework\TestCase;

class JSwordParityTest extends TestCase
{
    private string $tmpDir;

    protected function setUp(): void
    {
        parent::setUp();
        $this->tmpDir = sys_get_temp_dir() . DIRECTORY_SEPARATOR . 'hisword_jsword_' . uniqid();
        mkdir($this->tmpDir, 0775, true);
    }

    protected function tearDown(): void
    {
        $this->removeDir($this->tmpDir);
        parent::tearDown();
    }

    private function removeDir(string $dir): void
    {
        if (!is_dir($dir)) {
            return;
        }
        foreach (scandir($dir) ?: [] as $item) {
            if ($item === '.' || $item === '..') {
                continue;
            }
            $p = $dir . DIRECTORY_SEPARATOR . $item;
            is_dir($p) ? $this->removeDir($p) : @unlink($p);
        }
        @rmdir($dir);
    }

    public function test_js1_sapphire_ii_cipher_roundtrip_and_non_xor(): void
    {
        $key = 'CrossWireSecretKey';
        $plain = 'In the beginning God created the heaven and the earth.';
        $encrypted = SapphireCipher::encryptBytes($plain, $key);

        $this->assertNotSame($plain, $encrypted);
        // Verify it is NOT repeating-key XOR
        $xorByte0 = ord($plain[0]) ^ ord($key[0]);
        $this->assertNotSame($xorByte0, ord($encrypted[0]));

        $decrypted = SapphireCipher::decryptBytes($encrypted, $key);
        $this->assertSame($plain, $decrypted);
    }

    public function test_js2_ztext4_chapter_block_with_sapphire_before_decompress_and_cp1252(): void
    {
        $v11n = (new VersificationRegistry())->get('KJV');
        $gen11Idx = $v11n->flatIndex('Gen', 1, 1);

        // CP1252 verse containing smart quotes (0x93/0x94) & accented é (0xE9)
        $rawVerse = "\x93In the beginning\x94 \xE9";
        $compressed = gzcompress($rawVerse);
        $cipherKey = 'Unlock123';
        // SWORD spec: encrypt raw compressed block BEFORE storage
        $encBlock = SapphireCipher::encryptBytes($compressed, $cipherKey);

        file_put_contents($this->tmpDir . '/ot.czz', $encBlock);
        file_put_contents($this->tmpDir . '/ot.czs', pack('VVV', 0, strlen($encBlock), strlen($rawVerse)));

        // zText4 uses 12-byte entries: (uint32 blockNum, uint32 offsetInBlock, uint32 textSize)
        $czv = str_repeat("\0", $gen11Idx * 12) . pack('VVV', 0, 0, strlen($rawVerse));
        file_put_contents($this->tmpDir . '/ot.czv', $czv);

        $reader = new ZTextReader(
            dataPath: $this->tmpDir,
            cipherKey: $cipherKey,
            versification: $v11n,
            is4Byte: true,
            blockType: 'CHAPTER',
            compressType: 'ZIP',
            encoding: 'Latin-1',
        );

        $this->assertSame('zText4', $reader->getDriverName());
        $this->assertSame("\u{201C}In the beginning\u{201D} é", $reader->readVerse('Gen', 1, 1));
    }

    public function test_js3_real_zld_rawld_link_and_rawgenbook_treekey(): void
    {
        // 1. Real 6-byte RawLD with @LINK
        $entry1 = "G0026\n@LINK AGAPE";
        $entry2 = "AGAPE\nDivine unconditional love";
        file_put_contents($this->tmpDir . '/lex.dat', $entry1 . $entry2);
        file_put_contents($this->tmpDir . '/lex.idx', pack('VvVv', 0, strlen($entry1), strlen($entry1), strlen($entry2)));

        $rawLd = new RawLDReader($this->tmpDir . '/lex', is4Byte: false, encoding: 'UTF-8');
        $this->assertSame('Divine unconditional love', $rawLd->readEntry('G26'));

        // 2. Real 4-file zLD (Sapphire + LZSS compressed block)
        $val0 = "First compressed lexicon entry\0";
        $val1 = "Second compressed lexicon entry\0";
        $entryTableOffset = 4 + 16; // uint32 count + 2 * (uint32 start + uint32 size)
        $block = pack('VVVVV', 2, $entryTableOffset, strlen($val0), $entryTableOffset + strlen($val0), strlen($val1)) . $val0 . $val1;
        $lzss = SwordDecompressor::compressLzss($block);
        $encZdt = SapphireCipher::encryptBytes($lzss, 'DictKey');

        file_put_contents($this->tmpDir . '/zdict.zdt', $encZdt);
        file_put_contents($this->tmpDir . '/zdict.zdx', pack('VV', 0, strlen($encZdt)));
        $d0 = "ALPHA\n" . pack('VV', 0, 0);
        $d1 = "BETA\n" . pack('VV', 0, 1);
        file_put_contents($this->tmpDir . '/zdict.dat', $d0 . $d1);
        file_put_contents($this->tmpDir . '/zdict.idx', pack('VVVV', 0, strlen($d0), strlen($d0), strlen($d1)));

        $zld = new ZLDReader($this->tmpDir . '/zdict', cipherKey: 'DictKey', compressType: 'LZSS', encoding: 'UTF-8');
        $this->assertSame('First compressed lexicon entry', $zld->readEntry('ALPHA'));
        $this->assertSame('Second compressed lexicon entry', $zld->readEntry('BETA'));
        $this->assertSame(['ALPHA', 'BETA'], $zld->getKeys());

        // 3. Real 3-file RawGenBook TreeKey (.idx/.dat/.bdt)
        $payload = 'Chapter 1 body text';
        file_put_contents($this->tmpDir . '/book.bdt', $payload);
        // Node 0 (root): parent=-1, next=-1, firstChild=4, name="", udLen=0
        $node0 = pack('lll', -1, -1, 4) . "\0" . pack('v', 0);
        // Node 1 (idx=4): parent=0, next=-1, firstChild=-1, name="Chapter 1", udLen=8, bdt(0, len)
        $node1 = pack('lll', 0, -1, -1) . "Chapter 1\0" . pack('vVV', 8, 0, strlen($payload));
        file_put_contents($this->tmpDir . '/book.dat', $node0 . $node1);
        file_put_contents($this->tmpDir . '/book.idx', pack('VV', 0, strlen($node0)));

        $gb = new RawGenBookReader($this->tmpDir . '/book', 'book', encoding: 'UTF-8');
        $this->assertSame(['/Chapter 1'], $gb->getKeys());
        $this->assertSame($payload, $gb->readEntry('/Chapter 1'));
    }

    public function test_js4_and_js5_all_18_versifications_and_cross_v11n_mapping(): void
    {
        $registry = new VersificationRegistry();
        $this->assertCount(18, $registry->supported());

        // Verify distinct exact v11ns & aliases
        $this->assertSame('KJV', $registry->get('KJV')->getName());
        $this->assertSame('SynodalProt', $registry->get('SynodalP')->getName());
        $this->assertSame('Vulg', $registry->get('Vulgate')->getName());
        $this->assertSame('Luther', $registry->get('Luther')->getName());
        $this->assertSame(55, $registry->get('KJV')->getVerseCount('Gen', 31));
        $this->assertSame(54, $registry->get('German')->getVerseCount('Gen', 31));
        $this->assertSame(24, $registry->get('Synodal')->getVerseCount('Rom', 16));

        // Cross-v11n mapping: MT Gen 32:1 -> KJV Gen 31:55; MT Ps 51:1 -> KJV Ps 51:0; NRSV 3John 1:15 -> KJV 3John 1:14!b
        $mapper = new VersificationMapper($registry);
        $genShift = $mapper->mapPrimary('Gen', 32, 1, 'MT', 'KJV');
        $this->assertSame('Gen.31.55', $genShift['osis']);

        $psSuperscription = $mapper->mapPrimary('Ps', 51, 1, 'MT', 'KJV');
        $this->assertSame('Ps.51.0!a', $psSuperscription['osis']);

        $thirdJohn = $mapper->mapPrimary('3John', 1, 15, 'NRSV', 'KJV');
        $this->assertSame('3John.1.14!b', $thirdJohn['osis']);
    }

    public function test_js6_js7_js8_lzss_conf_defaults_and_markup_filters(): void
    {
        // LZSS roundtrip
        $sample = str_repeat('Grace and peace to you from God our Father. ', 20);
        $this->assertSame($sample, SwordDecompressor::decompressLzss(SwordDecompressor::compressLzss($sample)));
        $this->assertSame('Café', SwordEncoding::toUtf8("Caf\xE9", 'Latin-1'));

        // ConfParser spec defaults, ; comments, \ continuation, RTF \'XX & \u-NNNN?
        $conf = <<<CONF
; leading semicolon comment
[TestMod]
ModDrv=zText4
Description=Line one \\
line two
About=Caf\\'e9 \\par \\u8212?
GlobalOptionFilter=OSISStrongs
GlobalOptionFilter=OSISFootnotes
PreferredAbbreviation=TST
Category=Images
CONF;
        $parser = new ConfParser();
        $meta = $parser->extractMetadata($parser->parse($conf));
        $this->assertSame('Latin-1', $meta['encoding']);
        $this->assertSame('CHAPTER', $meta['block_type']);
        $this->assertSame('LZSS', $meta['compress_type']);
        $this->assertSame('TST', $meta['abbreviation']);
        $this->assertTrue($meta['is_images']);
        $this->assertCount(2, $meta['global_option_filters']);
        $this->assertStringContainsString('Café', $meta['description']);
        $this->assertStringContainsString('—', $meta['description']);

        // OSIS variants, <q marker>, note-free toPlainText, <abbr>
        $osis = new OsisFilter();
        $raw = '<q who="Jesus" marker="“">Peace</q> <seg type="x-variant" subType="x-1">first</seg><seg type="x-variant" subType="x-2">second</seg><note>secret footnote</note> <abbr expansion="Old Testament">OT</abbr>';
        $plain = $osis->toPlainText($raw);
        $this->assertStringContainsString('first', $plain);
        $this->assertStringNotContainsString('second', $plain);
        $this->assertStringNotContainsString('secret footnote', $plain);

        $secondaryHtml = $osis->toHtml($raw, ['variants' => 'secondary']);
        $this->assertStringContainsString('second', $secondaryHtml);
        $this->assertStringNotContainsString('first', $secondaryHtml);
        $this->assertStringContainsString('data-expansion="Old Testament"', $secondaryHtml);

        // ThML, GBF, TEI
        $thml = new ThmlFilter();
        $this->assertStringContainsString('data-strongs="G26"', $thml->toHtml('love<sync value="G26" type="Strongs"/>', ['strongs' => true]));
        $this->assertSame('love', $thml->toPlainText('love<note>hidden</note>'));

        $gbf = new GbfFilter();
        $this->assertSame('a < b > c', $gbf->toPlainText('a <CT> b <CG> c<RF>hidden<Rf>'));

        $tei = new TeiFilter();
        $this->assertStringContainsString('data-strongs="G26"', $tei->toHtml('<entryFree><ref target="Strong:G26">agape</ref></entryFree>'));
    }

    public function test_js9_js10_and_rawfiles_passage_parser_query_builder_and_personal_commentary(): void
    {
        $parser = new PassageParser();
        $ranges = $parser->parse('Gen 1:1-5, 10; Ps 23:1-ff; 3Jn 1:14!a; يوحنا ٣:١٦');
        $this->assertSame('Gen.1.1-Gen.1.5', $ranges[0]['osis']);
        $this->assertSame('Gen.1.10', $ranges[1]['osis']);
        $this->assertSame('Ps.23.1-Ps.23.6', $ranges[2]['osis']);
        $this->assertSame('3John.1.14!a', $ranges[3]['osis']);
        $this->assertSame('John.3.16', $ranges[4]['osis']);

        $this->assertSame(['Gen', 'Exod', 'Lev', 'Num', 'Deut'], $parser->expandToBooks('Gen-Deut'));

        // Fielded FTS5 query syntax & script normalization
        $searcher = new SwordSearcher(new SwordManager());
        $this->assertSame('strong : "G0026" AND "love"*', $searcher->buildFtsQuery('strong:G26 AND love'));
        $this->assertSame('NEAR("grace" "truth", 5)', $searcher->buildFtsQuery('"grace truth"~5'));
        $this->assertSame('בראשית', SwordSearcher::normalizeScript("בְּרֵאשִׁית"));

        // Writable SWORD RawFiles Personal Commentary (BT.7)
        $rf = new RawFilesReader($this->tmpDir . '/personal');
        $rf->writeVerse('John', 3, 16, '<p>My personal reflection</p>');
        $this->assertSame('<p>My personal reflection</p>', $rf->readVerse('John', 3, 16));
        $rf->writeVerse('John', 3, 16, '');
        $this->assertNull($rf->readVerse('John', 3, 16));
    }
}
