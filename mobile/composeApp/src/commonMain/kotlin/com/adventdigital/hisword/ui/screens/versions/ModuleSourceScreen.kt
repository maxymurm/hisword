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
    val isBeta: Boolean = false,
) {
    fun buildZipUrl(moduleKey: String): String {
        val scheme = protocol.lowercase()
        val cleanHost = host.trim().trimEnd('/')
        val cleanDir = "/" + directory.trim().trim('/') + "/"
        return "$scheme://$cleanHost$cleanDir$moduleKey.zip"
    }
}

object SwordRepoSourceRegistry {
    const val SETTINGS_KEY = "sword_custom_repo_sources"
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * All 10 AndBible / CrossWire built-in SWORD HTTPS repositories in priority order (AN.2).
     */
    val builtInSources = listOf(
        SwordRepoSource("andbible", "AndBible Repository", "HTTPS", "andbible.github.io", "/data/andbible/packages", true),
        SwordRepoSource("crosswire", "CrossWire Bible Society", "HTTPS", "www.crosswire.org", "/ftpmirror/pub/sword/packages/rawzip", true),
        SwordRepoSource("ebible", "eBible.org", "HTTPS", "ebible.org", "/sword/zip", true),
        SwordRepoSource("lockman", "Lockman (CrossWire)", "HTTPS", "www.crosswire.org", "/ftpmirror/pub/sword/lockmanpackages/rawzip", true),
        SwordRepoSource("wycliffe", "Wycliffe (CrossWire)", "HTTPS", "www.crosswire.org", "/ftpmirror/pub/sword/wycliffepackages/rawzip", true),
        SwordRepoSource("andbible_extra", "AndBible Extra", "HTTPS", "andbible.github.io", "/andbible-extra/packages", true),
        SwordRepoSource("ibt", "IBT (Institute for Bible Translation)", "HTTPS", "ibtrussia.org", "/ftpmirror/pub/modsword/packages/rawzip", true),
        SwordRepoSource("stepbible", "STEP Bible (Tyndale)", "HTTPS", "public.modules.stepbible.org", "/sword/packages", true),
        SwordRepoSource("crosswire_beta", "CrossWire Beta", "HTTPS", "www.crosswire.org", "/ftpmirror/pub/sword/betapackages/rawzip", true, isBeta = true),
        SwordRepoSource("andbible_beta", "AndBible Beta", "HTTPS", "andbible.github.io", "/data/andbible/beta/packages", true, isBeta = true),
    )

    fun loadAll(settings: Settings): List<SwordRepoSource> {
        val raw = settings.getStringOrNull(SETTINGS_KEY) ?: return builtInSources
        val custom = runCatching { json.decodeFromString<List<SwordRepoSource>>(raw) }.getOrDefault(emptyList())
        return builtInSources + custom
    }

    fun addOrUpdateCustom(settings: Settings, source: SwordRepoSource): List<SwordRepoSource> {
        val existing = loadAll(settings).filter { !it.isBuiltIn && it.id != source.id }
        val updated = existing + source
        settings.putString(SETTINGS_KEY, json.encodeToString(updated))
        return builtInSources + updated
    }

    fun addCustom(settings: Settings, source: SwordRepoSource): List<SwordRepoSource> =
        addOrUpdateCustom(settings, source)

    fun removeCustom(settings: Settings, id: String): List<SwordRepoSource> {
        val updated = loadAll(settings).filter { !it.isBuiltIn && it.id != id }
        settings.putString(SETTINGS_KEY, json.encodeToString(updated))
        return builtInSources + updated
    }

    fun isValidHost(host: String): Boolean {
        val trimmed = host.trim()
        return trimmed.isNotBlank() && trimmed.contains('.') && !trimmed.contains(' ') && !trimmed.contains("://")
    }
}

/**
 * Custom SWORD Repository Source Manager Screen (PS.11 + AN.2).
 */
class ModuleSourceScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val settings: Settings = koinInject()
        var sources by remember { mutableStateOf(SwordRepoSourceRegistry.loadAll(settings)) }
        var editingSource by remember { mutableStateOf<SwordRepoSource?>(null) }
        var showAddDialog by remember { mutableStateOf(false) }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("SWORD Repository Sources (${sources.size})") },
                    navigationIcon = {
                        TextButton(onClick = { navigator.pop() }) { Text("\u2190") }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                )
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(onClick = {
                    editingSource = null
                    showAddDialog = true
                }) {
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
                                Text(
                                    when {
                                        src.isBeta -> "Built-in beta repository"
                                        src.isBuiltIn -> "Built-in repository"
                                        else -> "Custom user repository"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            if (!src.isBuiltIn) {
                                Row {
                                    TextButton(onClick = {
                                        editingSource = src
                                        showAddDialog = true
                                    }) { Text("Edit") }
                                    TextButton(onClick = { sources = SwordRepoSourceRegistry.removeCustom(settings, src.id) }) {
                                        Text("Remove", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showAddDialog) {
            val existing = editingSource
            var caption by remember(existing) { mutableStateOf(existing?.caption ?: "") }
            var protocol by remember(existing) { mutableStateOf(existing?.protocol ?: "HTTPS") }
            var host by remember(existing) { mutableStateOf(existing?.host ?: "") }
            var dir by remember(existing) { mutableStateOf(existing?.directory ?: "/sword/zip") }
            val hostValid = SwordRepoSourceRegistry.isValidHost(host)

            AlertDialog(
                onDismissRequest = { showAddDialog = false },
                title = { Text(if (existing == null) "Add Custom SWORD Source" else "Edit SWORD Source") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = caption, onValueChange = { caption = it }, label = { Text("Name") }, singleLine = true)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("HTTPS", "HTTP", "FTP").forEach { proto ->
                                FilterChip(selected = protocol == proto, onClick = { protocol = proto }, label = { Text(proto) })
                            }
                        }
                        OutlinedTextField(
                            value = host,
                            onValueChange = { host = it.removePrefix("https://").removePrefix("http://") },
                            label = { Text("Server Host (e.g. ebible.org)") },
                            isError = host.isNotBlank() && !hostValid,
                            singleLine = true,
                        )
                        OutlinedTextField(value = dir, onValueChange = { dir = it }, label = { Text("Packages Directory Path") }, singleLine = true)
                    }
                },
                confirmButton = {
                    Button(
                        enabled = caption.isNotBlank() && hostValid,
                        onClick = {
                            val newSource = SwordRepoSource(
                                id = existing?.id ?: "custom_${caption.hashCode()}_${host.hashCode()}",
                                caption = caption.trim(),
                                protocol = protocol,
                                host = host.trim(),
                                directory = dir.trim().ifBlank { "/" },
                                isBuiltIn = false,
                            )
                            sources = SwordRepoSourceRegistry.addOrUpdateCustom(settings, newSource)
                            showAddDialog = false
                        },
                    ) { Text(if (existing == null) "Add" else "Save") }
                },
                dismissButton = {
                    TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
                },
            )
        }
    }
}
