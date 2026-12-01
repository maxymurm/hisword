package com.adventdigital.hisword.ui.screens.readingplan

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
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
import com.adventdigital.hisword.domain.model.ReadingPlan
import com.adventdigital.hisword.domain.model.ReadingPlanDay
import com.adventdigital.hisword.domain.model.ReadingPlanProgress
import com.adventdigital.hisword.domain.repository.ReadingPlanRepository
import com.adventdigital.hisword.ui.screens.bible.BibleReaderScreen
import com.adventdigital.hisword.util.Ari
import com.adventdigital.hisword.util.DailyReminderScheduler
import com.adventdigital.hisword.util.PassageReferenceParser
import com.russhwolf.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import org.koin.compose.koinInject
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

@Serializable
private data class CustomImportedPlan(
    val id: Long,
    val title: String,
    val description: String = "",
    val days: List<String>, // e.g. ["Gen 1-2; Matt 1", "Gen 3-4; Matt 2"]
)

/**
 * Full Reading Plans Engine (RD.1 + AB.8 — AndroidBible Parity):
 * - Persisted `startDate` & per-segment reading progress across restarts (`Settings` + `ReadingPlanRepository`)
 * - Go to Today, Go to First Unread, Catch Me Up (schedule shift), Set Start Date, Restart Plan, Delete Custom Plan
 * - Dual Actual % vs Target % schedule indicator ("On schedule" / "Ahead by X%" / "Behind by X%")
 * - Individual checkboxes per passage segment + Uncheck + "Mark Read Up To Here"
 * - Custom JSON reading plan import & Daily Reminder toggle
 */
class ReadingPlanScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = rememberScreenModel { ReadingPlanScreenModel() }
        val state by screenModel.state.collectAsState()
        val reminderScheduler: DailyReminderScheduler = koinInject()
        var reminderOn by remember { mutableStateOf(reminderScheduler.isReminderEnabled()) }
        var showImportDialog by remember { mutableStateOf(false) }
        var showStartDateDialog by remember { mutableStateOf(false) }
        var showConfirmRestart by remember { mutableStateOf(false) }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(state.selectedPlan?.title ?: "Reading Plans") },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                    navigationIcon = {
                        IconButton(onClick = {
                            if (state.selectedPlan != null) screenModel.goBack() else navigator.pop()
                        }) {
                            Text("\u2190", style = MaterialTheme.typography.titleLarge)
                        }
                    },
                    actions = {
                        if (state.selectedPlan == null) {
                            TextButton(onClick = {
                                if (reminderOn) {
                                    reminderScheduler.cancelDailyReminder()
                                    reminderOn = false
                                } else {
                                    reminderScheduler.scheduleDailyReminder(7, 30, "HisWord Reading Plan", "Time for today's Bible reading!")
                                    reminderOn = true
                                }
                            }) { Text(if (reminderOn) "\uD83D\uDD14 On" else "\uD83D\uDD15") }
                            TextButton(onClick = { showImportDialog = true }) { Text("+ Import") }
                        } else {
                            TextButton(onClick = { showConfirmRestart = true }) { Text("Reset") }
                            val plan = state.selectedPlan!!
                            if (plan.id <= -1000L) {
                                TextButton(onClick = { screenModel.deleteCustomPlan(plan.id) }) {
                                    Text("Delete", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    },
                )
            },
        ) { padding ->
            if (state.isLoading) {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (state.selectedPlan != null) {
                PlanDetailContent(
                    plan = state.selectedPlan!!,
                    days = state.days,
                    completedSegments = state.completedSegments,
                    startDate = state.activeStartDate,
                    onToggleSegment = { dayNum, segIdx -> screenModel.toggleSegment(dayNum, segIdx) },
                    onMarkUpToDay = { dayNum -> screenModel.markReadUpToDay(dayNum) },
                    onCatchMeUp = { screenModel.catchMeUp() },
                    onPickStartDate = { showStartDateDialog = true },
                    onNavigateToReading = { ari -> navigator.push(BibleReaderScreen(initialAri = ari)) },
                    modifier = Modifier.padding(padding),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.padding(padding).fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.plans, key = { it.id }) { plan ->
                        ReadingPlanCard(
                            plan = plan,
                            completedDays = state.planProgress[plan.id] ?: 0,
                            onClick = { screenModel.selectPlan(plan) },
                        )
                    }
                }
            }
        }

        if (showImportDialog) {
            var title by remember { mutableStateOf("") }
            var passagesLines by remember { mutableStateOf("Gen 1:1; Matt 1:1\nGen 2:1; Matt 2:1\nGen 3:1; Matt 3:1") }
            AlertDialog(
                onDismissRequest = { showImportDialog = false },
                title = { Text("Import Custom Reading Plan") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text("Plan Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = passagesLines,
                            onValueChange = { passagesLines = it },
                            label = { Text("One day per line (separate segments with ;)") },
                            minLines = 4,
                            maxLines = 8,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val lines = passagesLines.lines().map { it.trim() }.filter { it.isNotEmpty() }
                            if (title.isNotBlank() && lines.isNotEmpty()) {
                                screenModel.importCustomPlan(title.trim(), lines)
                            }
                            showImportDialog = false
                        },
                        enabled = title.isNotBlank(),
                    ) { Text("Import") }
                },
                dismissButton = {
                    TextButton(onClick = { showImportDialog = false }) { Text("Cancel") }
                },
            )
        }

        if (showStartDateDialog) {
            var offsetDays by remember { mutableStateOf(0f) }
            val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
            val previewDate = today.plus(DatePeriod(days = offsetDays.toInt()))
            AlertDialog(
                onDismissRequest = { showStartDateDialog = false },
                title = { Text("Set Plan Start Date") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Start Date: $previewDate", fontWeight = FontWeight.Bold)
                        Slider(value = offsetDays, onValueChange = { offsetDays = it }, valueRange = -60f..30f)
                        Text("Slide left for earlier start date, right for future start.", style = MaterialTheme.typography.bodySmall)
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        screenModel.setStartDate(previewDate)
                        showStartDateDialog = false
                    }) { Text("Set Date") }
                },
                dismissButton = {
                    TextButton(onClick = { showStartDateDialog = false }) { Text("Cancel") }
                },
            )
        }

        if (showConfirmRestart) {
            AlertDialog(
                onDismissRequest = { showConfirmRestart = false },
                title = { Text("Restart Plan?") },
                text = { Text("This clears all checkmarks for this plan and sets today as Day 1.") },
                confirmButton = {
                    Button(
                        onClick = {
                            screenModel.restartActivePlan()
                            showConfirmRestart = false
                        },
                    ) { Text("Restart") }
                },
                dismissButton = {
                    TextButton(onClick = { showConfirmRestart = false }) { Text("Cancel") }
                },
            )
        }
    }
}

