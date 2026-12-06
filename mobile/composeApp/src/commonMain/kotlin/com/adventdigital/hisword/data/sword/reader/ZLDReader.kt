package com.adventdigital.hisword.data.sword.reader

import com.adventdigital.hisword.data.sword.SwordModuleConfig
import com.adventdigital.hisword.data.sword.io.BinaryFileReader
import com.adventdigital.hisword.data.sword.io.CipherUtils
import com.adventdigital.hisword.data.sword.io.FileSystem
import com.adventdigital.hisword.data.sword.io.SwordDecompressor
import com.adventdigital.hisword.data.sword.io.SwordEncoding

/**
 * Reads SWORD `zLD` (compressed lexicon/dictionary) modules using the real CrossWire
 * 4-file binary layout (`org.crosswire.jsword.book.sword.ZLDBackend`):
 * 1. `{prefix}.idx` (8-byte LE records: `offset`, `size` into `.dat`)
 * 2. `{prefix}.dat` (`key[\][\r]\n` + 8-byte binary `blockNum`, `blockEntry`)
 * 3. `{prefix}.zdx` (8-byte LE records at `blockNum * 8`: `blockStart`, `blockSize`)
 * 4. `{prefix}.zdt` (compressed block -> Sapphire II decrypt BEFORE decompress ->
 *    `uint32 entryCount`, then `4 + 8*blockEntry`: `entryStart`, `entrySize`)
 *
 * Includes `@LINK` recursive alias resolution and block caching.
 */
