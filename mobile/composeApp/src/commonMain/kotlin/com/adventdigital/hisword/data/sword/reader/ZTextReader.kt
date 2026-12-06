package com.adventdigital.hisword.data.sword.reader

import com.adventdigital.hisword.data.sword.SwordModuleConfig
import com.adventdigital.hisword.data.sword.io.BinaryFileReader
import com.adventdigital.hisword.data.sword.io.CipherUtils
import com.adventdigital.hisword.data.sword.io.FileSystem
import com.adventdigital.hisword.data.sword.io.SwordDecompressor
import com.adventdigital.hisword.data.sword.io.SwordEncoding
import com.adventdigital.hisword.data.sword.versification.VersificationSystem

/**
 * Reads SWORD zText (10-byte index) and zText4 (12-byte index) compressed Bible modules.
 *
 * Full CrossWire JSword compliance:
 * - Uses the module's exact `Versification=` system (all 18 JSword v11ns)
 * - Supports `BlockType` BOOK (`.bz*`), CHAPTER (`.cz*`), VERSE (`.vz*`) with auto-fallback
 * - Applies Sapphire II decryption to raw compressed block BEFORE decompression
 * - Supports `ZIP` & `LZSS` via `SwordDecompressor`, and `Latin-1`/CP1252 or `UTF-8` via `SwordEncoding`
 */
class ZTextReader(
    private val config: SwordModuleConfig,
    private val modulePath: String,
) {
    private val v11n: VersificationSystem = VersificationSystem.get(config.versification)
    private val is4Byte: Boolean = config.modDrv == SwordModuleConfig.ModDrv.Z_TEXT4
    private val blockCache = mutableMapOf<Pair<String, Long>, ByteArray>()
    private val maxCacheEntries = 12

    fun readVerse(bookOsisId: String, chapter: Int, verse: Int): String {
        val testament = v11n.testamentFor(bookOsisId) ?: return ""
        val linearIndex = v11n.flatIndex(bookOsisId, chapter, verse)
        if (linearIndex < 0) return ""
        return readVerseByIndex(testament, linearIndex.toLong())
    }

    fun readChapter(bookOsisId: String, chapter: Int): List<Pair<Int, String>> {
        val testament = v11n.testamentFor(bookOsisId) ?: return emptyList()
        val verseCount = v11n.verseCount(bookOsisId, chapter)
        if (verseCount <= 0) return emptyList()

        val result = mutableListOf<Pair<Int, String>>()
        for (v in 1..verseCount) {
            val linearIndex = v11n.flatIndex(bookOsisId, chapter, v)
            if (linearIndex < 0) continue
            val text = readVerseByIndex(testament, linearIndex.toLong())
            if (text.isNotBlank()) {
                result.add(v to text)
            }
        }
        return result
    }

    private fun resolveBlockFiles(testament: String): Triple<String, String, String>? {
        val dataDir = "$modulePath/${config.dataPath}".trimEnd('/')
        val candidates = listOf(config.blockType.filePrefix, 'b', 'c', 'v').distinct()
        for (p in candidates) {
            val vPath = "$dataDir/$testament.${p}zv"
            val sPath = "$dataDir/$testament.${p}zs"
            val zPath = "$dataDir/$testament.${p}zz"
            if (FileSystem.exists(vPath) && FileSystem.exists(sPath) && FileSystem.exists(zPath)) {
                return Triple(vPath, sPath, zPath)
            }
        }
        return null
    }

    private fun readVerseByIndex(testament: String, linearIndex: Long): String {
        val (bzvPath, bzsPath, bzzPath) = resolveBlockFiles(testament) ?: return ""
        val entrySize = if (is4Byte) 12 else 10
        val bzvReader = try { BinaryFileReader(bzvPath) } catch (_: Exception) { return "" }
        try {
            val bzvOffset = linearIndex * entrySize
            if (bzvOffset + entrySize > bzvReader.fileSize()) return ""

            val bzvEntry = bzvReader.readBytes(bzvOffset, entrySize)
            val blockNum = ByteUtils.readUInt32LE(bzvEntry, 0)
            val verseStart = ByteUtils.readUInt32LE(bzvEntry, 4)
            val verseSize = if (is4Byte) {
                ByteUtils.readUInt32LE(bzvEntry, 8).toInt()
            } else {
                ByteUtils.readUInt16LE(bzvEntry, 8)
            }

            if (verseSize <= 0) return ""

            val block = getBlock(testament, blockNum, bzsPath, bzzPath) ?: return ""
            val start = verseStart.toInt()
            if (start < 0 || start >= block.size) return ""
            val end = minOf(start + verseSize, block.size)

            val verseBytes = block.copyOfRange(start, end)
            return SwordEncoding.decode(verseBytes, config.encoding).trimEnd('\u0000')
        } catch (_: Exception) {
            return ""
        } finally {
            bzvReader.close()
        }
    }

    private fun getBlock(testament: String, blockNum: Long, bzsPath: String, bzzPath: String): ByteArray? {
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
                val rawCompressed = bzzReader.readBytes(compOffset, compSize.toInt())
                // CRITICAL SWORD spec: Sapphire II decrypt BEFORE decompression
                val decryptedCompressed = CipherUtils.applyCipher(rawCompressed, config)
                val decompressed = SwordDecompressor.decompress(
                    decryptedCompressed,
                    config.compressType,
                    uncompSize.toInt(),
                )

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
