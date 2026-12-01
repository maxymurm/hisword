package com.adventdigital.hisword

import com.adventdigital.hisword.data.sword.io.PkZipExtractor
import com.adventdigital.hisword.di.ApiConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class Step1PlatformTest {

    @Test
    fun pkZipExtractorExtractsStoredEntriesAndBlocksZipSlip() {
        val zipBytes = buildMinimalStoredZip(
            listOf(
                "mods.d/" to ByteArray(0),
                "mods.d/kjv.conf" to "[KJV]\nDataPath=./modules/texts/ztext/kjv/\n".encodeToByteArray(),
                "../evil.txt" to "should be ignored".encodeToByteArray(),
            )
        )

        val entries = PkZipExtractor.extract(zipBytes)
        assertEquals(2, entries.size)
        assertTrue(entries.any { it.name == "mods.d/" && it.isDirectory })
        val conf = entries.first { it.name == "mods.d/kjv.conf" }
        assertEquals("[KJV]\nDataPath=./modules/texts/ztext/kjv/\n", conf.bytes.decodeToString())
        assertTrue(entries.none { it.name.contains("evil") })
    }

    @Test
    fun pkZipExtractorReturnsEmptyOnInvalidArchive() {
        assertTrue(PkZipExtractor.extract(ByteArray(0)).isEmpty())
        assertTrue(PkZipExtractor.extract("not a zip".encodeToByteArray()).isEmpty())
    }

    @Test
    fun apiConfigExposesSentryDsnDefaultBlank() {
        assertEquals("", ApiConfig.SENTRY_DSN)
    }

    private fun buildMinimalStoredZip(entries: List<Pair<String, ByteArray>>): ByteArray {
        val localChunks = mutableListOf<ByteArray>()
        val centralChunks = mutableListOf<ByteArray>()
        var offset = 0

        for ((name, data) in entries) {
            val nameBytes = name.encodeToByteArray()
            val local = ByteArray(30 + nameBytes.size + data.size)
            writeU32LE(local, 0, 0x04034b50)
            writeU16LE(local, 4, 20)
            writeU16LE(local, 8, 0) // STORED
            writeU32LE(local, 18, data.size)
            writeU32LE(local, 22, data.size)
            writeU16LE(local, 26, nameBytes.size)
            nameBytes.copyInto(local, 30)
            data.copyInto(local, 30 + nameBytes.size)
            localChunks.add(local)

            val central = ByteArray(46 + nameBytes.size)
            writeU32LE(central, 0, 0x02014b50)
            writeU16LE(central, 4, 20)
            writeU16LE(central, 6, 20)
            writeU16LE(central, 10, 0) // STORED
            writeU32LE(central, 20, data.size)
            writeU32LE(central, 24, data.size)
            writeU16LE(central, 28, nameBytes.size)
            writeU32LE(central, 42, offset)
            nameBytes.copyInto(central, 46)
            centralChunks.add(central)

            offset += local.size
        }

        val centralDirOffset = offset
        val centralDirSize = centralChunks.sumOf { it.size }
        val eocd = ByteArray(22)
        writeU32LE(eocd, 0, 0x06054b50)
        writeU16LE(eocd, 8, entries.size)
        writeU16LE(eocd, 10, entries.size)
        writeU32LE(eocd, 12, centralDirSize)
        writeU32LE(eocd, 16, centralDirOffset)

        val totalSize = offset + centralDirSize + eocd.size
        val out = ByteArray(totalSize)
        var pos = 0
        for (chunk in localChunks) {
            chunk.copyInto(out, pos)
            pos += chunk.size
        }
        for (chunk in centralChunks) {
            chunk.copyInto(out, pos)
            pos += chunk.size
        }
        eocd.copyInto(out, pos)
        return out
    }

    private fun writeU16LE(buf: ByteArray, off: Int, value: Int) {
        buf[off] = (value and 0xFF).toByte()
        buf[off + 1] = ((value ushr 8) and 0xFF).toByte()
    }

    private fun writeU32LE(buf: ByteArray, off: Int, value: Int) {
        buf[off] = (value and 0xFF).toByte()
        buf[off + 1] = ((value ushr 8) and 0xFF).toByte()
        buf[off + 2] = ((value ushr 16) and 0xFF).toByte()
        buf[off + 3] = ((value ushr 24) and 0xFF).toByte()
    }
}
