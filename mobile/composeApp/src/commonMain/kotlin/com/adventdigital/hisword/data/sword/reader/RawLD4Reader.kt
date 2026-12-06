package com.adventdigital.hisword.data.sword.reader

import com.adventdigital.hisword.data.sword.SwordModuleConfig
import com.adventdigital.hisword.data.sword.io.BinaryFileReader
import com.adventdigital.hisword.data.sword.io.CipherUtils
import com.adventdigital.hisword.data.sword.io.FileSystem
import com.adventdigital.hisword.data.sword.io.SwordEncoding

/**
 * Reads SWORD `RawLD` (6-byte LE `.idx`: uint32 offset + uint16 size) and
 * `RawLD4` (8-byte LE `.idx`: uint32 offset + uint32 size) lexicons.
 *
 * Full CrossWire JSword (`RawLDBackend` / `DataEntry`) compliance:
 * - Resolves `DataPath` directly as a file prefix (`.../strongsgreek.idx`) OR directory fallback
 * - Uses O(log N) binary search on sorted `.idx` entries with candidate fallback for Strong's keys
 * - Strips trailing `\` before `\r\n` on keys, follows `@LINK` recursively (max depth 10)
 * - Applies Sapphire II decryption to payload (after key line) & CP1252/UTF-8 decoding
 */
