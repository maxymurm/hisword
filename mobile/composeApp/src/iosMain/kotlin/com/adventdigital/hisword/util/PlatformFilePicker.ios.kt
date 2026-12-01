package com.adventdigital.hisword.util

import androidx.compose.runtime.Composable
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.writeToFile

@Composable
actual fun rememberFilePickerLauncher(
    mimeTypes: Array<String>,
    onFilePicked: (fileName: String, bytes: ByteArray) -> Unit,
): () -> Unit {
    // On iOS, files shared via Files app / AirDrop are routed through iOSApp.swift onOpenURL
    return {}
}

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun rememberFileSaverLauncher(
    mimeType: String,
    onResult: (saved: Boolean, message: String) -> Unit,
): (suggestedFileName: String, bytes: ByteArray) -> Unit {
    return { fileName, bytes ->
        val dirs = NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true)
        val docDir = dirs.firstOrNull() as? String
        if (docDir == null) {
            onResult(false, "Documents directory unavailable.")
        } else {
            val targetPath = "$docDir/$fileName"
            val ok = bytes.usePinned { pinned ->
                val data = NSData.create(bytes = pinned.addressOf(0), length = bytes.size.toULong())
                data.writeToFile(targetPath, atomically = true)
            }
            onResult(ok, if (ok) "Saved to Files/HisWord/$fileName" else "Failed to save $fileName")
        }
    }
}
