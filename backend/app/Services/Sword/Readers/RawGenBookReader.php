<?php

namespace App\Services\Sword\Readers;

use App\Services\Sword\Crypto\SapphireCipher;
use App\Services\Sword\Encoding\SwordEncoding;

/**
 * Reads SWORD RawGenBook (uncompressed general book) modules using the real
 * CrossWire 3-file TreeKey binary format (`org.crosswire.jsword.book.sword.TreeKeyIndex` + `GenBookBackend`):
 *   1. `{prefix}.idx`: 4-byte LE offsets into `{prefix}.dat` (node pointers are byte offsets into `.idx`)
 *   2. `{prefix}.dat`: TreeNode at `datOffset`:
 *        - int32LE parent (byte offset in `.idx`, or -1)
 *        - int32LE nextSibling (byte offset in `.idx`, or -1)
 *        - int32LE firstChild (byte offset in `.idx`, or -1)
 *        - null-terminated node name
 *        - uint16LE userDataSize
 *        - byte[userDataSize] userData (when length == 8: uint32LE start + uint32LE size into `.bdt`)
 *   3. `{prefix}.bdt`: raw payload at (start, size) -> Sapphire II decrypt -> CP1252/UTF-8 decode.
 *
 * Also retains legacy `.bks` fallback ONLY when `.idx`/`.dat` are absent.
 */
class RawGenBookReader implements DictionaryReaderInterface
{
    private string $dataPath;
    private string $moduleName;
    private ?string $cipherKey;
    private ?string $encoding;

    /** @var array<string, array{offset: int, size: int}>|null */
    private ?array $keyIndex = null;
    private ?string $bdtPath = null;

    public function __construct(
        string $dataPath,
        string $moduleName,
        ?string $cipherKey = null,
        ?string $encoding = null,
    ) {
        $this->dataPath = rtrim($dataPath, '/\\');
        $this->moduleName = $moduleName;
        $this->cipherKey = ($cipherKey !== null && $cipherKey !== '') ? $cipherKey : null;
        $this->encoding = $encoding;
    }

    public function getDriverName(): string
    {
        return 'RawGenBook';
    }

    public function readEntry(string $key): ?string
    {
        $this->ensureIndex();

        if (isset($this->keyIndex[$key])) {
            return $this->readData($this->keyIndex[$key]['offset'], $this->keyIndex[$key]['size']);
        }

        $normalizedKey = '/' . ltrim($key, '/');
        foreach ($this->keyIndex ?? [] as $k => $v) {
            if (strcasecmp($k, $key) === 0 || strcasecmp($k, $normalizedKey) === 0) {
                return $this->readData($v['offset'], $v['size']);
            }
        }

        return null;
    }

    public function getKeys(): array
    {
        $this->ensureIndex();

        return array_keys($this->keyIndex ?? []);
    }

    private function ensureIndex(): void
    {
        if ($this->keyIndex !== null) {
            return;
        }

        $this->keyIndex = [];

        // 1. Real 3-file CrossWire RawGenBook (.idx + .dat + .bdt)
        $files = $this->resolveTreeFiles();
        if ($files !== null) {
            $this->bdtPath = $files['bdt'];
            $this->parseTreeKeyIndex($files['idx'], $files['dat']);

            return;
        }

        // 2. Legacy .bks fallback
        $bksPath = $this->findFile($this->moduleName . '.bks');
        $this->bdtPath = $this->findFile($this->moduleName . '.bdt');
        if ($bksPath) {
            $this->parseLegacyBks($bksPath);
        }
    }

    private function parseTreeKeyIndex(string $idxPath, string $datPath): void
    {
        $idxBytes = @file_get_contents($idxPath);
        $datBytes = @file_get_contents($datPath);
        if ($idxBytes === false || $datBytes === false || strlen($idxBytes) < 4) {
            return;
        }

        $visited = [];
        $this->walkTree($idxBytes, $datBytes, 0, '', $visited);
    }

