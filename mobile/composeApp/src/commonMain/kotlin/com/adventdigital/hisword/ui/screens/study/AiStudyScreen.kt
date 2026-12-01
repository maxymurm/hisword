package com.adventdigital.hisword.ui.screens.study

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import com.adventdigital.hisword.data.andbible.AiProviderConfig
import com.adventdigital.hisword.data.andbible.AiProviderType
import com.adventdigital.hisword.data.andbible.AiStudyService
import com.adventdigital.hisword.data.andbible.AndBibleStore
import com.adventdigital.hisword.util.PlatformShareManager
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * Optional BYO-Key AI Study Assistant Screen (AN.15):
 * - 100% opt-in; user configures their own Gemini, OpenAI, Anthropic, or Local Ollama endpoint
 * - Built-in & custom prompt templates
 * - Offline AI response cache linked to passages
 */
class AiStudyScreen(
    private val initialReference: String = "John 3:16",
    private val initialPassageText: String = "For God so loved the world, that he gave his only begotten Son...",
    private val moduleKey: String = "KJV",
) : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val settings: Settings = koinInject()
        val aiService: AiStudyService = koinInject()
        val shareManager: PlatformShareManager = koinInject()
        val scope = rememberCoroutineScope()

        val prompts by AndBibleStore.aiPrompts.collectAsState()
        val cache by AndBibleStore.aiCache.collectAsState()

        var config by remember { mutableStateOf(aiService.loadConfig()) }
        var showConfigDialog by remember { mutableStateOf(false) }
        var reference by remember { mutableStateOf(initialReference) }
        var passageText by remember { mutableStateOf(initialPassageText) }
        var selectedPrompt by remember { mutableStateOf(prompts.first()) }
        var isRunning by remember { mutableStateOf(false) }
        var statusMsg by remember { mutableStateOf<String?>(null) }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("AI Study Assistant (BYO Key)") },
                    navigationIcon = {
                        TextButton(onClick = { navigator.pop() }) { Text("\u2190 Back") }
                    },
                    actions = {
                        TextButton(onClick = { showConfigDialog = true }) { Text("API Key") }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                )
            },
        ) { padding ->
            LazyColumn(
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Provider: ${config.provider.label} (${config.model.ifBlank { config.provider.defaultModel }})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            OutlinedTextField(
                                value = reference,
                                onValueChange = { reference = it },
                                label = { Text("Passage Reference") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = passageText,
                                onValueChange = { passageText = it },
                                label = { Text("Passage Text") },
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text("Prompt Template", style = MaterialTheme.typography.labelMedium)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(prompts, key = { it.id }) { p ->
                                    FilterChip(
                                        selected = selectedPrompt.id == p.id,
                                        onClick = { selectedPrompt = p },
                                        label = { Text(p.name) },
                                    )
                                }
                            }
                            Button(
                                enabled = !isRunning && reference.isNotBlank(),
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    scope.launch {
                                        isRunning = true
                                        statusMsg = "Querying ${config.provider.label}..."
                                        val res = aiService.runStudyPrompt(selectedPrompt, reference, moduleKey, passageText)
                                        isRunning = false
                                        statusMsg = res.fold(
                                            onSuccess = { "Saved study response to offline cache." },
                                            onFailure = { it.message ?: "Request failed" },
                                        )
                                    }
                                },
                            ) {
                                Text(if (isRunning) "Analyzing Passage..." else "Run Study Prompt")
                            }
                            statusMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary) }
                        }
                    }
                }

                item {
                    Text(
                        "Offline Cached Study Responses (${cache.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }

                items(cache, key = { it.id }) { entry ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${entry.passageRef} — ${entry.promptName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("${entry.provider} · ${entry.model}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(onClick = {
                                    shareManager.shareText("${entry.passageRef} (${entry.promptName})\n\n${entry.responseText}", entry.passageRef)
                                }) { Text("Share") }
                            }
                            Text(entry.responseText, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        if (showConfigDialog) {
            var provider by remember { mutableStateOf(config.provider) }
            var apiKey by remember { mutableStateOf(config.apiKey) }
            var model by remember { mutableStateOf(config.model) }
            var customUrl by remember { mutableStateOf(config.customBaseUrl) }

            AlertDialog(
                onDismissRequest = { showConfigDialog = false },
                title = { Text("Configure BYO AI Provider") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(AiProviderType.entries) { p ->
                                FilterChip(
                                    selected = provider == p,
                                    onClick = {
                                        provider = p
                                        model = p.defaultModel
                                    },
                                    label = { Text(p.label) },
                                )
                            }
                        }
                        OutlinedTextField(
                            value = apiKey,
                            onValueChange = { apiKey = it },
                            label = { Text("Your API Key (stored locally)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = model,
                            onValueChange = { model = it },
                            label = { Text("Model ID") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (provider == AiProviderType.CUSTOM_OPENAI) {
                            OutlinedTextField(
                                value = customUrl,
                                onValueChange = { customUrl = it },
                                label = { Text("Base URL (OpenAI-compatible)") },
                                placeholder = { Text("http://10.0.2.2:11434/v1") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        val updated = AiProviderConfig(provider, apiKey.trim(), model.trim(), customUrl.trim())
                        aiService.saveConfig(updated)
                        config = updated
                        showConfigDialog = false
                    }) { Text("Save") }
                },
                dismissButton = { TextButton(onClick = { showConfigDialog = false }) { Text("Cancel") } },
            )
        }
    }
}
