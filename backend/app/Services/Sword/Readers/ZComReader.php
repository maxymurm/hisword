<?php

namespace App\Services\Sword\Readers;

use App\Services\Sword\Compression\SwordDecompressor;
use App\Services\Sword\Crypto\SapphireCipher;
use App\Services\Sword\Encoding\SwordEncoding;
use App\Services\Sword\Versification\KjvVersification;
use App\Services\Sword\Versification\VersificationInterface;

/**
 * Reads SWORD zCom (10-byte index) and zCom4 (12-byte index) compressed commentary modules.
 *
 * Full CrossWire JSword compliance:
 * - Supports BlockType BOOK (.bz*), CHAPTER (.cz*), VERSE (.vz*) with auto-fallback
 * - Supports CompressType ZIP, LZSS, BZIP2, XZ via SwordDecompressor
 * - Applies Sapphire II decryption BEFORE decompression
 * - Supports verse 0 chapter-level commentary & CP1252/UTF-8 decoding
 */
class ZComReader implements ReaderInterface
{
    private VersificationInterface $versification;
    private string $dataPath;
    private ?string $cipherKey;
    private bool $is4Byte;
    private string $blockType;
    private ?string $compressType;
    private ?string $encoding;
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
        return $this->is4Byte ? 'zCom4' : 'zCom';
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

        $headingIndex = $this->versification->flatIndex($osisId, $chapter, 0);
        $heading = $this->readByIndex($testament, $headingIndex);
        if ($heading !== null && $heading !== '') {
            $verses[0] = $heading;
        }

        for ($v = 1; $v <= $verseCount; $v++) {
            $flatIndex = $this->versification->flatIndex($osisId, $chapter, $v);
            $text = $this->readByIndex($testament, $flatIndex);
            if ($text !== null && $text !== '') {
                $verses[$v] = $text;
            }
        }

        $this->blockCache = [];

        return $verses;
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

        $cacheKey = "{$testament}:{$verseData['blockNum']}";
        if (!isset($this->blockCache[$cacheKey])) {
            $blockData = $this->decompressBlock($files['s'], $files['z'], $verseData['blockNum']);
            if ($blockData === null) {
                return null;
            }
            $this->blockCache[$cacheKey] = $blockData;
            if (count($this->blockCache) > 20) {
                unset($this->blockCache[array_key_first($this->blockCache)]);
            }
        }

        $blockData = $this->blockCache[$cacheKey];
        if ($verseData['offsetInBlock'] + $verseData['textSize'] > strlen($blockData)) {
            return null;
        }

        $rawBytes = rtrim(substr($blockData, $verseData['offsetInBlock'], $verseData['textSize']), "\0");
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
