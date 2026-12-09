<?php

namespace App\Services\Sword\Readers;

use App\Services\Sword\Crypto\SapphireCipher;
use App\Services\Sword\Encoding\SwordEncoding;

/**
 * Reads SWORD rawLD (6-byte LE .idx: uint32 offset + uint16 size) and
 * rawLD4 (8-byte LE .idx: uint32 offset + uint32 size) uncompressed lexicons.
 *
 * Full CrossWire JSword (`RawLDBackend` / `DataEntry`) compliance:
 * - Resolves DataPath both as a file-prefix (`.../strongsgreek`) and as a directory
 * - Strips trailing `\` before `\r\n` on keys
 * - Supports Strong's zero-padding & H/G prefix normalization
 * - Follows `@LINK` aliases recursively (max depth 10)
 * - Decrypts payload (after key line) with Sapphire II and decodes CP1252/UTF-8
 */
class RawLDReader implements DictionaryReaderInterface
{
    private string $dataPath;
    private bool $is4Byte;
    private ?string $cipherKey;
    private string $moduleKey;
    private ?string $encoding;
    private bool $caseSensitive;

    /** @var array<string, array{offset: int, size: int}>|null */
    private ?array $keyIndex = null;
    private ?string $resolvedDatPath = null;

    public function __construct(
        string $dataPath,
        bool $is4Byte = false,
        ?string $cipherKey = null,
        string $moduleKey = '',
        ?string $encoding = null,
        bool $caseSensitive = false,
    ) {
        $this->dataPath = rtrim($dataPath, '/\\');
        $this->is4Byte = $is4Byte;
        $this->cipherKey = ($cipherKey !== null && $cipherKey !== '') ? $cipherKey : null;
        $this->moduleKey = strtolower($moduleKey);
        $this->encoding = $encoding;
        $this->caseSensitive = $caseSensitive;
    }

    public function getDriverName(): string
    {
        return $this->is4Byte ? 'rawLD4' : 'rawLD';
    }

    public function readEntry(string $key): ?string
    {
        $this->ensureIndex();

        return $this->lookupRecursive($key, 10);
    }

    public function getKeys(): array
    {
        $this->ensureIndex();

        return array_keys($this->keyIndex ?? []);
    }

    private function lookupRecursive(string $key, int $depth): ?string
    {
        if ($depth <= 0 || empty($this->keyIndex)) {
            return null;
        }

        $candidates = $this->buildKeyCandidates($key);
        $match = null;

        foreach ($candidates as $candidate) {
            if (isset($this->keyIndex[$candidate])) {
                $match = $this->keyIndex[$candidate];
                break;
            }
        }

        if ($match === null && !$this->caseSensitive) {
            foreach ($candidates as $candidate) {
                $candLower = mb_strtolower($candidate, 'UTF-8');
                foreach ($this->keyIndex as $k => $v) {
                    if (strcasecmp($k, $candidate) === 0 || mb_strtolower($k, 'UTF-8') === $candLower) {
                        $match = $v;
                        break 2;
                    }
                }
            }
        }

        if ($match === null) {
            return null;
        }

        $content = $this->readData($match['offset'], $match['size']);
        if ($content === null) {
            return null;
        }

        // JSword DataEntry.java: follow @LINK aliases recursively
        if (preg_match('/^@LINK\s+(.+)$/i', trim($content), $lm)) {
            $target = trim($lm[1]);
            if ($target !== '' && strcasecmp($target, $key) !== 0) {
                return $this->lookupRecursive($target, $depth - 1);
            }
        }

        return $content;
    }

    /**
     * @return list<string>
     */
    private function buildKeyCandidates(string $key): array
    {
        $key = trim($key);
        $candidates = [$key];

        if (preg_match('/^([GH])(\d+)$/i', $key, $m)) {
            $prefix = strtoupper($m[1]);
            $num = $m[2];
            $numStripped = ltrim($num, '0') ?: '0';

            $candidates[] = $num;
            $candidates[] = $numStripped;
            $candidates[] = $prefix . $numStripped;

            foreach ([4, 5] as $padLen) {
                $padded = str_pad($numStripped, $padLen, '0', STR_PAD_LEFT);
                $candidates[] = $prefix . $padded;
                $candidates[] = $padded;
            }
        } elseif (preg_match('/^(\d+)$/', $key, $m)) {
            $numStripped = ltrim($m[1], '0') ?: '0';
            $candidates[] = $numStripped;
            foreach ([4, 5] as $padLen) {
                $candidates[] = str_pad($numStripped, $padLen, '0', STR_PAD_LEFT);
            }
            $candidates[] = 'H' . $m[1];
            $candidates[] = 'G' . $m[1];
        }

        return array_values(array_unique($candidates));
    }

