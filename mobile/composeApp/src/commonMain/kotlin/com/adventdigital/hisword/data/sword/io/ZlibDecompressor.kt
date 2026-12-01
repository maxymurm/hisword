package com.adventdigital.hisword.data.sword.io

expect object ZlibDecompressor {
    fun decompress(compressed: ByteArray, uncompressedSize: Int): ByteArray
    fun decompressRawDeflate(compressed: ByteArray, uncompressedSize: Int): ByteArray
}
