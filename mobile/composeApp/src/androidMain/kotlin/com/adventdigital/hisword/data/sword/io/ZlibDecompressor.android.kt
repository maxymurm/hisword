package com.adventdigital.hisword.data.sword.io

import java.io.ByteArrayOutputStream
import java.util.zip.Inflater

actual object ZlibDecompressor {
    actual fun decompress(compressed: ByteArray, uncompressedSize: Int): ByteArray {
        if (compressed.isEmpty()) return ByteArray(0)
        val inflater = Inflater()
        try {
            inflater.setInput(compressed)
            if (uncompressedSize > 0) {
                val output = ByteArray(uncompressedSize)
                var total = 0
                while (!inflater.finished() && total < uncompressedSize) {
                    val count = inflater.inflate(output, total, uncompressedSize - total)
                    if (count == 0) break
                    total += count
                }
                return if (total == uncompressedSize) output else output.copyOf(total)
            }
            // Unknown uncompressed size (e.g. SWORD zLD .zdt blocks): stream-inflate dynamically
            val out = ByteArrayOutputStream(maxOf(1024, compressed.size * 3))
            val buf = ByteArray(8192)
            while (!inflater.finished()) {
                val count = inflater.inflate(buf)
                if (count > 0) {
                    out.write(buf, 0, count)
                } else if (inflater.needsInput() || inflater.needsDictionary()) {
                    break
                }
            }
            return out.toByteArray()
        } finally {
            inflater.end()
        }
    }

    actual fun decompressRawDeflate(compressed: ByteArray, uncompressedSize: Int): ByteArray {
        if (uncompressedSize <= 0) return ByteArray(0)
        val inflater = Inflater(true)
        inflater.setInput(compressed)
        val output = ByteArray(uncompressedSize)
        var total = 0
        while (!inflater.finished() && total < uncompressedSize) {
            val count = inflater.inflate(output, total, uncompressedSize - total)
            if (count == 0) break
            total += count
        }
        inflater.end()
        return if (total == uncompressedSize) output else output.copyOf(total)
    }
}
