package com.adventdigital.hisword.data.sword.reader

import com.adventdigital.hisword.data.sword.SwordModuleConfig
import com.adventdigital.hisword.data.sword.io.BinaryFileReader
import com.adventdigital.hisword.data.sword.io.FileSystem
import com.adventdigital.hisword.data.sword.io.SwordEncoding
import com.adventdigital.hisword.data.sword.versification.VersificationSystem

/**
 * Reads & writes SWORD `ModDrv=RawFiles` Personal Commentary modules
 * (BibleTime `BT.7` / Xiphos `XI.1` / CrossWire `Personal` module compatible).
 */
class RawFilesReader(
    private val config: SwordModuleConfig,
    private val modulePath: String,
) {
    private val v11n: VersificationSystem = VersificationSystem.get(config.versification)
    private val dataDir: String = "$modulePath/${config.dataPath}".trimEnd('/')

    fun readVerse(bookOsisId: String, chapter: Int, verse: Int): String {
        val testament = v11n.testamentFor(bookOsisId) ?: return ""
        val flatIndex = v11n.flatIndex(bookOsisId, chapter, verse)
        if (flatIndex < 0) return ""
        val fileName = readFilename(testament, flatIndex.toLong()) ?: return ""
        val target = "$dataDir/$fileName"
        if (!FileSystem.exists(target)) return ""
        return runCatching { FileSystem.readText(target) }.getOrDefault("")
    }

    fun readChapter(bookOsisId: String, chapter: Int): List<Pair<Int, String>> {
        val verseCount = v11n.verseCount(bookOsisId, chapter)
        if (verseCount <= 0) return emptyList()
        val out = mutableListOf<Pair<Int, String>>()
        val h = readVerse(bookOsisId, chapter, 0)
        if (h.isNotBlank()) out.add(0 to h)
        for (v in 1..verseCount) {
            val t = readVerse(bookOsisId, chapter, v)
            if (t.isNotBlank()) out.add(v to t)
        }
        return out
    }

    fun writeVerse(bookOsisId: String, chapter: Int, verse: Int, content: String) {
        val testament = v11n.testamentFor(bookOsisId) ?: return
        val flatIndex = v11n.flatIndex(bookOsisId, chapter, verse)
        if (flatIndex < 0) return

        FileSystem.mkdirs(dataDir)
        val existingName = readFilename(testament, flatIndex.toLong())

        if (content.isBlank()) {
            if (existingName != null) {
                FileSystem.delete("$dataDir/$existingName")
                writeIndexRecord(testament, flatIndex, 0, 0)
            }
            return
        }

        if (existingName != null) {
            FileSystem.writeText("$dataDir/$existingName", content)
            return
        }

        val nextNum = allocateNextFileNumber()
        val fileName = nextNum.toString().padStart(7, '0')
        FileSystem.writeText("$dataDir/$fileName", content)

        val datPath = "$dataDir/$testament"
        val existingDat = if (FileSystem.exists(datPath)) readAllBytes(datPath) else ByteArray(0)
        val nameBytes = fileName.encodeToByteArray()
        val newDat = ByteArray(existingDat.size + nameBytes.size)
        existingDat.copyInto(newDat, 0)
        nameBytes.copyInto(newDat, existingDat.size)
        FileSystem.writeBytes(datPath, newDat)

        writeIndexRecord(testament, flatIndex, existingDat.size, nameBytes.size)
    }

    private fun readFilename(testament: String, flatIndex: Long): String? {
        val vssPath = "$dataDir/$testament.vss"
        val datPath = "$dataDir/$testament"
        if (!FileSystem.exists(vssPath) || !FileSystem.exists(datPath)) return null

        val vssReader = try { BinaryFileReader(vssPath) } catch (_: Exception) { return null }
        val offset: Long
        val size: Int
        try {
            val pos = flatIndex * 6L
            if (pos + 6 > vssReader.fileSize()) return null
            val rec = vssReader.readBytes(pos, 6)
            offset = ByteUtils.readUInt32LE(rec, 0)
            size = ByteUtils.readUInt16LE(rec, 4)
        } finally {
            vssReader.close()
        }
        if (size <= 0) return null

        val datReader = try { BinaryFileReader(datPath) } catch (_: Exception) { return null }
        try {
            if (offset + size > datReader.fileSize()) return null
            val bytes = datReader.readBytes(offset, size)
            return SwordEncoding.decode(bytes, "UTF-8").trim('\u0000', '\r', '\n', ' ').substringAfterLast('/').ifEmpty { null }
        } finally {
            datReader.close()
        }
    }

    private fun writeIndexRecord(testament: String, flatIndex: Int, offset: Int, size: Int) {
        val vssPath = "$dataDir/$testament.vss"
        val bytePos = flatIndex * 6
        val existing = if (FileSystem.exists(vssPath)) readAllBytes(vssPath) else ByteArray(0)
        val needed = maxOf(existing.size, bytePos + 6)
        val buf = ByteArray(needed)
        existing.copyInto(buf, 0)
        buf[bytePos] = (offset and 0xFF).toByte()
        buf[bytePos + 1] = ((offset ushr 8) and 0xFF).toByte()
        buf[bytePos + 2] = ((offset ushr 16) and 0xFF).toByte()
        buf[bytePos + 3] = ((offset ushr 24) and 0xFF).toByte()
        buf[bytePos + 4] = (size and 0xFF).toByte()
        buf[bytePos + 5] = ((size ushr 8) and 0xFF).toByte()
        FileSystem.writeBytes(vssPath, buf)
    }

    private fun allocateNextFileNumber(): Int {
        val incPath = "$dataDir/incfile"
        var num = 0
        if (FileSystem.exists(incPath)) {
            val bytes = readAllBytes(incPath)
            if (bytes.size >= 4) {
                num = ByteUtils.readUInt32LE(bytes, 0).toInt()
            }
        }
        num++
        val out = byteArrayOf(
            (num and 0xFF).toByte(),
            ((num ushr 8) and 0xFF).toByte(),
            ((num ushr 16) and 0xFF).toByte(),
            ((num ushr 24) and 0xFF).toByte(),
        )
        FileSystem.writeBytes(incPath, out)
        return num
    }

    private fun readAllBytes(path: String): ByteArray {
        val r = BinaryFileReader(path)
        return try { r.readAll() } finally { r.close() }
    }
}
