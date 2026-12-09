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
        if (compressed.isEmpty()) return ByteArray(0)
        if (uncompressedSize <= 0) {
            // Unknown uncompressed size (e.g. SWORD zLD .zdt blocks): stream-inflate with zlib header (MAX_WBITS)
            val chunkSize = 8192
            val chunks = mutableListOf<ByteArray>()
            var total = 0
            memScoped {
                val stream = alloc<z_stream>()
                compressed.usePinned { inPinned ->
                    stream.next_in = inPinned.addressOf(0).reinterpret()
                    stream.avail_in = compressed.size.toUInt()
                    val initResult = inflateInit2(stream.ptr, MAX_WBITS)
                    if (initResult != Z_OK) {
                        throw RuntimeException("zlib inflateInit2 failed with code $initResult")
                    }
                    try {
                        val buf = ByteArray(chunkSize)
                        while (true) {
                            var produced = 0
                            var res = Z_OK
                            buf.usePinned { outPinned ->
                                stream.next_out = outPinned.addressOf(0).reinterpret()
                                stream.avail_out = chunkSize.toUInt()
                                res = inflate(stream.ptr, 0)
                                produced = chunkSize - stream.avail_out.toInt()
                            }
                            if (produced > 0) {
                                chunks.add(buf.copyOf(produced))
                                total += produced
                            }
                            if (res == Z_STREAM_END || produced == 0) break
                            if (res != Z_OK) throw RuntimeException("zlib inflate failed with code $res")
                        }
                    } finally {
                        inflateEnd(stream.ptr)
                    }
                }
            }
            val result = ByteArray(total)
            var offset = 0
            for (c in chunks) {
                c.copyInto(result, offset)
                offset += c.size
            }
            return result
        }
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
