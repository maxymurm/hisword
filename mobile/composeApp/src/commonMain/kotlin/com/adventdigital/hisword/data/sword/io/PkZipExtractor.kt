package com.adventdigital.hisword.data.sword.io

/**
 * Pure-Kotlin PKZIP archive reader using [ZlibDecompressor.decompressRawDeflate].
 * Reads the Central Directory so entries with Data Descriptors (flag bit 3) are
 * handled accurately across Android and iOS without external native libraries.
 */
object PkZipExtractor {

    private const val SIG_EOCD = 0x06054b50
    private const val SIG_CENTRAL_DIR = 0x02014b50
    private const val SIG_LOCAL_HEADER = 0x04034b50
    private const val METHOD_STORED = 0
    private const val METHOD_DEFLATED = 8

    data class ZipEntryData(
        val name: String,
        val isDirectory: Boolean,
        val bytes: ByteArray,
    )

    fun extract(zipBytes: ByteArray): List<ZipEntryData> {
        if (zipBytes.size < 22) return emptyList()

        val eocdOffset = findEocdOffset(zipBytes)
        if (eocdOffset < 0) return emptyList()

        val totalEntries = readU16LE(zipBytes, eocdOffset + 10)
        val centralDirOffset = readU32LE(zipBytes, eocdOffset + 16).toInt()
        if (centralDirOffset < 0 || centralDirOffset >= zipBytes.size) return emptyList()

        val results = mutableListOf<ZipEntryData>()
        var cursor = centralDirOffset

        for (i in 0 until totalEntries) {
            if (cursor + 46 > zipBytes.size) break
            if (readU32LE(zipBytes, cursor).toInt() != SIG_CENTRAL_DIR) break

            val method = readU16LE(zipBytes, cursor + 10)
            val compressedSize = readU32LE(zipBytes, cursor + 20).toInt()
            val uncompressedSize = readU32LE(zipBytes, cursor + 24).toInt()
            val nameLen = readU16LE(zipBytes, cursor + 28)
            val extraLen = readU16LE(zipBytes, cursor + 30)
            val commentLen = readU16LE(zipBytes, cursor + 32)
            val localHeaderOffset = readU32LE(zipBytes, cursor + 42).toInt()

            val nameStart = cursor + 46
            if (nameStart + nameLen > zipBytes.size) break
            val rawName = zipBytes.decodeToString(nameStart, nameStart + nameLen)
            cursor = nameStart + nameLen + extraLen + commentLen

            // Zip-Slip path traversal protection
            val cleanName = rawName.replace('\\', '/').trimStart('/')
            if (cleanName.isBlank() || cleanName.contains("..")) continue

            if (cleanName.endsWith("/")) {
                results.add(ZipEntryData(cleanName, isDirectory = true, bytes = ByteArray(0)))
                continue
            }

            if (localHeaderOffset < 0 || localHeaderOffset + 30 > zipBytes.size) continue
            if (readU32LE(zipBytes, localHeaderOffset).toInt() != SIG_LOCAL_HEADER) continue

            val localNameLen = readU16LE(zipBytes, localHeaderOffset + 26)
            val localExtraLen = readU16LE(zipBytes, localHeaderOffset + 28)
            val dataOffset = localHeaderOffset + 30 + localNameLen + localExtraLen
            if (dataOffset < 0 || dataOffset + compressedSize > zipBytes.size) continue

            val payload = zipBytes.copyOfRange(dataOffset, dataOffset + compressedSize)
            val content = when (method) {
                METHOD_STORED -> payload
                METHOD_DEFLATED -> ZlibDecompressor.decompressRawDeflate(payload, uncompressedSize)
                else -> continue
            }

            results.add(ZipEntryData(cleanName, isDirectory = false, bytes = content))
        }

        return results
    }

    private fun findEocdOffset(data: ByteArray): Int {
        val minOffset = (data.size - 22 - 65535).coerceAtLeast(0)
        for (pos in (data.size - 22) downTo minOffset) {
            if (readU32LE(data, pos).toInt() == SIG_EOCD) {
                return pos
            }
        }
        return -1
    }

    private fun readU16LE(data: ByteArray, offset: Int): Int {
        return (data[offset].toInt() and 0xFF) or
            ((data[offset + 1].toInt() and 0xFF) shl 8)
    }

    private fun readU32LE(data: ByteArray, offset: Int): Long {
        return (data[offset].toLong() and 0xFFL) or
            ((data[offset + 1].toLong() and 0xFFL) shl 8) or
            ((data[offset + 2].toLong() and 0xFFL) shl 16) or
            ((data[offset + 3].toLong() and 0xFFL) shl 24)
    }
}