class ZLDReader(
    private val config: SwordModuleConfig,
    private val modulePath: String,
) {
    private data class ZldFiles(val idx: String, val dat: String, val zdx: String, val zdt: String)
    private data class KeyPointer(val blockNum: Int, val blockEntry: Int)

    private var keyMap: LinkedHashMap<String, KeyPointer>? = null
    private var resolvedFiles: ZldFiles? = null
    private val blockCache = mutableMapOf<Int, ByteArray>()

    fun lookup(key: String): String {
        ensureIndex()
        return lookupRecursive(key, 10)
    }

    fun getAllKeys(): List<String> {
        ensureIndex()
        return keyMap?.keys?.toList() ?: emptyList()
    }

    fun clearCache() {
        keyMap = null
        resolvedFiles = null
        blockCache.clear()
    }

    private fun lookupRecursive(key: String, depth: Int): String {
        val map = keyMap ?: return ""
        if (depth <= 0 || map.isEmpty()) return ""

        val candidates = buildKeyCandidates(key)
        var ptr: KeyPointer? = null
        for (c in candidates) {
            ptr = map[c]
            if (ptr != null) break
        }
        if (ptr == null && !config.caseSensitiveKeys) {
            for (c in candidates) {
                ptr = map.entries.firstOrNull { it.key.equals(c, ignoreCase = true) }?.value
                if (ptr != null) break
            }
        }
        if (ptr == null) return ""

        val value = readBlockEntry(ptr.blockNum, ptr.blockEntry)
        if (value.startsWith("@LINK", ignoreCase = true)) {
            val target = value.substringAfter(" ").trim()
            if (target.isNotEmpty() && !target.equals(key, ignoreCase = true)) {
                return lookupRecursive(target, depth - 1)
            }
        }
        return value
    }

    private fun ensureIndex() {
        if (keyMap != null) return
        val files = resolveFiles() ?: run {
            keyMap = linkedMapOf()
            return
        }
        resolvedFiles = files

        val map = linkedMapOf<String, KeyPointer>()
        val idxReader = try { BinaryFileReader(files.idx) } catch (_: Exception) {
            keyMap = map
            return
        }
        val datReader = try { BinaryFileReader(files.dat) } catch (_: Exception) {
            idxReader.close()
            keyMap = map
            return
        }

        try {
            val idxAll = idxReader.readAll()
            val count = idxAll.size / 8
            for (i in 0 until count) {
                val offset = ByteUtils.readUInt32LE(idxAll, i * 8)
                val size = ByteUtils.readUInt32LE(idxAll, i * 8 + 4).toInt()
                if (size < 9) continue

                val raw = datReader.readBytes(offset, size)
                val nlIdx = raw.indexOf('\n'.code.toByte())
                if (nlIdx < 0 || nlIdx + 9 > raw.size) continue

                var keyStr = SwordEncoding.decode(raw.copyOfRange(0, nlIdx), config.encoding).trimEnd('\r')
                if (keyStr.endsWith("\\")) keyStr = keyStr.dropLast(1)
                keyStr = keyStr.trim()
                if (keyStr.isEmpty()) continue

                val blockNum = ByteUtils.readUInt32LE(raw, nlIdx + 1).toInt()
                val blockEntry = ByteUtils.readUInt32LE(raw, nlIdx + 5).toInt()
                map[keyStr] = KeyPointer(blockNum, blockEntry)
            }
        } finally {
            datReader.close()
            idxReader.close()
        }
        keyMap = map
    }

    private fun readBlockEntry(blockNum: Int, blockEntry: Int): String {
        val block = getBlock(blockNum) ?: return ""
        if (block.size < 4) return ""
        val entryCount = ByteUtils.readUInt32LE(block, 0).toInt()
        if (blockEntry < 0 || blockEntry >= entryCount) return ""

        val tableOff = 4 + (8 * blockEntry)
        if (tableOff + 8 > block.size) return ""
        val start = ByteUtils.readUInt32LE(block, tableOff).toInt()
        val size = ByteUtils.readUInt32LE(block, tableOff + 4).toInt()
        if (size <= 0 || start < 0 || start + size > block.size) return ""

        val rawVal = block.copyOfRange(start, start + size)
        return SwordEncoding.decode(rawVal, config.encoding).trimEnd('\u0000').trim()
    }

    private fun getBlock(blockNum: Int): ByteArray? {
        blockCache[blockNum]?.let { return it }
        val files = resolvedFiles ?: return null

        val zdxReader = try { BinaryFileReader(files.zdx) } catch (_: Exception) { return null }
        val blockStart: Long
        val blockSize: Int
        try {
            val zdxOff = blockNum.toLong() * 8L
            if (zdxOff + 8 > zdxReader.fileSize()) return null
            val rec = zdxReader.readBytes(zdxOff, 8)
            blockStart = ByteUtils.readUInt32LE(rec, 0)
            blockSize = ByteUtils.readUInt32LE(rec, 4).toInt()
        } finally {
            zdxReader.close()
        }
        if (blockSize <= 0) return null

        val zdtReader = try { BinaryFileReader(files.zdt) } catch (_: Exception) { return null }
        try {
            val compressed = zdtReader.readBytes(blockStart, blockSize)
            // CRITICAL SWORD spec: Sapphire II decrypt BEFORE decompression
            val decrypted = CipherUtils.applyCipher(compressed, config)
            val decompressed = SwordDecompressor.decompress(decrypted, config.compressType)
            if (blockCache.size >= 10) blockCache.remove(blockCache.keys.first())
            blockCache[blockNum] = decompressed
            return decompressed
        } catch (_: Exception) {
            return null
        } finally {
            zdtReader.close()
        }
    }

    private fun resolveFiles(): ZldFiles? {
        val base = "$modulePath/${config.dataPath}".trimEnd('/')
        val name = base.substringAfterLast("/")
        val prefixes = listOf(base, "$base/$name", "$base/${config.moduleName.lowercase()}", "$base/dict").distinct()
        for (p in prefixes) {
            if (FileSystem.exists("$p.idx") && FileSystem.exists("$p.dat") &&
                FileSystem.exists("$p.zdx") && FileSystem.exists("$p.zdt")
            ) {
                return ZldFiles("$p.idx", "$p.dat", "$p.zdx", "$p.zdt")
            }
        }
        return null
    }

    private fun buildKeyCandidates(key: String): List<String> {
        val trimmed = key.trim()
        val out = linkedSetOf(trimmed)
        val strongs = Regex("""^([GH])(\d+)$""", RegexOption.IGNORE_CASE).matchEntire(trimmed)
        if (strongs != null) {
            val prefix = strongs.groupValues[1].uppercase()
            val stripped = strongs.groupValues[2].trimStart('0').ifEmpty { "0" }
            out += strongs.groupValues[2]
            out += stripped
            out += "$prefix$stripped"
            for (pad in listOf(4, 5)) {
                val p = stripped.padStart(pad, '0')
                out += "$prefix$p"
                out += p
            }
        }
        return out.toList()
    }
}
