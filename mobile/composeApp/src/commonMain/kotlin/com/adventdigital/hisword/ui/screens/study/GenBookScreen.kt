package com.adventdigital.hisword.ui.screens.study

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.adventdigital.hisword.data.sword.SwordManager
import com.adventdigital.hisword.data.sword.SwordModuleConfig
import com.adventdigital.hisword.ui.layout.ReadableContentContainer
import com.adventdigital.hisword.ui.layout.ReadableWidth
import org.koin.compose.koinInject

/**
 * Offline SWORD General Books (GenBook) reader with hierarchical Table of Contents
 * navigation for classics, confessions, catechisms, and study books.
 */
class GenBookScreen(
    private val initialModuleKey: String? = null,
) : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val swordManager: SwordManager = koinInject()

        var modules by remember { mutableStateOf<List<SwordModuleConfig>>(emptyList()) }
        var selectedModule by remember { mutableStateOf<SwordModuleConfig?>(null) }
        var allKeys by remember { mutableStateOf<List<String>>(emptyList()) }
        var filterQuery by remember { mutableStateOf("") }
        var selectedKey by remember { mutableStateOf<String?>(null) }
        var entryText by remember { mutableStateOf<String?>(null) }
        var isLoading by remember { mutableStateOf(true) }

        LaunchedEffect(Unit) {
            withContext(Dispatchers.Default) {
                swordManager.loadModules()
                val genBooks = swordManager.getGenBookModules().values.toList()
                val chosen = initialModuleKey?.let { initKey ->
                    genBooks.firstOrNull { it.moduleName.equals(initKey, ignoreCase = true) }
                } ?: genBooks.firstOrNull()
                modules = genBooks
                selectedModule = chosen
                isLoading = false
            }
        }

        LaunchedEffect(selectedModule) {
            val mod = selectedModule ?: return@LaunchedEffect
            isLoading = true
            selectedKey = null
            entryText = null
            withContext(Dispatchers.Default) {
                allKeys = swordManager.getGenBookKeys(mod.moduleName)
            }
            isLoading = false
        }

        LaunchedEffect(selectedModule, selectedKey) {
            val mod = selectedModule ?: return@LaunchedEffect
            val key = selectedKey ?: return@LaunchedEffect
            entryText = withContext(Dispatchers.Default) {
                swordManager.readGenBookEntry(mod.moduleName, key).ifBlank {
                    "No content available for this section."
                }
            }
        }

        val filteredKeys = remember(allKeys, filterQuery) {
            val q = filterQuery.trim()
            if (q.isEmpty()) allKeys else allKeys.filter { it.contains(q, ignoreCase = true) }
        }

        val currentIndex = remember(allKeys, selectedKey) {
            selectedKey?.let { allKeys.indexOf(it) } ?: -1
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                selectedModule?.description?.ifBlank { selectedModule?.moduleName }
                                    ?: "General Books",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (selectedKey != null) {
                                Text(
                                    selectedKey!!.trimStart('/').replace("/", " › "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = {
                            if (selectedKey != null) {
                                selectedKey = null
                                entryText = null
                            } else {
                                navigator.pop()
                            }
                        }) {
                            Text("\u2190", style = MaterialTheme.typography.titleLarge)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                )
            },
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                if (modules.isEmpty() && !isLoading) {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "No General Book modules installed",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Install SWORD GenBook modules (classics, confessions, catechisms) to read them offline here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    return@Scaffold
                }

                // Book switcher chips
                if (modules.size > 1 && selectedKey == null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        modules.forEach { mod ->
                            FilterChip(
                                selected = selectedModule?.moduleName == mod.moduleName,
                                onClick = { selectedModule = mod },
                                label = { Text(mod.moduleName) },
                            )
                        }
                    }
                }

                if (selectedKey != null) {
                    // Article reader view with structured paragraph rhythm & 720dp readable measure (§3a)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                    ReadableContentContainer(maxWidth = ReadableWidth.Text) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val heading = selectedKey!!.split('/').lastOrNull { it.isNotBlank() } ?: selectedKey!!
                        Text(
                            text = heading.replace('_', ' '),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        val rawBody = entryText
                        if (rawBody == null) {
                            Text(
                                text = "Loading...",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            val paragraphs = remember(rawBody) {
                                rawBody.split(Regex("\\n{2,}"))
                                    .map { it.trim() }
                                    .filter { it.isNotEmpty() }
                            }
                            SelectionContainer {
                                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    paragraphs.forEach { para ->
                                        val isShortHeading = !para.contains('\n') &&
                                            para.length <= 72 &&
                                            !para.endsWith('.') &&
                                            !para.endsWith(',') &&
                                            !para.endsWith(';') &&
                                            (para.startsWith("Chapter ", ignoreCase = true) ||
                                                para.startsWith("Paragraph ", ignoreCase = true) ||
                                                para.startsWith("CHAP.", ignoreCase = true) ||
                                                para.startsWith("PART ", ignoreCase = true) ||
                                                para == para.uppercase())
                                        Text(
                                            text = para,
                                            style = if (isShortHeading) {
                                                MaterialTheme.typography.titleMedium.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    lineHeight = 24.sp,
                                                )
                                            } else {
                                                MaterialTheme.typography.bodyLarge.copy(
                                                    lineHeight = 27.sp,
                                                )
                                            },
                                            color = if (isShortHeading) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onBackground
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    }
                    }

                    // Prev / Next section bar
                    HorizontalDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        TextButton(
                            onClick = {
                                if (currentIndex > 0) selectedKey = allKeys[currentIndex - 1]
                            },
                            enabled = currentIndex > 0,
                        ) {
                            Text("\u2190 Previous")
                        }
                        TextButton(
                            onClick = { selectedKey = null; entryText = null },
                        ) {
                            Text("Contents")
                        }
                        TextButton(
                            onClick = {
                                if (currentIndex in 0 until allKeys.lastIndex) {
                                    selectedKey = allKeys[currentIndex + 1]
                                }
                            },
                            enabled = currentIndex in 0 until allKeys.lastIndex,
                        ) {
                            Text("Next \u2192")
                        }
                    }
                } else {
                    // Table of Contents browser
                    OutlinedTextField(
                        value = filterQuery,
                        onValueChange = { filterQuery = it },
                        placeholder = { Text("Filter table of contents...") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )

                    if (isLoading) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    } else if (filteredKeys.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "No sections found.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            items(filteredKeys, key = { it }) { keyPath ->
                                val segments = keyPath.split('/').filter { it.isNotBlank() }
                                val depth = (segments.size - 1).coerceAtLeast(0)
                                val label = segments.lastOrNull() ?: keyPath

                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = (depth * 16).dp)
                                        .clickable { selectedKey = keyPath },
                                    shape = MaterialTheme.shapes.small,
                                    tonalElevation = if (depth == 0) 1.dp else 0.dp,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = if (depth == 0) "\uD83D\uDCD6" else "\u2022",
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = label,
                                            style = if (depth == 0) {
                                                MaterialTheme.typography.titleSmall
                                            } else {
                                                MaterialTheme.typography.bodyMedium
                                            },
                                            fontWeight = if (depth == 0) FontWeight.SemiBold else FontWeight.Normal,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
