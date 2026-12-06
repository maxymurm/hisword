<?php

namespace App\Services\Sword\Readers;

use App\Services\Sword\Crypto\SapphireCipher;
use App\Services\Sword\Encoding\SwordEncoding;
use App\Services\Sword\Versification\KjvVersification;
use App\Services\Sword\Versification\VersificationInterface;

/**
 * Reads SWORD rawText (6-byte .vss) and rawText4 (8-byte .vss) uncompressed Bible modules
 * with Sapphire II decryption and CP1252/UTF-8 encoding support.
 */
class RawTextReader implements ReaderInterface
{
    private VersificationInterface $versification;
    private string $dataPath;
    private bool $is4Byte;
    private ?string $cipherKey;
    private ?string $encoding;

    public function __construct(
        string $dataPath,
        bool $is4Byte = false,
        ?string $cipherKey = null,
        ?VersificationInterface $versification = null,
        ?string $encoding = null,
    ) {
        $this->dataPath = rtrim($dataPath, '/\\');
        $this->is4Byte = $is4Byte;
        $this->cipherKey = ($cipherKey !== null && $cipherKey !== '') ? $cipherKey : null;
        $this->versification = $versification ?? new KjvVersification();
        $this->encoding = $encoding;
    }

    public function getDriverName(): string
    {
        return $this->is4Byte ? 'rawText4' : 'rawText';
    }

    public function readVerse(string $osisId, int $chapter, int $verse): ?string
    {
        $testament = $this->versification->getTestament($osisId);
        $flatIndex = $this->versification->flatIndex($osisId, $chapter, $verse);

        return $this->readByIndex($testament, $flatIndex);
    }

    public function readChapter(string $osisId, int $chapter): array
    {
        $testament = $this->versification->getTestament($osisId);
        $verseCount = $this->versification->getVerseCount($osisId, $chapter);
        $verses = [];

        for ($v = 1; $v <= $verseCount; $v++) {
            $flatIndex = $this->versification->flatIndex($osisId, $chapter, $v);
            $text = $this->readByIndex($testament, $flatIndex);
            if ($text !== null && $text !== '') {
                $verses[$v] = $text;
            }
        }

        return $verses;
    }

    public function readBook(string $osisId): array
    {
        $chapterCount = $this->versification->getChapterCount($osisId);
        $chapters = [];
        for ($c = 1; $c <= $chapterCount; $c++) {
            $chapterVerses = $this->readChapter($osisId, $c);
            if (!empty($chapterVerses)) {
                $chapters[$c] = $chapterVerses;
            }
        }

        return $chapters;
    }

    private function readByIndex(string $testament, int $flatIndex): ?string
    {
        $vssPath = $this->dataPath . DIRECTORY_SEPARATOR . $testament . '.vss';
        $datPath = $this->dataPath . DIRECTORY_SEPARATOR . $testament;

        if (!is_file($vssPath) || !is_file($datPath)) {
            return null;
        }

        $entrySize = $this->is4Byte ? 8 : 6;
        $fh = @fopen($vssPath, 'rb');
        if (!$fh) {
            return null;
        }

        fseek($fh, $flatIndex * $entrySize);
        $data = fread($fh, $entrySize);
        fclose($fh);

        if ($data === false || strlen($data) < $entrySize) {
            return null;
        }

        $entry = unpack($this->is4Byte ? 'Voffset/Vsize' : 'Voffset/vsize', $data);
        if (!$entry || $entry['size'] === 0) {
            return null;
        }

        $fh = @fopen($datPath, 'rb');
        if (!$fh) {
            return null;
        }
        fseek($fh, $entry['offset']);
        $text = fread($fh, $entry['size']);
        fclose($fh);

        if ($text === false) {
            return null;
        }

        if ($this->cipherKey !== null) {
            $text = SapphireCipher::decryptBytes($text, $this->cipherKey);
        }

        $text = rtrim($text, "\0");
        if ($text === '') {
            return null;
        }

        return SwordEncoding::toUtf8($text, $this->encoding);
    }
}