class RawLD4Reader(
    private val config: SwordModuleConfig,
    private val modulePath: String,
) {
    private val is4Byte: Boolean = config.modDrv != SwordModuleConfig.ModDrv.RAW_LD
    private var indexEntries: List<IndexEntry>? = null
    private var resolvedPaths: Pair<String, String>? = null

    private data class IndexEntry(
        val offset: Long,
        val size: Int,
    )

    fun lookup(key: String): String {
        val (idxPath, datPath) = resolveIdxDatPaths() ?: return ""
        val entries = loadIndex(idxPath)
        if (entries.isEmpty()) return ""

        val datReader = try { BinaryFileReader(datPath) } catch (_: Exception) { return "" }
        try {
            return findEntry(key, entries, datReader, maxDepth = 10)
        } finally {
            datReader.close()
        }
    }

    fun getAllKeys(): List<String> {
        val (idxPath, datPath) = resolveIdxDatPaths() ?: return emptyList()
        val entries = loadIndex(idxPath)
        if (entries.isEmpty()) return emptyList()

        val datReader = try { BinaryFileReader(datPath) } catch (_: Exception) { return emptyList() }
        try {
            return entries.mapNotNull { entry -> readKeyOnly(entry, datReader) }
        } finally {
            datReader.close()
        }
    }

    private fun resolveIdxDatPaths(): Pair<String, String>? {
        resolvedPaths?.let { return it }
        val base = "$modulePath/${config.dataPath}".trimEnd('/')

        // 1. Standard SWORD DataPath is already the file prefix (`modules/lexdict/rawld4/strongsgreek/strongsgreek`)
        if (FileSystem.exists("$base.idx") && FileSystem.exists("$base.dat")) {
            return ("$base.idx" to "$base.dat").also { resolvedPaths = it }
        }

        // 2. Fallback: DataPath is a directory containing `{name}.idx` / `dict.idx`
        val name = base.substringAfterLast("/")
        for (prefix in listOf("$base/$name", "$base/${config.moduleName.lowercase()}", "$base/dict")) {
            if (FileSystem.exists("$prefix.idx") && FileSystem.exists("$prefix.dat")) {
                return ("$prefix.idx" to "$prefix.dat").also { resolvedPaths = it }
            }
        }
        return null
    }

    private fun loadIndex(idxPath: String): List<IndexEntry> {
        indexEntries?.let { return it }
        val entryWidth = if (is4Byte) 8 else 6
        val idxReader = try { BinaryFileReader(idxPath) } catch (_: Exception) { return emptyList() }
        try {
            val allData = idxReader.readAll()
            val entryCount = allData.size / entryWidth
            val entries = ArrayList<IndexEntry>(entryCount)
            for (i in 0 until entryCount) {
                val baseOff = i * entryWidth
                val offset = ByteUtils.readUInt32LE(allData, baseOff)
                val size = if (is4Byte) {
                    ByteUtils.readUInt32LE(allData, baseOff + 4).toInt()
                } else {
                    ByteUtils.readUInt16LE(allData, baseOff + 4)
                }
                entries.add(IndexEntry(offset, size))
            }
            indexEntries = entries
            return entries
        } finally {
            idxReader.close()
        }
    }

    private fun readKeyOnly(entry: IndexEntry, datReader: BinaryFileReader): String? {
        if (entry.size <= 0) return null
        val peekLen = minOf(entry.size, 256)
        val raw = datReader.readBytes(entry.offset, peekLen)
        val nlIdx = raw.indexOf('\n'.code.toByte())
        val keyBytes = if (nlIdx >= 0) raw.copyOfRange(0, nlIdx) else raw
        var key = SwordEncoding.decode(keyBytes, config.encoding).trimEnd('\r', '\u0000')
        if (key.endsWith("\\")) key = key.dropLast(1)
        return key.trim().ifEmpty { null }
    }

    private fun readFullValue(entry: IndexEntry, datReader: BinaryFileReader): String {
        val raw = datReader.readBytes(entry.offset, entry.size)
        val nlIdx = raw.indexOf('\n'.code.toByte())
        if (nlIdx < 0 || nlIdx + 1 >= raw.size) return ""
        val contentBytes = raw.copyOfRange(nlIdx + 1, raw.size)
        val decrypted = CipherUtils.applyCipher(contentBytes, config)
        return SwordEncoding.decode(decrypted, config.encoding).trimEnd('\u0000').trim()
    }

    private fun binarySearchKey(
        target: String,
        entries: List<IndexEntry>,
        datReader: BinaryFileReader,
    ): IndexEntry? {
        var low = 0
        var high = entries.lastIndex
        val cmpTarget = if (config.caseSensitiveKeys) target else target.uppercase()

        while (low <= high) {
            val mid = (low + high) ushr 1
            val key = readKeyOnly(entries[mid], datReader) ?: ""
            val cmpKey = if (config.caseSensitiveKeys) key else key.uppercase()
            val cmp = cmpKey.compareTo(cmpTarget)
            when {
                cmp == 0 -> return entries[mid]
                cmp < 0 -> low = mid + 1
                else -> high = mid - 1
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
            val num = strongs.groupValues[2]
            val stripped = num.trimStart('0').ifEmpty { "0" }
            out += num
            out += stripped
            out += "$prefix$stripped"
            for (pad in listOf(4, 5)) {
                val p = stripped.padStart(pad, '0')
                out += "$prefix$p"
                out += p
            }
        } else if (trimmed.all { it.isDigit() } && trimmed.isNotEmpty()) {
            val stripped = trimmed.trimStart('0').ifEmpty { "0" }
            out += stripped
            for (pad in listOf(4, 5)) out += stripped.padStart(pad, '0')
            out += "H$trimmed"
            out += "G$trimmed"
        }
        return out.toList()
    }

    private fun findEntry(
        targetKey: String,
        entries: List<IndexEntry>,
        datReader: BinaryFileReader,
        maxDepth: Int,
    ): String {
        if (maxDepth <= 0) return ""
        val candidates = buildKeyCandidates(targetKey)

        // 1. O(log N) binary search across candidates
        var found: IndexEntry? = null
        for (cand in candidates) {
            found = binarySearchKey(cand, entries, datReader)
            if (found != null) break
        }

        // 2. Fallback scan if module keys are non-ASCII/unsorted
        if (found == null) {
            val targetSet = candidates.map { if (config.caseSensitiveKeys) it else it.uppercase() }.toSet()
            for (entry in entries) {
                val k = readKeyOnly(entry, datReader) ?: continue
                val cmp = if (config.caseSensitiveKeys) k else k.uppercase()
                if (cmp in targetSet) {
                    found = entry
                    break
                }
            }
        }

        if (found == null) return ""
        val content = readFullValue(found, datReader)

        if (content.startsWith("@LINK", ignoreCase = true)) {
            val linkTarget = content.substringAfter(" ").trim()
            if (linkTarget.isNotEmpty() && !linkTarget.equals(targetKey, ignoreCase = true)) {
                return findEntry(linkTarget, entries, datReader, maxDepth - 1)
            }
        }
        return content
    }

    fun clearCache() {
        indexEntries = null
        resolvedPaths = null
    }
}
