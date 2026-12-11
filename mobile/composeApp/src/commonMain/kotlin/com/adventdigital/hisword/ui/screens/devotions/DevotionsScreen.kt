package com.adventdigital.hisword.ui.screens.devotions

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adventdigital.hisword.ui.theme.ReaderPreferences
import com.adventdigital.hisword.ui.layout.LocalAdaptiveLayout
import com.adventdigital.hisword.ui.layout.ReadableWidth
import com.adventdigital.hisword.ui.theme.ReaderPreferencesStore
import com.adventdigital.hisword.util.KeepScreenOn
import com.adventdigital.hisword.util.PassageReferenceParser
import com.adventdigital.hisword.util.PlatformShareManager
import org.koin.compose.koinInject
import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import com.adventdigital.hisword.data.sword.SwordManager
import com.adventdigital.hisword.data.sword.SwordModuleConfig
import com.adventdigital.hisword.domain.model.Devotional
import com.adventdigital.hisword.domain.repository.DevotionalRepository
import com.adventdigital.hisword.ui.screens.bible.BibleReaderScreen
import com.adventdigital.hisword.util.Ari
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class DevotionsScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = rememberScreenModel { DevotionsScreenModel() }
        val state by screenModel.state.collectAsState()
        val readerPrefs by ReaderPreferencesStore.prefs.collectAsState()
        val shareManager: PlatformShareManager = koinInject()
        val clipboardManager = LocalClipboardManager.current

        KeepScreenOn(enabled = readerPrefs.keepScreenOn)

        val currentDevotional = state.selectedDevotional ?: state.todayDevotional

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(state.activeSwordModule?.description?.ifBlank { state.activeSwordModule?.moduleName } ?: "Daily Devotion")
                    },
                    navigationIcon = {
                        IconButton(onClick = { navigator.pop() }) {
                            Text("\u2190", style = MaterialTheme.typography.titleLarge)
                        }
                    },
                    actions = {
                        if (currentDevotional != null) {
                            TextButton(onClick = {
                                val text = "${currentDevotional.title} (${currentDevotional.publishDate})\n\n${currentDevotional.body}"
                                clipboardManager.setText(AnnotatedString(text))
                            }) { Text("Copy") }
                            TextButton(onClick = {
                                val text = "${currentDevotional.title} (${currentDevotional.publishDate})\n\n${currentDevotional.body}"
                                shareManager.shareText(text, currentDevotional.title)
                            }) { Text("Share") }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                )
            },
        ) { padding ->
            Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                // Offline SWORD devotional module switcher
                if (state.swordModules.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        state.swordModules.forEach { mod ->
                            FilterChip(
                                selected = state.activeSwordModule?.moduleName == mod.moduleName,
                                onClick = { screenModel.selectSwordModule(mod) },
                                label = { Text(mod.moduleName) },
                            )
                        }
                    }
                }

                if (state.isLoading) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                } else if (state.selectedDevotional != null) {
                    DevotionalDetailView(
                        devotional = state.selectedDevotional!!,
                        onNavigateToVerse = { ari ->
                            navigator.push(BibleReaderScreen(initialAri = ari))
                        },
                        onBack = { screenModel.clearSelection() },
                    )
                } else if (state.todayDevotional != null) {
                    var showDatePicker by remember { mutableStateOf(false) }
                    DevotionalDetailView(
                        devotional = state.todayDevotional!!,
                        onNavigateToVerse = { ari ->
                            navigator.push(BibleReaderScreen(initialAri = ari))
                        },
                        onBack = null,
                        showDateNav = true,
                        onPrevious = { screenModel.previousDay() },
                        onNext = { screenModel.nextDay() },
                        onToday = { screenModel.goToToday() },
                        onPickDate = { showDatePicker = true },
                    )
                    if (showDatePicker) {
                        var pickMonth by remember { mutableStateOf(state.activeDate.monthNumber) }
                        var pickDay by remember { mutableStateOf(state.activeDate.dayOfMonth) }
                        val maxDaysInMonth = when (pickMonth) {
                            2 -> 29
                            4, 6, 9, 11 -> 30
                            else -> 31
                        }
                        if (pickDay > maxDaysInMonth) pickDay = maxDaysInMonth
                        AlertDialog(
                            onDismissRequest = { showDatePicker = false },
                            title = { Text("Pick Devotional Date") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Month: $pickMonth")
                                    Slider(value = pickMonth.toFloat(), onValueChange = { pickMonth = it.toInt().coerceIn(1, 12) }, valueRange = 1f..12f, steps = 10)
                                    Text("Day: $pickDay (1..$maxDaysInMonth)")
                                    Slider(
                                        value = pickDay.toFloat().coerceIn(1f, maxDaysInMonth.toFloat()),
                                        onValueChange = { pickDay = it.toInt().coerceIn(1, maxDaysInMonth) },
                                        valueRange = 1f..maxDaysInMonth.toFloat(),
                                    )
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    screenModel.selectMonthDay(pickMonth, pickDay)
                                    showDatePicker = false
                                }) { Text("Go") }
                            },
                            dismissButton = {
                                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
                            },
                        )
                    }
                } else if (state.allDevotionals.isNotEmpty()) {
                    DevotionalListView(
                        devotionals = state.allDevotionals,
                        onSelect = { screenModel.select(it) },
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "No devotionals available",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "Install a SWORD Daily Devotional module (e.g. Spurgeon's Morning & Evening) or sync from the server.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            FilledTonalButton(onClick = { screenModel.refresh() }) {
                                Text("Refresh")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DevotionalDetailView(
    devotional: Devotional,
    onNavigateToVerse: (Int) -> Unit,
    onBack: (() -> Unit)?,
    showDateNav: Boolean = false,
    onPrevious: (() -> Unit)? = null,
    onNext: (() -> Unit)? = null,
    onToday: (() -> Unit)? = null,
    onPickDate: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val readerPrefs by ReaderPreferencesStore.prefs.collectAsState()
    val inlineRefs = remember(devotional.body) {
        PassageReferenceParser.extractInlineReferences(devotional.body)
            .distinctBy { it.ref.startAri }
            .map { it.ref.displayText to it.ref.startAri }
    }
    var dragAccum by remember { mutableStateOf(0f) }
    val layout = LocalAdaptiveLayout.current
    val horizontalInset = remember(layout.contentWidthDp, readerPrefs.marginDp) {
        val textCol = ReadableWidth.TEXT_DP
        val extra = if (layout.contentWidthDp > textCol) (layout.contentWidthDp - textCol) / 2f else 0f
        (readerPrefs.marginDp + extra).dp
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(readerPrefs.effectiveBgColor)
            .pointerInput(devotional.publishDate) {
                if (onPrevious != null || onNext != null) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (dragAccum > 100f) onPrevious?.invoke()
                            else if (dragAccum < -100f) onNext?.invoke()
                            dragAccum = 0f
                        },
                        onDragCancel = { dragAccum = 0f },
                        onHorizontalDrag = { _, delta -> dragAccum += delta },
                    )
                }
            }
            .verticalScroll(rememberScrollState())
            .padding(horizontal = horizontalInset, vertical = 16.dp),
    ) {
        if (showDateNav) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = { onPrevious?.invoke() },
                    enabled = onPrevious != null,
                ) {
                    Text("< Prev")
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { onPickDate?.invoke() }) {
                        Text(
                            devotional.publishDate,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (onToday != null) {
                        TextButton(onClick = onToday) { Text("Today") }
                    }
                }
                TextButton(
                    onClick = { onNext?.invoke() },
                    enabled = onNext != null,
                ) {
                    Text("Next >")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (onBack != null) {
            TextButton(onClick = onBack) {
                Text("< Back to list")
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        Text(
            text = devotional.title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = readerPrefs.effectiveTextColor,
        )
        Spacer(modifier = Modifier.height(8.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            devotional.author?.let {
                Text(
                    "By $it",
                    style = MaterialTheme.typography.bodySmall,
                    color = readerPrefs.effectiveTextColor.copy(alpha = 0.72f),
                )
            }
            Text(
                devotional.publishDate,
                style = MaterialTheme.typography.bodySmall,
                color = readerPrefs.effectiveTextColor.copy(alpha = 0.72f),
            )
        }

        devotional.ariReference?.let { ari ->
            if (ari != 0) {
                Spacer(modifier = Modifier.height(12.dp))
                AssistChip(
                    onClick = { onNavigateToVerse(ari) },
                    label = { Text(Ari.referenceString(ari)) },
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider()
        Spacer(modifier = Modifier.height(16.dp))

        val devotionalParagraphs = remember(devotional.body) {
            devotional.body.split(Regex("\\n{2,}"))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            devotionalParagraphs.forEach { para ->
                val isSectionHeader = !para.contains('\n') && para.length <= 50 && (
                    para.startsWith("Morning", ignoreCase = true) ||
                        para.startsWith("Evening", ignoreCase = true)
                    )
                Text(
                    text = para,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = if (isSectionHeader) (readerPrefs.fontSize + 2f).sp else readerPrefs.fontSize.sp,
                        lineHeight = (readerPrefs.fontSize * readerPrefs.lineSpacing).sp,
                        fontFamily = readerPrefs.fontOption.toFontFamily(),
                        fontWeight = if (isSectionHeader || readerPrefs.boldText) FontWeight.Bold else FontWeight.Normal,
                        color = readerPrefs.effectiveTextColor,
                    ),
                )
            }
        }

        if (inlineRefs.isNotEmpty()) {
            Spacer(modifier = Modifier.height(14.dp))
            Text("Referenced Scriptures", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                inlineRefs.forEach { (label, ari) ->
                    AssistChip(
                        onClick = { onNavigateToVerse(ari) },
                        label = { Text(label) },
                    )
                }
            }
        }
    }
}

private fun extractScriptureAris(text: String): List<Pair<String, Int>> {
    val map = mapOf(
        "genesis" to 1, "gen" to 1, "exodus" to 2, "exod" to 2, "psalm" to 19, "psalms" to 19, "ps" to 19,
        "proverbs" to 20, "prov" to 20, "isaiah" to 23, "isa" to 23, "jeremiah" to 24, "daniel" to 27,
        "matthew" to 40, "matt" to 40, "mark" to 41, "luke" to 42, "john" to 43, "acts" to 44,
        "romans" to 45, "rom" to 45, "galatians" to 48, "ephesians" to 49, "eph" to 49,
        "philippians" to 50, "phil" to 50, "colossians" to 51, "hebrews" to 58, "heb" to 58,
        "james" to 59, "revelation" to 66, "rev" to 66,
    )
    val pattern = map.keys.joinToString("|")
    val regex = Regex("\\b($pattern)\\.?\\s+(\\d{1,3}):(\\d{1,3})", RegexOption.IGNORE_CASE)
    return regex.findAll(text).mapNotNull { m ->
        val bookId = map[m.groupValues[1].lowercase()] ?: return@mapNotNull null
        val ch = m.groupValues[2].toIntOrNull() ?: return@mapNotNull null
        val v = m.groupValues[3].toIntOrNull() ?: return@mapNotNull null
        m.value to Ari.encode(bookId, ch, v)
    }.distinctBy { it.second }.take(12).toList()
}

@Composable
fun DevotionalListView(
    devotionals: List<Devotional>,
    onSelect: (Devotional) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text(
            "All Devotionals",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(16.dp),
        )

        devotionals.forEach { devo ->
            ListItem(
                headlineContent = { Text(devo.title) },
                supportingContent = {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(devo.publishDate)
                        devo.author?.let { Text("by $it") }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(devo) }
                    .padding(horizontal = 8.dp),
                colors = ListItemDefaults.colors(),
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
        }
    }
}

data class DevotionsState(
    val swordModules: List<SwordModuleConfig> = emptyList(),
    val activeSwordModule: SwordModuleConfig? = null,
    val activeDate: LocalDate = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date,
    val todayDevotional: Devotional? = null,
    val selectedDevotional: Devotional? = null,
    val allDevotionals: List<Devotional> = emptyList(),
    val currentDateIndex: Int = -1,
    val isLoading: Boolean = false,
)

class DevotionsScreenModel : ScreenModel, KoinComponent {

    private val devotionalRepo: DevotionalRepository by inject()
    private val swordManager: SwordManager by inject()

    private val _state = MutableStateFlow(DevotionsState())
    val state: StateFlow<DevotionsState> = _state.asStateFlow()

    init {
        loadOfflineAndSynced()
    }

    private fun loadOfflineAndSynced() {
        _state.value = _state.value.copy(isLoading = true)
        screenModelScope.launch {
            // 1. Check installed offline SWORD daily devotional modules first
            val swordMods = withContext(Dispatchers.Default) {
                swordManager.loadModules()
                swordManager.getDevotionalModules().values.toList()
            }
            if (swordMods.isNotEmpty()) {
                val chosen = swordMods.first()
                _state.value = _state.value.copy(
                    swordModules = swordMods,
                    activeSwordModule = chosen,
                )
                loadSwordEntry(chosen, _state.value.activeDate)
            }

            // 2. Also observe synced DB devotionals as fallback
            devotionalRepo.getDevotionals().collect { devotionals ->
                val sorted = devotionals.sortedByDescending { it.publishDate }
                val hasSwordEntry = _state.value.activeSwordModule != null && _state.value.todayDevotional != null
                _state.value = _state.value.copy(
                    allDevotionals = sorted,
                    todayDevotional = if (hasSwordEntry) _state.value.todayDevotional else sorted.firstOrNull(),
                    currentDateIndex = 0,
                    isLoading = false,
                )
            }
        }
    }

    fun selectSwordModule(module: SwordModuleConfig) {
        _state.value = _state.value.copy(activeSwordModule = module)
        screenModelScope.launch {
            loadSwordEntry(module, _state.value.activeDate)
        }
    }

    private suspend fun loadSwordEntry(module: SwordModuleConfig, date: LocalDate) {
        val mm = date.monthNumber.toString().padStart(2, '0')
        val dd = date.dayOfMonth.toString().padStart(2, '0')
        val key = "$mm.$dd"

        val body = withContext(Dispatchers.Default) {
            swordManager.lookupDictionary(module.moduleName, key).ifBlank {
                swordManager.lookupDictionary(module.moduleName, "$mm/$dd")
            }
        }

        if (body.isNotBlank()) {
            _state.value = _state.value.copy(
                activeDate = date,
                todayDevotional = Devotional(
                    title = module.description.ifBlank { module.moduleName },
                    body = body,
                    publishDate = "$mm.$dd (${date.month.name.lowercase().replaceFirstChar { it.uppercase() }} ${date.dayOfMonth})",
                    author = module.moduleName,
                ),
                isLoading = false,
            )
        } else {
            _state.value = _state.value.copy(
                activeDate = date,
                isLoading = false,
            )
        }
    }

    fun select(devotional: Devotional) {
        _state.value = _state.value.copy(selectedDevotional = devotional)
    }

    fun clearSelection() {
        _state.value = _state.value.copy(selectedDevotional = null)
    }

    fun goToToday() {
        val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
        val swordMod = _state.value.activeSwordModule
        if (swordMod != null) {
            screenModelScope.launch { loadSwordEntry(swordMod, today) }
        }
    }

    fun selectMonthDay(month: Int, day: Int) {
        val year = _state.value.activeDate.year
        val target = runCatching { LocalDate(year, month, day) }.getOrDefault(_state.value.activeDate)
        val swordMod = _state.value.activeSwordModule
        if (swordMod != null) {
            screenModelScope.launch { loadSwordEntry(swordMod, target) }
        }
    }

    fun previousDay() {
        val s = _state.value
        val swordMod = s.activeSwordModule
        if (swordMod != null) {
            val prevDate = s.activeDate.minus(DatePeriod(days = 1))
            screenModelScope.launch { loadSwordEntry(swordMod, prevDate) }
            return
        }
        val newIndex = s.currentDateIndex + 1
        if (newIndex < s.allDevotionals.size) {
            _state.value = s.copy(
                currentDateIndex = newIndex,
                todayDevotional = s.allDevotionals[newIndex],
            )
        }
    }

    fun nextDay() {
        val s = _state.value
        val swordMod = s.activeSwordModule
        if (swordMod != null) {
            val nextDate = s.activeDate.plus(DatePeriod(days = 1))
            screenModelScope.launch { loadSwordEntry(swordMod, nextDate) }
            return
        }
        val newIndex = s.currentDateIndex - 1
        if (newIndex >= 0) {
            _state.value = s.copy(
                currentDateIndex = newIndex,
                todayDevotional = s.allDevotionals[newIndex],
            )
        }
    }

    fun refresh() {
        screenModelScope.launch {
            _state.value = _state.value.copy(isLoading = true)
            try {
                devotionalRepo.syncDevotionals()
            } catch (_: Exception) {
                // Ignore sync errors
            }
            val swordMods = withContext(Dispatchers.Default) {
                swordManager.loadModules()
                swordManager.getDevotionalModules().values.toList()
            }
            if (swordMods.isNotEmpty()) {
                val active = _state.value.activeSwordModule ?: swordMods.first()
                _state.value = _state.value.copy(swordModules = swordMods, activeSwordModule = active)
                loadSwordEntry(active, _state.value.activeDate)
            } else {
                _state.value = _state.value.copy(isLoading = false)
            }
        }
    }
}
