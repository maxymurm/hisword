package com.adventdigital.hisword

import com.adventdigital.hisword.data.sword.io.PkZipExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class PkZipDeflateAndroidTest {

    @Test
    fun pkZipExtractorDecompressesStandardDeflatedSwordZip() {
        val baos = ByteArrayOutputStream()
        val sampleConf = "[KJV]\nDataPath=./modules/texts/ztext/kjv/\nModDrv=zText\n"
        val sampleData = "In the beginning God created the heaven and the earth. ".repeat(20)

        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry("mods.d/"))
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("mods.d/kjv.conf"))
            zos.write(sampleConf.toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("modules/texts/ztext/kjv/ot.bzv"))
            zos.write(sampleData.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }

        val extracted = PkZipExtractor.extract(baos.toByteArray())
        assertEquals(3, extracted.size)
        assertTrue(extracted.any { it.name == "mods.d/" && it.isDirectory })
        assertEquals(
            sampleConf,
            extracted.first { it.name == "mods.d/kjv.conf" }.bytes.decodeToString(),
        )
        assertEquals(
            sampleData,
            extracted.first { it.name == "modules/texts/ztext/kjv/ot.bzv" }.bytes.decodeToString(),
        )
    }
}
