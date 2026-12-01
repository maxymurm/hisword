package com.adventdigital.hisword.ui.screens.study

import androidx.compose.foundation.clickable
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
import com.adventdigital.hisword.data.andbible.AndBibleStore
import com.adventdigital.hisword.data.andbible.GenericBookmark
import com.adventdigital.hisword.data.andbible.UserDocumentItem
import com.adventdigital.hisword.data.andbible.UserDocumentPage
import com.adventdigital.hisword.ui.screens.bible.BibleReaderScreen
import com.adventdigital.hisword.util.PassageReferenceParser
import com.adventdigital.hisword.util.PlatformShareManager
import kotlinx.datetime.Clock
import org.koin.compose.koinInject

/**
 * MyDocuments Screen (AN.15):
 * Create and browse custom multi-page user books/guides in Markdown, HTML, or OSIS
 * with clickable 66-book inline scripture chips, Generic Bookmarking, and Export/Share.
 */
class MyDocumentsScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val settings: Settings = koinInject()
        val shareManager: PlatformShareManager = koinInject()
        val docs by AndBibleStore.userDocuments.collectAsState()

        var selectedDocId by remember { mutableStateOf<String?>(null) }
        var showNewDocDialog by remember { mutableStateOf(false) }
        var showNewPageDialog by remember { mutableStateOf(false) }
        var statusMsg by remember { mutableStateOf<String?>(null) }

        val activeDoc = docs.find { it.id == selectedDocId }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(activeDoc?.title ?: "My Documents (${docs.size})") },
                    navigationIcon = {
                        TextButton(onClick = {
                            if (activeDoc != null) selectedDocId = null else navigator.pop()
                        }) { Text("\u2190 Back") }
                    },
                    actions = {
                        if (activeDoc != null) {
                            TextButton(onClick = {
                                val text = buildString {
                                    appendLine("# ${activeDoc.title}")
                                    activeDoc.pages.forEach { p ->
                                        appendLine("\n## ${p.title}\n${p.content}")
                                    }
                                }
                                shareManager.shareText(text, activeDoc.title)
                            }) { Text("Share") }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                )
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(onClick = {
                    if (activeDoc == null) showNewDocDialog = true else showNewPageDialog = true
                }) {
                    Text(if (activeDoc == null) "+ New Document" else "+ Add Page")
                }
            },
        ) { padding ->
            Column(modifier = Modifier.padding(padding).fillMaxSize()) {
                statusMsg?.let { msg ->
                    Text(
                        msg,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                if (activeDoc == null) {
                    if (docs.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize().padding(24.dp)) {
                            Text(
                                "Create your own multi-page Bible study books, sermon notes, or topical guides in Markdown, HTML, or OSIS.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(docs, key = { it.id }) { doc ->
                                Card(modifier = Modifier.fillMaxWidth().clickable { selectedDocId = doc.id }) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(doc.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Text(
                                                "${doc.format.uppercase()} · ${doc.pages.size} page(s)",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        TextButton(onClick = { AndBibleStore.deleteUserDocument(settings, doc.id) }) {
                                            Text("Delete", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(activeDoc.pages, key = { it.id }) { page ->
                            val refs = remember(page.content) { PassageReferenceParser.extractInlineReferences(page.content) }
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(page.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        TextButton(
                                            onClick = {
                                                AndBibleStore.addGenericBookmark(
                                                    settings,
                                                    GenericBookmark(
                                                        id = "",
                                                        moduleKey = "MyDoc:${activeDoc.title}",
                                                        entryKey = page.title,
                                                        caption = page.content.take(120),
                                                    ),
                                                )
                                                statusMsg = "Bookmarked '${page.title}' in Generic Bookmarks."
                                            },
                                            contentPadding = PaddingValues(horizontal = 6.dp),
                                        ) { Text("\uD83D\uDD16 Bookmark") }
                                    }
                                    Text(page.content.ifBlank { "(Empty page)" }, style = MaterialTheme.typography.bodyMedium)
                                    if (refs.isNotEmpty()) {
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            refs.forEach { detected ->
                                                SuggestionChip(
                                                    onClick = { navigator.push(BibleReaderScreen(initialAri = detected.ref.startAri)) },
                                                    label = { Text("\uD83D\uDCD6 ${detected.ref.displayText}") },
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

        if (showNewDocDialog) {
            var title by remember { mutableStateOf("") }
            var format by remember { mutableStateOf("markdown") }
            AlertDialog(
                onDismissRequest = { showNewDocDialog = false },
                title = { Text("New Custom Document") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("markdown", "html", "osis").forEach { fmt ->
                                FilterChip(selected = format == fmt, onClick = { format = fmt }, label = { Text(fmt.uppercase()) })
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = title.isNotBlank(),
                        onClick = {
                            val created = AndBibleStore.saveUserDocument(
                                settings,
                                UserDocumentItem(
                                    id = "",
                                    title = title.trim(),
                                    format = format,
                                    pages = listOf(UserDocumentPage("p1", "Introduction", "")),
                                ),
                            )
                            selectedDocId = created.id
                            showNewDocDialog = false
                        },
                    ) { Text("Create") }
                },
                dismissButton = { TextButton(onClick = { showNewDocDialog = false }) { Text("Cancel") } },
            )
        }

        if (showNewPageDialog && activeDoc != null) {
            var pageTitle by remember { mutableStateOf("") }
            var pageContent by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { showNewPageDialog = false },
                title = { Text("Add Page to ${activeDoc.title}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = pageTitle, onValueChange = { pageTitle = it }, label = { Text("Page Title") }, singleLine = true)
                        OutlinedTextField(value = pageContent, onValueChange = { pageContent = it }, label = { Text("Content (e.g. John 3:16...)") }, minLines = 4)
                    }
                },
                confirmButton = {
                    Button(
                        enabled = pageTitle.isNotBlank(),
                        onClick = {
                            val nextPage = UserDocumentPage("p_${Clock.System.now().toEpochMilliseconds()}", pageTitle.trim(), pageContent)
                            AndBibleStore.saveUserDocument(settings, activeDoc.copy(pages = activeDoc.pages + nextPage))
                            showNewPageDialog = false
                        },
                    ) { Text("Save Page") }
                },
                dismissButton = { TextButton(onClick = { showNewPageDialog = false }) { Text("Cancel") } },
            )
        }
    }
}
