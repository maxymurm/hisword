package com.adventdigital.hisword.ui.screens.study

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.adventdigital.hisword.data.sword.io.FileSystem

data class EpubChapter(
    val title: String,
    val content: String,
)

data class EpubBook(
    val title: String,
    val author: String,
    val chapters: List<EpubChapter>,
)

/**
 * Lightweight KMP ePub / XHTML text parser for Christian literature & study books (PS.9).
 */
object EpubParser {
    fun stripXhtml(xhtml: String): String {
        return xhtml
            .replace(Regex("<(script|style)[^>]*>.*?</\\1>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), "")
            .replace(Regex("</(p|div|h[1-6]|li|br)>", RegexOption.IGNORE_CASE), "\n\n")
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    fun loadFromDirectory(dirPath: String): EpubBook? {
        if (!FileSystem.exists(dirPath)) return null
        val files = FileSystem.listDir(dirPath)
            .filter { it.endsWith(".xhtml", true) || it.endsWith(".html", true) || it.endsWith(".htm", true) }
            .sorted()
        if (files.isEmpty()) return null
        val chapters = files.mapIndexed { idx, file ->
            val raw = runCatching { FileSystem.readText("$dirPath/$file") }.getOrDefault("")
            val titleMatch = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)).find(raw)
            val title = titleMatch?.groupValues?.get(1)?.trim()?.ifBlank { null } ?: "Chapter ${idx + 1}"
            EpubChapter(title = title, content = stripXhtml(raw))
        }
        return EpubBook(title = dirPath.substringAfterLast('/'), author = "Local ePub", chapters = chapters)
    }

    val bundledClassics: List<EpubBook> = listOf(
        EpubBook(
            title = "Steps to Christ (Study Excerpt)",
            author = "Ellen G. White",
            chapters = listOf(
                EpubChapter("Chapter 1 — God's Love for Man", "Nature and revelation alike testify of God's love. Our Father in heaven is the source of life, of wisdom, and of joy. Look at the wonderful and beautiful things of nature. Think of their marvelous adaptation to the needs and happiness, not only of man, but of all living creatures."),
                EpubChapter("Chapter 11 — The Privilege of Prayer", "Through nature and revelation, through His providence, and by the influence of His Spirit, God speaks to us. But these are not enough; we need also to pour out our hearts to Him. Prayer is the opening of the heart to God as to a friend."),
            ),
        ),
        EpubBook(
            title = "The Imitation of Christ (Excerpt)",
            author = "Thomas à Kempis",
            chapters = listOf(
                EpubChapter("Book I, Ch. 1 — Of Following Christ", "\"He that followeth Me walketh not in darkness,\" saith the Lord. These are the words of Christ, by which we are admonished how we ought to imitate His life and manners, if we will truly be enlightened and be delivered from all blindness of heart."),
                EpubChapter("Book I, Ch. 5 — Of Reading the Holy Scriptures", "Truth, not eloquence, is to be sought for in Holy Scripture. Each part of the Scripture is to be read with the same Spirit wherewith it was written. We should rather search after our spiritual profit in the Scriptures than subtlety of speech."),
            ),
        ),
    )
}

/**
 * Offline ePub & Christian Literature Reader Screen (PS.9).
 */
class EpubReaderScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        var selectedBook by remember { mutableStateOf<EpubBook?>(null) }
        var chapterIdx by remember { mutableStateOf(0) }
        var fontSize by remember { mutableStateOf(16) }
        var customPath by remember { mutableStateOf("") }
        var loadError by remember { mutableStateOf<String?>(null) }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(selectedBook?.title ?: "ePub & Literature Reader") },
                    navigationIcon = {
                        TextButton(onClick = {
                            if (selectedBook != null) selectedBook = null else navigator.pop()
                        }) { Text("\u2190") }
                    },
                    actions = {
                        if (selectedBook != null) {
                            TextButton(onClick = { fontSize = (fontSize - 2).coerceAtLeast(12) }) { Text("A-") }
                            TextButton(onClick = { fontSize = (fontSize + 2).coerceAtMost(28) }) { Text("A+") }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                )
            },
        ) { padding ->
            val book = selectedBook
            if (book == null) {
                LazyColumn(
                    modifier = Modifier.padding(padding).fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Text("Load Extracted ePub Folder", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = customPath,
                                onValueChange = { customPath = it; loadError = null },
                                placeholder = { Text("/path/to/extracted-epub/OEBPS") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            FilledTonalButton(onClick = {
                                val loaded = EpubParser.loadFromDirectory(customPath.trim())
                                if (loaded != null) {
                                    selectedBook = loaded
                                    chapterIdx = 0
                                } else {
                                    loadError = "No .xhtml/.html chapters found at path."
                                }
                            }) { Text("Open") }
                        }
                        if (loadError != null) {
                            Text(loadError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    item {
                        HorizontalDivider()
                        Spacer(Modifier.height(6.dp))
                        Text("Bundled Christian Classics", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }

                    itemsIndexed(EpubParser.bundledClassics) { _, item ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable {
                                selectedBook = item
                                chapterIdx = 0
                            },
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text("${item.author} · ${item.chapters.size} chapters", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            } else {
                val chapter = book.chapters.getOrNull(chapterIdx)
                Column(modifier = Modifier.padding(padding).fillMaxSize()) {
                    if (chapter != null) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(chapter.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text(chapter.content, fontSize = fontSize.sp, lineHeight = (fontSize * 1.6f).sp)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        TextButton(enabled = chapterIdx > 0, onClick = { chapterIdx-- }) { Text("\u25C0 Prev Chapter") }
                        Text("${chapterIdx + 1} / ${book.chapters.size}", style = MaterialTheme.typography.labelLarge)
                        TextButton(enabled = chapterIdx < book.chapters.lastIndex, onClick = { chapterIdx++ }) { Text("Next Chapter \u25B6") }
                    }
                }
            }
        }
    }
}
