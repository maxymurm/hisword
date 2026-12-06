package com.adventdigital.hisword.data.sword.io

import java.io.File

actual object FileSystem {
    actual fun exists(path: String): Boolean = File(path).exists()

    actual fun listDir(path: String): List<String> =
        File(path).list()?.toList() ?: emptyList()

    actual fun readText(path: String): String = File(path).readText(Charsets.UTF_8)

    actual fun mkdirs(path: String): Boolean = File(path).mkdirs()

    actual fun writeText(path: String, content: String) {
        val f = File(path)
        f.parentFile?.mkdirs()
        f.writeText(content, Charsets.UTF_8)
    }

    actual fun writeBytes(path: String, bytes: ByteArray) {
        val f = File(path)
        f.parentFile?.mkdirs()
        f.writeBytes(bytes)
    }

    actual fun delete(path: String): Boolean = File(path).delete()
}
