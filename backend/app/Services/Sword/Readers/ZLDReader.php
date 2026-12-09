<?php

namespace App\Services\Sword\Readers;

use App\Services\Sword\Compression\SwordDecompressor;
use App\Services\Sword\Crypto\SapphireCipher;
use App\Services\Sword\Encoding\SwordEncoding;

/**
 * Reads SWORD zLD (compressed lexicon/dictionary) modules using the real CrossWire
 * 4-file SWORD format (`org.crosswire.jsword.book.sword.ZLDBackend`):
 *   1. `{prefix}.idx`: 8-byte LE records (`uint32 offset`, `uint32 size` into `.dat`)
 *   2. `{prefix}.dat`: `key[\][\r]\n` + 8-byte binary DataIndex (`uint32 blockNum`, `uint32 blockEntry`)
 *   3. `{prefix}.zdx`: 8-byte LE records at `blockNum * 8` (`uint32 blockStart`, `uint32 blockSize`)
 *   4. `{prefix}.zdt`: compressed block -> Sapphire II decrypt BEFORE decompress ->
 *      `uint32 entryCount`, then at `4 + (8 * blockEntry)`: `uint32 entryStart`, `uint32 entrySize`
 *      -> payload slice -> `@LINK` alias resolution -> CP1252/UTF-8 decode.
 */
class ZLDReader implements DictionaryReaderInterface
{
    private string $dataPath;
    private ?string $cipherKey;
    private string $moduleKey;
    private ?string $compressType;
    private ?string $encoding;
    private bool $caseSensitive;

    /** @var array<string, array{blockNum: int, blockEntry: int}>|null */
    private ?array $keyIndex = null;
    /** @var array<int, string> */
    private array $blockCache = [];
    private ?string $zdxPath = null;
    private ?string $zdtPath = null;

    public function __construct(
        string $dataPath,
        ?string $cipherKey = null,
        string $moduleKey = '',
        ?string $compressType = null,
        ?string $encoding = null,
        bool $caseSensitive = false,
    ) {
        $this->dataPath = rtrim($dataPath, '/\\');
        $this->cipherKey = ($cipherKey !== null && $cipherKey !== '') ? $cipherKey : null;
        $this->moduleKey = strtolower($moduleKey);
        $this->compressType = $compressType;
        $this->encoding = $encoding;
        $this->caseSensitive = $caseSensitive;
    }

    public function getDriverName(): string
    {
        return 'zLD';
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
        $entryMeta = null;

        foreach ($candidates as $cand) {
            if (isset($this->keyIndex[$cand])) {
                $entryMeta = $this->keyIndex[$cand];
                break;
            }
        }

        if ($entryMeta === null && !$this->caseSensitive) {
            foreach ($candidates as $cand) {
                $candLower = mb_strtolower($cand, 'UTF-8');
                foreach ($this->keyIndex as $k => $v) {
                    if (strcasecmp($k, $cand) === 0 || mb_strtolower($k, 'UTF-8') === $candLower) {
                        $entryMeta = $v;
                        break 2;
                    }
                }
            }
        }

        if ($entryMeta === null) {
            return null;
        }

        $value = $this->readBlockEntry($entryMeta['blockNum'], $entryMeta['blockEntry']);
        if ($value === null) {
            return null;
        }

        if (preg_match('/^@LINK\s+(.+)$/i', trim($value), $lm)) {
            $target = trim($lm[1]);
            if ($target !== '' && strcasecmp($target, $key) !== 0) {
                return $this->lookupRecursive($target, $depth - 1);
            }
        }

        return $value;
    }

    private function ensureIndex(): void
    {
        if ($this->keyIndex !== null) {
            return;
        }

        $this->keyIndex = [];
        $files = $this->resolveFiles();
        if ($files === null) {
            return;
        }

        $this->zdxPath = $files['zdx'];
        $this->zdtPath = $files['zdt'];

        $idxData = @file_get_contents($files['idx']);
        if ($idxData === false || strlen($idxData) < 8) {
            return;
        }

        $datFh = @fopen($files['dat'], 'rb');
        if (!$datFh) {
            return;
        }

        $numEntries = intdiv(strlen($idxData), 8);
        for ($i = 0; $i < $numEntries; $i++) {
            $rec = unpack('Voffset/Vsize', substr($idxData, $i * 8, 8));
            if (!$rec || $rec['size'] < 9) {
                continue;
            }

            fseek($datFh, $rec['offset']);
            $raw = fread($datFh, $rec['size']);
            if ($raw === false) {
                continue;
            }

            $nlPos = strpos($raw, "\n");
            if ($nlPos === false || $nlPos + 9 > strlen($raw)) {
                continue;
            }

            $rawKey = rtrim(substr($raw, 0, $nlPos), "\r");
            if (str_ends_with($rawKey, '\\')) {
                $rawKey = substr($rawKey, 0, -1);
            }
            $key = trim(SwordEncoding::toUtf8($rawKey, $this->encoding));
            if ($key === '') {
                continue;
            }

            $dataIdx = unpack('VblockNum/VblockEntry', substr($raw, $nlPos + 1, 8));
            if ($dataIdx) {
                $this->keyIndex[$key] = [
                    'blockNum' => $dataIdx['blockNum'],
                    'blockEntry' => $dataIdx['blockEntry'],
                ];
            }
        }

        fclose($datFh);
    }

