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
import org.koin.compose.koinInject

/**
 * Local SWORD `.zip` Sideload & Direct URL Importer Screen (PS.11).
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
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Import from Local Storage Path", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Sideload any standard CrossWire SWORD .zip archive (containing mods.d/*.conf and modules/...).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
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
                                    val ok = withContext(Dispatchers.Default) {
                                        val path = localZipPath.trim()
                                        if (!FileSystem.exists(path)) return@withContext false
                                        val reader = BinaryFileReader(path)
                                        try {
                                            val bytes = reader.readAll()
                                            initializer.installFromZip(bytes).also {
                                                if (it) swordManager.loadModules()
                                            }
                                        } finally {
                                            reader.close()
                                        }
                                    }
                                    isImporting = false
                                    status = if (ok) "Module imported and loaded successfully!" else "Failed to read or extract ZIP at path."
                                }
                            },
                        ) {
                            Text(if (isImporting) "Importing..." else "Import Local ZIP")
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
                                    val ok = withContext(Dispatchers.Default) {
                                        runCatching {
                                            val bytes: ByteArray = httpClient.get(zipUrl.trim()).body()
                                            initializer.installFromZip(bytes).also {
                                                if (it) swordManager.loadModules()
                                            }
                                        }.getOrDefault(false)
                                    }
                                    isImporting = false
                                    status = if (ok) "Downloaded & installed module successfully!" else "Download or extraction failed."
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
    }
}