@Composable
fun ReadingPlanCard(
    plan: ReadingPlan,
    completedDays: Int = 0,
    onClick: () -> Unit = {},
) {
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = plan.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (!plan.description.isNullOrEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(text = plan.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(10.dp))
            val ratio = if (plan.totalDays > 0) (completedDays.toFloat() / plan.totalDays).coerceIn(0f, 1f) else 0f
            LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(4.dp))
            Text("$completedDays / ${plan.totalDays} days (${(ratio * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun PlanDetailContent(
    plan: ReadingPlan,
    days: List<ReadingPlanDay>,
    completedSegments: Set<String>,
    startDate: LocalDate,
    onToggleSegment: (dayNum: Int, segIdx: Int) -> Unit,
    onMarkUpToDay: (dayNum: Int) -> Unit,
    onCatchMeUp: () -> Unit,
    onPickStartDate: () -> Unit,
    onNavigateToReading: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
    val todayDayNum = (startDate.daysUntil(today) + 1).coerceIn(1, plan.totalDays.coerceAtLeast(1))

    val allSegmentKeys = remember(days) {
        days.flatMap { d ->
            val count = parseAriList(d.ariRanges).size.coerceAtLeast(1)
            (0 until count).map { idx -> "${d.dayNumber}:$idx" }
        }
    }
    val totalSegments = allSegmentKeys.size.coerceAtLeast(1)
    val doneSegments = allSegmentKeys.count { it in completedSegments }
    val actualPct = (doneSegments * 100f) / totalSegments
    val targetPct = ((todayDayNum.toFloat() / plan.totalDays.coerceAtLeast(1)) * 100f).coerceIn(0f, 100f)
    val deltaPct = actualPct - targetPct
    val scheduleText = when {
        deltaPct >= 2f -> "Ahead by ${deltaPct.toInt()}%"
        deltaPct <= -2f -> "Behind by ${(-deltaPct).toInt()}%"
        else -> "On schedule"
    }

    val firstUnreadIdx = remember(days, completedSegments) {
        days.indexOfFirst { d ->
            val count = parseAriList(d.ariRanges).size.coerceAtLeast(1)
            (0 until count).any { idx -> "${d.dayNumber}:$idx" !in completedSegments }
        }.coerceAtLeast(0)
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Actual: ${actualPct.toInt()}%", fontWeight = FontWeight.Bold)
                        Text("Target: ${targetPct.toInt()}% (Day $todayDayNum)", style = MaterialTheme.typography.labelLarge)
                    }
                    LinearProgressIndicator(progress = { (actualPct / 100f).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                    Text(
                        "$scheduleText · Started $startDate",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilledTonalButton(onClick = {
                            val idx = days.indexOfFirst { it.dayNumber == todayDayNum }.coerceAtLeast(0)
                            scope.launch { listState.animateScrollToItem(idx + 1) }
                        }) { Text("Today") }
                        FilledTonalButton(onClick = {
                            scope.launch { listState.animateScrollToItem(firstUnreadIdx + 1) }
                        }) { Text("First Unread") }
                        FilledTonalButton(onClick = onCatchMeUp) { Text("Catch Me Up") }
                        OutlinedButton(onClick = onPickStartDate) { Text("Start Date") }
                    }
                }
            }
        }

        items(days, key = { it.id }) { day ->
            val aris = remember(day.ariRanges) { parseAriList(day.ariRanges) }
            val segCount = aris.size.coerceAtLeast(1)
            val allDone = (0 until segCount).all { idx -> "${day.dayNumber}:$idx" in completedSegments }
            val dayDate = startDate.plus(DatePeriod(days = day.dayNumber - 1))
            val isToday = day.dayNumber == todayDayNum

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = when {
                        allDone -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                        isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        else -> MaterialTheme.colorScheme.surfaceContainerLow
                    },
                ),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Day ${day.dayNumber}${if (isToday) " · Today" else ""} ($dayDate)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                            if (!day.title.isNullOrBlank()) {
                                Text(day.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        TextButton(
                            onClick = { onMarkUpToDay(day.dayNumber) },
                            contentPadding = PaddingValues(horizontal = 6.dp),
                        ) { Text("Read up to here", style = MaterialTheme.typography.labelSmall) }
                    }

                    if (aris.isEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = "${day.dayNumber}:0" in completedSegments,
                                onCheckedChange = { onToggleSegment(day.dayNumber, 0) },
                            )
                            Text(day.title ?: "Day ${day.dayNumber} Reading", style = MaterialTheme.typography.bodyMedium)
                        }
                    } else {
                        aris.forEachIndexed { idx, ari ->
                            val segDone = "${day.dayNumber}:$idx" in completedSegments
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = segDone,
                                    onCheckedChange = { onToggleSegment(day.dayNumber, idx) },
                                )
                                AssistChip(
                                    onClick = { onNavigateToReading(ari) },
                                    label = { Text(Ari.referenceString(ari)) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun parseAriList(ariRangesJson: String): List<Int> {
    return try {
        val arr = Json.parseToJsonElement(ariRangesJson).jsonArray
        arr.mapNotNull { el ->
            val raw = el.jsonPrimitive.content
            raw.toIntOrNull() ?: PassageReferenceParser.parse(raw)?.startAri
        }
    } catch (_: Exception) {
        ariRangesJson.split(",", ";")
            .mapNotNull { token ->
                val t = token.trim()
                t.toIntOrNull() ?: PassageReferenceParser.parse(t)?.startAri
            }
    }
}

data class ReadingPlanState(
    val plans: List<ReadingPlan> = emptyList(),
    val selectedPlan: ReadingPlan? = null,
    val days: List<ReadingPlanDay> = emptyList(),
    val progress: List<ReadingPlanProgress> = emptyList(),
    val completedSegments: Set<String> = emptySet(),
    val activeStartDate: LocalDate = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date,
    val planProgress: Map<Long, Int> = emptyMap(),
    val isLoading: Boolean = true,
)

class ReadingPlanScreenModel : ScreenModel, KoinComponent {

    private val repo: ReadingPlanRepository by inject()
    private val settings: Settings by inject()
    private val json = Json { ignoreUnknownKeys = true }

    private val _state = MutableStateFlow(ReadingPlanState())
    val state: StateFlow<ReadingPlanState> = _state.asStateFlow()

    init {
        loadPlans()
    }

    private fun loadPlans() {
        screenModelScope.launch {
            repo.getReadingPlans().collect { dbPlans ->
                val custom = loadCustomPlans().map { cp ->
                    ReadingPlan(
                        id = cp.id,
                        title = cp.title,
                        description = cp.description.ifBlank { "${cp.days.size}-day custom reading plan" },
                        totalDays = cp.days.size,
                    )
                }
                val combined = (if (dbPlans.isNotEmpty()) dbPlans else (builtInStarterPlans() + com.adventdigital.hisword.data.andbible.ReadingPlanCatalog.SEVEN_CLASSIC_PLANS)) + custom
                val progressMap = combined.associate { p -> p.id to countCompletedDays(p.id) }
                _state.value = _state.value.copy(
                    plans = combined,
                    planProgress = progressMap,
                    isLoading = false,
                )
            }
        }
    }

    fun selectPlan(plan: ReadingPlan) {
        val savedStart = loadStartDate(plan.id)
        val savedSegments = loadSegments(plan.id)
        _state.value = _state.value.copy(
            selectedPlan = plan,
            activeStartDate = savedStart,
            completedSegments = savedSegments,
            isLoading = true,
        )

        val customPlan = loadCustomPlans().firstOrNull { it.id == plan.id }
        if (customPlan != null) {
            val customDays = customPlan.days.mapIndexed { idx, line ->
                val aris = line.split(";").mapNotNull { PassageReferenceParser.parse(it.trim())?.startAri }
                ReadingPlanDay(
                    id = plan.id * 1000L - (idx + 1),
                    readingPlanId = plan.id,
                    dayNumber = idx + 1,
                    title = line,
                    ariRanges = aris.joinToString(",", prefix = "[", postfix = "]"),
                )
            }
            _state.value = _state.value.copy(days = customDays, isLoading = false)
            return
        }

        if (plan.id <= -10L && plan.id > -1000L) {
            _state.value = _state.value.copy(
                days = com.adventdigital.hisword.data.andbible.ReadingPlanCatalog.buildDaysForClassicPlan(plan.id),
                isLoading = false,
            )
            return
        }

        if (plan.id < 0L) {
            _state.value = _state.value.copy(days = builtInDaysFor(plan.id), isLoading = false)
            return
        }

        screenModelScope.launch {
            repo.getDays(plan.id).collect { days ->
                _state.value = _state.value.copy(days = days, isLoading = false)
            }
        }
    }

    fun toggleSegment(dayNumber: Int, segIndex: Int) {
        val plan = _state.value.selectedPlan ?: return
        val key = "$dayNumber:$segIndex"
        val next = _state.value.completedSegments.toMutableSet()
        if (key in next) next.remove(key) else next.add(key)
        saveSegments(plan.id, next)
        updatePlanCounts(plan.id, next)

        // Also mirror to DB repository when online/DB-backed plan
        if (plan.id > 0L && key in next) {
            val dayObj = _state.value.days.firstOrNull { it.dayNumber == dayNumber }
            if (dayObj != null) {
                screenModelScope.launch { runCatching { repo.markDayComplete(plan.id, dayObj.id) } }
            }
        }
    }

    fun markReadUpToDay(targetDay: Int) {
        val plan = _state.value.selectedPlan ?: return
        val next = _state.value.completedSegments.toMutableSet()
        _state.value.days.filter { it.dayNumber <= targetDay }.forEach { d ->
            val count = parseAriList(d.ariRanges).size.coerceAtLeast(1)
            for (idx in 0 until count) {
                next.add("${d.dayNumber}:$idx")
            }
        }
        saveSegments(plan.id, next)
        updatePlanCounts(plan.id, next)
    }

    fun catchMeUp() {
        val plan = _state.value.selectedPlan ?: return
        val firstUnreadDay = _state.value.days.firstOrNull { d ->
            val count = parseAriList(d.ariRanges).size.coerceAtLeast(1)
            (0 until count).any { idx -> "${d.dayNumber}:$idx" !in _state.value.completedSegments }
        }?.dayNumber ?: 1
        val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
        val shiftedStart = today.minus(DatePeriod(days = firstUnreadDay - 1))
        setStartDate(shiftedStart)
    }

    fun setStartDate(date: LocalDate) {
        val plan = _state.value.selectedPlan ?: return
        settings.putString("rplan_start_${plan.id}", date.toString())
        _state.value = _state.value.copy(activeStartDate = date)
    }

    fun restartActivePlan() {
        val plan = _state.value.selectedPlan ?: return
        val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
        settings.putString("rplan_start_${plan.id}", today.toString())
        saveSegments(plan.id, emptySet())
        _state.value = _state.value.copy(activeStartDate = today, completedSegments = emptySet())
        updatePlanCounts(plan.id, emptySet())
    }

    fun importCustomPlan(title: String, dayLines: List<String>) {
        val existing = loadCustomPlans().toMutableList()
        val nextId = (existing.minOfOrNull { it.id } ?: -1000L) - 1L
        existing.add(CustomImportedPlan(id = nextId, title = title, days = dayLines))
        settings.putString("rplan_custom_json", json.encodeToString(existing))
        loadPlans()
    }

    fun deleteCustomPlan(planId: Long) {
        val remaining = loadCustomPlans().filterNot { it.id == planId }
        settings.putString("rplan_custom_json", json.encodeToString(remaining))
        settings.remove("rplan_segments_$planId")
        settings.remove("rplan_start_$planId")
        goBack()
        loadPlans()
    }

    fun goBack() {
        _state.value = _state.value.copy(selectedPlan = null, days = emptyList())
    }

    private fun updatePlanCounts(planId: Long, segments: Set<String>) {
        val daysDone = segments.mapNotNull { it.substringBefore(':').toIntOrNull() }.toSet().size
        val nextMap = _state.value.planProgress.toMutableMap()
        nextMap[planId] = daysDone
        _state.value = _state.value.copy(completedSegments = segments, planProgress = nextMap)
    }

    private fun loadStartDate(planId: Long): LocalDate {
        val raw = settings.getString("rplan_start_$planId", "")
        return runCatching { LocalDate.parse(raw) }.getOrElse {
            val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
            settings.putString("rplan_start_$planId", today.toString())
            today
        }
    }

    private fun loadSegments(planId: Long): Set<String> {
        val raw = settings.getString("rplan_segments_$planId", "")
        if (raw.isBlank()) return emptySet()
        return raw.split(",").filter { it.isNotBlank() }.toSet()
    }

    private fun saveSegments(planId: Long, segments: Set<String>) {
        settings.putString("rplan_segments_$planId", segments.joinToString(","))
    }

    private fun countCompletedDays(planId: Long): Int {
        return loadSegments(planId).mapNotNull { it.substringBefore(':').toIntOrNull() }.toSet().size
    }

    private fun loadCustomPlans(): List<CustomImportedPlan> {
        val raw = settings.getString("rplan_custom_json", "")
        if (raw.isBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<CustomImportedPlan>>(raw) }.getOrDefault(emptyList())
    }

    private fun builtInStarterPlans(): List<ReadingPlan> = listOf(
        ReadingPlan(
            id = -1L,
            title = "Proverbs in 31 Days",
            description = "Read one chapter of Proverbs each day for a month of wisdom.",
            totalDays = 31,
        ),
        ReadingPlan(
            id = -2L,
            title = "Gospel of John in 21 Days",
            description = "Walk through the Gospel of John chapter by chapter.",
            totalDays = 21,
        ),
        ReadingPlan(
            id = -3L,
            title = "Psalms & Gospels (30 Days)",
            description = "Two daily readings: a Psalm and a Gospel chapter.",
            totalDays = 30,
        ),
    )

    private fun builtInDaysFor(planId: Long): List<ReadingPlanDay> = when (planId) {
        -1L -> (1..31).map { ch ->
            ReadingPlanDay(
                id = -1000L - ch,
                readingPlanId = -1L,
                dayNumber = ch,
                title = "Proverbs $ch",
                ariRanges = "[${Ari.encode(20, ch, 1)}]",
            )
        }
        -2L -> (1..21).map { ch ->
            ReadingPlanDay(
                id = -2000L - ch,
                readingPlanId = -2L,
                dayNumber = ch,
                title = "John $ch",
                ariRanges = "[${Ari.encode(43, ch, 1)}]",
            )
        }
        else -> (1..30).map { d ->
            val psAri = Ari.encode(19, d, 1)
            val mtAri = Ari.encode(40, ((d - 1) % 28) + 1, 1)
            ReadingPlanDay(
                id = -3000L - d,
                readingPlanId = -3L,
                dayNumber = d,
                title = "Psalm $d & Matthew ${((d - 1) % 28) + 1}",
                ariRanges = "[$psAri,$mtAri]",
            )
        }
    }
}
