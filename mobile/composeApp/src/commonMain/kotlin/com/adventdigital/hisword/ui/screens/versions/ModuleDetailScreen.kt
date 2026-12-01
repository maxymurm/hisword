package com.adventdigital.hisword.ui.screens.versions

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.russhwolf.settings.Settings
import com.adventdigital.hisword.data.sword.SwordManager
import com.adventdigital.hisword.data.sword.SwordModuleConfig
import com.adventdigital.hisword.util.PlatformShareManager
import org.koin.compose.koinInject

/**
 * Full SWORD Module Detail Inspector (PS.11):
 * - RTF-decoded About text, Copyright, License, Version, Language, Driver, Versification
 * - Complete 17-feature SWORD capability checklist
 * - Live 3-verse CipherKey decryption preview (Gen 1:1, Ps 23:1, John 3:16)
 */
class ModuleDetailScreen(
    private val moduleKey: String,
) : Screen {

    @OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val swordManager: SwordManager = koinInject()
        val settings: Settings = koinInject()
        val shareManager: PlatformShareManager = koinInject()

        val config = remember(moduleKey) { swordManager.getModules()[moduleKey.lowercase()] }
        var cipherInput by remember { mutableStateOf(settings.getString("cipher_key_${moduleKey.lowercase()}", "")) }
        var previewVerses by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }

        fun refreshPreview() {
            if (config == null) return
            val probes = listOf(
                Triple("Gen", 1, 1) to "Genesis 1:1",
                Triple("Ps", 23, 1) to "Psalm 23:1",
                Triple("John", 3, 16) to "John 3:16",
            )
            previewVerses = probes.map { (ref, label) ->
                val text = swordManager.readVerse(moduleKey, ref.first, ref.second, ref.third, stripMarkup = true)
                    .ifBlank { "(empty / locked)" }
                label to text
            }
        }

        LaunchedEffect(moduleKey) { refreshPreview() }

        val rtfDecodedAbout = remember(config?.about) {
            decodeRtfAbout(config?.about.orEmpty())
        }

        val featureChecklist = remember(config) {
            if (config == null) emptyList()
            else {
                val raw = config.rawEntries.values.joinToString(" ").lowercase()
                listOf(
                    "Strong's Numbers" to (raw.contains("osisstrongs") || raw.contains("strongs")),
                    "Red Letter Words" to (raw.contains("osisredletter") || raw.contains("redletter")),
                    "Footnotes" to raw.contains("footnotes"),
                    "Section Headings" to raw.contains("headings"),
                    "Morphology" to raw.contains("morph"),
                    "Cross-References" to (raw.contains("scripref") || raw.contains("crossref")),
                    "Glosses / Ruby" to raw.contains("gloss"),
                    "Hebrew Vowels" to raw.contains("hebrewvowels"),
                    "Hebrew Cantillation" to raw.contains("hebrewcantillation"),
                    "Greek Accents" to raw.contains("greekaccents"),
                    "OSIS Markup" to (config.sourceType.name.equals("OSIS", true)),
                    "ThML Markup" to (config.sourceType.name.equals("THML", true)),
                    "GBF Markup" to (config.sourceType.name.equals("GBF", true)),
                    "UTF-8 Encoding" to (config.encoding.equals("UTF-8", true)),
                    "Right-to-Left (RTL)" to ((config.rawEntries["direction"] ?: "").equals("RtoL", true)),
                    "Compressed Driver" to (config.modDrv == SwordModuleConfig.ModDrv.Z_TEXT || config.modDrv == SwordModuleConfig.ModDrv.Z_COM || config.modDrv == SwordModuleConfig.ModDrv.Z_LD),
                    "Cipher Encrypted" to swordManager.moduleRequiresCipherKey(moduleKey),
                )
            }
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(config?.moduleName ?: moduleKey) },
                    navigationIcon = {
                        TextButton(onClick = { navigator.pop() }) { Text("\u2190") }
                    },
                    actions = {
                        if (config != null) {
                            TextButton(onClick = {
                                val summary = buildString {
                                    appendLine("${config.description.ifBlank { config.moduleName }} (${config.moduleName})")
                                    appendLine("Language: ${config.language} · Driver: ${config.modDrv}")
                                    appendLine("Version: ${config.rawEntries["version"] ?: "1.0"} · Versification: ${config.rawEntries["versification"] ?: "KJV"}")
                                    config.rawEntries["distributionlicense"]?.let { appendLine("License: $it") }
                                    config.rawEntries["copyright"]?.let { appendLine("Copyright: $it") }
                                    if (rtfDecodedAbout.isNotBlank()) {
                                        appendLine()
                                        append(rtfDecodedAbout.take(500))
                                    }
                                }
                                shareManager.shareText(summary, "SWORD Module: ${config.moduleName}")
                            }) { Text("Share") }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                )
            },
        ) { padding ->
            if (config == null) {
                Box(Modifier.padding(padding).fillMaxSize()) {
                    Text("Module '$moduleKey' not found.", modifier = Modifier.padding(16.dp))
                }
            } else {
                LazyColumn(
                    modifier = Modifier.padding(padding).fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(config.description.ifBlank { config.moduleName }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Key: ${config.moduleName} · Language: ${config.language} · Driver: ${config.modDrv}", style = MaterialTheme.typography.bodySmall)
                                Text("Version: ${config.rawEntries["version"] ?: "1.0"} · Versification: ${config.rawEntries["versification"] ?: "KJV"}", style = MaterialTheme.typography.bodySmall)
                                config.rawEntries["copyright"]?.let {
                                    Text("Copyright: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                config.rawEntries["distributionlicense"]?.let {
                                    Text("License: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }

                    if (rtfDecodedAbout.isNotBlank()) {
                        item {
                            Text("About", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Text(rtfDecodedAbout, style = MaterialTheme.typography.bodyMedium)
                        }
                    }

                    item {
                        Text("SWORD Features (17 Capabilities)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            featureChecklist.forEach { (label, supported) ->
                                FilterChip(
                                    selected = supported,
                                    onClick = {},
                                    label = { Text("${if (supported) "✓" else "·"} $label") },
                                )
                            }
                        }
                    }

                    // Live 3-verse CipherKey preview section
                    item {
                        HorizontalDivider()
                        Spacer(Modifier.height(8.dp))
                        Text("CipherKey & Live 3-Verse Preview", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = cipherInput,
                                onValueChange = { cipherInput = it },
                                label = { Text("CipherKey (if encrypted)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            Button(onClick = {
                                settings.putString("cipher_key_${moduleKey.lowercase()}", cipherInput.trim())
                                swordManager.setCipherKey(moduleKey, cipherInput.trim())
                                refreshPreview()
                            }) { Text("Test") }
                        }
                        Spacer(Modifier.height(8.dp))
                        previewVerses.forEach { (ref, text) ->
                            Card(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(ref, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    Text(text, style = MaterialTheme.typography.bodySmall, maxLines = 3)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        fun decodeRtfAbout(raw: String): String {
            return raw
                .replace("\\par", "\n")
                .replace("\\pard", "\n")
                .replace("\\qc", "")
                .replace("\\b ", "")
                .replace("\\b0", "")
                .replace("\\i ", "")
                .replace("\\i0", "")
                .replace(Regex("\\\\u(-?\\d+)\\?")) { m ->
                    val code = m.groupValues[1].toIntOrNull() ?: 32
                    (if (code < 0) code + 65536 else code).toChar().toString()
                }
                .replace(Regex("\\\\[a-zA-Z]+\\d*\\s?"), "")
                .replace(Regex("\n{3,}"), "\n\n")
                .trim()
        }
    }
}
