package com.adventdigital.hisword.data.sword.reader

import com.adventdigital.hisword.data.sword.SwordModuleConfig
import com.adventdigital.hisword.data.sword.io.BinaryFileReader
import com.adventdigital.hisword.data.sword.io.CipherUtils
import com.adventdigital.hisword.data.sword.io.SwordEncoding
import com.adventdigital.hisword.data.sword.versification.VersificationSystem

/**
 * Reads SWORD RawText (6-byte .vss) and RawText4 (8-byte .vss) uncompressed Bible modules
 * using the module's exact `Versification=`, Sapphire II decryption, and CP1252/UTF-8 decoding.
 */
class RawTextReader(
    private val config: SwordModuleConfig,
    private val modulePath: String,
) {
    private val v11n: VersificationSystem = VersificationSystem.get(config.versification)
    private val is4Byte: Boolean = config.modDrv == SwordModuleConfig.ModDrv.RAW_TEXT4

    fun readVerse(bookOsisId: String, chapter: Int, verse: Int): String {
        val testament = v11n.testamentFor(bookOsisId) ?: return ""
        val linearIndex = v11n.flatIndex(bookOsisId, chapter, verse)
        if (linearIndex < 0) return ""
        return readByIndex(testament, linearIndex.toLong())
    }

    fun readChapter(bookOsisId: String, chapter: Int): List<Pair<Int, String>> {
        val testament = v11n.testamentFor(bookOsisId) ?: return emptyList()
        val verseCount = v11n.verseCount(bookOsisId, chapter)
        if (verseCount <= 0) return emptyList()

        val result = mutableListOf<Pair<Int, String>>()
        for (v in 1..verseCount) {
            val linearIndex = v11n.flatIndex(bookOsisId, chapter, v)
            if (linearIndex < 0) continue
            val text = readByIndex(testament, linearIndex.toLong())
            if (text.isNotBlank()) result.add(v to text)
        }
        return result
    }

    private fun readByIndex(testament: String, linearIndex: Long): String {
        val dataDir = "$modulePath/${config.dataPath}".trimEnd('/')
        val vssPath = "$dataDir/$testament.vss"
        val datPath = "$dataDir/$testament"

        val entrySize = if (is4Byte) 8 else 6
        val vssReader = try { BinaryFileReader(vssPath) } catch (_: Exception) { return "" }
        try {
            val vssOffset = linearIndex * entrySize
            if (vssOffset + entrySize > vssReader.fileSize()) return ""

            val vssEntry = vssReader.readBytes(vssOffset, entrySize)
            val start = ByteUtils.readUInt32LE(vssEntry, 0)
            val size = if (is4Byte) {
                ByteUtils.readUInt32LE(vssEntry, 4).toInt()
            } else {
                ByteUtils.readUInt16LE(vssEntry, 4)
            }
            if (size <= 0) return ""

            val datReader = BinaryFileReader(datPath)
            try {
                if (start + size > datReader.fileSize()) return ""
                val data = datReader.readBytes(start, size)
                val decrypted = CipherUtils.applyCipher(data, config)
                return SwordEncoding.decode(decrypted, config.encoding).trimEnd('\u0000')
            } finally {
                datReader.close()
            }
        } catch (_: Exception) {
            return ""
        } finally {
            vssReader.close()
        }
    }
}