    /**
     * Recursive DFS traversal of SWORD TreeKeyIndex starting from root (`idxOffset = 0`).
     *
     * @param array<int, bool> $visited
     */
    private function walkTree(string $idxBytes, string $datBytes, int $idxOffset, string $parentPath, array &$visited): void
    {
        $idxLen = strlen($idxBytes);
        $datLen = strlen($datBytes);

        while ($idxOffset >= 0 && $idxOffset + 4 <= $idxLen) {
            if (isset($visited[$idxOffset])) {
                return;
            }
            $visited[$idxOffset] = true;

            $datOffArr = unpack('Voff', substr($idxBytes, $idxOffset, 4));
            $datOff = $datOffArr['off'] ?? -1;
            if ($datOff < 0 || $datOff + 12 > $datLen) {
                return;
            }

            $hdr = unpack('lparent/lnextSibling/lfirstChild', substr($datBytes, $datOff, 12));
            if (!$hdr) {
                return;
            }

            $nameStart = $datOff + 12;
            $nullPos = strpos($datBytes, "\0", $nameStart);
            if ($nullPos === false) {
                return;
            }

            $rawName = substr($datBytes, $nameStart, $nullPos - $nameStart);
            $nodeName = trim(SwordEncoding::toUtf8($rawName, $this->encoding));
            $userDataLenOff = $nullPos + 1;

            $bdtOffset = 0;
            $bdtSize = 0;
            if ($userDataLenOff + 2 <= $datLen) {
                $udLenArr = unpack('vlen', substr($datBytes, $userDataLenOff, 2));
                $udLen = $udLenArr['len'] ?? 0;
                $udStart = $userDataLenOff + 2;
                if ($udLen === 8 && $udStart + 8 <= $datLen) {
                    $bdtArr = unpack('Vstart/Vsize', substr($datBytes, $udStart, 8));
                    if ($bdtArr) {
                        $bdtOffset = $bdtArr['start'];
                        $bdtSize = $bdtArr['size'];
                    }
                }
            }

            $currentPath = $nodeName === ''
                ? $parentPath
                : rtrim($parentPath, '/') . '/' . ltrim($nodeName, '/');

            if ($currentPath !== '') {
                $this->keyIndex[$currentPath] = [
                    'offset' => $bdtOffset,
                    'size' => $bdtSize,
                ];
            }

            if ($hdr['firstChild'] >= 0) {
                $this->walkTree($idxBytes, $datBytes, $hdr['firstChild'], $currentPath, $visited);
            }

            $idxOffset = $hdr['nextSibling'];
        }
    }

    private function parseLegacyBks(string $bksPath): void
    {
        $bksData = @file_get_contents($bksPath);
        if ($bksData === false) {
            return;
        }
        $len = strlen($bksData);
        $pos = 0;
        while ($pos + 4 <= $len) {
            $keySize = unpack('V', substr($bksData, $pos, 4))[1] ?? 0;
            $pos += 4;
            if ($keySize === 0 || $keySize > 1024 || $pos + $keySize + 8 > $len) {
                break;
            }
            $key = rtrim(substr($bksData, $pos, $keySize), "\0");
            $pos += $keySize;
            $entry = unpack('Voffset/Vsize', substr($bksData, $pos, 8));
            $pos += 8;
            if ($entry && $key !== '') {
                $this->keyIndex[$key] = ['offset' => $entry['offset'], 'size' => $entry['size']];
            }
            if ($pos + 12 <= $len) {
                $pos += 12;
            }
        }
    }

    private function readData(int $offset, int $size): ?string
    {
        if ($size <= 0 || !$this->bdtPath) {
            return null;
        }

        $fh = @fopen($this->bdtPath, 'rb');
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
     * @return array{idx: string, dat: string, bdt: ?string}|null
     */
    private function resolveTreeFiles(): ?array
    {
        if (is_file($this->dataPath . '.idx') && is_file($this->dataPath . '.dat')) {
            return [
                'idx' => $this->dataPath . '.idx',
                'dat' => $this->dataPath . '.dat',
                'bdt' => is_file($this->dataPath . '.bdt') ? $this->dataPath . '.bdt' : null,
            ];
        }

        $dir = is_dir($this->dataPath) ? $this->dataPath : dirname($this->dataPath);
        if (!is_dir($dir)) {
            return null;
        }

        $prefixes = array_unique(array_filter([basename($this->dataPath), strtolower($this->moduleName), $this->moduleName]));
        foreach ($prefixes as $prefix) {
            $idx = $this->findFileInDir($dir, $prefix . '.idx');
            $dat = $this->findFileInDir($dir, $prefix . '.dat');
            if ($idx && $dat) {
                return [
                    'idx' => $idx,
                    'dat' => $dat,
                    'bdt' => $this->findFileInDir($dir, $prefix . '.bdt'),
                ];
            }
        }

        foreach (scandir($dir) ?: [] as $file) {
            if (str_ends_with(strtolower($file), '.idx')) {
                $base = substr($file, 0, -4);
                $dat = $this->findFileInDir($dir, $base . '.dat');
                if ($dat) {
                    return [
                        'idx' => $dir . DIRECTORY_SEPARATOR . $file,
                        'dat' => $dat,
                        'bdt' => $this->findFileInDir($dir, $base . '.bdt'),
                    ];
                }
            }
        }

        return null;
    }

    private function findFile(string $filename): ?string
    {
        $path = $this->dataPath . DIRECTORY_SEPARATOR . $filename;
        if (is_file($path)) {
            return $path;
        }

        return is_dir($this->dataPath) ? $this->findFileInDir($this->dataPath, $filename) : null;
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
