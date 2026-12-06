package com.adventdigital.hisword.data.sword.reader

import com.adventdigital.hisword.data.sword.SwordModuleConfig
import com.adventdigital.hisword.data.sword.io.BinaryFileReader
import com.adventdigital.hisword.data.sword.io.CipherUtils
import com.adventdigital.hisword.data.sword.io.FileSystem
import com.adventdigital.hisword.data.sword.io.SwordEncoding

/**
 * Reads SWORD `RawGenBook` modules using the real CrossWire 3-file TreeKey format
 * (`org.crosswire.jsword.book.sword.TreeKeyIndex` + `GenBookBackend`):
 *   - `{prefix}.idx`: 4-byte LE offsets into `{prefix}.dat`
 *   - `{prefix}.dat`: TreeNode (`int32 parent`, `int32 nextSibling`, `int32 firstChild`,
 *     null-terminated name, `uint16 userDataSize`, `userData` where length=8 is `bdtStart, bdtSize`)
 *   - `{prefix}.bdt`: raw payload -> Sapphire II decrypt -> CP1252/UTF-8 decode.
 *
 * Retains legacy `.bks` fallback ONLY when `.idx`/`.dat` are absent.
 */
class RawGenBookReader(
    private val config: SwordModuleConfig,
    private val modulePath: String,
) {
    private data class KeyEntry(
        val key: String,
        val offset: Long,
        val size: Int,
    )

    private var keyIndex: List<KeyEntry>? = null
    private var resolvedBdtPath: String? = null

    fun lookup(key: String): String {
        val entries = ensureIndex()
        if (entries.isEmpty()) return ""

        val exact = entries.find { it.key == key }
        if (exact != null && exact.size > 0) return readData(exact.offset, exact.size)

        val normalizedKey = "/" + key.trimStart('/')
        val match = entries.find { entry ->
            entry.key.equals(key, ignoreCase = true) ||
                entry.key.equals(normalizedKey, ignoreCase = true)
        }
        return if (match != null && match.size > 0) readData(match.offset, match.size) else ""
    }

    fun getAllKeys(): List<String> = ensureIndex().map { it.key }

    fun clearCache() {
        keyIndex = null
        resolvedBdtPath = null
    }

    private fun ensureIndex(): List<KeyEntry> {
        keyIndex?.let { return it }

        val base = "$modulePath/${config.dataPath}".trimEnd('/')
        val name = base.substringAfterLast("/")
        val prefixes = listOf(base, "$base/$name", "$base/${config.moduleName.lowercase()}", "$base/${config.moduleName}").distinct()

        // 1. Real 3-file CrossWire TreeKey format (.idx + .dat + .bdt)
        for (p in prefixes) {
            if (FileSystem.exists("$p.idx") && FileSystem.exists("$p.dat")) {
                resolvedBdtPath = if (FileSystem.exists("$p.bdt")) "$p.bdt" else null
                val entries = parseTreeKey("$p.idx", "$p.dat")
                keyIndex = entries
                return entries
            }
        }

        // 2. Legacy .bks fallback
        for (p in prefixes) {
            if (FileSystem.exists("$p.bks")) {
                resolvedBdtPath = if (FileSystem.exists("$p.bdt")) "$p.bdt" else null
                val entries = parseLegacyBks("$p.bks")
                keyIndex = entries
                return entries
            }
        }

        keyIndex = emptyList()
        return emptyList()
    }

    private fun parseTreeKey(idxPath: String, datPath: String): List<KeyEntry> {
        val idxReader = try { BinaryFileReader(idxPath) } catch (_: Exception) { return emptyList() }
        val datReader = try { BinaryFileReader(datPath) } catch (_: Exception) {
            idxReader.close()
            return emptyList()
        }
        val idxBytes: ByteArray
        val datBytes: ByteArray
        try {
            idxBytes = idxReader.readAll()
            datBytes = datReader.readAll()
        } finally {
            datReader.close()
            idxReader.close()
        }
        if (idxBytes.size < 4) return emptyList()

        val entries = mutableListOf<KeyEntry>()
        val visited = mutableSetOf<Int>()

        fun walk(startIdxOffset: Int, parentPath: String) {
            var idxOff = startIdxOffset
            while (idxOff >= 0 && idxOff + 4 <= idxBytes.size) {
                if (!visited.add(idxOff)) return
                val datOff = ByteUtils.readInt32LE(idxBytes, idxOff)
                if (datOff < 0 || datOff + 12 > datBytes.size) return

                val nextSibling = ByteUtils.readInt32LE(datBytes, datOff + 4)
                val firstChild = ByteUtils.readInt32LE(datBytes, datOff + 8)

                val nameStart = datOff + 12
                var nullPos = nameStart
                while (nullPos < datBytes.size && datBytes[nullPos] != 0.toByte()) nullPos++
                if (nullPos >= datBytes.size) return

                val nodeName = SwordEncoding.decode(datBytes.copyOfRange(nameStart, nullPos), config.encoding).trim()
                val udLenOff = nullPos + 1
                var bdtOffset = 0L
                var bdtSize = 0
                if (udLenOff + 2 <= datBytes.size) {
                    val udLen = ByteUtils.readUInt16LE(datBytes, udLenOff)
                    val udStart = udLenOff + 2
                    if (udLen == 8 && udStart + 8 <= datBytes.size) {
                        bdtOffset = ByteUtils.readUInt32LE(datBytes, udStart)
                        bdtSize = ByteUtils.readUInt32LE(datBytes, udStart + 4).toInt()
                    }
                }

                val currentPath = if (nodeName.isEmpty()) {
                    parentPath
                } else {
                    parentPath.trimEnd('/') + "/" + nodeName.trimStart('/')
                }

                if (currentPath.isNotEmpty()) {
                    entries.add(KeyEntry(currentPath, bdtOffset, bdtSize))
                }

                if (firstChild >= 0) {
                    walk(firstChild, currentPath)
                }
                idxOff = nextSibling
            }
        }

        walk(0, "")
        return entries
    }

    private fun parseLegacyBks(bksPath: String): List<KeyEntry> {
        val reader = try { BinaryFileReader(bksPath) } catch (_: Exception) { return emptyList() }
        try {
            val bksData = reader.readAll()
            val len = bksData.size
            val entries = mutableListOf<KeyEntry>()
            var pos = 0
            while (pos + 4 <= len) {
                val keySize = ByteUtils.readInt32LE(bksData, pos)
                pos += 4
                if (keySize <= 0 || keySize > 1024 || pos + keySize + 8 > len) break
                val key = SwordEncoding.decode(bksData.copyOfRange(pos, pos + keySize), config.encoding).trimEnd('\u0000')
                pos += keySize
                val dataOffset = ByteUtils.readUInt32LE(bksData, pos)
                val dataSize = ByteUtils.readUInt32LE(bksData, pos + 4).toInt()
                pos += 8
                if (key.isNotEmpty()) entries.add(KeyEntry(key, dataOffset, dataSize))
                if (pos + 12 <= len) pos += 12
            }
            return entries
        } finally {
            reader.close()
        }
    }

    private fun readData(offset: Long, size: Int): String {
        val bdtPath = resolvedBdtPath ?: return ""
        if (size <= 0) return ""
        val bdtReader = try { BinaryFileReader(bdtPath) } catch (_: Exception) { return "" }
        try {
            val data = bdtReader.readBytes(offset, size)
            val decrypted = CipherUtils.applyCipher(data, config)
            return SwordEncoding.decode(decrypted, config.encoding).trimEnd('\u0000')
        } finally {
            bdtReader.close()
        }
    }
}
