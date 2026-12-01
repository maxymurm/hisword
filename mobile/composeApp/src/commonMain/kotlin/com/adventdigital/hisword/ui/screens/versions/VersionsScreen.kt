package com.adventdigital.hisword.ui.screens.versions

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.russhwolf.settings.Settings
import com.russhwolf.settings.set
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.adventdigital.hisword.data.sword.SwordManager
import com.adventdigital.hisword.domain.repository.BibleVersionRepository
import com.adventdigital.hisword.domain.repository.ModuleInfo
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class VersionsScreen(
    private val onModuleSelected: ((ModuleInfo) -> Unit)? = null,
) : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = rememberScreenModel { VersionsScreenModel() }
        val state by screenModel.state.collectAsState()
        var unlockTarget by remember { mutableStateOf<ModuleInfo?>(null) }
        var cipherKeyInput by remember { mutableStateOf("") }

        LaunchedEffect(Unit) { screenModel.loadModules() }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Bible Versions") },
                    navigationIcon = {
                        TextButton(onClick = { navigator.pop() }) {
                            Text("Back")
                        }
                    },
                    actions = {
                        TextButton(onClick = { navigator.push(ModuleSourceScreen()) }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                            Text("Sources")
                        }
                        TextButton(onClick = { navigator.push(ImportModuleScreen()) }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                            Text("Import")
                        }
                        TextButton(onClick = { navigator.push(ModuleCatalogScreen()) }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                            Text("+ Catalog")
                        }
                    },
                )
            },
        ) { padding ->
            when {
                state.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(padding),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
                state.modules.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(padding),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("No modules installed", style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.height(12.dp))
                            FilledTonalButton(onClick = { navigator.push(ModuleCatalogScreen()) }) {
                                Text("Browse CrossWire Catalog")
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(padding),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(state.modules, key = { it.key }) { module ->
                            val isLocked = module.key in state.lockedKeys
                            ModuleCard(
                                module = module,
                                isLocked = isLocked,
                                onUnlockClick = {
                                    navigator.push(ModuleDetailScreen(module.key))
                                },
                                onClick = {
                                    if (isLocked) {
                                        cipherKeyInput = ""
                                        unlockTarget = module
                                    } else {
                                        screenModel.selectModule(module)
                                        onModuleSelected?.let { callback ->
                                            callback(module)
                                            navigator.pop()
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }

        val lockedModule = unlockTarget
        if (lockedModule != null) {
            AlertDialog(
                onDismissRequest = { unlockTarget = null },
                title = { Text("Unlock ${lockedModule.name}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "This SWORD module is encrypted. Enter its CipherKey to unlock offline reading.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        OutlinedTextField(
                            value = cipherKeyInput,
                            onValueChange = { cipherKeyInput = it },
                            label = { Text("CipherKey") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = cipherKeyInput.isNotBlank(),
                        onClick = {
                            screenModel.unlockModule(lockedModule.key, cipherKeyInput.trim())
                            unlockTarget = null
                        },
                    ) {
                        Text("Unlock")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { unlockTarget = null }) {
                        Text("Cancel")
                    }
                },
            )
        }
    }
}

@Composable
private fun ModuleCard(
    module: ModuleInfo,
    isLocked: Boolean = false,
    onUnlockClick: () -> Unit = {},
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = module.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                if (module.description.isNotBlank()) {
                    Text(
                        text = module.description.take(80),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = module.language.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (module.hasOT) {
                        Text("OT", style = MaterialTheme.typography.labelSmall)
                    }
                    if (module.hasNT) {
                        Text("NT", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            if (isLocked) {
                OutlinedButton(onClick = onUnlockClick) {
                    Text("\uD83D\uDD12 Unlock")
                }
            } else {
                EngineBadge(engine = module.engine)
            }
        }
    }
}

@Composable
private fun EngineBadge(engine: String) {
    val (label, color) = when (engine) {
        "sword" -> "SWORD" to MaterialTheme.colorScheme.primary
        else -> engine.uppercase() to MaterialTheme.colorScheme.secondary
    }
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = color.copy(alpha = 0.15f),
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color,
        )
    }
}

data class VersionsUiState(
    val modules: List<ModuleInfo> = emptyList(),
    val lockedKeys: Set<String> = emptySet(),
    val isLoading: Boolean = false,
    val selectedModule: ModuleInfo? = null,
)

class VersionsScreenModel : ScreenModel, KoinComponent {
    private val repo: BibleVersionRepository by inject()
    private val swordManager: SwordManager by inject()
    private val settings: Settings by inject()

    private val _state = MutableStateFlow(VersionsUiState())
    val state: StateFlow<VersionsUiState> = _state.asStateFlow()

    fun loadModules() {
        screenModelScope.launch {
            _state.value = _state.value.copy(isLoading = true)
            repo.refreshModules()
            repo.getInstalledModules().collect { modules ->
                // Restore any saved cipher keys
                modules.forEach { mod ->
                    val savedKey = settings.getStringOrNull("cipher_key_${mod.key.lowercase()}")
                    if (!savedKey.isNullOrBlank() && swordManager.isModuleLocked(mod.key)) {
                        swordManager.setCipherKey(mod.key, savedKey)
                    }
                }
                val locked = modules.filter { swordManager.isModuleLocked(it.key) }.map { it.key }.toSet()
                _state.value = _state.value.copy(modules = modules, lockedKeys = locked, isLoading = false)
            }
        }
    }

    fun unlockModule(moduleKey: String, cipherKey: String) {
        swordManager.setCipherKey(moduleKey, cipherKey)
        settings["cipher_key_${moduleKey.lowercase()}"] = cipherKey
        val updatedLocked = _state.value.lockedKeys - moduleKey
        _state.value = _state.value.copy(lockedKeys = updatedLocked)
    }

    fun selectModule(module: ModuleInfo) {
        _state.value = _state.value.copy(selectedModule = module)
    }
}
