package com.adventdigital.hisword.data.sword.io

/**
 * Byte-exact KMP port of CrossWire JSword's `org.crosswire.common.crypt.Sapphire`
 * (Sapphire II stream cipher used by locked SWORD modules).
 *
 * CRITICAL SWORD ordering:
 * - Compressed modules (`zText`, `zText4`, `zCom`, `zCom4`, `zLD`): decipher raw
 *   compressed block BEFORE decompression using a fresh instance per block.
 * - Uncompressed modules (`RawText`, `RawCom`, `RawLD`, `RawGenBook`): decipher
 *   payload bytes (after key line for `RawLD`/`RawLD4`) with a fresh instance per entry.
 */
class SapphireCipher(key: ByteArray = ByteArray(0)) {

    private val cards = IntArray(256)
    private var rotor = 0
    private var ratchet = 0
    private var avalanche = 0
    private var lastPlain = 0
    private var lastCipher = 0
    private var keypos = 0
    private var rsum = 0

    init {
        if (key.isNotEmpty()) {
            initialize(key)
        } else {
            hashInit()
        }
    }

    /** Decrypt one byte — byte-exact match to JSword `Sapphire.cipher(byte)`. */
    fun decryptByte(b: Byte): Byte {
        val bVal = b.toInt() and 0xFF
        ratchet = (ratchet + cards[rotor]) and 0xFF
        rotor = (rotor + 1) and 0xFF

        val swaptemp = cards[lastCipher]
        cards[lastCipher] = cards[ratchet]
        cards[ratchet] = cards[lastPlain]
        cards[lastPlain] = cards[rotor]
        cards[rotor] = swaptemp

        avalanche = (avalanche + cards[swaptemp]) and 0xFF

        lastPlain = bVal xor
            cards[(cards[ratchet] + cards[rotor]) and 0xFF] xor
            cards[cards[(cards[lastPlain] + cards[lastCipher] + cards[avalanche]) and 0xFF]]

        lastCipher = bVal
        return lastPlain.toByte()
    }

    /** Encrypt one byte — exact inverse of `decryptByte`. */
    fun encryptByte(b: Byte): Byte {
        val bVal = b.toInt() and 0xFF
        ratchet = (ratchet + cards[rotor]) and 0xFF
        rotor = (rotor + 1) and 0xFF

        val swaptemp = cards[lastCipher]
        cards[lastCipher] = cards[ratchet]
        cards[ratchet] = cards[lastPlain]
        cards[lastPlain] = cards[rotor]
        cards[rotor] = swaptemp

        avalanche = (avalanche + cards[swaptemp]) and 0xFF

        lastCipher = bVal xor
            cards[(cards[ratchet] + cards[rotor]) and 0xFF] xor
            cards[cards[(cards[lastPlain] + cards[lastCipher] + cards[avalanche]) and 0xFF]]

        lastPlain = bVal
        return lastCipher.toByte()
    }

    fun decrypt(data: ByteArray): ByteArray = ByteArray(data.size) { i -> decryptByte(data[i]) }

    fun encrypt(data: ByteArray): ByteArray = ByteArray(data.size) { i -> encryptByte(data[i]) }

    fun burn() {
        cards.fill(0)
        rotor = 0
        ratchet = 0
        avalanche = 0
        lastPlain = 0
        lastCipher = 0
        keypos = 0
        rsum = 0
    }

    private fun initialize(key: ByteArray) {
        for (i in 0 until 256) cards[i] = i
        keypos = 0
        rsum = 0
        for (i in 255 downTo 0) {
            val toswap = keyrand(i, key)
            val swaptemp = cards[i]
            cards[i] = cards[toswap]
            cards[toswap] = swaptemp
        }
        rotor = cards[1]
        ratchet = cards[3]
        avalanche = cards[5]
        lastPlain = cards[7]
        lastCipher = cards[rsum]
        rsum = 0
        keypos = 0
    }

    private fun hashInit() {
        rotor = 1
        ratchet = 3
        avalanche = 5
        lastPlain = 7
        lastCipher = 11
        var j = 255
        for (i in 0 until 256) cards[i] = j--
    }

    private fun keyrand(limit: Int, key: ByteArray): Int {
        if (limit == 0) return 0
        var retryLimiter = 0
        var mask = 1
        while (mask < limit) {
            mask = (mask shl 1) + 1
        }
        var u: Int
        do {
            rsum = (cards[rsum] + (key[keypos++].toInt() and 0xFF)) and 0xFF
            if (keypos >= key.size) {
                keypos = 0
                rsum = (rsum + key.size) and 0xFF
            }
            u = mask and rsum
            if (++retryLimiter > 11) {
                u %= limit
            }
        } while (u > limit)
        return u
    }

    companion object {
        fun decryptBytes(data: ByteArray, key: String): ByteArray {
            if (key.isEmpty() || data.isEmpty()) return data
            val cipher = SapphireCipher(key.encodeToByteArray())
            val out = cipher.decrypt(data)
            cipher.burn()
            return out
        }

        fun encryptBytes(data: ByteArray, key: String): ByteArray {
            if (key.isEmpty() || data.isEmpty()) return data
            val cipher = SapphireCipher(key.encodeToByteArray())
            val out = cipher.encrypt(data)
            cipher.burn()
            return out
        }
    }
}
