package com.adventdigital.hisword.ui.screens.study

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.russhwolf.settings.Settings
import com.adventdigital.hisword.data.repository.HistoryRepository
import org.koin.compose.koinInject

/**
 * Reading Statistics & Daily Goals Screen (PS.9):
 * - Daily chapter reading goal (persisted in Settings)
 * - Current streak, total chapters read, today's goal progress bar
 * - 7-day reading activity bar chart
 * - Most-read books breakdown
 */
class ReadingStatsScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val historyRepo: HistoryRepository = koinInject()
        val settings: Settings = koinInject()

        var dailyGoal by remember { mutableStateOf(settings.getInt("reading_daily_goal_chapters", 3)) }
        val streakDays = remember { historyRepo.getCurrentStreakDays() }
        val allHistory = remember { historyRepo.getRecentHistory(1000) }
        val weeklyData = remember { historyRepo.getLast7DaysCounts() }
        val mostRead = remember { historyRepo.getMostReadBooks(8) }
        val todayCount = weeklyData.lastOrNull()?.second ?: 0
        val maxWeekly = weeklyData.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Reading Stats & Goals") },
                    navigationIcon = {
                        TextButton(onClick = { navigator.pop() }) { Text("\u2190") }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                )
            },
        ) { padding ->
            LazyColumn(
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Summary cards
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SummaryCard("Streak", "$streakDays d", Modifier.weight(1f))
                        SummaryCard("Today", "$todayCount / $dailyGoal ch", Modifier.weight(1f))
                        SummaryCard("Total", "${allHistory.size} ch", Modifier.weight(1f))
                    }
                }

                // Daily goal slider & progress
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Daily Goal: $dailyGoal chapter${if (dailyGoal == 1) "" else "s"} / day", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            LinearProgressIndicator(
                                progress = { (todayCount.toFloat() / dailyGoal.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Slider(
                                value = dailyGoal.toFloat(),
                                onValueChange = { v ->
                                    dailyGoal = v.toInt().coerceIn(1, 15)
                                    settings.putInt("reading_daily_goal_chapters", dailyGoal)
                                },
                                valueRange = 1f..15f,
                                steps = 13,
                            )
                        }
                    }
                }

                // 7-day bar chart
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Last 7 Days", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = Modifier.fillMaxWidth().height(120.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.Bottom,
                            ) {
                                weeklyData.forEach { (dayLabel, count) ->
                                    val frac = (count.toFloat() / maxWeekly.toFloat()).coerceIn(0.06f, 1f)
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                                        Text("$count", style = MaterialTheme.typography.labelSmall)
                                        Spacer(Modifier.height(4.dp))
                                        Box(
                                            modifier = Modifier
                                                .width(24.dp)
                                                .height((80 * frac).dp)
                                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                                .background(if (count > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(dayLabel, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }

                // Most read books
                if (mostRead.isNotEmpty()) {
                    item {
                        Text("Most Read Books", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    items(mostRead, key = { it.bookId }) { stat ->
                        ListItem(
                            headlineContent = { Text(stat.bookName) },
                            trailingContent = { Text("${stat.readCount} chapters", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
