package com.adventdigital.hisword.ui.screens.songs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.russhwolf.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.adventdigital.hisword.data.sword.SwordManager
import com.adventdigital.hisword.domain.model.Song
import com.adventdigital.hisword.domain.model.SongBook
import com.adventdigital.hisword.domain.repository.SongRepository
import com.adventdigital.hisword.ui.screens.bible.BibleReaderScreen
import com.adventdigital.hisword.ui.theme.ReaderPreferences
import com.adventdigital.hisword.ui.theme.ReaderPreferencesStore
import com.adventdigital.hisword.util.KeepScreenOn
import com.adventdigital.hisword.util.PassageReferenceParser
import com.adventdigital.hisword.util.PlatformShareManager
import org.koin.compose.koinInject
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class SongsScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = rememberScreenModel { SongsScreenModel() }
        val state by screenModel.state.collectAsState()
        val readerPrefs by ReaderPreferencesStore.prefs.collectAsState()
        val shareManager: PlatformShareManager = koinInject()
        val clipboardManager = LocalClipboardManager.current

        var showKeypadDialog by remember { mutableStateOf(false) }
        var songFontSize by remember { mutableStateOf(readerPrefs.fontSize.toFloat().coerceIn(14f, 30f)) }
        var snackbarMessage by remember { mutableStateOf<String?>(null) }

        KeepScreenOn(enabled = readerPrefs.keepScreenOn)

        val currentSong = state.currentSong
        val currentSwordEntryTitle = state.currentSwordEntryKey
        val currentSwordContent = state.swordContent

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            currentSong?.let { "#${it.number} ${it.title}" }
                                ?: currentSwordEntryTitle
                                ?: state.currentBookTitle
                                ?: "Song Books",
                            maxLines = 1,
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                    navigationIcon = {
                        IconButton(onClick = {
                            if (state.currentSong != null || state.currentSwordEntryKey != null ||
                                state.currentBookId != null || state.currentSwordModuleKey != null
                            ) {
                                screenModel.goBack()
                            } else {
                                navigator.pop()
                            }
                        }) {
                            Text("\u2190", style = MaterialTheme.typography.titleLarge)
                        }
                    },
                    actions = {
                        if (state.currentBookId != null && state.songs.isNotEmpty()) {
                            TextButton(
                                onClick = { showKeypadDialog = true },
                                contentPadding = PaddingValues(horizontal = 6.dp),
                            ) { Text("#") }
                        }
                        if (currentSong != null || currentSwordContent != null) {
                            TextButton(
                                onClick = { songFontSize = (songFontSize - 2f).coerceAtLeast(13f) },
                                contentPadding = PaddingValues(horizontal = 4.dp),
                            ) { Text("A-") }
                            TextButton(
                                onClick = { songFontSize = (songFontSize + 2f).coerceAtMost(32f) },
                                contentPadding = PaddingValues(horizontal = 4.dp),
                            ) { Text("A+") }
                            TextButton(
                                onClick = {
                                    val text = formatSongForShare(currentSong, currentSwordEntryTitle, currentSwordContent)
                                    clipboardManager.setText(AnnotatedString(text))
                                    snackbarMessage = "Copied lyrics to clipboard"
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp),
                            ) { Text("Copy") }
                            TextButton(
                                onClick = {
                                    val text = formatSongForShare(currentSong, currentSwordEntryTitle, currentSwordContent)
                                    val title = currentSong?.title ?: currentSwordEntryTitle ?: "Hymn"
                                    shareManager.shareText(text, title)
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp),
                            ) { Text("Share") }
                        }
                    },
                )
            },
        ) { padding ->
            Column(modifier = Modifier.padding(padding).fillMaxSize()) {
                if (snackbarMessage != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(snackbarMessage!!, style = MaterialTheme.typography.labelMedium)
                            TextButton(onClick = { snackbarMessage = null }) { Text("OK") }
                        }
                    }
                }

                // Search bar + deep search toggle when not inside a song sheet
                if (currentSong == null && currentSwordContent == null) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = { screenModel.search(it) },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        placeholder = {
                            Text(
                                if (state.deepSearch) "Search titles, numbers, lyrics, author, tune..."
                                else "Search hymn # or title...",
                            )
                        },
                        singleLine = true,
                        trailingIcon = {
                            if (state.searchQuery.isNotEmpty()) {
                                TextButton(onClick = { screenModel.search("") }) { Text("Clear") }
                            }
                        },
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item {
                            FilterChip(
                                selected = state.deepSearch,
                                onClick = { screenModel.toggleDeepSearch() },
                                label = { Text("Deep Search (Lyrics/Author/Tune)") },
                            )
                        }
                        if (state.currentBookId != null) {
                            item {
                                AssistChip(
                                    onClick = { showKeypadDialog = true },
                                    label = { Text("# Number Keypad") },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }

                if (state.isLoading) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) { CircularProgressIndicator() }
                } else if (currentSong != null) {
                    SongDetailContent(
                        song = currentSong,
                        fontSizeSp = songFontSize,
                        readerPrefs = readerPrefs,
                        hasPrev = screenModel.hasPrevSong(),
                        hasNext = screenModel.hasNextSong(),
                        onPrev = { screenModel.goToPrevSong() },
                        onNext = { screenModel.goToNextSong() },
                        onPinchScale = { zoom ->
                            songFontSize = (songFontSize * zoom).coerceIn(13f, 34f)
                        },
                        onScriptureRefClick = { ari ->
                            navigator.push(BibleReaderScreen(initialAri = ari))
                        },
                    )
                } else if (state.currentSwordModuleKey != null && currentSwordContent != null) {
                    SwordHymnDetailContent(
                        title = currentSwordEntryTitle ?: state.currentBookTitle ?: "SWORD Entry",
                        content = currentSwordContent,
                        fontSizeSp = songFontSize,
                        readerPrefs = readerPrefs,
                        hasPrev = screenModel.hasPrevSwordEntry(),
                        hasNext = screenModel.hasNextSwordEntry(),
                        onPrev = { screenModel.goToPrevSwordEntry() },
                        onNext = { screenModel.goToNextSwordEntry() },
                        onScriptureRefClick = { ari ->
                            navigator.push(BibleReaderScreen(initialAri = ari))
                        },
                    )
                } else if (state.currentSwordModuleKey != null) {
                    // SWORD GenBook key browser
                    val filteredKeys = remember(state.swordEntryKeys, state.searchQuery) {
                        val q = state.searchQuery.trim()
                        if (q.isBlank()) state.swordEntryKeys
                        else state.swordEntryKeys.filter { it.contains(q, ignoreCase = true) }
                    }
                    if (filteredKeys.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No entries found in ${state.currentBookTitle ?: state.currentSwordModuleKey}")
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            items(filteredKeys) { key ->
                                ListItem(
                                    headlineContent = { Text(key.trimStart('/')) },
                                    modifier = Modifier.clickable {
                                        screenModel.selectSwordEntry(key)
                                    },
                                )
                                HorizontalDivider()
                            }
                        }
                    }
                } else if (state.searchQuery.isNotBlank()) {
                    if (state.searchResults.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No matching hymns for \"${state.searchQuery}\"")
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            items(state.searchResults) { song ->
                                ListItem(
                                    headlineContent = { Text("#${song.number}. ${song.title}") },
                                    supportingContent = {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            song.author?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                                            song.tune?.let { Text("Tune: $it", style = MaterialTheme.typography.bodySmall) }
                                            song.key?.let {
                                                Text(
                                                    "Key: $it",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        }
                                    },
                                    modifier = Modifier.clickable {
                                        screenModel.selectSong(song)
                                    },
                                )
                                HorizontalDivider()
                            }
                        }
                    }
                } else if (state.currentBookId != null) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(state.songs, key = { it.id }) { song ->
                            ListItem(
                                headlineContent = { Text("#${song.number}. ${song.title}") },
                                supportingContent = {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        song.author?.let {
                                            Text(it, style = MaterialTheme.typography.bodySmall)
                                        }
                                        song.tune?.let {
                                            Text("Tune: $it", style = MaterialTheme.typography.bodySmall)
                                        }
                                        song.key?.let {
                                            Text(
                                                "Key: $it",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier.clickable {
                                    screenModel.selectSong(song)
                                },
                            )
                            HorizontalDivider()
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        state.lastReadSongLabel?.let { lastLabel ->
                            item {
                                Card(
                                    modifier = Modifier.fillMaxWidth().clickable { screenModel.resumeLastSong() },
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    ),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                "Continue Last Hymn",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            )
                                            Text(
                                                lastLabel,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                        Text("\u2192", style = MaterialTheme.typography.titleMedium)
                                    }
                                }
                            }
                        }

                        if (state.songBooks.isNotEmpty()) {
                            item {
                                Text(
                                    "Song Books",
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.padding(bottom = 4.dp),
                                )
                            }
                        }
                        items(state.songBooks) { book ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    screenModel.selectBook(book)
                                },
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(book.title, style = MaterialTheme.typography.titleMedium)
                                    book.description?.let {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            it,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                        if (state.swordSongModules.isNotEmpty()) {
                            item {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    "Local SWORD Modules",
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.padding(bottom = 4.dp),
                                )
                            }
                            items(state.swordSongModules) { mod ->
                                Card(
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        screenModel.selectSwordModule(mod)
                                    },
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    ),
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text(mod.description, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "SWORD GenBook \u2022 ${mod.language}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showKeypadDialog) {
            HymnNumberKeypadDialog(
                availableNumbers = state.songs.map { it.number },
                onDismiss = { showKeypadDialog = false },
                onJump = { input ->
                    val found = screenModel.jumpToSongNumber(input)
                    showKeypadDialog = false
                    if (!found) {
                        snackbarMessage = "Hymn #$input not found in this songbook"
                    }
                },
            )
        }
    }
}

private fun formatSongForShare(song: Song?, swordTitle: String?, swordContent: String?): String {
    if (song != null) {
        return buildString {
            appendLine("#${song.number}. ${song.title}")
            val meta = listOfNotNull(
                song.author?.let { "By $it" },
                song.tune?.let { "Tune: $it" },
                song.key?.let { "Key: $it" },
            ).joinToString(" · ")
            if (meta.isNotBlank()) appendLine(meta)
            appendLine()
            append(song.lyrics)
        }
    }
    return buildString {
        if (!swordTitle.isNullOrBlank()) {
            appendLine(swordTitle.trimStart('/'))
            appendLine()
        }
        append(swordContent.orEmpty())
    }
}

@Composable
private fun HymnNumberKeypadDialog(
    availableNumbers: List<Int>,
    onDismiss: () -> Unit,
    onJump: (String) -> Unit,
) {
    var digits by remember { mutableStateOf("") }
    val matchingHint = remember(digits, availableNumbers) {
        if (digits.isBlank()) "Enter hymn number (${availableNumbers.minOrNull() ?: 1}–${availableNumbers.maxOrNull() ?: 1})"
        else {
            val numeric = digits.filter { it.isDigit() }.toIntOrNull()
            if (numeric != null && numeric in availableNumbers) "Ready: Hymn #$digits"
            else "Matching: ${availableNumbers.filter { it.toString().startsWith(digits.filter { c -> c.isDigit() }) }.take(4).joinToString(", ").ifBlank { "none" }}"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Jump to Hymn #") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = digits.ifBlank { "—" },
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(matchingHint, style = MaterialTheme.typography.labelSmall)
                    }
                }
                val rows = listOf(
                    listOf("1", "2", "3", "A"),
                    listOf("4", "5", "6", "B"),
                    listOf("7", "8", "9", "C"),
                    listOf("Clear", "0", "\u232B", "Go"),
                )
                rows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        row.forEach { key ->
                            val isGo = key == "Go"
                            val buttonModifier = Modifier.weight(1f).height(46.dp)
                            if (isGo) {
                                Button(
                                    onClick = { if (digits.isNotBlank()) onJump(digits) },
                                    enabled = digits.isNotBlank(),
                                    modifier = buttonModifier,
                                    contentPadding = PaddingValues(0.dp),
                                ) { Text(key) }
                            } else {
                                FilledTonalButton(
                                    onClick = {
                                        when (key) {
                                            "Clear" -> digits = ""
                                            "\u232B" -> if (digits.isNotEmpty()) digits = digits.dropLast(1)
                                            else -> if (digits.length < 5) digits += key
                                        }
                                    },
                                    modifier = buttonModifier,
                                    contentPadding = PaddingValues(0.dp),
                                ) { Text(key, fontWeight = FontWeight.SemiBold) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SongDetailContent(
    song: Song,
    fontSizeSp: Float = 16f,
    readerPrefs: ReaderPreferences = ReaderPreferences(),
    hasPrev: Boolean = false,
    hasNext: Boolean = false,
    onPrev: () -> Unit = {},
    onNext: () -> Unit = {},
    onPinchScale: (Float) -> Unit = {},
    onScriptureRefClick: (Int) -> Unit = {},
) {
    val bgColor = readerPrefs.effectiveBgColor
    val textColor = readerPrefs.effectiveTextColor
    val stanzas = remember(song.lyrics) {
        song.lyrics
            .replace("\r\n", "\n")
            .split(Regex("\n\\s*\n"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }
    val scriptureRefs = remember(song.lyrics, song.title) {
        PassageReferenceParser.extractInlineReferences("${song.title}\n${song.lyrics}")
    }
    var dragAccum by remember(song.id) { mutableStateOf(0f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .pointerInput(song.id) {
                detectTransformGestures { _, _, zoom, _ ->
                    if (zoom != 1f) onPinchScale(zoom)
                }
            }
            .pointerInput(song.id) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (dragAccum > 110f && hasPrev) onPrev()
                        else if (dragAccum < -110f && hasNext) onNext()
                        dragAccum = 0f
                    },
                    onDragCancel = { dragAccum = 0f },
                ) { _, dragAmount ->
                    dragAccum += dragAmount
                }
            }
            .verticalScroll(rememberScrollState())
            .padding(horizontal = readerPrefs.marginDp.dp.coerceAtLeast(16.dp), vertical = 16.dp),
    ) {
        Text(
            text = "#${song.number}. ${song.title}",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = textColor,
        )
        Spacer(modifier = Modifier.height(8.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            song.author?.let {
                AssistChip(onClick = {}, label = { Text("By $it") })
            }
            song.tune?.let {
                AssistChip(onClick = {}, label = { Text("Tune: $it") })
            }
            song.key?.let {
                AssistChip(onClick = {}, label = { Text("Key: $it") })
            }
        }

        if (scriptureRefs.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                scriptureRefs.forEach { detected ->
                    SuggestionChip(
                        onClick = { onScriptureRefClick(detected.ref.startAri) },
                        label = { Text("\uD83D\uDCD6 ${detected.ref.displayText}") },
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = textColor.copy(alpha = 0.2f))
        Spacer(modifier = Modifier.height(16.dp))

        // Structured stanzas & indented refrains
        stanzas.forEachIndexed { idx, block ->
            val lower = block.lowercase()
            val isRefrain = lower.startsWith("refrain") ||
                lower.startsWith("chorus") ||
                lower.startsWith("[chorus") ||
                lower.startsWith("[refrain")

            if (isRefrain) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, bottom = 16.dp),
                ) {
                    Text(
                        text = block,
                        modifier = Modifier.padding(12.dp),
                        color = textColor,
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp * readerPrefs.lineSpacing.coerceAtLeast(1.35f)).sp,
                        fontStyle = FontStyle.Italic,
                    )
                }
            } else {
                Text(
                    text = block,
                    modifier = Modifier.padding(bottom = if (idx < stanzas.lastIndex) 16.dp else 8.dp),
                    color = textColor,
                    fontSize = fontSizeSp.sp,
                    lineHeight = (fontSizeSp * readerPrefs.lineSpacing.coerceAtLeast(1.35f)).sp,
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(color = textColor.copy(alpha = 0.2f))
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            OutlinedButton(onClick = onPrev, enabled = hasPrev) {
                Text("\u2190 Prev Hymn")
            }
            OutlinedButton(onClick = onNext, enabled = hasNext) {
                Text("Next Hymn \u2192")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SwordHymnDetailContent(
    title: String,
    content: String,
    fontSizeSp: Float,
    readerPrefs: ReaderPreferences,
    hasPrev: Boolean,
    hasNext: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onScriptureRefClick: (Int) -> Unit,
) {
    val bgColor = readerPrefs.effectiveBgColor
    val textColor = readerPrefs.effectiveTextColor
    val refs = remember(content) { PassageReferenceParser.extractInlineReferences(content) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text(
            text = title.trimStart('/'),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = textColor,
        )
        if (refs.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                refs.forEach { detected ->
                    SuggestionChip(
                        onClick = { onScriptureRefClick(detected.ref.startAri) },
                        label = { Text("\uD83D\uDCD6 ${detected.ref.displayText}") },
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = content,
            color = textColor,
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp * readerPrefs.lineSpacing.coerceAtLeast(1.35f)).sp,
        )
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            OutlinedButton(onClick = onPrev, enabled = hasPrev) { Text("\u2190 Previous") }
            OutlinedButton(onClick = onNext, enabled = hasNext) { Text("Next \u2192") }
        }
    }
}

data class SongsState(
    val songBooks: List<SongBook> = emptyList(),
    val songs: List<Song> = emptyList(),
    val currentBookId: Long? = null,
    val currentBookTitle: String? = null,
    val currentSong: Song? = null,
    val searchQuery: String = "",
    val deepSearch: Boolean = true,
    val searchResults: List<Song> = emptyList(),
    val isLoading: Boolean = false,
    val lastReadSongLabel: String? = null,
    // SWORD-based hymn/song GenBook modules
    val swordSongModules: List<SwordSongModule> = emptyList(),
    val currentSwordModuleKey: String? = null,
    val swordEntryKeys: List<String> = emptyList(),
    val currentSwordEntryKey: String? = null,
    val swordContent: String? = null,
)

data class SwordSongModule(
    val key: String,
    val description: String,
    val language: String,
)

class SongsScreenModel : ScreenModel, KoinComponent {

    private val songRepo: SongRepository by inject()
    private val swordManager: SwordManager by inject()
    private val settings: Settings by inject()

    private val _state = MutableStateFlow(SongsState())
    val state: StateFlow<SongsState> = _state.asStateFlow()

    init {
        val lastLabel = settings.getStringOrNull(KEY_LAST_SONG_LABEL)
        _state.value = _state.value.copy(isLoading = true, lastReadSongLabel = lastLabel)
        screenModelScope.launch {
            songRepo.getSongBooks().collect { dbBooks ->
                val books = dbBooks.ifEmpty { builtInStarterBooks() }
                _state.value = _state.value.copy(songBooks = books, isLoading = false)
            }
        }
        loadSwordSongModules()
    }

    private fun loadSwordSongModules() {
        val genBooks = swordManager.getGenBookModules()
        val songModules = genBooks.map { (key, config) ->
            SwordSongModule(
                key = key,
                description = config.description.ifBlank { config.moduleName },
                language = config.language,
            )
        }
        _state.value = _state.value.copy(swordSongModules = songModules)
    }

    fun selectBook(book: SongBook) {
        settings.putLong(KEY_LAST_BOOK_ID, book.id)
        if (book.id < 0L) {
            _state.value = _state.value.copy(
                currentBookId = book.id,
                currentBookTitle = book.title,
                currentSong = null,
                currentSwordModuleKey = null,
                swordEntryKeys = emptyList(),
                currentSwordEntryKey = null,
                swordContent = null,
                songs = builtInStarterSongs(),
                isLoading = false,
            )
            return
        }
        _state.value = _state.value.copy(
            currentBookId = book.id,
            currentBookTitle = book.title,
            currentSong = null,
            currentSwordModuleKey = null,
            swordEntryKeys = emptyList(),
            currentSwordEntryKey = null,
            swordContent = null,
            isLoading = true,
        )
        screenModelScope.launch {
            songRepo.getSongs(book.id).collect { songs ->
                _state.value = _state.value.copy(songs = songs, isLoading = false)
            }
        }
    }

    fun resumeLastSong() {
        val bookId = settings.getLongOrNull(KEY_LAST_BOOK_ID) ?: return
        val songId = settings.getLongOrNull(KEY_LAST_SONG_ID) ?: return
        val book = _state.value.songBooks.find { it.id == bookId } ?: return
        if (bookId < 0L) {
            val songs = builtInStarterSongs()
            val target = songs.find { it.id == songId } ?: songs.firstOrNull()
            _state.value = _state.value.copy(
                currentBookId = book.id,
                currentBookTitle = book.title,
                songs = songs,
                currentSong = target,
            )
            return
        }
        screenModelScope.launch {
            songRepo.getSongs(book.id).collect { songs ->
                val target = songs.find { it.id == songId } ?: songs.firstOrNull()
                _state.value = _state.value.copy(
                    currentBookId = book.id,
                    currentBookTitle = book.title,
                    songs = songs,
                    currentSong = target,
                    isLoading = false,
                )
            }
        }
    }

    fun selectSwordModule(module: SwordSongModule) {
        val keys = swordManager.getGenBookKeys(module.key)
        _state.value = _state.value.copy(
            currentSwordModuleKey = module.key,
            currentBookTitle = module.description,
            swordEntryKeys = keys,
            currentSwordEntryKey = null,
            swordContent = null,
            currentBookId = null,
            currentSong = null,
        )
    }

    fun selectSwordEntry(entryKey: String) {
        val modKey = _state.value.currentSwordModuleKey ?: return
        val content = swordManager.readGenBookEntry(modKey, entryKey, stripMarkup = true)
            .ifBlank { "(Empty entry)" }
        _state.value = _state.value.copy(
            currentSwordEntryKey = entryKey,
            swordContent = content,
        )
    }

    fun hasPrevSwordEntry(): Boolean {
        val keys = _state.value.swordEntryKeys
        val idx = keys.indexOf(_state.value.currentSwordEntryKey)
        return idx > 0
    }

    fun hasNextSwordEntry(): Boolean {
        val keys = _state.value.swordEntryKeys
        val idx = keys.indexOf(_state.value.currentSwordEntryKey)
        return idx >= 0 && idx < keys.lastIndex
    }

    fun goToPrevSwordEntry() {
        val keys = _state.value.swordEntryKeys
        val idx = keys.indexOf(_state.value.currentSwordEntryKey)
        if (idx > 0) selectSwordEntry(keys[idx - 1])
    }

    fun goToNextSwordEntry() {
        val keys = _state.value.swordEntryKeys
        val idx = keys.indexOf(_state.value.currentSwordEntryKey)
        if (idx >= 0 && idx < keys.lastIndex) selectSwordEntry(keys[idx + 1])
    }

    fun selectSong(song: Song) {
        val label = "#${song.number} ${song.title}"
        settings.putLong(KEY_LAST_BOOK_ID, song.songBookId)
        settings.putLong(KEY_LAST_SONG_ID, song.id)
        settings.putString(KEY_LAST_SONG_LABEL, label)
        _state.value = _state.value.copy(
            currentSong = song,
            lastReadSongLabel = label,
        )
    }

    fun jumpToSongNumber(input: String): Boolean {
        val numeric = input.filter { it.isDigit() }.toIntOrNull() ?: return false
        val target = _state.value.songs.find { it.number == numeric } ?: return false
        selectSong(target)
        return true
    }

    fun hasPrevSong(): Boolean {
        val songs = _state.value.songs
        val idx = songs.indexOfFirst { it.id == _state.value.currentSong?.id }
        return idx > 0
    }

    fun hasNextSong(): Boolean {
        val songs = _state.value.songs
        val idx = songs.indexOfFirst { it.id == _state.value.currentSong?.id }
        return idx >= 0 && idx < songs.lastIndex
    }

    fun goToPrevSong() {
        val songs = _state.value.songs
        val idx = songs.indexOfFirst { it.id == _state.value.currentSong?.id }
        if (idx > 0) selectSong(songs[idx - 1])
    }

    fun goToNextSong() {
        val songs = _state.value.songs
        val idx = songs.indexOfFirst { it.id == _state.value.currentSong?.id }
        if (idx >= 0 && idx < songs.lastIndex) selectSong(songs[idx + 1])
    }

    fun toggleDeepSearch() {
        _state.value = _state.value.copy(deepSearch = !_state.value.deepSearch)
        if (_state.value.searchQuery.isNotBlank()) {
            search(_state.value.searchQuery)
        }
    }

    fun goBack() {
        val s = _state.value
        when {
            s.currentSong != null -> _state.value = s.copy(currentSong = null)
            s.currentSwordEntryKey != null -> _state.value = s.copy(
                currentSwordEntryKey = null,
                swordContent = null,
            )
            s.currentBookId != null -> _state.value = s.copy(
                currentBookId = null,
                currentBookTitle = null,
                songs = emptyList(),
            )
            s.currentSwordModuleKey != null -> _state.value = s.copy(
                currentSwordModuleKey = null,
                currentBookTitle = null,
                swordEntryKeys = emptyList(),
                swordContent = null,
            )
        }
    }

    fun search(query: String) {
        _state.value = _state.value.copy(searchQuery = query)
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _state.value = _state.value.copy(searchResults = emptyList())
            return
        }
        if (trimmed.length >= 1) {
            val deep = _state.value.deepSearch
            val activeBookId = _state.value.currentBookId
            screenModelScope.launch {
                try {
                    val dbResults = if (trimmed.length >= 2) songRepo.searchSongs(trimmed) else emptyList()
                    val pool = when {
                        activeBookId != null && _state.value.songs.isNotEmpty() -> _state.value.songs
                        dbResults.isNotEmpty() -> dbResults
                        else -> builtInStarterSongs()
                    }
                    val filtered = pool.filter { song ->
                        song.number.toString() == trimmed ||
                            song.number.toString().startsWith(trimmed) ||
                            song.title.contains(trimmed, ignoreCase = true) ||
                            (deep && (
                                song.lyrics.contains(trimmed, ignoreCase = true) ||
                                    (song.author?.contains(trimmed, ignoreCase = true) == true) ||
                                    (song.tune?.contains(trimmed, ignoreCase = true) == true) ||
                                    (song.key?.contains(trimmed, ignoreCase = true) == true)
                                ))
                    }
                    _state.value = _state.value.copy(searchResults = filtered)
                } catch (_: Exception) {
                    // Ignore search errors
                }
            }
        }
    }

    companion object {
        private const val KEY_LAST_BOOK_ID = "song_last_book_id"
        private const val KEY_LAST_SONG_ID = "song_last_song_id"
        private const val KEY_LAST_SONG_LABEL = "song_last_song_label"

        private fun builtInStarterBooks(): List<SongBook> = listOf(
            SongBook(
                id = -1L,
                title = "Classic Christian Hymns (Offline)",
                description = "Timeless public-domain hymns available offline out of the box.",
            ),
        )

        private fun builtInStarterSongs(): List<Song> = listOf(
            Song(
                id = -101L,
                songBookId = -1L,
                number = 1,
                title = "Amazing Grace",
                author = "John Newton (1779)",
                tune = "NEW BRITAIN",
                key = "G Major",
                lyrics = "1. Amazing grace! how sweet the sound,\nThat saved a wretch like me!\nI once was lost, but now am found,\nWas blind, but now I see.\n\n2. 'Twas grace that taught my heart to fear,\nAnd grace my fears relieved;\nHow precious did that grace appear\nThe hour I first believed!\n\n3. Through many dangers, toils, and snares,\nI have already come;\n'Tis grace hath brought me safe thus far,\nAnd grace will lead me home.",
            ),
            Song(
                id = -102L,
                songBookId = -1L,
                number = 2,
                title = "Holy, Holy, Holy! Lord God Almighty",
                author = "Reginald Heber (1826)",
                tune = "NICAEA",
                key = "D Major",
                lyrics = "1. Holy, holy, holy! Lord God Almighty!\nEarly in the morning our song shall rise to Thee;\nHoly, holy, holy! merciful and mighty!\nGod in three Persons, blessed Trinity!\n\n2. Holy, holy, holy! all the saints adore Thee,\nCasting down their golden crowns around the glassy sea;\nCherubim and seraphim falling down before Thee,\nWho wert, and art, and evermore shalt be.",
            ),
            Song(
                id = -103L,
                songBookId = -1L,
                number = 3,
                title = "It Is Well with My Soul",
                author = "Horatio G. Spafford (1873)",
                tune = "VILLE DU HAVRE",
                key = "C Major",
                lyrics = "1. When peace, like a river, attendeth my way,\nWhen sorrows like sea billows roll;\nWhatever my lot, Thou hast taught me to say,\nIt is well, it is well with my soul.\n\nRefrain:\nIt is well with my soul,\nIt is well, it is well with my soul.",
            ),
            Song(
                id = -104L,
                songBookId = -1L,
                number = 4,
                title = "Blessed Assurance",
                author = "Fanny J. Crosby (1873)",
                tune = "ASSURANCE",
                key = "D Major",
                lyrics = "1. Blessed assurance, Jesus is mine!\nOh, what a foretaste of glory divine!\nHeir of salvation, purchase of God,\nBorn of His Spirit, washed in His blood.\n\nRefrain:\nThis is my story, this is my song,\nPraising my Savior all the day long.",
            ),
            Song(
                id = -105L,
                songBookId = -1L,
                number = 5,
                title = "Be Thou My Vision",
                author = "Dallan Forgaill, tr. Eleanor Hull",
                tune = "SLANE",
                key = "Eb Major",
                lyrics = "1. Be Thou my Vision, O Lord of my heart;\nNaught be all else to me, save that Thou art\u2014\nThou my best thought, by day or by night,\nWaking or sleeping, Thy presence my light.",
            ),
        )
    }
}
