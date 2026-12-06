<?php

namespace App\Services\Sword\Readers;

use App\Services\Sword\Versification\VersificationInterface;

/**
 * Factory creating the exact SWORD binary reader for every ModDrv driver:
 * zText, zText4, RawText, RawText4, zCom, zCom4, RawCom, RawCom4, RawFiles,
 * zLD, RawLD, RawLD4, RawGenBook.
 */
class ReaderFactory
{
    /**
     * @param array{block_type?: ?string, compress_type?: ?string, encoding?: ?string} $options
     */
    public static function createTextReader(
        string $modDrv,
        string $dataPath,
        ?string $cipherKey = null,
        ?VersificationInterface $versification = null,
        array $options = [],
    ): ReaderInterface {
        $blockType = $options['block_type'] ?? null;
        $compressType = $options['compress_type'] ?? null;
        $encoding = $options['encoding'] ?? null;

        return match (strtolower(trim($modDrv))) {
            'ztext'    => new ZTextReader($dataPath, $cipherKey, $versification, false, $blockType, $compressType, $encoding),
            'ztext4'   => new ZTextReader($dataPath, $cipherKey, $versification, true, $blockType, $compressType, $encoding),
            'rawtext'  => new RawTextReader($dataPath, false, $cipherKey, $versification, $encoding),
            'rawtext4' => new RawTextReader($dataPath, true, $cipherKey, $versification, $encoding),
            'zcom'     => new ZComReader($dataPath, $cipherKey, $versification, false, $blockType, $compressType, $encoding),
            'zcom4'    => new ZComReader($dataPath, $cipherKey, $versification, true, $blockType, $compressType, $encoding),
            'rawcom'   => new RawComReader($dataPath, false, $cipherKey, $versification, $encoding),
            'rawcom4'  => new RawComReader($dataPath, true, $cipherKey, $versification, $encoding),
            'rawfiles' => new RawFilesReader($dataPath, $versification, $encoding),
            default    => throw new \InvalidArgumentException("Unknown text driver: {$modDrv}"),
        };
    }

    /**
     * @param array{compress_type?: ?string, encoding?: ?string, case_sensitive_keys?: bool} $options
     */
    public static function createDictionaryReader(
        string $modDrv,
        string $dataPath,
        string $moduleName = '',
        ?string $cipherKey = null,
        array $options = [],
    ): DictionaryReaderInterface {
        $compressType = $options['compress_type'] ?? null;
        $encoding = $options['encoding'] ?? null;
        $caseSensitive = (bool) ($options['case_sensitive_keys'] ?? false);

        return match (strtolower(trim($modDrv))) {
            'zld'        => new ZLDReader($dataPath, $cipherKey, $moduleName, $compressType, $encoding, $caseSensitive),
            'rawld'      => new RawLDReader($dataPath, false, $cipherKey, $moduleName, $encoding, $caseSensitive),
            'rawld4'     => new RawLDReader($dataPath, true, $cipherKey, $moduleName, $encoding, $caseSensitive),
            'rawgenbook' => new RawGenBookReader($dataPath, $moduleName, $cipherKey, $encoding),
            default      => throw new \InvalidArgumentException("Unknown dictionary driver: {$modDrv}"),
        };
    }

    public static function isTextDriver(string $modDrv): bool
    {
        return in_array(strtolower(trim($modDrv)), [
            'ztext', 'ztext4', 'rawtext', 'rawtext4',
            'zcom', 'zcom4', 'rawcom', 'rawcom4', 'rawfiles',
        ], true);
    }

    public static function isDictionaryDriver(string $modDrv): bool
    {
        return in_array(strtolower(trim($modDrv)), ['zld', 'rawld', 'rawld4', 'rawgenbook'], true);
    }
}
