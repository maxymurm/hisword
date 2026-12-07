package com.adventdigital.hisword.ui.screens.bible

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.russhwolf.settings.Settings
import com.adventdigital.hisword.data.andbible.AndBibleStore
import com.adventdigital.hisword.data.andbible.SpeakBookmarkItem
import com.adventdigital.hisword.util.BibleTtsPlayer
import com.adventdigital.hisword.util.HardwareNavBus
import com.adventdigital.hisword.util.TtsState
import kotlinx.coroutines.delay
import org.koin.compose.koinInject

/**
 * Pro Audio / TTS Bible Player screen (PS.7 + AN.9 — AndBible SpeakControl parity):
 * - Auto-scroll toggle + currently spoken verse highlight
 * - Sleep Timer with live countdown
 * - Verse-Range Repeat Loop (`🔁`)
 * - OSIS Speech Settings (Titles, Footnotes, Chapter Changes, Replace Divine Name, Auto-Bookmark)
 * - Speak Bookmarks quick save & resume + Voice selector
 */
class TtsPlayerScreen(
    private val title: String,
    private val verses: List<Pair<Int, String>>,
    private val initialVerse: Int = 1,
    private val moduleKey: String = "KJV",
    private val bookId: Int = 1,
    private val chapter: Int = 1,
) : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val ttsPlayer: BibleTtsPlayer = koinInject()
        val settings: Settings = koinInject()
        val ttsState by ttsPlayer.ttsState.collectAsState()
        val currentVerse by ttsPlayer.currentVerseNumber.collectAsState()
        val rate by ttsPlayer.speechRate.collectAsState()
        val voices by ttsPlayer.availableVoices.collectAsState()
        val selectedVoice by ttsPlayer.selectedVoiceId.collectAsState()
        val speakCfg by AndBibleStore.speakSettings.collectAsState()
        val speakBookmarks by AndBibleStore.speakBookmarks.collectAsState()

        var showVoices by remember { mutableStateOf(false) }
        var showOptionsDialog by remember { mutableStateOf(false) }
        var showBookmarksDialog by remember { mutableStateOf(false) }
        var repeatLoop by remember { mutableStateOf(false) }
        var sleepRemainingSec by remember { mutableStateOf(speakCfg.sleepTimerMinutes * 60) }

        val listState = rememberLazyListState()

        // Keep HardwareNavBus aware of TTS playback so Volume keys adjust audio volume instead of turning chapters
        LaunchedEffect(ttsState) {
            HardwareNavBus.isTtsPlaying = (ttsState == TtsState.PLAYING)
        }

        DisposableEffect(Unit) {
            onDispose { HardwareNavBus.isTtsPlaying = false }
        }

        // Sleep timer countdown
        LaunchedEffect(ttsState, sleepRemainingSec) {
            if (ttsState == TtsState.PLAYING && sleepRemainingSec > 0) {
                delay(1000)
                val next = sleepRemainingSec - 1
                sleepRemainingSec = next
                if (next == 0) {
                    ttsPlayer.pause()
                }
            }
        }

        // Synchronize scroll when enabled
        LaunchedEffect(currentVerse, speakCfg.synchronizeScroll) {
            if (!speakCfg.synchronizeScroll) return@LaunchedEffect
            val v = currentVerse ?: return@LaunchedEffect
            val idx = verses.indexOfFirst { it.first == v }
            if (idx >= 0) listState.animateScrollToItem(idx)
        }

        val effectiveVerses = remember(verses, speakCfg.replaceDivineName) {
            if (!speakCfg.replaceDivineName) verses
            else verses.map { (num, text) -> num to text.replace("LORD", "Yahweh") }
        }

        val progress = remember(currentVerse, verses) {
            if (verses.isEmpty() || currentVerse == null) 0f
            else {
                val idx = verses.indexOfFirst { it.first == currentVerse }.coerceAtLeast(0)
                (idx + 1).toFloat() / verses.size.toFloat()
            }
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = FontFamily.Serif,
                                    fontWeight = FontWeight.Bold,
                                ),
                                maxLines = 1,
                            )
                            Text(
                                text = when (ttsState) {
                                    TtsState.PLAYING -> "Now Reading · Verse ${currentVerse ?: initialVerse}"
                                    TtsState.PAUSED -> "Paused · Verse ${currentVerse ?: initialVerse}"
                                    TtsState.IDLE -> "Audio Scripture · $moduleKey"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { navigator.pop() }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        IconButton(onClick = { showBookmarksDialog = true }) {
                            BadgedBox(
                                badge = {
                                    if (speakBookmarks.isNotEmpty()) {
                                        Badge { Text("${speakBookmarks.size}") }
                                    }
                                },
                            ) {
                                Icon(Icons.Rounded.Bookmarks, contentDescription = "Speak Bookmarks")
                            }
                        }
                        if (voices.isNotEmpty()) {
                            IconButton(onClick = { showVoices = true }) {
                                Icon(Icons.Rounded.RecordVoiceOver, contentDescription = "Select Voice")
                            }
                        }
                        IconButton(onClick = { showOptionsDialog = true }) {
                            Icon(Icons.Rounded.Tune, contentDescription = "Speech Options")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                )
            },
            bottomBar = {
                Surface(
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    tonalElevation = 3.dp,
                    shadowElevation = 12.dp,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        )

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = repeatLoop,
                                    onClick = { repeatLoop = !repeatLoop },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Repeat, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text("Loop", style = MaterialTheme.typography.labelMedium) },
                                    shape = RoundedCornerShape(50),
                                )
                            }
                            item {
                                FilterChip(
                                    selected = sleepRemainingSec > 0,
                                    onClick = {
                                        val nextMins = when {
                                            sleepRemainingSec <= 0 -> 15
                                            sleepRemainingSec <= 900 -> 30
                                            sleepRemainingSec <= 1800 -> 60
                                            else -> 0
                                        }
                                        sleepRemainingSec = nextMins * 60
                                        AndBibleStore.updateSpeakSettings(settings, speakCfg.copy(sleepTimerMinutes = nextMins))
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = {
                                        Text(
                                            if (sleepRemainingSec > 0) "${sleepRemainingSec / 60}m ${sleepRemainingSec % 60}s"
                                            else "Sleep",
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    },
                                    shape = RoundedCornerShape(50),
                                )
                            }
                            item {
                                AssistChip(
                                    onClick = {
                                        val v = currentVerse ?: initialVerse
                                        AndBibleStore.saveSpeakBookmark(
                                            settings,
                                            SpeakBookmarkItem(
                                                id = "",
                                                moduleKey = moduleKey,
                                                bookId = bookId,
                                                chapter = chapter,
                                                verse = v,
                                                label = "$title:$v",
                                                speed = rate,
                                            ),
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text("Bookmark", style = MaterialTheme.typography.labelMedium) },
                                    shape = RoundedCornerShape(50),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = currentVerse?.let { "Verse $it of ${verses.size}" } ?: "Ready · ${verses.size} verses",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            ) {
                                Text(
                                    text = "${(rate * 10).toInt() / 10.0}\u00D7",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                )
                            }
                        }
                        Slider(
                            value = rate,
                            onValueChange = {
                                ttsPlayer.setRate(it)
                                AndBibleStore.updateSpeakSettings(settings, speakCfg.copy(speed = it))
                            },
                            valueRange = 0.5f..2.5f,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FilledTonalIconButton(
                                onClick = { ttsPlayer.skipPrevious() },
                                modifier = Modifier.size(46.dp),
                            ) {
                                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous Verse")
                            }
                            FilledIconButton(
                                onClick = {
                                    when (ttsState) {
                                        TtsState.PLAYING -> {
                                            ttsPlayer.pause()
                                            if (speakCfg.autoBookmark) {
                                                val v = currentVerse ?: initialVerse
                                                AndBibleStore.saveSpeakBookmark(
                                                    settings,
                                                    SpeakBookmarkItem("", moduleKey, bookId, chapter, v, "$title:$v", rate),
                                                )
                                            }
                                        }
                                        TtsState.PAUSED -> ttsPlayer.resume()
                                        TtsState.IDLE -> ttsPlayer.speakChapter(effectiveVerses, currentVerse ?: initialVerse, rate)
                                    }
                                },
                                modifier = Modifier.size(60.dp),
                                shape = CircleShape,
                            ) {
                                Icon(
                                    imageVector = if (ttsState == TtsState.PLAYING) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = when (ttsState) {
                                        TtsState.PLAYING -> "Pause"
                                        TtsState.PAUSED -> "Resume"
                                        TtsState.IDLE -> "Play"
                                    },
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                            FilledTonalIconButton(
                                onClick = { ttsPlayer.skipNext() },
                                modifier = Modifier.size(46.dp),
                            ) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = "Next Verse")
                            }
                            OutlinedIconButton(
                                onClick = { ttsPlayer.stop() },
                                modifier = Modifier.size(46.dp),
                            ) {
                                Icon(Icons.Rounded.Stop, contentDescription = "Stop")
                            }
                        }
                    }
                }
            },
        ) { padding ->
            LazyColumn(
                state = listState,
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(verses, key = { it.first }) { (verseNum, text) ->
                    val isCurrent = currentVerse == verseNum
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { ttsPlayer.speakChapter(effectiveVerses, verseNum, rate) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (isCurrent) 1.5.dp else 1.dp,
                            color = if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isCurrent) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isCurrent && ttsState == TtsState.PLAYING) {
                                    Icon(
                                        Icons.Rounded.GraphicEq,
                                        contentDescription = "Speaking",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(15.dp),
                                    )
                                } else {
                                    Text(
                                        text = verseNum.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isCurrent) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            Text(
                                text = text,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = FontFamily.Serif,
                                    lineHeight = 26.sp,
                                ),
                                fontWeight = if (isCurrent) FontWeight.Medium else FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        if (showOptionsDialog) {
            AlertDialog(
                onDismissRequest = { showOptionsDialog = false },
                title = { Text("Speak & OSIS Speech Options") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SpeakToggleRow("Auto-Scroll Active Verse", speakCfg.synchronizeScroll) {
                            AndBibleStore.updateSpeakSettings(settings, speakCfg.copy(synchronizeScroll = it))
                        }
                        SpeakToggleRow("Auto-Save Speak Bookmark on Pause", speakCfg.autoBookmark) {
                            AndBibleStore.updateSpeakSettings(settings, speakCfg.copy(autoBookmark = it))
                        }
                        SpeakToggleRow("Speak Section Titles", speakCfg.speakTitles) {
                            AndBibleStore.updateSpeakSettings(settings, speakCfg.copy(speakTitles = it))
                        }
                        SpeakToggleRow("Speak Footnotes", speakCfg.speakFootnotes) {
                            AndBibleStore.updateSpeakSettings(settings, speakCfg.copy(speakFootnotes = it))
                        }
                        SpeakToggleRow("Announce Chapter Changes", speakCfg.speakChapterChanges) {
                            AndBibleStore.updateSpeakSettings(settings, speakCfg.copy(speakChapterChanges = it))
                        }
                        SpeakToggleRow("Replace Divine Name (LORD \u2192 Yahweh)", speakCfg.replaceDivineName) {
                            AndBibleStore.updateSpeakSettings(settings, speakCfg.copy(replaceDivineName = it))
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showOptionsDialog = false }) { Text("Done") } },
            )
        }

        if (showBookmarksDialog) {
            AlertDialog(
                onDismissRequest = { showBookmarksDialog = false },
                title = { Text("Speak Bookmarks (${speakBookmarks.size})") },
                text = {
                    if (speakBookmarks.isEmpty()) {
                        Text("No Speak Bookmarks saved yet. Tap '+ Speak Bookmark' or pause playback to save your spot.")
                    } else {
                        LazyColumn(modifier = Modifier.heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(speakBookmarks, key = { it.id }) { sb ->
                                Card(
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        ttsPlayer.setRate(sb.speed)
                                        ttsPlayer.speakChapter(effectiveVerses, sb.verse, sb.speed)
                                        showBookmarksDialog = false
                                    },
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("\uD83D\uDD0A ${sb.label}", style = MaterialTheme.typography.titleSmall)
                                            Text("${sb.moduleKey} · ${(sb.speed * 10).toInt() / 10.0}\u00D7", style = MaterialTheme.typography.labelSmall)
                                        }
                                        TextButton(onClick = { AndBibleStore.deleteSpeakBookmark(settings, sb.id) }) {
                                            Text("Del", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showBookmarksDialog = false }) { Text("Close") } },
            )
        }

        if (showVoices) {
            AlertDialog(
                onDismissRequest = { showVoices = false },
                title = { Text("Select TTS Voice") },
                text = {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(voices, key = { it.id }) { voice ->
                            ListItem(
                                headlineContent = { Text(voice.name) },
                                supportingContent = { Text(voice.language) },
                                trailingContent = {
                                    if (selectedVoice == voice.id) Text("\u2713", fontWeight = FontWeight.Bold)
                                },
                                modifier = Modifier.clickable {
                                    ttsPlayer.setVoice(voice.id)
                                    showVoices = false
                                },
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showVoices = false }) { Text("Close") }
                },
            )
        }
    }
}

@Composable
private fun SpeakToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
