<?php

namespace App\Services\Sword\Readers;

use App\Services\Sword\Compression\SwordDecompressor;
use App\Services\Sword\Crypto\SapphireCipher;
use App\Services\Sword\Encoding\SwordEncoding;
use App\Services\Sword\Versification\KjvVersification;
use App\Services\Sword\Versification\VersificationInterface;

/**
 * Reads SWORD zText (10-byte index) and zText4 (12-byte index) compressed Bible modules.
 *
 * Full CrossWire JSword compliance:
 * - Supports BlockType BOOK (.bz*), CHAPTER (.cz*, SWORD default), VERSE (.vz*) with auto-fallback
 * - Supports CompressType ZIP, LZSS, BZIP2, XZ via SwordDecompressor
 * - Applies Sapphire II decryption to the raw compressed block BEFORE decompression
 * - Decodes Latin-1/CP1252 or UTF-8 via SwordEncoding
 * - Supports verse 0 (chapter heading/Psalm superscription) and chapter 0 (book intro)
 */
class ZTextReader implements ReaderInterface
{
    private VersificationInterface $versification;
    private string $dataPath;
    private ?string $cipherKey;
    private bool $is4Byte;
    private string $blockType;
    private ?string $compressType;
    private ?string $encoding;

    /** @var array<string, string> */
    private array $blockCache = [];

    public function __construct(
        string $dataPath,
        ?string $cipherKey = null,
        ?VersificationInterface $versification = null,
        bool $is4Byte = false,
        ?string $blockType = null,
        ?string $compressType = null,
        ?string $encoding = null,
    ) {
        $this->dataPath = rtrim($dataPath, '/\\');
        $this->cipherKey = ($cipherKey !== null && $cipherKey !== '') ? $cipherKey : null;
        $this->versification = $versification ?? new KjvVersification();
        $this->is4Byte = $is4Byte;
        $this->blockType = strtoupper(trim((string) ($blockType ?: 'BOOK')));
        $this->compressType = $compressType;
        $this->encoding = $encoding;
    }

    public function getDriverName(): string
    {
        return $this->is4Byte ? 'zText4' : 'zText';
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

    /**
     * Read all chapters for a book (used during import/indexing).
     *
     * @return array<int, array<int, string>>
     */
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

        $this->blockCache = [];

        return $chapters;
    }

    /**
     * Fast scope check: does the module contain any non-empty verse slots for this book?
     */
    public function hasBookContent(string $osisId): bool
    {
        try {
            $testament = $this->versification->getTestament($osisId);
            $files = $this->resolveBlockFiles($testament);
            if ($files === null) {
                return false;
            }
            $entrySize = $this->is4Byte ? 12 : 10;
            $idx = $this->versification->flatIndex($osisId, 1, 1);
            $entry = $this->readBytes($files['v'], $idx * $entrySize, $entrySize);
            if ($entry === null || strlen($entry) < $entrySize) {
                return false;
            }
            $fmt = $this->is4Byte ? 'VblockNum/VoffsetInBlock/VtextSize' : 'VblockNum/VoffsetInBlock/vtextSize';
            $parsed = unpack($fmt, $entry);

            return $parsed && $parsed['textSize'] > 0;
        } catch (\Throwable) {
            return false;
        }
    }

    /**
     * @return array{v: string, s: string, z: string}|null
     */
    private function resolveBlockFiles(string $testament): ?array
    {
        $preferred = match ($this->blockType) {
            'CHAPTER' => 'c',
            'VERSE' => 'v',
            default => 'b',
        };
        $candidates = array_unique([$preferred, 'b', 'c', 'v']);

        foreach ($candidates as $p) {
            $vPath = $this->dataPath . DIRECTORY_SEPARATOR . "{$testament}.{$p}zv";
            $sPath = $this->dataPath . DIRECTORY_SEPARATOR . "{$testament}.{$p}zs";
            $zPath = $this->dataPath . DIRECTORY_SEPARATOR . "{$testament}.{$p}zz";
            if (is_file($vPath) && is_file($sPath) && is_file($zPath)) {
                return ['v' => $vPath, 's' => $sPath, 'z' => $zPath];
            }
        }

        return null;
    }

    private function readByIndex(string $testament, int $flatIndex): ?string
    {
        $files = $this->resolveBlockFiles($testament);
        if ($files === null) {
            return null;
        }

        $entrySize = $this->is4Byte ? 12 : 10;
        $bzvEntry = $this->readBytes($files['v'], $flatIndex * $entrySize, $entrySize);
        if ($bzvEntry === null || strlen($bzvEntry) < $entrySize) {
            return null;
        }

        $fmt = $this->is4Byte ? 'VblockNum/VoffsetInBlock/VtextSize' : 'VblockNum/VoffsetInBlock/vtextSize';
        $verseData = unpack($fmt, $bzvEntry);
        if (!$verseData || $verseData['textSize'] === 0) {
            return null;
        }

        $blockNum = $verseData['blockNum'];
        $offsetInBlock = $verseData['offsetInBlock'];
        $textSize = $verseData['textSize'];

        $cacheKey = "{$testament}:{$blockNum}";
        if (!isset($this->blockCache[$cacheKey])) {
            $blockData = $this->decompressBlock($files['s'], $files['z'], $blockNum);
            if ($blockData === null) {
                return null;
            }
            $this->blockCache[$cacheKey] = $blockData;

            if (count($this->blockCache) > 20) {
                unset($this->blockCache[array_key_first($this->blockCache)]);
            }
        }

        $blockData = $this->blockCache[$cacheKey];
        if ($offsetInBlock + $textSize > strlen($blockData)) {
            return null;
        }

        $rawBytes = substr($blockData, $offsetInBlock, $textSize);
        $rawBytes = rtrim($rawBytes, "\0");
        if ($rawBytes === '') {
            return null;
        }

        $text = SwordEncoding::toUtf8($rawBytes, $this->encoding);

        return $text !== '' ? $text : null;
    }

    private function decompressBlock(string $bzsPath, string $bzzPath, int $blockNum): ?string
    {
        $bzsEntry = $this->readBytes($bzsPath, $blockNum * 12, 12);
        if ($bzsEntry === null || strlen($bzsEntry) < 12) {
            return null;
        }

        $blockInfo = unpack('VblockOffset/VcompSize/VuncompSize', $bzsEntry);
        if (!$blockInfo || $blockInfo['compSize'] === 0) {
            return null;
        }

        $compressed = $this->readBytes($bzzPath, $blockInfo['blockOffset'], $blockInfo['compSize']);
        if ($compressed === null) {
            return null;
        }

        // CRITICAL SWORD spec: Sapphire II decrypt raw compressed block BEFORE decompression
        if ($this->cipherKey !== null) {
            $compressed = SapphireCipher::decryptBytes($compressed, $this->cipherKey);
        }

        return SwordDecompressor::decompress($compressed, $this->compressType);
    }

    private function readBytes(string $path, int $offset, int $length): ?string
    {
        $fh = @fopen($path, 'rb');
        if (!$fh) {
            return null;
        }
        fseek($fh, $offset);
        $data = fread($fh, $length);
        fclose($fh);

        return $data !== false ? $data : null;
    }
}
