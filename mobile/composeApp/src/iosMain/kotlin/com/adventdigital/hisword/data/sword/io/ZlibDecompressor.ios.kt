package com.adventdigital.hisword.data.sword.io

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.zlib.MAX_WBITS
import platform.zlib.Z_FINISH
import platform.zlib.Z_OK
import platform.zlib.Z_STREAM_END
import platform.zlib.inflate
import platform.zlib.inflateEnd
import platform.zlib.inflateInit2
import platform.zlib.uLongVar
import platform.zlib.uncompress
import platform.zlib.z_stream

@OptIn(ExperimentalForeignApi::class)
actual object ZlibDecompressor {
    actual fun decompress(compressed: ByteArray, uncompressedSize: Int): ByteArray {
        if (uncompressedSize <= 0) return ByteArray(0)
        val output = ByteArray(uncompressedSize)
        memScoped {
            val destLen = alloc<uLongVar>()
            destLen.value = uncompressedSize.toULong()
            output.usePinned { outPinned ->
                compressed.usePinned { inPinned ->
                    val result = uncompress(
                        outPinned.addressOf(0).reinterpret(),
                        destLen.ptr,
                        inPinned.addressOf(0).reinterpret(),
                        compressed.size.toULong()
                    )
                    if (result != Z_OK) {
                        throw RuntimeException("zlib uncompress failed with code $result")
                    }
                }
            }
        }
        return output
    }

    actual fun decompressRawDeflate(compressed: ByteArray, uncompressedSize: Int): ByteArray {
        if (uncompressedSize <= 0) return ByteArray(0)
        val output = ByteArray(uncompressedSize)
        var produced = 0
        memScoped {
            val stream = alloc<z_stream>()
            compressed.usePinned { inPinned ->
                output.usePinned { outPinned ->
                    stream.next_in = inPinned.addressOf(0).reinterpret()
                    stream.avail_in = compressed.size.toUInt()
                    stream.next_out = outPinned.addressOf(0).reinterpret()
                    stream.avail_out = uncompressedSize.toUInt()

                    val initResult = inflateInit2(stream.ptr, -MAX_WBITS)
                    if (initResult != Z_OK) {
                        throw RuntimeException("zlib inflateInit2 failed with code $initResult")
                    }
                    try {
                        val inflateResult = inflate(stream.ptr, Z_FINISH)
                        if (inflateResult != Z_STREAM_END && inflateResult != Z_OK) {
                            throw RuntimeException("zlib raw inflate failed with code $inflateResult")
                        }
                        produced = stream.total_out.toInt()
                    } finally {
                        inflateEnd(stream.ptr)
                    }
                }
            }
        }
        return if (produced == uncompressedSize) output else output.copyOf(produced.coerceAtMost(output.size))
    }
}
