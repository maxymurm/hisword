<?php

namespace App\Services\Sword\Crypto;

/**
 * Byte-exact PHP port of CrossWire JSword's `org.crosswire.common.crypt.Sapphire`
 * (Sapphire II stream cipher used by SWORD locked modules).
 *
 * CRITICAL SWORD rule:
 * - For compressed modules (zText, zText4, zCom, zCom4, zLD), the raw compressed
 *   block is deciphered BEFORE decompression using a fresh Sapphire instance per block.
 * - For uncompressed modules (RawText, RawCom, RawLD, RawGenBook), each entry payload
 *   (after the key line for RawLD/RawLD4) is deciphered with a fresh Sapphire instance.
 */
final class SapphireCipher
{
    /** @var int[] */
    private array $cards = [];
    private int $rotor = 0;
    private int $ratchet = 0;
    private int $avalanche = 0;
    private int $lastPlain = 0;
    private int $lastCipher = 0;
    private int $keypos = 0;
    private int $rsum = 0;

    public function __construct(string $key = '')
    {
        if ($key !== '') {
            $this->initialize($key);
        } else {
            $this->hashInit();
        }
    }

    /**
     * Convenience one-shot decryption of a raw binary buffer with a fresh cipher state.
     */
    public static function decryptBytes(string $data, string $key): string
    {
        if ($key === '' || $data === '') {
            return $data;
        }
        $cipher = new self($key);
        $out = $cipher->decrypt($data);
        $cipher->burn();

        return $out;
    }

    /**
     * Convenience one-shot encryption of a raw binary buffer with a fresh cipher state.
     */
    public static function encryptBytes(string $data, string $key): string
    {
        if ($key === '' || $data === '') {
            return $data;
        }
        $cipher = new self($key);
        $out = $cipher->encrypt($data);
        $cipher->burn();

        return $out;
    }

    /**
     * Decrypt a single byte (exact match to JSword `Sapphire.cipher(byte)`).
     */
    public function decryptByte(int $b): int
    {
        $bVal = $b & 0xFF;
        $this->ratchet = ($this->ratchet + $this->cards[$this->rotor]) & 0xFF;
        $this->rotor = ($this->rotor + 1) & 0xFF;

        $swaptemp = $this->cards[$this->lastCipher];
        $this->cards[$this->lastCipher] = $this->cards[$this->ratchet];
        $this->cards[$this->ratchet] = $this->cards[$this->lastPlain];
        $this->cards[$this->lastPlain] = $this->cards[$this->rotor];
        $this->cards[$this->rotor] = $swaptemp;

        $this->avalanche = ($this->avalanche + $this->cards[$swaptemp]) & 0xFF;

        $this->lastPlain = $bVal
            ^ $this->cards[($this->cards[$this->ratchet] + $this->cards[$this->rotor]) & 0xFF]
            ^ $this->cards[$this->cards[($this->cards[$this->lastPlain] + $this->cards[$this->lastCipher] + $this->cards[$this->avalanche]) & 0xFF]];

        $this->lastCipher = $bVal;

        return $this->lastPlain & 0xFF;
    }

    /**
     * Encrypt a single byte (inverse of `decryptByte`).
     */
    public function encryptByte(int $b): int
    {
        $bVal = $b & 0xFF;
        $this->ratchet = ($this->ratchet + $this->cards[$this->rotor]) & 0xFF;
        $this->rotor = ($this->rotor + 1) & 0xFF;

        $swaptemp = $this->cards[$this->lastCipher];
        $this->cards[$this->lastCipher] = $this->cards[$this->ratchet];
        $this->cards[$this->ratchet] = $this->cards[$this->lastPlain];
        $this->cards[$this->lastPlain] = $this->cards[$this->rotor];
        $this->cards[$this->rotor] = $swaptemp;

        $this->avalanche = ($this->avalanche + $this->cards[$swaptemp]) & 0xFF;

        $this->lastCipher = $bVal
            ^ $this->cards[($this->cards[$this->ratchet] + $this->cards[$this->rotor]) & 0xFF]
            ^ $this->cards[$this->cards[($this->cards[$this->lastPlain] + $this->cards[$this->lastCipher] + $this->cards[$this->avalanche]) & 0xFF]];

        $this->lastPlain = $bVal;

        return $this->lastCipher & 0xFF;
    }

    public function decrypt(string $data): string
    {
        $len = strlen($data);
        $out = str_repeat("\0", $len);
        for ($i = 0; $i < $len; $i++) {
            $out[$i] = chr($this->decryptByte(ord($data[$i])));
        }

        return $out;
    }

    public function encrypt(string $data): string
    {
        $len = strlen($data);
        $out = str_repeat("\0", $len);
        for ($i = 0; $i < $len; $i++) {
            $out[$i] = chr($this->encryptByte(ord($data[$i])));
        }

        return $out;
    }

    public function burn(): void
    {
        for ($i = 0; $i < 256; $i++) {
            $this->cards[$i] = 0;
        }
        $this->rotor = 0;
        $this->ratchet = 0;
        $this->avalanche = 0;
        $this->lastPlain = 0;
        $this->lastCipher = 0;
        $this->keypos = 0;
        $this->rsum = 0;
    }

    private function initialize(string $key): void
    {
        for ($i = 0; $i < 256; $i++) {
            $this->cards[$i] = $i;
        }

        $keyLen = strlen($key);
        $keyBytes = [];
        for ($i = 0; $i < $keyLen; $i++) {
            $keyBytes[$i] = ord($key[$i]);
        }

        $this->keypos = 0;
        $this->rsum = 0;

        for ($i = 255; $i >= 0; $i--) {
            $toswap = $this->keyrand($i, $keyBytes, $keyLen);
            $swaptemp = $this->cards[$i];
            $this->cards[$i] = $this->cards[$toswap];
            $this->cards[$toswap] = $swaptemp;
        }

        $this->rotor = $this->cards[1];
        $this->ratchet = $this->cards[3];
        $this->avalanche = $this->cards[5];
        $this->lastPlain = $this->cards[7];
        $this->lastCipher = $this->cards[$this->rsum];

        $this->rsum = 0;
        $this->keypos = 0;
    }

    private function hashInit(): void
    {
        $this->rotor = 1;
        $this->ratchet = 3;
        $this->avalanche = 5;
        $this->lastPlain = 7;
        $this->lastCipher = 11;

        $j = 255;
        for ($i = 0; $i < 256; $i++) {
            $this->cards[$i] = $j--;
        }
    }

    /**
     * @param int[] $keyBytes
     */
    private function keyrand(int $limit, array $keyBytes, int $keyLen): int
    {
        if ($limit === 0) {
            return 0;
        }

        $retryLimiter = 0;
        $mask = 1;
        while ($mask < $limit) {
            $mask = ($mask << 1) + 1;
        }

        do {
            $this->rsum = ($this->cards[$this->rsum] + $keyBytes[$this->keypos++]) & 0xFF;
            if ($this->keypos >= $keyLen) {
                $this->keypos = 0;
                $this->rsum = ($this->rsum + $keyLen) & 0xFF;
            }
            $u = $mask & $this->rsum;
            if (++$retryLimiter > 11) {
                $u %= $limit;
            }
        } while ($u > $limit);

        return $u;
    }
}
