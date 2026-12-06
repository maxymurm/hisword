<?php

namespace App\Services\Sword\Compression;

/**
 * Unified SWORD block decompressor supporting ZIP (zlib/deflate), LZSS (SWORD spec default),
 * BZIP2, and XZ — mirroring CrossWire JSword's `org.crosswire.common.compress.*`.
 */
final class SwordDecompressor
{
    private const LZSS_RING_SIZE = 4096;
    private const LZSS_RING_WRAP = 4095;
    private const LZSS_MAX_STORE_LENGTH = 18;
    private const LZSS_THRESHOLD = 3;

    /**
     * Decompress a SWORD block using the configured CompressType (ZIP, LZSS, BZIP2, XZ).
     * When $compressType is null/empty, tries ZIP if a zlib header is detected, else LZSS.
     */
    public static function decompress(string $compressed, ?string $compressType = null): ?string
    {
        if ($compressed === '') {
            return '';
        }

        $type = strtoupper(trim((string) $compressType));

        if ($type === '' || $type === 'NONE') {
            // Auto-detect common magic headers for robustness when conf omits CompressType
            if (self::looksLikeZlib($compressed)) {
                $zip = self::decompressZip($compressed);
                if ($zip !== null) {
                    return $zip;
                }
            }
            if (str_starts_with($compressed, 'BZh')) {
                return self::decompressBzip2($compressed);
            }
            if (str_starts_with($compressed, "\xFD7zXZ\x00")) {
                return self::decompressXz($compressed);
            }
            // SWORD spec default for compressed drivers when CompressType is omitted is LZSS
            return self::decompressLzss($compressed);
        }

        return match ($type) {
            'ZIP' => self::decompressZip($compressed),
            'LZSS' => self::decompressLzss($compressed),
            'BZIP2', 'BZ2' => self::decompressBzip2($compressed),
            'XZ' => self::decompressXz($compressed),
            default => self::decompressZip($compressed) ?? self::decompressLzss($compressed),
        };
    }

    public static function decompressZip(string $compressed): ?string
    {
        $decompressed = @gzuncompress($compressed);
        if ($decompressed !== false) {
            return $decompressed;
        }

        $decompressed = @gzinflate($compressed);
        if ($decompressed !== false) {
            return $decompressed;
        }

        $decompressed = @gzdecode($compressed);

        return $decompressed !== false ? $decompressed : null;
    }

    /**
     * Byte-exact port of CrossWire JSword's `LZSS.uncompress()` (Okumura LZSS):
     * 4096-byte ring buffer prefilled with 0x20 (' ') up to RING_SIZE - MAX_STORE_LENGTH,
     * LSB-first 8-bit flag bytes, 12-bit position + 4-bit (length - 3) back-references.
     */
    public static function decompressLzss(string $compressed): string
    {
        $len = strlen($compressed);
        if ($len === 0) {
            return '';
        }

        $r = self::LZSS_RING_SIZE - self::LZSS_MAX_STORE_LENGTH;
        $ring = array_fill(0, self::LZSS_RING_SIZE, 0x20);

        $out = '';
        $inPos = 0;
        $flags = 0;
        $flagCount = 0;

        while (true) {
            if ($flagCount > 0) {
                $flags >>= 1;
                $flagCount--;
            } else {
                if ($inPos >= $len) {
                    break;
                }
                $flags = ord($compressed[$inPos++]);
                $flagCount = 7;
            }

            if (($flags & 1) !== 0) {
                if ($inPos >= $len) {
                    break;
                }
                $ch = ord($compressed[$inPos++]);
                $out .= chr($ch);
                $ring[$r] = $ch;
                $r = ($r + 1) & self::LZSS_RING_WRAP;
            } else {
                if ($inPos + 2 > $len) {
                    break;
                }
                $c0 = ord($compressed[$inPos++]);
                $c1 = ord($compressed[$inPos++]);

                $pos = $c0 | (($c1 & 0xF0) << 4);
                $matchLen = ($c1 & 0x0F) + self::LZSS_THRESHOLD;

                for ($k = 0; $k < $matchLen; $k++) {
                    $ch = $ring[($pos + $k) & self::LZSS_RING_WRAP];
                    $out .= chr($ch);
                    $ring[$r] = $ch;
                    $r = ($r + 1) & self::LZSS_RING_WRAP;
                }
            }
        }

        return $out;
    }

    /**
     * Minimal valid Okumura LZSS compressor (used for round-trip tests and RW SWORD export).
     */
    public static function compressLzss(string $plain): string
    {
        $len = strlen($plain);
        if ($len === 0) {
            return '';
        }

        $r = self::LZSS_RING_SIZE - self::LZSS_MAX_STORE_LENGTH;
        $ring = array_fill(0, self::LZSS_RING_SIZE, 0x20);
        $out = '';
        $pos = 0;

        while ($pos < $len) {
            $flagByte = 0;
            $chunk = '';
            for ($bit = 0; $bit < 8 && $pos < $len; $bit++) {
                // Search ring buffer for longest match >= THRESHOLD
                $bestLen = 0;
                $bestPos = 0;
                $maxMatch = min(self::LZSS_MAX_STORE_LENGTH, $len - $pos);
                if ($maxMatch >= self::LZSS_THRESHOLD) {
                    $firstByte = ord($plain[$pos]);
                    $searchStart = max(0, $r - 512);
                    for ($cand = $searchStart; $cand < $r; $cand++) {
                        $idx = $cand & self::LZSS_RING_WRAP;
                        if ($ring[$idx] !== $firstByte) {
                            continue;
                        }
                        $m = 1;
                        while ($m < $maxMatch && $ring[($idx + $m) & self::LZSS_RING_WRAP] === ord($plain[$pos + $m])) {
                            $m++;
                        }
                        if ($m > $bestLen) {
                            $bestLen = $m;
                            $bestPos = $idx;
                            if ($bestLen === $maxMatch) {
                                break;
                            }
                        }
                    }
                }

                if ($bestLen >= self::LZSS_THRESHOLD) {
                    $c0 = $bestPos & 0xFF;
                    $c1 = (($bestPos >> 4) & 0xF0) | (($bestLen - self::LZSS_THRESHOLD) & 0x0F);
                    $chunk .= chr($c0) . chr($c1);
                    for ($k = 0; $k < $bestLen; $k++) {
                        $ring[$r] = ord($plain[$pos++]);
                        $r = ($r + 1) & self::LZSS_RING_WRAP;
                    }
                } else {
                    $flagByte |= (1 << $bit);
                    $b = ord($plain[$pos++]);
                    $chunk .= chr($b);
                    $ring[$r] = $b;
                    $r = ($r + 1) & self::LZSS_RING_WRAP;
                }
            }
            $out .= chr($flagByte) . $chunk;
        }

        return $out;
    }

    public static function decompressBzip2(string $compressed): ?string
    {
        if (function_exists('bzdecompress')) {
            $res = @bzdecompress($compressed);
            if (is_string($res)) {
                return $res;
            }
        }

        return null;
    }

    public static function decompressXz(string $compressed): ?string
    {
        // Use PHP xz extension if installed
        if (function_exists('xzdecode')) {
            $res = @xzdecode($compressed);
            if (is_string($res)) {
                return $res;
            }
        }

        return null;
    }

    private static function looksLikeZlib(string $bytes): bool
    {
        if (strlen($bytes) < 2) {
            return false;
        }
        $cmf = ord($bytes[0]);
        $flg = ord($bytes[1]);

        return ($cmf & 0x0F) === 8 && ((($cmf << 8) + $flg) % 31) === 0;
    }
}
