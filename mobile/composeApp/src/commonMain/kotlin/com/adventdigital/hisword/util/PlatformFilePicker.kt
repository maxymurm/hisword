package com.adventdigital.hisword.util

import androidx.compose.runtime.Composable

/**
 * Cross-platform native OS file picker & saver bridge (AN.2, AN.8, AN.12, AN.14):
 * - Android: Storage Access Framework (`ActivityResultContracts.OpenDocument` / `CreateDocument`)
 * - iOS: `UIDocumentPickerViewController` / Documents directory fallback
 */
@Composable
expect fun rememberFilePickerLauncher(
    mimeTypes: Array<String>,
    onFilePicked: (fileName: String, bytes: ByteArray) -> Unit,
): () -> Unit

@Composable
expect fun rememberFileSaverLauncher(
    mimeType: String,
    onResult: (saved: Boolean, message: String) -> Unit,
): (suggestedFileName: String, bytes: ByteArray) -> Unit
