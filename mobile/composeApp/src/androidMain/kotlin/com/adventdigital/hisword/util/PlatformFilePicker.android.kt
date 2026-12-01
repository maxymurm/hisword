package com.adventdigital.hisword.util

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

@Composable
actual fun rememberFilePickerLauncher(
    mimeTypes: Array<String>,
    onFilePicked: (fileName: String, bytes: ByteArray) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val resolver = context.contentResolver
            var displayName = uri.lastPathSegment ?: "imported_file"
            runCatching {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) displayName = cursor.getString(idx) ?: displayName
                    }
                }
            }
            val bytes = runCatching {
                resolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()
            if (bytes != null) {
                onFilePicked(displayName, bytes)
            }
        }
    }
    return { launcher.launch(mimeTypes) }
}

@Composable
actual fun rememberFileSaverLauncher(
    mimeType: String,
    onResult: (saved: Boolean, message: String) -> Unit,
): (suggestedFileName: String, bytes: ByteArray) -> Unit {
    val context = LocalContext.current
    var pendingBytes by remember { mutableStateOf<ByteArray?>(null) }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(mimeType),
    ) { uri ->
        val data = pendingBytes
        pendingBytes = null
        if (uri != null && data != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(data) }
                true
            }.getOrDefault(false)
            onResult(ok, if (ok) "Saved ${data.size} bytes to device storage." else "Failed to write file.")
        } else {
            onResult(false, "Save cancelled.")
        }
    }

    return { fileName, bytes ->
        pendingBytes = bytes
        launcher.launch(fileName)
    }
}
