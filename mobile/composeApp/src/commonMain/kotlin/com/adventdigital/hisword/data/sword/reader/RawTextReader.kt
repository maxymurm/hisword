package com.adventdigital.hisword.data.sword.reader

import com.adventdigital.hisword.data.sword.SwordModuleConfig
import com.adventdigital.hisword.data.sword.SwordVersification
import com.adventdigital.hisword.data.sword.io.BinaryFileReader
import com.adventdigital.hisword.data.sword.io.CipherUtils

/**
 * Reads SWORD RawText and RawText4 (uncompressed Bible text) modules.
 *
 * Binary format:
 * - RawText:  6 bytes/entry in .vss (uint32 offset, uint16 size)
 * - RawText4: 8 bytes/entry in .vss (uint32 offset, uint32 size)
 * - Separate OT/NT files: ot.vss + ot, nt.vss + nt
 */
class RawTextReader(
    private val config: SwordModuleConfig,
    private val modulePath: String,
) {
    private val is4Byte: Boolean = config.modDrv == SwordModuleConfig.ModDrv.RAW_TEXT4

    fun readVerse(bookOsisId: String, chapter: Int, verse: Int): String {
        val (bookIndex, _) = SwordVersification.findBookByOsisId(bookOsisId)
            ?: return ""

        val testament = SwordVersification.getTestament(bookIndex)
        val testamentBookIndex = SwordVersification.getTestamentBookIndex(bookIndex)
        val books = if (testament == 0) SwordVersification.otBooks else SwordVersification.ntBooks

        val linearIndex = SwordVersification.computeLinearIndex(
            testamentBookIndex, chapter, verse, books,
        )

        return readByIndex(testament, linearIndex)
    }

    fun readChapter(bookOsisId: String, chapter: Int): List<Pair<Int, String>> {
        val (bookIndex, bookDef) = SwordVersification.findBookByOsisId(bookOsisId)
            ?: return emptyList()

        if (chapter < 1 || chapter > bookDef.chapterCount) return emptyList()

        val verseCount = SwordVersification.getVerseCount(bookIndex, chapter)
        val testament = SwordVersification.getTestament(bookIndex)
        val testamentBookIndex = SwordVersification.getTestamentBookIndex(bookIndex)
        val books = if (testament == 0) SwordVersification.otBooks else SwordVersification.ntBooks

        val result = mutableListOf<Pair<Int, String>>()
        for (v in 1..verseCount) {
            val linearIndex = SwordVersification.computeLinearIndex(
                testamentBookIndex, chapter, v, books,
            )
            val text = readByIndex(testament, linearIndex)
            if (text.isNotBlank()) {
                result.add(v to text)
            }
        }
        return result
    }

    private fun readByIndex(testament: Int, linearIndex: Long): String {
        val prefix = if (testament == 0) "ot" else "nt"
        val dataDir = "$modulePath/${config.dataPath}"
        val vssPath = "$dataDir/$prefix.vss"
        val datPath = "$dataDir/$prefix"

        val entrySize = if (is4Byte) 8 else 6
        val vssReader = BinaryFileReader(vssPath)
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
                return decrypted.decodeToString().trimEnd('\u0000')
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
