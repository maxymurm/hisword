<?php

namespace App\Services\Sword\Versification;

/**
 * Registry of all 18 canonical CrossWire JSword versification systems:
 * Calvin, Catholic, Catholic2, DarbyFr, German, KJV, KJVA, LXX, Leningrad,
 * Luther, MT, NRSV, NRSVA, Orthodox, Segond, Synodal, SynodalProt, Vulg.
 */
class VersificationRegistry
{
    /** @var array<string, VersificationInterface> */
    private array $cache = [];

    /** @var array<string, array{ot: array<string, int[]>, nt: array<string, int[]>}>|null */
    private static ?array $rawData = null;

    /** Case-insensitive aliases to canonical JSword names */
    private const ALIASES = [
        'kjv' => 'KJV',
        'kjva' => 'KJVA',
        'nrsv' => 'NRSV',
        'nrsva' => 'NRSVA',
        'mt' => 'MT',
        'leningrad' => 'Leningrad',
        'lxx' => 'LXX',
        'catholic' => 'Catholic',
        'catholic2' => 'Catholic2',
        'german' => 'German',
        'luther' => 'Luther',
        'orthodox' => 'Orthodox',
        'synodal' => 'Synodal',
        'synodalp' => 'SynodalProt',
        'synodalprot' => 'SynodalProt',
        'vulg' => 'Vulg',
        'vulgate' => 'Vulg',
        'calvin' => 'Calvin',
        'darbyfr' => 'DarbyFr',
        'segond' => 'Segond',
    ];

    /**
     * Get a versification instance by name (case-insensitive, supports SWORD aliases).
     * Falls back to KJV if unknown.
     */
    public function get(string $name): VersificationInterface
    {
        $canonical = $this->resolveCanonicalName($name) ?? 'KJV';

        if (isset($this->cache[$canonical])) {
            return $this->cache[$canonical];
        }

        $data = self::loadData();
        if (isset($data[$canonical])) {
            $this->cache[$canonical] = new DataVersification(
                $canonical,
                $data[$canonical]['ot'],
                $data[$canonical]['nt'],
            );

            return $this->cache[$canonical];
        }

        $this->cache[$canonical] = new KjvVersification();

        return $this->cache[$canonical];
    }

    public function has(string $name): bool
    {
        return $this->resolveCanonicalName($name) !== null;
    }

    /**
     * @return array<string> All 18 canonical versification names
     */
    public function supported(): array
    {
        return array_keys(self::loadData());
    }

    public function resolveCanonicalName(string $name): ?string
    {
        $key = strtolower(trim($name));

        return self::ALIASES[$key] ?? null;
    }

    /**
     * @return array<string, array{ot: array<string, int[]>, nt: array<string, int[]>}>
     */
    private static function loadData(): array
    {
        if (self::$rawData === null) {
            $path = __DIR__ . DIRECTORY_SEPARATOR . 'data' . DIRECTORY_SEPARATOR . 'versifications.json';
            $json = is_file($path) ? file_get_contents($path) : false;
            self::$rawData = is_string($json) ? (json_decode($json, true) ?: []) : [];
        }

        return self::$rawData;
    }
}