    private function ensureIndex(): void
    {
        if ($this->keyIndex !== null) {
            return;
        }

        $this->keyIndex = [];
        [$idxPath, $datPath] = $this->resolveIdxDatPaths();
        if (!$idxPath || !$datPath) {
            return;
        }
        $this->resolvedDatPath = $datPath;

        $idxData = @file_get_contents($idxPath);
        if ($idxData === false || $idxData === '') {
            return;
        }

        $entryWidth = $this->is4Byte ? 8 : 6;
        $fmt = $this->is4Byte ? 'Voffset/Vsize' : 'Voffset/vsize';
        $len = strlen($idxData);
        if ($len < $entryWidth) {
            return;
        }

        $datFh = @fopen($datPath, 'rb');
        if (!$datFh) {
            return;
        }

        $numEntries = intdiv($len, $entryWidth);
        for ($i = 0; $i < $numEntries; $i++) {
            $rec = unpack($fmt, substr($idxData, $i * $entryWidth, $entryWidth));
            if (!$rec || $rec['size'] === 0) {
                continue;
            }

            fseek($datFh, $rec['offset']);
            $peek = fread($datFh, min($rec['size'], 256));
            if ($peek === false) {
                continue;
            }

            $nlPos = strpos($peek, "\n");
            if ($nlPos !== false) {
                $rawKey = substr($peek, 0, $nlPos);
                $rawKey = rtrim($rawKey, "\r");
                // JSword DataEntry.java: strip trailing continuation backslash before newline
                if (str_ends_with($rawKey, '\\')) {
                    $rawKey = substr($rawKey, 0, -1);
                }
                $contentOffset = $rec['offset'] + $nlPos + 1;
                $contentSize = max(0, $rec['size'] - ($nlPos + 1));
            } else {
                $rawKey = rtrim($peek, "\0\r\n");
                $contentOffset = $rec['offset'] + strlen($rawKey);
                $contentSize = max(0, $rec['size'] - strlen($rawKey));
            }

            $key = trim(SwordEncoding::toUtf8($rawKey, $this->encoding));
            if ($key !== '') {
                $this->keyIndex[$key] = [
                    'offset' => $contentOffset,
                    'size' => $contentSize,
                ];
            }
        }

        fclose($datFh);
    }

    private function readData(int $offset, int $size): ?string
    {
        if ($size <= 0 || !$this->resolvedDatPath) {
            return null;
        }

        $fh = @fopen($this->resolvedDatPath, 'rb');
        if (!$fh) {
            return null;
        }

        fseek($fh, $offset);
        $data = fread($fh, $size);
        fclose($fh);

        if ($data === false) {
            return null;
        }

        if ($this->cipherKey !== null) {
            $data = SapphireCipher::decryptBytes($data, $this->cipherKey);
        }

        $data = rtrim($data, "\0");
        if ($data === '') {
            return null;
        }

        return SwordEncoding::toUtf8($data, $this->encoding);
    }

    /**
     * Resolve `.idx` and `.dat` paths whether DataPath is a file-basename prefix
     * (standard SWORD: `.../strongsgreek`) or a directory (`.../strongsgreek/`).
     *
     * @return array{0: ?string, 1: ?string}
     */
    private function resolveIdxDatPaths(): array
    {
        // 1. Direct SWORD DataPath file-prefix: {dataPath}.idx / {dataPath}.dat
        if (is_file($this->dataPath . '.idx') && is_file($this->dataPath . '.dat')) {
            return [$this->dataPath . '.idx', $this->dataPath . '.dat'];
        }

        // 2. Directory containing dict.idx or {moduleKey}.idx or first *.idx
        $dir = is_dir($this->dataPath) ? $this->dataPath : dirname($this->dataPath);
        if (!is_dir($dir)) {
            return [null, null];
        }

        $prefixes = array_unique(array_filter([
            basename($this->dataPath),
            $this->moduleKey,
            'dict',
        ]));

        foreach ($prefixes as $prefix) {
            $idx = $this->findFileInDir($dir, $prefix . '.idx');
            $dat = $this->findFileInDir($dir, $prefix . '.dat');
            if ($idx && $dat) {
                return [$idx, $dat];
            }
        }

        foreach (scandir($dir) ?: [] as $file) {
            if (str_ends_with(strtolower($file), '.idx')) {
                $base = substr($file, 0, -4);
                $dat = $this->findFileInDir($dir, $base . '.dat');
                if ($dat) {
                    return [$dir . DIRECTORY_SEPARATOR . $file, $dat];
                }
            }
        }

        return [null, null];
    }

    private function findFileInDir(string $dir, string $filename): ?string
    {
        $direct = $dir . DIRECTORY_SEPARATOR . $filename;
        if (is_file($direct)) {
            return $direct;
        }
        foreach (scandir($dir) ?: [] as $file) {
            if (strcasecmp($file, $filename) === 0 && is_file($dir . DIRECTORY_SEPARATOR . $file)) {
                return $dir . DIRECTORY_SEPARATOR . $file;
            }
        }

        return null;
    }
}
