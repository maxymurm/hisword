<?php

namespace App\Services\Sword;

/**
 * Parses SWORD module .conf files (INI-like format with multi-line values).
 *
 * SWORD .conf files follow a format similar to INI but with these differences:
 * - The module name is in brackets [ModuleName]
 * - Multi-line values use a continuation line starting with whitespace
 * - Values can contain = signs (only the first = splits key/value)
 * - RTF-encoded text in About= fields
 * - Some keys can appear multiple times (GlobalOptionFilter, Feature, etc.)
 */
class ConfParser
{
    /**
     * Keys that can have multiple values (appear multiple times in .conf).
     */
    private const MULTI_VALUE_KEYS = [
        'GlobalOptionFilter',
        'Feature',
        'LocalStripFilter',
    ];

    /**
     * Parse a .conf file string into an associative array.
     *
     * @return array{module_name: string, config: array<string, string|array>}
     */
    public function parse(string $content): array
    {
        // Strip BOM
        $content = ltrim($content, "\xEF\xBB\xBF");

        // Normalize line endings
        $content = str_replace(["\r\n", "\r"], "\n", $content);

        $lines = explode("\n", $content);
        $moduleName = '';
        $config = [];
        $currentKey = null;
        $continueWithBackslash = false;

        foreach ($lines as $line) {
            $trimmed = trim($line);

            // Handle backslash continuation from previous line (JSword IniSection.java)
            if ($continueWithBackslash && $currentKey !== null) {
                $hasTrailing = str_ends_with($line, '\\') && !str_ends_with($line, '\\\\');
                $piece = $hasTrailing ? substr($line, 0, -1) : $line;
                if (is_string($config[$currentKey])) {
                    $config[$currentKey] .= $piece;
                } elseif (is_array($config[$currentKey]) && !empty($config[$currentKey])) {
                    $lastIdx = array_key_last($config[$currentKey]);
                    $config[$currentKey][$lastIdx] .= $piece;
                }
                $continueWithBackslash = $hasTrailing;
                continue;
            }

            // Skip empty lines and comments (# or ;)
            if ($trimmed === '' || str_starts_with($trimmed, '#') || str_starts_with($trimmed, ';')) {
                continue;
            }

            // Module name in brackets: [ModuleName]
            if (preg_match('/^\[(.+)\]$/', $trimmed, $matches)) {
                $moduleName = $matches[1];
                continue;
            }

            // Continuation line (starts with whitespace or tab)
            if ($currentKey !== null && preg_match('/^[\t ]+/', $line)) {
                $continuation = ltrim($line);
                if (is_array($config[$currentKey]) && !$this->isMultiValueKey($currentKey)) {
                    $config[$currentKey][] = $continuation;
                } elseif (is_string($config[$currentKey])) {
                    $config[$currentKey] .= "\n" . $continuation;
                }
                continue;
            }

            // Key=Value pair (only split on first =)
            $eqPos = strpos($line, '=');
            if ($eqPos !== false) {
                $key = trim(substr($line, 0, $eqPos));
                $rawValue = ltrim(substr($line, $eqPos + 1));
                $hasTrailing = str_ends_with($rawValue, '\\') && !str_ends_with($rawValue, '\\\\');
                $value = $hasTrailing ? substr($rawValue, 0, -1) : rtrim($rawValue);

                if ($this->isMultiValueKey($key)) {
                    if (!isset($config[$key])) {
                        $config[$key] = [];
                    }
                    $config[$key][] = $value;
                } else {
                    $config[$key] = $value;
                }

                $currentKey = $key;
                $continueWithBackslash = $hasTrailing;
            }
        }

        return [
            'module_name' => $moduleName,
            'config' => $config,
        ];
    }

    /**
     * Parse a .conf file from a file path.
     */
    public function parseFile(string $path): array
    {
        $content = file_get_contents($path);
        if ($content === false) {
            throw new \RuntimeException("Cannot read conf file: {$path}");
        }

        return $this->parse($content);
    }

