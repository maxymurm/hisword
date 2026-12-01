package com.adventdigital.hisword.data.sword.io

import java.util.zip.Inflater

actual object ZlibDecompressor {
    actual fun decompress(compressed: ByteArray, uncompressedSize: Int): ByteArray {
        val inflater = Inflater()
        inflater.setInput(compressed)
        val output = ByteArray(uncompressedSize)
        val resultLen = inflater.inflate(output)
        inflater.end()
        return if (resultLen == uncompressedSize) output else output.copyOf(resultLen)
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
