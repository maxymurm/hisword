<?php

namespace App\Services\Sword\Readers;

use App\Services\Sword\Encoding\SwordEncoding;
use App\Services\Sword\Versification\KjvVersification;
use App\Services\Sword\Versification\VersificationInterface;

/**
 * Reads & writes SWORD `ModDrv=RawFiles` Personal Commentary modules
 * (compatible with CrossWire SWORD, BibleTime `BT.7`, and Xiphos `XI.1`).
 *
 * Binary format:
 *   - `ot.vss` / `nt.vss`: 6-byte LE records (`uint32 offset`, `uint16 size`) into `ot` / `nt`
 *   - `ot` / `nt`: contains ASCII filename strings like `0000001`, `0000002`, ...
 *   - `{dataPath}/0000001`, `{dataPath}/0000002`, ...: individual verse commentary files (UTF-8 HTML/Plain)
 *   - `incfile`: 4-byte LE uint32 counter storing the highest allocated file number
 */
class RawFilesReader implements ReaderInterface
{
    private VersificationInterface $versification;
    private string $dataPath;
    private ?string $encoding;

    public function __construct(
        string $dataPath,
        ?VersificationInterface $versification = null,
        ?string $encoding = null,
    ) {
        $this->dataPath = rtrim($dataPath, '/\\');
        $this->versification = $versification ?? new KjvVersification();
        $this->encoding = $encoding;
    }

    public function getDriverName(): string
    {
        return 'RawFiles';
    }

    public function readVerse(string $osisId, int $chapter, int $verse): ?string
    {
        $testament = $this->versification->getTestament($osisId);
        $flatIndex = $this->versification->flatIndex($osisId, $chapter, $verse);

        $fileName = $this->readFilenameByIndex($testament, $flatIndex);
        if ($fileName === null) {
            return null;
        }

        $target = $this->dataPath . DIRECTORY_SEPARATOR . $fileName;
        if (!is_file($target)) {
            return null;
        }

        $content = @file_get_contents($target);
        if ($content === false || $content === '') {
            return null;
        }

        return SwordEncoding::toUtf8($content, $this->encoding ?? 'UTF-8');
    }

    public function readChapter(string $osisId, int $chapter): array
    {
        $verseCount = $this->versification->getVerseCount($osisId, $chapter);
        $verses = [];

        $heading = $this->readVerse($osisId, $chapter, 0);
        if ($heading !== null && $heading !== '') {
            $verses[0] = $heading;
        }

        for ($v = 1; $v <= $verseCount; $v++) {
            $text = $this->readVerse($osisId, $chapter, $v);
            if ($text !== null && $text !== '') {
                $verses[$v] = $text;
            }
        }

        return $verses;
    }

    /**
     * Write or delete (when empty string) a verse entry in this SWORD RawFiles personal commentary.
     */
    public function writeVerse(string $osisId, int $chapter, int $verse, string $content): void
    {
        if (!is_dir($this->dataPath)) {
            mkdir($this->dataPath, 0775, true);
        }

        $testament = $this->versification->getTestament($osisId);
        $flatIndex = $this->versification->flatIndex($osisId, $chapter, $verse);

        $existingName = $this->readFilenameByIndex($testament, $flatIndex);

        if (trim($content) === '') {
            if ($existingName !== null) {
                @unlink($this->dataPath . DIRECTORY_SEPARATOR . $existingName);
                $this->writeIndexRecord($testament, $flatIndex, 0, 0);
            }

            return;
        }

        if ($existingName !== null) {
            file_put_contents($this->dataPath . DIRECTORY_SEPARATOR . $existingName, $content);

            return;
        }

        // Allocate next 7-digit numbered file (`0000001`, `0000002`, ...)
        $nextNum = $this->allocateNextFileNumber();
        $fileName = str_pad((string) $nextNum, 7, '0', STR_PAD_LEFT);
        file_put_contents($this->dataPath . DIRECTORY_SEPARATOR . $fileName, $content);

        // Append filename to `ot` or `nt` file and record (offset, len) in `.vss`
        $datPath = $this->dataPath . DIRECTORY_SEPARATOR . $testament;
        $offset = is_file($datPath) ? (int) filesize($datPath) : 0;
        file_put_contents($datPath, $fileName, FILE_APPEND);
        $this->writeIndexRecord($testament, $flatIndex, $offset, strlen($fileName));
    }

    private function readFilenameByIndex(string $testament, int $flatIndex): ?string
    {
        $vssPath = $this->dataPath . DIRECTORY_SEPARATOR . $testament . '.vss';
        $datPath = $this->dataPath . DIRECTORY_SEPARATOR . $testament;
        if (!is_file($vssPath) || !is_file($datPath)) {
            return null;
        }

        $fh = @fopen($vssPath, 'rb');
        if (!$fh) {
            return null;
        }
        fseek($fh, $flatIndex * 6);
        $rec = fread($fh, 6);
        fclose($fh);

        if ($rec === false || strlen($rec) < 6) {
            return null;
        }

        $entry = unpack('Voffset/vsize', $rec);
        if (!$entry || $entry['size'] === 0) {
            return null;
        }

        $datFh = @fopen($datPath, 'rb');
        if (!$datFh) {
            return null;
        }
        fseek($datFh, $entry['offset']);
        $name = fread($datFh, $entry['size']);
        fclose($datFh);

        if ($name === false) {
            return null;
        }

        $name = trim(rtrim($name, "\0\r\n"));

        return $name !== '' ? basename($name) : null;
    }

    private function writeIndexRecord(string $testament, int $flatIndex, int $offset, int $size): void
    {
        $vssPath = $this->dataPath . DIRECTORY_SEPARATOR . $testament . '.vss';
        $bytePos = $flatIndex * 6;
        $fh = fopen($vssPath, is_file($vssPath) ? 'r+b' : 'w+b');
        if (!$fh) {
            throw new \RuntimeException("Unable to open RawFiles index: {$vssPath}");
        }
        fseek($fh, 0, SEEK_END);
        $currentSize = ftell($fh);
        if ($currentSize < $bytePos) {
            fwrite($fh, str_repeat("\0", $bytePos - $currentSize));
        }
        fseek($fh, $bytePos);
        fwrite($fh, pack('Vv', $offset, $size));
        fclose($fh);
    }

    private function allocateNextFileNumber(): int
    {
        $incPath = $this->dataPath . DIRECTORY_SEPARATOR . 'incfile';
        $num = 0;
        if (is_file($incPath)) {
            $raw = @file_get_contents($incPath);
            if ($raw !== false && strlen($raw) >= 4) {
                $num = unpack('Vnum', $raw)['num'] ?? 0;
            }
        }
        $num++;
        file_put_contents($incPath, pack('V', $num));

        return $num;
    }
}
