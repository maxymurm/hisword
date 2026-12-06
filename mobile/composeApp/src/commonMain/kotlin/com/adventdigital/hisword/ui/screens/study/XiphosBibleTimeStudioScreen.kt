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
import com.adventdigital.hisword.data.sword.SwordManager
import com.adventdigital.hisword.data.sword.passage.PassageParser
import com.adventdigital.hisword.data.xiphos.*
import org.koin.compose.koinInject

/**
 * Unified Xiphos (`XI.1`–`XI.11`) & BibleTime (`BT.1`–`BT.10`) Study Studio Screen:
 * 0. Prayer Lists & TreeKey Journals (6 Xiphos templates + Add Sibling/Child/Delete)
 * 1. Verse List & Passage Exporter (multi-ref parser + Plain/Markdown/HTML/LaTeX)
 * 2. Personal Commentary (writable SWORD `ModDrv=RawFiles` verse editor)
 * 3. Display Templates & Bookshelf Grouping (6 BibleTime palettes + 6 Bookshelf grouping modes)
 * 4. CrossWire XML Bookmarks & Tab Sessions (`<SwordBookmarks>` & `<Xiphos_Tabs>`)
 * 5. Bible Study HowTo & Tips of the Day
 */
class XiphosBibleTimeStudioScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val swordManager: SwordManager = koinInject()
        var tab by remember { mutableStateOf(0) }

        // Tab 0: Prayer Lists & TreeKey
        var selectedTemplate by remember { mutableStateOf(PrayerJournalTemplate.OUTLINED_TOPIC) }
        var nodes by remember { mutableStateOf(PrayerJournalTemplates.generate(PrayerJournalTemplate.OUTLINED_TOPIC)) }
        var activeNodeId by remember { mutableStateOf(nodes.first().id) }

        // Tab 1: Verse List & LaTeX Exporter
        var refInput by remember { mutableStateOf("John 3:16; Rom 8:28-30; Ps 23:1-ff") }
        var parsedRanges by remember { mutableStateOf(PassageParser.parse("John 3:16; Rom 8:28-30; Ps 23:1-ff")) }
        var exportFormat by remember { mutableStateOf(PassageExportFormat.LATEX) }
        var exportedText by remember { mutableStateOf("") }

        // Tab 2: Personal Commentary (RawFiles)
        var personalRef by remember { mutableStateOf("John.3.16") }
        var personalContent by remember { mutableStateOf("") }
        var personalMsg by remember { mutableStateOf("") }

        // Tab 3: Display Templates & Bookshelf Grouping
        var selectedTemplateId by remember { mutableStateOf("Simple") }
        var selectedGrouping by remember { mutableStateOf(BookshelfGroupingMode.CATEGORY_LANGUAGE) }

        // Tab 4: XML Bookmarks & Tab Sessions
        var xmlPreview by remember {
            mutableStateOf(
                SwordBookmarkXmlCodec.exportXml(
                    SwordBookmarksDocument(
                        folders = listOf(
                            XmlBookmarkFolder("Favorites", listOf(XmlBookmarkItem("John.3.16", "KJV", "God's love"))),
                        ),
                    ),
                ),
            )
        }
        var tipIdx by remember { mutableStateOf(0) }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Xiphos & BibleTime Studio") },
                    navigationIcon = { TextButton(onClick = { navigator.pop() }) { Text("Back") } },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                )
            },
        ) { padding ->
            Column(modifier = Modifier.padding(padding).fillMaxSize()) {
                ScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp) {
                    listOf("Prayer Lists", "Verse List & Export", "Personal Com", "Templates", "XML & Sessions", "Study HowTo").forEachIndexed { i, title ->
                        Tab(selected = tab == i, onClick = { tab = i }, text = { Text(title) })
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (tab) {
                        0 -> {
                            item {
                                Text("6 Xiphos Prayer & Journal Templates", fontWeight = FontWeight.Bold)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    PrayerJournalTemplate.entries.forEach { tpl ->
                                        FilterChip(
                                            selected = selectedTemplate == tpl,
                                            onClick = {
                                                selectedTemplate = tpl
                                                nodes = PrayerJournalTemplates.generate(tpl)
                                                activeNodeId = nodes.first().id
                                            },
                                            label = { Text(tpl.label) },
                                        )
                                    }
                                }
                            }
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = {
                                        val cur = nodes.firstOrNull { it.id == activeNodeId }
                                        val next = PrayerTreeNode("n_${nodes.size + 1}", cur?.parentId, "New Sibling")
                                        nodes = nodes + next
                                        activeNodeId = next.id
                                    }) { Text("+ Sibling") }
                                    OutlinedButton(onClick = {
                                        val next = PrayerTreeNode("c_${nodes.size + 1}", activeNodeId, "New Child")
                                        nodes = nodes + next
                                        activeNodeId = next.id
                                    }) { Text("+ Child") }
                                }
                            }
                            items(nodes.take(40), key = { it.id }) { n ->
                                Card(
                                    modifier = Modifier.fillMaxWidth().clickable { activeNodeId = n.id },
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (n.id == activeNodeId) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    ),
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text("${if (n.parentId != null) "  ↳ " else "📁 "}${n.title}", fontWeight = FontWeight.SemiBold)
                                        if (n.content.isNotBlank()) Text(n.content, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }

                        1 -> {
                            item {
                                OutlinedTextField(
                                    value = refInput,
                                    onValueChange = { refInput = it },
                                    label = { Text("Multi-Reference Verse List") },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    PassageExportFormat.entries.forEach { fmt ->
                                        FilterChip(selected = exportFormat == fmt, onClick = { exportFormat = fmt }, label = { Text(fmt.name) })
                                    }
                                }
                                Button(onClick = {
                                    parsedRanges = PassageParser.parse(refInput)
                                    exportedText = PassageTextExporter.export(
                                        header = refInput,
                                        verses = parsedRanges.mapIndexed { idx, r -> (idx + 1) to r.osis },
                                        format = exportFormat,
                                    )
                                }) { Text("Parse & Export") }
                            }
                            if (exportedText.isNotBlank()) {
                                item {
                                    Card(modifier = Modifier.fillMaxWidth()) {
                                        Text(exportedText, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }

                        2 -> {
                            item {
                                Text("Writable SWORD RawFiles Personal Commentary (BT.7)", fontWeight = FontWeight.Bold)
                                OutlinedTextField(
                                    value = personalRef,
                                    onValueChange = { personalRef = it },
                                    label = { Text("OSIS Reference (e.g. John.3.16)") },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = personalContent,
                                    onValueChange = { personalContent = it },
                                    label = { Text("Commentary Entry (HTML / Plain)") },
                                    minLines = 4,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Spacer(Modifier.height(8.dp))
                                Button(onClick = {
                                    val parts = personalRef.split('.')
                                    val ok = if (parts.size >= 3) {
                                        swordManager.writePersonalCommentary(
                                            "Personal",
                                            parts[0],
                                            parts[1].toIntOrNull() ?: 1,
                                            parts[2].toIntOrNull() ?: 1,
                                            personalContent,
                                        )
                                    } else {
                                        false
                                    }
                                    personalMsg = if (ok) "Saved to Personal RawFiles module." else "Install/create a RawFiles Personal module to persist on disk."
                                }) { Text("Save Verse Commentary") }
                                if (personalMsg.isNotBlank()) Text(personalMsg, style = MaterialTheme.typography.bodySmall)
                            }
                        }

                        3 -> {
                            item {
                                Text("BibleTime 6 Display Templates (BT.3)", fontWeight = FontWeight.Bold)
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    BibleTimeCatalog.displayTemplates.forEach { tpl ->
                                        FilterChip(
                                            selected = selectedTemplateId == tpl.id,
                                            onClick = { selectedTemplateId = tpl.id },
                                            label = { Text(tpl.label) },
                                        )
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                Text("BibleTime 6 Bookshelf Grouping Modes (BT.1)", fontWeight = FontWeight.Bold)
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    BookshelfGroupingMode.entries.forEach { mode ->
                                        FilterChip(
                                            selected = selectedGrouping == mode,
                                            onClick = { selectedGrouping = mode },
                                            label = { Text(mode.label) },
                                        )
                                    }
                                }
                            }
                        }

                        4 -> {
                            item {
                                Text("CrossWire <SwordBookmarks> XML & <Xiphos_Tabs> Sessions", fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = {
                                        val parsed = SwordBookmarkXmlCodec.importXml(xmlPreview)
                                        xmlPreview = SwordBookmarkXmlCodec.exportXml(SwordBookmarkXmlCodec.sortRecursively(parsed))
                                    }) { Text("Sort XML Folders") }
                                    OutlinedButton(onClick = {
                                        xmlPreview = XiphosTabSessionCodec.exportXml(listOf(XiphosTabSession("KJV", key = "John 3:16")))
                                    }) { Text("Sample <Xiphos_Tabs>") }
                                }
                                Spacer(Modifier.height(8.dp))
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Text(xmlPreview, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }

                        else -> {
                            item {
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("Tip of the Day (${tipIdx + 1}/${BibleTimeCatalog.startupTips.size})", fontWeight = FontWeight.Bold)
                                        Text(BibleTimeCatalog.startupTips[tipIdx], style = MaterialTheme.typography.bodySmall)
                                        TextButton(onClick = { tipIdx = (tipIdx + 1) % BibleTimeCatalog.startupTips.size }) { Text("Next Tip →") }
                                    }
                                }
                            }
                            items(BibleTimeCatalog.studyHowToChapters) { (title, refs, body) ->
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(title, fontWeight = FontWeight.Bold)
                                        Text(body, style = MaterialTheme.typography.bodySmall)
                                        Text("Key Passages: ${refs.joinToString(" · ")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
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
