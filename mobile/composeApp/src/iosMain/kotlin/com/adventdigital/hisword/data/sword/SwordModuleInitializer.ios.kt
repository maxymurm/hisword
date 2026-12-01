package com.adventdigital.hisword.data.sword

import com.adventdigital.hisword.data.sword.io.PkZipExtractor
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSBundle
import platform.Foundation.NSData
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathDirectory
import platform.Foundation.NSSearchPathDomainMask
import platform.Foundation.NSString
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.stringByAppendingPathComponent
import platform.Foundation.stringByDeletingLastPathComponent
import platform.Foundation.writeToFile
import platform.posix.memcpy

actual class SwordModuleInitializer {

    private val swordDir: String by lazy {
        val paths = NSSearchPathForDirectoriesInDomains(
            NSDocumentDirectory,
            NSUserDomainMask,
            true
        )
        val docDir = paths.firstOrNull() as? String ?: ""
        (docDir as NSString).stringByAppendingPathComponent("sword")
    }

    actual fun getModulesBasePath(): String = swordDir

    actual fun isInitialized(): Boolean {
        val modsD = (swordDir as NSString).stringByAppendingPathComponent("mods.d")
        val fm = NSFileManager.defaultManager
        if (!fm.fileExistsAtPath(modsD)) return false
        @OptIn(ExperimentalForeignApi::class)
        val contents = fm.contentsOfDirectoryAtPath(modsD, error = null)
        return contents != null && contents.isNotEmpty()
    }

    @OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
    actual suspend fun initializeModules(): Boolean {
        if (isInitialized()) return true

        val fm = NSFileManager.defaultManager
        fm.createDirectoryAtPath(swordDir, withIntermediateDirectories = true, attributes = null, error = null)

        val bundledZips = NSBundle.mainBundle.pathsForResourcesOfType("zip", inDirectory = "sword")
        for (item in bundledZips) {
            val zipPath = item as? String ?: continue
            val data = NSData.dataWithContentsOfFile(zipPath) ?: continue
            val bytes = data.toByteArray()
            if (bytes.isNotEmpty()) {
                installFromZip(bytes)
            }
        }

        return isInitialized()
    }

    @OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
    actual suspend fun installFromZip(zipBytes: ByteArray): Boolean {
        return try {
            val fm = NSFileManager.defaultManager
            fm.createDirectoryAtPath(swordDir, withIntermediateDirectories = true, attributes = null, error = null)

            val entries = PkZipExtractor.extract(zipBytes)
            if (entries.isEmpty()) return false

            for (entry in entries) {
                val targetPath = (swordDir as NSString).stringByAppendingPathComponent(entry.name)
                if (entry.isDirectory) {
                    fm.createDirectoryAtPath(targetPath, withIntermediateDirectories = true, attributes = null, error = null)
                } else {
                    val parentDir = (targetPath as NSString).stringByDeletingLastPathComponent
                    fm.createDirectoryAtPath(parentDir, withIntermediateDirectories = true, attributes = null, error = null)
                    val nsData = entry.bytes.toNSData()
                    nsData.writeToFile(targetPath, atomically = true)
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    @OptIn(ExperimentalForeignApi::class)
    actual suspend fun uninstallModule(moduleKey: String, relativeDataPath: String?): Boolean {
        val fm = NSFileManager.defaultManager
        val lower = moduleKey.lowercase()
        val confPath = ((swordDir as NSString).stringByAppendingPathComponent("mods.d") as NSString)
            .stringByAppendingPathComponent("$lower.conf")
        var removed = false
        if (fm.fileExistsAtPath(confPath)) {
            removed = fm.removeItemAtPath(confPath, error = null) || removed
        }
        if (!relativeDataPath.isNullOrBlank() && !relativeDataPath.contains("..")) {
            val clean = relativeDataPath.trimStart('.', '/')
            if (clean.isNotBlank()) {
                val dataPath = (swordDir as NSString).stringByAppendingPathComponent(clean)
                if (fm.fileExistsAtPath(dataPath)) {
                    removed = fm.removeItemAtPath(dataPath, error = null) || removed
                }
            }
        }
        return removed
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun NSData.toByteArray(): ByteArray {
    val size = length.toInt()
    if (size <= 0) return ByteArray(0)
    val bytes = ByteArray(size)
    bytes.usePinned { pinned ->
        memcpy(pinned.addressOf(0), this.bytes, length)
    }
    return bytes
}

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private fun ByteArray.toNSData(): NSData {
    if (isEmpty()) return NSData()
    return usePinned { pinned ->
        NSData.create(bytes = pinned.addressOf(0), length = size.toULong())
    }
}

private fun NSSearchPathForDirectoriesInDomains(
    directory: NSSearchPathDirectory,
    domainMask: NSSearchPathDomainMask,
    expandTilde: Boolean,
): List<*> {
    return platform.Foundation.NSSearchPathForDirectoriesInDomains(directory, domainMask, expandTilde)
}
