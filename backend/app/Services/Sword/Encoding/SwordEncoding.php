<?php

namespace App\Services\Sword\Encoding;

/**
 * Decodes raw SWORD module byte strings into valid UTF-8 per CrossWire JSword's
 * `SwordBookMetaData.getBookCharset()`:
 * - SWORD spec default when `Encoding=` is omitted is `Latin-1` (Windows-1252 / CP1252).
 * - `UTF-8` / `UTF8` stays UTF-8 (sanitized).
 */
final class SwordEncoding
{
    public static function toUtf8(string $bytes, ?string $encoding = null): string
    {
        if ($bytes === '') {
            return '';
        }

        $enc = strtolower(trim((string) $encoding));

        if ($enc === 'utf-8' || $enc === 'utf8') {
            return $bytes;
        }

        // If encoding is explicitly Latin-1 / ISO-8859-1 / CP1252 / Windows-1252, or omitted (SWORD default):
        // If bytes are already pure ASCII, fast-path return.
        if (!preg_match('/[\x80-\xFF]/', $bytes)) {
            return $bytes;
        }

        // If encoding was omitted AND bytes are already valid multi-byte UTF-8 (e.g. modern modules/fixtures), preserve UTF-8
        if ($enc === '' && mb_check_encoding($bytes, 'UTF-8')) {
            return $bytes;
        }

        if (function_exists('mb_convert_encoding')) {
            $converted = @mb_convert_encoding($bytes, 'UTF-8', 'Windows-1252');
            if (is_string($converted)) {
                return $converted;
            }
        }

        // Pure-PHP Windows-1252 fallback
        return self::cp1252ToUtf8($bytes);
    }

    public static function cp1252ToUtf8(string $bytes): string
    {
        static $cp1252Map = [
            0x80 => 0x20AC, 0x82 => 0x201A, 0x83 => 0x0192, 0x84 => 0x201E,
            0x85 => 0x2026, 0x86 => 0x2020, 0x87 => 0x2021, 0x88 => 0x02C6,
            0x89 => 0x2030, 0x8A => 0x0160, 0x8B => 0x2039, 0x8C => 0x0152,
            0x8E => 0x017D, 0x91 => 0x2018, 0x92 => 0x2019, 0x93 => 0x201C,
            0x94 => 0x201D, 0x95 => 0x2022, 0x96 => 0x2013, 0x97 => 0x2014,
            0x98 => 0x02DC, 0x99 => 0x2122, 0x9A => 0x0161, 0x9B => 0x203A,
            0x9C => 0x0153, 0x9E => 0x017E, 0x9F => 0x0178,
        ];

        $out = '';
        $len = strlen($bytes);
        for ($i = 0; $i < $len; $i++) {
            $b = ord($bytes[$i]);
            if ($b < 0x80) {
                $out .= chr($b);
            } else {
                $cp = $cp1252Map[$b] ?? $b;
                $out .= mb_chr($cp, 'UTF-8');
            }
        }

        return $out;
    }
}