    private function readBlockEntry(int $blockNum, int $blockEntry): ?string
    {
        $block = $this->getBlock($blockNum);
        if ($block === null || strlen($block) < 4) {
            return null;
        }

        $countUnpack = unpack('Vcount', substr($block, 0, 4));
        $entryCount = $countUnpack['count'] ?? 0;
        if ($blockEntry < 0 || $blockEntry >= $entryCount) {
            return null;
        }

        $tableOffset = 4 + (8 * $blockEntry);
        if ($tableOffset + 8 > strlen($block)) {
            return null;
        }

        $entryHeader = unpack('Vstart/Vsize', substr($block, $tableOffset, 8));
        if (!$entryHeader || $entryHeader['size'] === 0) {
            return null;
        }

        $start = $entryHeader['start'];
        $size = $entryHeader['size'];
        if ($start + $size > strlen($block)) {
            return null;
        }

        $rawValue = rtrim(substr($block, $start, $size), "\0");
        if ($rawValue === '') {
            return null;
        }

        return SwordEncoding::toUtf8($rawValue, $this->encoding);
    }

    private function getBlock(int $blockNum): ?string
    {
        if (isset($this->blockCache[$blockNum])) {
            return $this->blockCache[$blockNum];
        }

        if (!$this->zdxPath || !$this->zdtPath) {
            return null;
        }

        $zdxFh = @fopen($this->zdxPath, 'rb');
        if (!$zdxFh) {
            return null;
        }
        fseek($zdxFh, $blockNum * 8);
        $zdxRec = fread($zdxFh, 8);
        fclose($zdxFh);

        if ($zdxRec === false || strlen($zdxRec) < 8) {
            return null;
        }

        $info = unpack('VblockStart/VblockSize', $zdxRec);
        if (!$info || $info['blockSize'] === 0) {
            return null;
        }

        $zdtFh = @fopen($this->zdtPath, 'rb');
        if (!$zdtFh) {
            return null;
        }
        fseek($zdtFh, $info['blockStart']);
        $compressed = fread($zdtFh, $info['blockSize']);
        fclose($zdtFh);

        if ($compressed === false) {
            return null;
        }

        // CRITICAL SWORD spec: Sapphire II decrypt BEFORE decompression
        if ($this->cipherKey !== null) {
            $compressed = SapphireCipher::decryptBytes($compressed, $this->cipherKey);
        }

        $decompressed = SwordDecompressor::decompress($compressed, $this->compressType);
        if ($decompressed === null) {
            return null;
        }

        if (count($this->blockCache) > 10) {
            unset($this->blockCache[array_key_first($this->blockCache)]);
        }

        return $this->blockCache[$blockNum] = $decompressed;
    }

    /**
     * @return array{idx: string, dat: string, zdx: string, zdt: string}|null
     */
    private function resolveFiles(): ?array
    {
        // 1. Direct SWORD DataPath file prefix
        if (is_file($this->dataPath . '.idx') && is_file($this->dataPath . '.dat')
            && is_file($this->dataPath . '.zdx') && is_file($this->dataPath . '.zdt')) {
            return [
                'idx' => $this->dataPath . '.idx',
                'dat' => $this->dataPath . '.dat',
                'zdx' => $this->dataPath . '.zdx',
                'zdt' => $this->dataPath . '.zdt',
            ];
        }

        $dir = is_dir($this->dataPath) ? $this->dataPath : dirname($this->dataPath);
        if (!is_dir($dir)) {
            return null;
        }

        $prefixes = array_unique(array_filter([basename($this->dataPath), $this->moduleKey, 'dict']));
        foreach ($prefixes as $prefix) {
            $idx = $this->findFileInDir($dir, $prefix . '.idx');
            $dat = $this->findFileInDir($dir, $prefix . '.dat');
            $zdx = $this->findFileInDir($dir, $prefix . '.zdx');
            $zdt = $this->findFileInDir($dir, $prefix . '.zdt');
            if ($idx && $dat && $zdx && $zdt) {
                return ['idx' => $idx, 'dat' => $dat, 'zdx' => $zdx, 'zdt' => $zdt];
            }
        }

        foreach (scandir($dir) ?: [] as $file) {
            if (str_ends_with(strtolower($file), '.zdx')) {
                $base = substr($file, 0, -4);
                $idx = $this->findFileInDir($dir, $base . '.idx');
                $dat = $this->findFileInDir($dir, $base . '.dat');
                $zdt = $this->findFileInDir($dir, $base . '.zdt');
                if ($idx && $dat && $zdt) {
                    return [
                        'idx' => $idx,
                        'dat' => $dat,
                        'zdx' => $dir . DIRECTORY_SEPARATOR . $file,
                        'zdt' => $zdt,
                    ];
                }
            }
        }

        return null;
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

    /**
     * @return list<string>
     */
    private function buildKeyCandidates(string $key): array
    {
        $key = trim($key);
        $candidates = [$key];
        if (preg_match('/^([GH])(\d+)$/i', $key, $m)) {
            $prefix = strtoupper($m[1]);
            $numStripped = ltrim($m[2], '0') ?: '0';
            $candidates[] = $m[2];
            $candidates[] = $numStripped;
            $candidates[] = $prefix . $numStripped;
            foreach ([4, 5] as $pad) {
                $p = str_pad($numStripped, $pad, '0', STR_PAD_LEFT);
                $candidates[] = $prefix . $p;
                $candidates[] = $p;
            }
        }

        return array_values(array_unique($candidates));
    }
}