    /**
     * Extract normalized module metadata from parsed config.
     */
    public function extractMetadata(array $parsed): array
    {
        $config = $parsed['config'];

        return [
            'key' => $parsed['module_name'],
            'name' => $config['Description'] ?? $parsed['module_name'],
            'description' => $this->decodeRtf($config['About'] ?? ''),
            'type' => $this->resolveModuleType($config),
            'language' => $config['Lang'] ?? 'en',
            'version' => $config['Version'] ?? '1.0',
            'mod_drv' => $config['ModDrv'] ?? '',
            'data_path' => $config['DataPath'] ?? '',
            'source_type' => $config['SourceType'] ?? 'Plain',
            'compress_type' => $config['CompressType'] ?? ($this->isCompressedDriver($config['ModDrv'] ?? '') ? 'LZSS' : null),
            'block_type' => $config['BlockType'] ?? ($this->isCompressedDriver($config['ModDrv'] ?? '') ? 'CHAPTER' : null),
            'versification' => $config['Versification'] ?? 'KJV',
            'encoding' => $config['Encoding'] ?? 'Latin-1',
            'direction' => $config['Direction'] ?? 'LtoR',
            'category' => $config['Category'] ?? null,
            'abbreviation' => $config['PreferredAbbreviation'] ?? $config['Abbreviation'] ?? null,
            'distribution_license' => $config['DistributionLicense'] ?? 'Public Domain',
            'unlock_url' => $config['UnlockURL'] ?? null,
            'osis_version' => $config['OSISVersion'] ?? null,
            'osis_q_to_tick' => strtolower((string) ($config['OSISqToTick'] ?? 'true')) !== 'false',
            'strongs_padding' => strtolower((string) ($config['StrongsPadding'] ?? 'true')) !== 'false',
            'case_sensitive_keys' => strtolower((string) ($config['CaseSensitiveKeys'] ?? 'false')) === 'true',
            'preferred_css_xhtml' => $config['PreferredCSSXHTML'] ?? null,
            'glossary_from' => $config['GlossaryFrom'] ?? null,
            'glossary_to' => $config['GlossaryTo'] ?? null,
            'scope' => $config['Scope'] ?? null,
            'sigla' => array_values(array_filter([
                $config['Siglum1'] ?? null,
                $config['Siglum2'] ?? null,
                $config['Siglum3'] ?? null,
                $config['Siglum4'] ?? null,
                $config['Siglum5'] ?? null,
            ])),
            'lcsh' => $config['LCSH'] ?? null,
            'minimum_version' => $config['MinimumVersion'] ?? null,
            'install_size' => isset($config['InstallSize']) ? (int) $config['InstallSize'] : null,
            'sword_version_date' => $config['SwordVersionDate'] ?? null,
            'features' => $config['Feature'] ?? [],
            'global_option_filters' => $config['GlobalOptionFilter'] ?? [],
            'local_strip_filters' => $config['LocalStripFilter'] ?? [],
            'cipher_key' => $config['CipherKey'] ?? null,
            'unlock_info' => $this->decodeRtf($config['UnlockInfo'] ?? ''),
            'short_copyright' => $config['ShortCopyright'] ?? null,
            'short_promo' => $config['ShortPromo'] ?? null,
            'is_unorthodox' => stripos((string) ($config['Category'] ?? ''), 'Cults / Unorthodox') !== false
                || stripos((string) ($config['Category'] ?? ''), 'Questionable') !== false,
            'is_images' => stripos((string) ($config['Category'] ?? ''), 'Images') !== false
                || in_array('Images', (array) ($config['Feature'] ?? []), true),
            'localized_descriptions' => $this->extractLocalizedPrefix($config, 'Description_'),
            'localized_about' => array_map(fn ($v) => $this->decodeRtf((string) $v), $this->extractLocalizedPrefix($config, 'About_')),
            'localized_short_promo' => $this->extractLocalizedPrefix($config, 'ShortPromo_'),
            'conf_data' => $config,
        ];
    }

    /**
     * Extract locale-suffixed SWORD .conf keys such as `Description_de`, `About_fr`, `ShortPromo_es`.
     */
    private function extractLocalizedPrefix(array $config, string $prefix): array
    {
        $out = [];
        foreach ($config as $k => $v) {
            if (is_string($k) && str_starts_with($k, $prefix) && is_string($v)) {
                $out[substr($k, strlen($prefix))] = $v;
            }
        }
        return $out;
    }

    /**
     * Determine the module type from the ModDrv and Category fields.
     */
    private function resolveModuleType(array $config): string
    {
        $modDrv = strtolower($config['ModDrv'] ?? '');
        $category = $config['Category'] ?? '';

        // Check category first for special types
        if (stripos($category, 'Daily Devotional') !== false) {
            return 'devotional';
        }
        if (stripos($category, 'Images') !== false || in_array('Images', (array) ($config['Feature'] ?? []), true)) {
            return 'images';
        }

        // Determine type from driver (case-insensitive)
        return match (true) {
            in_array($modDrv, ['ztext', 'ztext4', 'rawtext', 'rawtext4'], true) => 'bible',
            in_array($modDrv, ['zcom', 'zcom4', 'rawcom', 'rawcom4', 'rawfiles'], true) => 'commentary',
            in_array($modDrv, ['zld', 'rawld', 'rawld4', 'mybibledictionary'], true) || str_contains($modDrv, 'dict') => 'dictionary',
            $modDrv === 'rawgenbook' || $modDrv === 'epubbook' || stripos($category, 'Generic Books') !== false => 'genbook',
            default => 'bible',
        };
    }

    private function isCompressedDriver(string $modDrv): bool
    {
        return in_array(strtolower(trim($modDrv)), ['ztext', 'ztext4', 'zcom', 'zcom4', 'zld'], true);
    }

    /**
     * Decode RTF-encoded About / UnlockInfo text.
     * Supports \par, \pard, \qc, \'XX CP1252 hex escapes, and signed \u-NNNN? Unicode escapes.
     */
    private function decodeRtf(string $text): string
    {
        if (empty($text)) {
            return '';
        }

        // Replace SWORD RTF-like escapes
        $text = str_replace('\\par ', "\n", $text);
        $text = str_replace('\\par', "\n", $text);
        $text = str_replace('\\pard', '', $text);
        $text = str_replace('\\qc', '', $text);

        // Handle CP1252 hex escapes like \'e9
        $text = preg_replace_callback("/\\\\'([0-9a-fA-F]{2})/", function ($m) {
            return \App\Services\Sword\Encoding\SwordEncoding::cp1252ToUtf8(chr(hexdec($m[1])));
        }, $text);

        // Handle signed/unsigned Unicode escapes like \u1234? or \u-1234?
        $text = preg_replace_callback('/\\\\u(-?\d+)\??/', function ($m) {
            $code = (int) $m[1];
            if ($code < 0) {
                $code += 65536;
            }
            return mb_chr($code, 'UTF-8');
        }, $text);

        // Remove remaining RTF control words
        $text = preg_replace('/\\\\[a-z]+\d*\s?/', '', $text);

        return trim($text);
    }

    /**
     * Check if a key supports multiple values.
     */
    private function isMultiValueKey(string $key): bool
    {
        return in_array($key, self::MULTI_VALUE_KEYS, true);
    }
}
