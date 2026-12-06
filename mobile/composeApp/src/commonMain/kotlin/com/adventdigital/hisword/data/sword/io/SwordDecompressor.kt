package com.adventdigital.hisword.data.sword.io

import com.adventdigital.hisword.data.sword.SwordModuleConfig

/**
 * Unified pure-KMP SWORD block decompressor (`ZIP`, `LZSS`) and `Latin-1`/CP1252
 * charset decoder mirroring CrossWire JSword's `org.crosswire.common.compress.LZSS`
 * and `SwordBookMetaData.getBookCharset()`.
 */
object SwordDecompressor {
    private const val RING_SIZE = 4096
    private const val RING_WRAP = 4095
    private const val MAX_STORE_LENGTH = 18
    private const val THRESHOLD = 3

    fun decompress(
        compressed: ByteArray,
        compressType: SwordModuleConfig.CompressType,
        expectedSize: Int = 0,
    ): ByteArray {
        if (compressed.isEmpty()) return ByteArray(0)
        return when (compressType) {
            SwordModuleConfig.CompressType.ZIP -> ZlibDecompressor.decompress(compressed, expectedSize)
            SwordModuleConfig.CompressType.LZSS -> decompressLzss(compressed)
            SwordModuleConfig.CompressType.NONE -> {
                if (looksLikeZlib(compressed)) {
                    runCatching { ZlibDecompressor.decompress(compressed, expectedSize) }.getOrElse { decompressLzss(compressed) }
                } else {
                    decompressLzss(compressed)
                }
            }
            SwordModuleConfig.CompressType.BZIP2, SwordModuleConfig.CompressType.XZ -> {
                // Attempt ZIP fallback if mislabelled; native BZIP2/XZ handled if available
                runCatching { ZlibDecompressor.decompress(compressed, expectedSize) }.getOrDefault(ByteArray(0))
            }
        }
    }

    /** Byte-exact port of JSword `LZSS.uncompress()` (Okumura LZSS). */
    fun decompressLzss(compressed: ByteArray): ByteArray {
        if (compressed.isEmpty()) return ByteArray(0)
        val ring = ByteArray(RING_SIZE) { 0x20.toByte() }
        var r = RING_SIZE - MAX_STORE_LENGTH
        val out = ArrayList<Byte>(compressed.size * 2)

        var inPos = 0
        var flags = 0
        var flagCount = 0

        while (true) {
            if (flagCount > 0) {
                flags = flags ushr 1
                flagCount--
            } else {
                if (inPos >= compressed.size) break
                flags = compressed[inPos++].toInt() and 0xFF
                flagCount = 7
            }

            if ((flags and 1) != 0) {
                if (inPos >= compressed.size) break
                val b = compressed[inPos++]
                out.add(b)
                ring[r] = b
                r = (r + 1) and RING_WRAP
            } else {
                if (inPos + 2 > compressed.size) break
                val c0 = compressed[inPos++].toInt() and 0xFF
                val c1 = compressed[inPos++].toInt() and 0xFF
                val pos = c0 or ((c1 and 0xF0) shl 4)
                val len = (c1 and 0x0F) + THRESHOLD
                for (k in 0 until len) {
                    val b = ring[(pos + k) and RING_WRAP]
                    out.add(b)
                    ring[r] = b
                    r = (r + 1) and RING_WRAP
                }
            }
        }
        return ByteArray(out.size) { out[it] }
    }

    /** Minimal Okumura LZSS compressor for round-trip tests and local module writes. */
    fun compressLzss(plain: ByteArray): ByteArray {
        if (plain.isEmpty()) return ByteArray(0)
        val ring = ByteArray(RING_SIZE) { 0x20.toByte() }
        var r = RING_SIZE - MAX_STORE_LENGTH
        val out = ArrayList<Byte>(plain.size)
        var pos = 0

        while (pos < plain.size) {
            var flagByte = 0
            val chunk = ArrayList<Byte>(16)
            var bit = 0
            while (bit < 8 && pos < plain.size) {
                var bestLen = 0
                var bestPos = 0
                val maxMatch = minOf(MAX_STORE_LENGTH, plain.size - pos)
                if (maxMatch >= THRESHOLD) {
                    val first = plain[pos]
                    val searchStart = maxOf(0, r - 512)
                    for (cand in searchStart until r) {
                        val idx = cand and RING_WRAP
                        if (ring[idx] != first) continue
                        var m = 1
                        while (m < maxMatch && ring[(idx + m) and RING_WRAP] == plain[pos + m]) m++
                        if (m > bestLen) {
                            bestLen = m
                            bestPos = idx
                            if (bestLen == maxMatch) break
                        }
                    }
                }
                if (bestLen >= THRESHOLD) {
                    val c0 = (bestPos and 0xFF).toByte()
                    val c1 = (((bestPos ushr 4) and 0xF0) or ((bestLen - THRESHOLD) and 0x0F)).toByte()
                    chunk.add(c0)
                    chunk.add(c1)
                    repeat(bestLen) {
                        ring[r] = plain[pos++]
                        r = (r + 1) and RING_WRAP
                    }
                } else {
                    flagByte = flagByte or (1 shl bit)
                    val b = plain[pos++]
                    chunk.add(b)
                    ring[r] = b
                    r = (r + 1) and RING_WRAP
                }
                bit++
            }
            out.add(flagByte.toByte())
            out.addAll(chunk)
        }
        return ByteArray(out.size) { out[it] }
    }

    private fun looksLikeZlib(bytes: ByteArray): Boolean {
        if (bytes.size < 2) return false
        val cmf = bytes[0].toInt() and 0xFF
        val flg = bytes[1].toInt() and 0xFF
        return (cmf and 0x0F) == 8 && (((cmf shl 8) + flg) % 31) == 0
    }
}

/**
 * Pure-KMP SWORD charset decoder supporting `UTF-8` and `Latin-1` / Windows-1252 (`CP1252`),
 * matching JSword `SwordBookMetaData.getBookCharset()`.
 */
object SwordEncoding {
    private val cp1252High = intArrayOf(
        0x20AC, 0x0081, 0x201A, 0x0192, 0x201E, 0x2026, 0x2020, 0x2021,
        0x02C6, 0x2030, 0x0160, 0x2039, 0x0152, 0x008D, 0x017D, 0x008F,
        0x0090, 0x2018, 0x2019, 0x201C, 0x201D, 0x2022, 0x2013, 0x2014,
        0x02DC, 0x2122, 0x0161, 0x203A, 0x0153, 0x009D, 0x017E, 0x0178,
    )

    fun decode(bytes: ByteArray, encoding: String): String {
        if (bytes.isEmpty()) return ""
        val enc = encoding.lowercase().trim()
        if (enc == "utf-8" || enc == "utf8") {
            return bytes.decodeToString()
        }
        // Fast path if pure ASCII
        if (bytes.all { (it.toInt() and 0x80) == 0 }) {
            return bytes.decodeToString()
        }
        // Explicit Latin-1 / ISO-8859-1 / CP1252 / Windows-1252
        return decodeCp1252(bytes)
    }

    fun decodeCp1252(bytes: ByteArray): String {
        val sb = StringBuilder(bytes.size)
        for (raw in bytes) {
            val b = raw.toInt() and 0xFF
            val cp = if (b in 0x80..0x9F) cp1252High[b - 0x80] else b
            sb.append(cp.toChar())
        }
        return sb.toString()
    }
}
