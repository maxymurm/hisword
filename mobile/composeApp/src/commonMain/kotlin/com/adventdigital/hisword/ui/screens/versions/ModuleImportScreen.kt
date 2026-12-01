package com.adventdigital.hisword.ui.screens.versions

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.adventdigital.hisword.data.sword.SwordManager
import com.adventdigital.hisword.data.sword.SwordModuleInitializer
import com.adventdigital.hisword.data.sword.io.BinaryFileReader
import com.adventdigital.hisword.data.sword.io.FileSystem
import com.adventdigital.hisword.util.rememberFilePickerLauncher
import org.koin.compose.koinInject

/**
 * Local SWORD `.zip` / `.abmd.zip` Sideload & Direct URL Importer Screen (PS.11 + AN.2):
 * - Native OS file picker (Android SAF `OpenDocument`) with PKZIP validation & overwrite confirmation
 * - Direct local path & HTTPS URL download fallback
 */
class ImportModuleScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val initializer: SwordModuleInitializer = koinInject()
        val swordManager: SwordManager = koinInject()
        val httpClient: HttpClient = koinInject()
        val scope = rememberCoroutineScope()

        var localZipPath by remember { mutableStateOf("") }
        var zipUrl by remember { mutableStateOf("") }
        var isImporting by remember { mutableStateOf(false) }
        var status by remember { mutableStateOf<String?>(null) }
        var pendingOverwrite by remember { mutableStateOf<Pair<String, ByteArray>?>(null) }

        fun isValidZipBytes(bytes: ByteArray): Boolean =
            bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()

        fun performInstall(fileName: String, bytes: ByteArray) {
            scope.launch {
                isImporting = true
                status = "Extracting $fileName (${bytes.size / 1024} KB)..."
                val ok = withContext(Dispatchers.Default) {
                    initializer.installFromZip(bytes).also {
                        if (it) swordManager.loadModules()
                    }
                }
                isImporting = false
                status = if (ok) "Installed $fileName successfully!" else "Failed to extract valid SWORD module from $fileName."
            }
        }

        val launchFilePicker = rememberFilePickerLauncher(
            mimeTypes = arrayOf("application/zip", "application/octet-stream", "*/*"),
        ) { fileName, bytes ->
            if (!isValidZipBytes(bytes)) {
                status = "$fileName is not a valid PKZIP archive."
                return@rememberFilePickerLauncher
            }
            val baseKey = fileName.substringBeforeLast('.').lowercase()
            if (baseKey in swordManager.getModules().keys) {
                pendingOverwrite = fileName to bytes
            } else {
                performInstall(fileName, bytes)
            }
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Import SWORD Module (.zip)") },
                    navigationIcon = {
                        TextButton(onClick = { navigator.pop() }) { Text("\u2190") }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                )
            },
        ) { padding ->
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Pick Module Archive from Device", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Browse Downloads or Files to sideload any SWORD .zip or HisWord/AndBible .abmd.zip module backup.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Button(
                            enabled = !isImporting,
                            onClick = { launchFilePicker() },
                        ) {
                            Text(if (isImporting) "Importing..." else "Browse Device Files (.zip)")
                        }
                    }
                }

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Import from Local Storage Path", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = localZipPath,
                            onValueChange = { localZipPath = it },
                            label = { Text("Path to .zip file") },
                            placeholder = { Text("/sdcard/Download/ESV2011.zip") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            enabled = !isImporting && localZipPath.isNotBlank(),
                            onClick = {
                                scope.launch {
                                    isImporting = true
                                    status = "Reading local ZIP..."
                                    val bytes = withContext(Dispatchers.Default) {
                                        val path = localZipPath.trim()
                                        if (!FileSystem.exists(path)) return@withContext null
                                        val reader = BinaryFileReader(path)
                                        try { reader.readAll() } finally { reader.close() }
                                    }
                                    isImporting = false
                                    if (bytes == null || !isValidZipBytes(bytes)) {
                                        status = "File not found or invalid PKZIP archive."
                                    } else {
                                        performInstall(localZipPath.substringAfterLast('/'), bytes)
                                    }
                                }
                            },
                        ) {
                            Text(if (isImporting) "Importing..." else "Import Local Path")
                        }
                    }
                }

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Import from Direct ZIP URL", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = zipUrl,
                            onValueChange = { zipUrl = it },
                            label = { Text("HTTPS URL to SWORD .zip") },
                            placeholder = { Text("https://www.crosswire.org/.../KJV.zip") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            enabled = !isImporting && zipUrl.startsWith("http", ignoreCase = true),
                            onClick = {
                                scope.launch {
                                    isImporting = true
                                    status = "Downloading ZIP..."
                                    val bytes = withContext(Dispatchers.IO) {
                                        runCatching { httpClient.get(zipUrl.trim()).body<ByteArray>() }.getOrNull()
                                    }
                                    isImporting = false
                                    if (bytes == null || !isValidZipBytes(bytes)) {
                                        status = "Download failed or URL did not return a valid ZIP."
                                    } else {
                                        performInstall(zipUrl.substringAfterLast('/'), bytes)
                                    }
                                }
                            },
                        ) {
                            Text(if (isImporting) "Downloading..." else "Download & Install ZIP")
                        }
                    }
                }

                if (status != null) {
                    Text(
                        text = status!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        val conflict = pendingOverwrite
        if (conflict != null) {
            AlertDialog(
                onDismissRequest = { pendingOverwrite = null },
                title = { Text("Overwrite Existing Module?") },
                text = { Text("A module matching '${conflict.first}' is already installed. Overwrite it with the imported archive?") },
                confirmButton = {
                    Button(onClick = {
                        pendingOverwrite = null
                        performInstall(conflict.first, conflict.second)
                    }) { Text("Overwrite") }
                },
                dismissButton = {
                    TextButton(onClick = { pendingOverwrite = null }) { Text("Cancel") }
                },
            )
        }
    }
}
