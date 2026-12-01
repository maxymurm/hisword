package com.adventdigital.hisword.ui.screens.study

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.adventdigital.hisword.data.sword.ParallelCategory
import com.adventdigital.hisword.data.sword.ParallelPassageRegistry
import com.adventdigital.hisword.data.sword.ParallelPassageSet
import com.adventdigital.hisword.data.sword.SwordManager
import com.adventdigital.hisword.ui.screens.bible.BibleReaderScreen
import org.koin.compose.koinInject

/**
 * Offline Parallel Passages & Gospel Harmony viewer backed by installed SWORD Bibles.
 */
class ParallelPassagesScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val swordManager: SwordManager = koinInject()

        var selectedCategory by remember { mutableStateOf(ParallelCategory.ALL) }
        var selectedSet by remember { mutableStateOf<ParallelPassageSet?>(null) }
        var activeModuleKey by remember { mutableStateOf<String?>(null) }
        var loadedTexts by remember { mutableStateOf<Map<String, List<Pair<Int, String>>>>(emptyMap()) }

        LaunchedEffect(Unit) {
            withContext(Dispatchers.Default) {
                swordManager.loadModules()
                activeModuleKey = swordManager.getBibleModules().values.firstOrNull()?.moduleName
            }
        }

        LaunchedEffect(selectedSet, activeModuleKey) {
            val set = selectedSet ?: return@LaunchedEffect
            val modKey = activeModuleKey ?: return@LaunchedEffect
            loadedTexts = withContext(Dispatchers.Default) {
                set.passages.associate { ref ->
                    val chapter = swordManager.readChapter(modKey, ref.osisBook, ref.chapter, stripMarkup = true)
                    val slice = chapter.filter { (v, _) -> v in ref.verseStart..ref.verseEnd }
                    ref.label to slice
                }
            }
        }

        val sets = remember(selectedCategory) { ParallelPassageRegistry.byCategory(selectedCategory) }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(selectedSet?.title ?: "Parallel Passages") },
                    navigationIcon = {
                        IconButton(onClick = {
                            if (selectedSet != null) {
                                selectedSet = null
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
            if (selectedSet != null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    selectedSet!!.passages.forEach { ref ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = ref.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    TextButton(
                                        onClick = {
                                            navigator.push(BibleReaderScreen(initialAri = ref.startAri))
                                        },
                                    ) {
                                        Text("Open \u2192")
                                    }
                                }
                                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                                val verses = loadedTexts[ref.label].orEmpty()
                                if (verses.isEmpty()) {
                                    Text(
                                        text = if (activeModuleKey == null) {
                                            "Install a SWORD Bible module to view passage text offline."
                                        } else {
                                            "Loading verses..."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    verses.forEach { (num, text) ->
                                        Text(
                                            text = "$num  $text",
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.padding(vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ParallelCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat.label) },
                            )
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(sets, key = { it.id }) { set ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedSet = set },
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = set.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = set.passages.joinToString("  •  ") { it.label },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
