package com.adventdigital.hisword.data.sword.io

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.writeToFile

actual object FileSystem {
    actual fun exists(path: String): Boolean =
        NSFileManager.defaultManager.fileExistsAtPath(path)

    actual fun listDir(path: String): List<String> =
        NSFileManager.defaultManager.contentsOfDirectoryAtPath(path, error = null)
            ?.map { it as String }
            ?: emptyList()

    @Suppress("CAST_NEVER_SUCCEEDS")
    actual fun readText(path: String): String =
        NSString.stringWithContentsOfFile(path, NSUTF8StringEncoding, null) as? String ?: ""

    @OptIn(ExperimentalForeignApi::class)
    actual fun mkdirs(path: String): Boolean =
        NSFileManager.defaultManager.createDirectoryAtPath(path, withIntermediateDirectories = true, attributes = null, error = null)

    @OptIn(ExperimentalForeignApi::class)
    @Suppress("CAST_NEVER_SUCCEEDS")
    actual fun writeText(path: String, content: String) {
        val ns = content as NSString
        ns.writeToFile(path, atomically = true, encoding = NSUTF8StringEncoding, error = null)
    }

    @OptIn(ExperimentalForeignApi::class)
    actual fun writeBytes(path: String, bytes: ByteArray) {
        val data = if (bytes.isEmpty()) {
            NSData()
        } else {
            bytes.usePinned { pinned ->
                NSData.create(bytes = pinned.addressOf(0), length = bytes.size.toULong())
            }
        }
        data.writeToFile(path, atomically = true)
    }

    @OptIn(ExperimentalForeignApi::class)
    actual fun delete(path: String): Boolean =
        NSFileManager.defaultManager.removeItemAtPath(path, error = null)
}
