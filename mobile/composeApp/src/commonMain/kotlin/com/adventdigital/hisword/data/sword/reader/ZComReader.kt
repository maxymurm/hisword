package com.adventdigital.hisword.data.sword.reader

import com.adventdigital.hisword.data.sword.SwordModuleConfig
import com.adventdigital.hisword.data.sword.SwordVersification
import com.adventdigital.hisword.data.sword.io.BinaryFileReader
import com.adventdigital.hisword.data.sword.io.CipherUtils
import com.adventdigital.hisword.data.sword.io.ZlibDecompressor

/**
 * Reads SWORD zCom and zCom4 (compressed commentary) modules.
 *
 * Uses the same .bzv / .bzs / .bzz block-compressed layout as zText,
 * supporting verse-0 chapter headings and block-level LRU caching.
 * - zCom:  10 bytes/entry in .bzv (uint32 blockNum, uint32 offsetInBlock, uint16 size)
 * - zCom4: 12 bytes/entry in .bzv (uint32 blockNum, uint32 offsetInBlock, uint32 size)
 */
class ZComReader(
    private val config: SwordModuleConfig,
    private val modulePath: String,
) {
    private val is4Byte: Boolean = config.modDrv == SwordModuleConfig.ModDrv.Z_COM4
    private val blockCache = mutableMapOf<Pair<Int, Long>, ByteArray>()
    private val maxCacheEntries = 15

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

        // Include chapter-level commentary heading (verse 0) if present
        val headingIdx = SwordVersification.computeLinearIndex(testamentBookIndex, chapter, 0, books)
        val heading = readByIndex(testament, headingIdx)
        if (heading.isNotBlank()) {
            result.add(0 to heading)
        }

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
        val bzvPath = "$dataDir/$prefix.bzv"
        val bzsPath = "$dataDir/$prefix.bzs"
        val bzzPath = "$dataDir/$prefix.bzz"

        val entrySize = if (is4Byte) 12 else 10
        val bzvReader = BinaryFileReader(bzvPath)
        try {
            val bzvOffset = linearIndex * entrySize
            if (bzvOffset + entrySize > bzvReader.fileSize()) return ""

            val bzvEntry = bzvReader.readBytes(bzvOffset, entrySize)
            val blockNum = ByteUtils.readUInt32LE(bzvEntry, 0)
            val offsetInBlock = ByteUtils.readUInt32LE(bzvEntry, 4)
            val textSize = if (is4Byte) {
                ByteUtils.readUInt32LE(bzvEntry, 8).toInt()
            } else {
                ByteUtils.readUInt16LE(bzvEntry, 8)
            }

            if (textSize <= 0) return ""

            val block = getBlock(testament, blockNum, bzsPath, bzzPath) ?: return ""

            val start = offsetInBlock.toInt()
            if (start < 0 || start >= block.size) return ""
            val end = minOf(start + textSize, block.size)

            val bytes = block.copyOfRange(start, end)
            val decrypted = CipherUtils.applyCipher(bytes, config)
            return decrypted.decodeToString().trimEnd('\u0000')
        } catch (_: Exception) {
            return ""
        } finally {
            bzvReader.close()
        }
    }

    private fun getBlock(testament: Int, blockNum: Long, bzsPath: String, bzzPath: String): ByteArray? {
        val cacheKey = testament to blockNum
        blockCache[cacheKey]?.let { return it }

        val bzsReader = BinaryFileReader(bzsPath)
        try {
            val bzsOffset = blockNum * 12
            if (bzsOffset + 12 > bzsReader.fileSize()) return null

            val bzsEntry = bzsReader.readBytes(bzsOffset, 12)
            val compOffset = ByteUtils.readUInt32LE(bzsEntry, 0)
            val compSize = ByteUtils.readUInt32LE(bzsEntry, 4)
            val uncompSize = ByteUtils.readUInt32LE(bzsEntry, 8)

            if (compSize == 0L || uncompSize == 0L) return null

            val bzzReader = BinaryFileReader(bzzPath)
            try {
                val compressed = bzzReader.readBytes(compOffset, compSize.toInt())
                val decompressed = ZlibDecompressor.decompress(compressed, uncompSize.toInt())

                if (blockCache.size >= maxCacheEntries) {
                    blockCache.remove(blockCache.keys.first())
                }
                blockCache[cacheKey] = decompressed
                return decompressed
            } finally {
                bzzReader.close()
            }
        } catch (_: Exception) {
            return null
        } finally {
            bzsReader.close()
        }
    }

    fun clearCache() {
        blockCache.clear()
    }
}
