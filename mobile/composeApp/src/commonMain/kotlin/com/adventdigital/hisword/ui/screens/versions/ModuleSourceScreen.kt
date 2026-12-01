package com.adventdigital.hisword.ui.screens.versions

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.russhwolf.settings.Settings
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.koin.compose.koinInject

@Serializable
data class SwordRepoSource(
    val id: String,
    val caption: String,
    val protocol: String, // HTTPS, HTTP, FTP
    val host: String,
    val directory: String,
    val isBuiltIn: Boolean = false,
)

object SwordRepoSourceRegistry {
    const val SETTINGS_KEY = "sword_custom_repo_sources"
    private val json = Json { ignoreUnknownKeys = true }

    val builtInSources = listOf(
        SwordRepoSource("crosswire", "CrossWire Main", "HTTPS", "www.crosswire.org", "/ftpmirror/pub/sword/packages/rawzip", true),
        SwordRepoSource("crosswire_beta", "CrossWire Beta", "HTTPS", "www.crosswire.org", "/ftpmirror/pub/sword/betapackages/rawzip", true),
        SwordRepoSource("ebible", "eBible.org", "HTTPS", "ebible.org", "/sword/zip", true),
        SwordRepoSource("xiphos", "Xiphos Repository", "HTTPS", "ftp.xiphos.org", "/sword/zip", true),
        SwordRepoSource("ibt", "IBT (Institute for Bible Translation)", "HTTP", "ibt.org.ru", "/pub/sword/packages/rawzip", true),
    )

    fun loadAll(settings: Settings): List<SwordRepoSource> {
        val raw = settings.getStringOrNull(SETTINGS_KEY) ?: return builtInSources
        val custom = runCatching { json.decodeFromString<List<SwordRepoSource>>(raw) }.getOrDefault(emptyList())
        return builtInSources + custom
    }

    fun addCustom(settings: Settings, source: SwordRepoSource): List<SwordRepoSource> {
        val existing = loadAll(settings).filter { !it.isBuiltIn }
        val updated = existing + source
        settings.putString(SETTINGS_KEY, json.encodeToString(updated))
        return builtInSources + updated
    }

    fun removeCustom(settings: Settings, id: String): List<SwordRepoSource> {
        val updated = loadAll(settings).filter { !it.isBuiltIn && it.id != id }
        settings.putString(SETTINGS_KEY, json.encodeToString(updated))
        return builtInSources + updated
    }
}

/**
 * Custom SWORD Repository Source Manager Screen (PS.11).
 */
class ModuleSourceScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val settings: Settings = koinInject()
        var sources by remember { mutableStateOf(SwordRepoSourceRegistry.loadAll(settings)) }
        var showAddDialog by remember { mutableStateOf(false) }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("SWORD Repository Sources") },
                    navigationIcon = {
                        TextButton(onClick = { navigator.pop() }) { Text("\u2190") }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                )
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(onClick = { showAddDialog = true }) {
                    Text("+ Add Source")
                }
            },
        ) { padding ->
            LazyColumn(
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(sources, key = { it.id }) { src ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(src.caption, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "${src.protocol.lowercase()}://${src.host}${src.directory}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (src.isBuiltIn) {
                                    Text("Built-in repository", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            if (!src.isBuiltIn) {
                                TextButton(onClick = { sources = SwordRepoSourceRegistry.removeCustom(settings, src.id) }) {
                                    Text("Remove", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showAddDialog) {
            var caption by remember { mutableStateOf("") }
            var protocol by remember { mutableStateOf("HTTPS") }
            var host by remember { mutableStateOf("") }
            var dir by remember { mutableStateOf("/sword/zip") }

            AlertDialog(
                onDismissRequest = { showAddDialog = false },
                title = { Text("Add Custom SWORD Source") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = caption, onValueChange = { caption = it }, label = { Text("Name") }, singleLine = true)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("HTTPS", "HTTP", "FTP").forEach { proto ->
                                FilterChip(selected = protocol == proto, onClick = { protocol = proto }, label = { Text(proto) })
                            }
                        }
                        OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("Server Host") }, singleLine = true)
                        OutlinedTextField(value = dir, onValueChange = { dir = it }, label = { Text("Directory Path") }, singleLine = true)
                    }
                },
                confirmButton = {
                    Button(
                        enabled = caption.isNotBlank() && host.isNotBlank(),
                        onClick = {
                            val newSource = SwordRepoSource(
                                id = "custom_${caption.hashCode()}_${host.hashCode()}",
                                caption = caption.trim(),
                                protocol = protocol,
                                host = host.trim(),
                                directory = dir.trim().ifBlank { "/" },
                                isBuiltIn = false,
                            )
                            sources = SwordRepoSourceRegistry.addCustom(settings, newSource)
                            showAddDialog = false
                        },
                    ) { Text("Add") }
                },
                dismissButton = {
                    TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
                },
            )
        }
    }
}
