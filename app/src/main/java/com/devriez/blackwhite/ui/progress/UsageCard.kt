package com.devriez.blackwhite.ui.progress

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.devriez.blackwhite.BlackWhiteSettings
import com.devriez.blackwhite.data.model.SystemUsageSnapshot
import com.devriez.blackwhite.ui.components.SectionCard
import com.devriez.blackwhite.util.averageUsageOnDays
import com.devriez.blackwhite.util.averageUsageOnMeasuredDays
import com.devriez.blackwhite.util.bestBaselineDailyUsage
import com.devriez.blackwhite.util.buildCompletedProgressDays
import com.devriez.blackwhite.util.formatDuration
import com.devriez.blackwhite.util.isSystemAppPackage
import com.devriez.blackwhite.util.maxMergedWith
import com.devriez.blackwhite.util.measuredUsageEpochDays
import com.devriez.blackwhite.util.toDisplayedMinuteMillis
import com.devriez.blackwhite.util.totalUsageByPackage
import com.devriez.blackwhite.util.withDailyFallback
import java.time.LocalDate
import java.util.concurrent.TimeUnit

@Composable
fun UsageCard(
    settings: BlackWhiteSettings,
    appLabels: Map<String, String>,
    systemUsage: SystemUsageSnapshot,
    usageStatsGranted: Boolean,
    firstLaunchPreview: Boolean,
    detailed: Boolean,
    nowMillis: Long,
    candidateNotice: String,
    onOpenDetails: () -> Unit,
    onOpenPro: () -> Unit,
    onCandidateChange: (String, Boolean) -> Unit,
    onOpenUsageAccess: () -> Unit
) {
    val todayUsage = settings.usageToday.maxMergedWith(systemUsage.today)
    val selectedToday = settings.selectedPackages.sumOf { todayUsage[it] ?: 0L }
    val selectedYesterday = settings.selectedPackages.sumOf { settings.usageYesterday[it] ?: 0L }
    val baselineDailyUsage = bestBaselineDailyUsage(
        selectedPackages = settings.selectedPackages,
        storedDailyUsage = settings.baselineDailyUsage,
        liveDailyUsage = systemUsage.beforeInstallDailyUsage
    )
    val baselineUsage = when {
        baselineDailyUsage.isNotEmpty() -> baselineDailyUsage.totalUsageByPackage()
        settings.baselineUsage.isNotEmpty() -> settings.baselineUsage
        else -> systemUsage.beforeInstallUsage
    }
    val chartDailyUsage = systemUsage.last7DaysDaily.withDailyFallback(settings.usageHistory)
    val progressDays = buildCompletedProgressDays(
        selectedPackages = settings.selectedPackages,
        baselineDailyUsage = baselineDailyUsage,
        dailyUsage = chartDailyUsage,
        appInstallEpochDay = systemUsage.appInstallEpochDay
    )
    val baselineMeasuredEpochDays = measuredUsageEpochDays(settings.selectedPackages, baselineDailyUsage)
    val selectedBaselineDaily = averageUsageOnDays(
        selectedPackages = settings.selectedPackages,
        dailyUsage = baselineDailyUsage,
        totalUsage = baselineUsage,
        days = baselineMeasuredEpochDays
    )
    val selectedAfterDaily = if (progressDays.isNotEmpty()) {
        progressDays.sumOf { it.duration } / progressDays.size
    } else {
        0L
    }
    val baselineMeasuredDays = baselineMeasuredEpochDays.size
    val displayedBaselineDaily = selectedBaselineDaily.toDisplayedMinuteMillis()
    val displayedAfterDaily = selectedAfterDaily.toDisplayedMinuteMillis()
    val averageDelta = displayedBaselineDaily - displayedAfterDaily
    val averageSaved = averageDelta.coerceAtLeast(0L)
    val candidatePackages = appLabels.keys
        .filterNot { it.isSystemAppPackage() }
        .toSet()
    val currentTopCandidates = todayUsage
        .filterKeys { it !in settings.selectedPackages && it in candidatePackages }
        .filterValues { it >= 60_000L }
        .entries
        .sortedByDescending { it.value }
        .take(5)
    val historicalTopCandidates = baselineUsage.keys
        .filter { it !in settings.selectedPackages && it in candidatePackages }
        .mapNotNull { packageName ->
            val duration = averageUsageOnMeasuredDays(setOf(packageName), baselineDailyUsage, baselineUsage)
            if (duration >= TimeUnit.MINUTES.toMillis(5)) packageName to duration else null
        }
        .sortedByDescending { it.second }
        .take(5)
    val currentCandidatePairs = currentTopCandidates.map { it.key to it.value }
    val topCandidates = historicalTopCandidates.ifEmpty { currentCandidatePairs }
    var pinnedCandidates by remember { mutableStateOf<List<Pair<String, Long>>>(emptyList()) }
    var candidatesExpanded by remember { mutableStateOf(false) }
    LaunchedEffect(detailed, topCandidates) {
        if (!detailed) {
            pinnedCandidates = emptyList()
            candidatesExpanded = false
        } else if (pinnedCandidates.isEmpty()) {
            pinnedCandidates = topCandidates
        }
    }
    val displayedCandidates = if (detailed && pinnedCandidates.isNotEmpty()) pinnedCandidates else topCandidates
    val summaryText = if (settings.selectedPackages.isEmpty()) {
        "Выбери приложения, и ScrollLess начнет считать время в них."
    } else if (firstLaunchPreview && usageStatsGranted && selectedBaselineDaily > 0L) {
        "История подключена.\n\nВы можете посмотреть, сколько выбранные приложения использовались до ScrollLess. Статистику \"После\" сейчас собираем."
    } else if (firstLaunchPreview && usageStatsGranted) {
        "История подключена. Выбери приложения, чтобы увидеть их использование до ScrollLess."
    } else if (firstLaunchPreview) {
        "Подключи историю Android, чтобы увидеть прогресс."
    } else if (usageStatsGranted && selectedBaselineDaily > 0L && selectedAfterDaily > 0L && averageDelta >= 0L) {
        "С подключенным ScrollLess выбранные приложения используются в среднем на ${averageSaved.formatDuration()} меньше в день. Это примерно ${(averageDelta * 7L).formatDuration()} в неделю."
    } else if (usageStatsGranted && selectedBaselineDaily > 0L && selectedAfterDaily > 0L) {
        "Сейчас выбранные приложения используются на ${(-averageDelta).formatDuration()} больше старой нормы."
    } else if (usageStatsGranted && selectedBaselineDaily > 0L && selectedAfterDaily <= 0L) {
        "Ниже видно, сколько выбранные приложения использовались до ScrollLess. Статистику после этого пока собираем."
    } else if (usageStatsGranted && (selectedToday > 0L || selectedYesterday > 0L)) {
        "ScrollLess уже считает время в выбранных приложениях. Сравнение с прошлой привычкой появится после накопления первых данных."
    } else if (usageStatsGranted) {
        "История подключена. Когда появятся первые данные по выбранным приложениям, ScrollLess покажет, стали ли они забирать меньше времени."
    } else {
        "Подключи историю Android, чтобы увидеть прогресс."
    }

    val hasComparison = usageStatsGranted && selectedBaselineDaily > 0L && progressDays.isNotEmpty()
    if (!detailed) {
        val compare = hasComparison && displayedBaselineDaily > 0L
        val headline = when {
            settings.selectedPackages.isEmpty() -> "Выбери приложения"
            !usageStatsGranted -> "Подключи историю"
            !compare -> selectedToday.formatDuration()
            averageDelta > 0 -> "−${averageSaved.formatDuration()} в день"
            averageDelta < 0 -> "+${(-averageDelta).formatDuration()} в день"
            else -> "Без изменений"
        }
        val caption = when {
            settings.selectedPackages.isEmpty() -> "Настройки → Отслеживаемые приложения"
            !usageStatsGranted -> "Посмотри, как изменилось время в приложениях"
            compare -> "В среднем в выбранных приложениях"
            else -> "Сегодня в выбранных приложениях"
        }
        Card(
            onClick = if (usageStatsGranted || settings.selectedPackages.isEmpty()) onOpenDetails else onOpenUsageAccess,
            colors = CardDefaults.cardColors(containerColor = Color(0xFFE6EBDD)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                Modifier.fillMaxWidth().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Твой прогресс", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                }
                Text(
                    headline,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF304626)
                )
                Text(caption, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF485642))
                if (compare) {
                    Spacer(Modifier.height(6.dp))
                    androidx.compose.material3.HorizontalDivider(color = Color(0xFFC1CBB7))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Было ${displayedBaselineDaily.formatDuration()}", Modifier.weight(1f))
                        Text("→", Modifier.padding(horizontal = 8.dp))
                        Text("Сейчас ${displayedAfterDaily.formatDuration()}", Modifier.weight(1f))
                    }
                }
            }
        }
        return
    }

    val timeline: @Composable () -> Unit = {
        TodayTimelineCard(selectedToday, systemUsage.todayIntervals, settings, appLabels, nowMillis)
        WeeklyUsageChart(chartDailyUsage, settings.selectedPackages, nowMillis)
    }

    SectionCard {
        if (!usageStatsGranted) {
            Text(
                summaryText,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF444444)
            )
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onOpenUsageAccess,
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color(0xFFFFF1B8),
                    contentColor = Color(0xFF222222)
                ),
                border = BorderStroke(1.dp, Color(0xFFE0A800))
            ) {
                Text("Подключить историю")
            }
        } else {
            if (!hasComparison || displayedBaselineDaily <= 0L) {
                Text(
                    summaryText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF444444)
                )
            } else {
                UsageDashboard(
                    baselineAverageDaily = displayedBaselineDaily,
                    selectedAfterDaily = displayedAfterDaily,
                    averageDelta = averageDelta,
                    baselineMeasuredDays = baselineMeasuredDays,
                    timeline = timeline,
                    trackedAppsContent = {
                        ProgressTable(
                            settings = settings,
                            appLabels = appLabels,
                            baselineUsage = baselineUsage,
                            baselineDailyUsage = baselineDailyUsage,
                            baselineMeasuredDays = baselineMeasuredEpochDays,
                            dailyUsage = chartDailyUsage,
                            appInstallEpochDay = systemUsage.appInstallEpochDay
                        )
                    }
                )
            }
            if (settings.selectedPackages.isNotEmpty() && (!hasComparison || displayedBaselineDaily <= 0L)) {
                Spacer(Modifier.height(16.dp))
                timeline()
                Spacer(Modifier.height(20.dp))
                Text("По приложениям", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                ProgressTable(
                    settings = settings,
                    appLabels = appLabels,
                    baselineUsage = baselineUsage,
                    baselineDailyUsage = baselineDailyUsage,
                    baselineMeasuredDays = baselineMeasuredEpochDays,
                    dailyUsage = chartDailyUsage,
                    appInstallEpochDay = systemUsage.appInstallEpochDay
                )
            }
            if (displayedCandidates.isNotEmpty()) {
                Spacer(Modifier.height(26.dp))
                SectionHeaderRow(
                    title = "На какие еще приложения уходит время",
                    expanded = candidatesExpanded,
                    onClick = { candidatesExpanded = !candidatesExpanded }
                )
                if (candidatesExpanded) {
                    Spacer(Modifier.height(8.dp))
                    if (candidateNotice.isNotBlank()) {
                        Text(
                            candidateNotice,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF8A6D00)
                        )
                        Spacer(Modifier.height(8.dp))
                        if (!settings.isPro && settings.selectedPackages.size >= BlackWhiteSettings.FREE_APP_LIMIT) {
                            OutlinedButton(onClick = onOpenPro) {
                                Text("Снять лимит")
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        displayedCandidates.forEach { entry ->
                            CandidateRow(
                                label = appLabels[entry.first] ?: entry.first,
                                duration = entry.second,
                                checked = settings.selectedPackages.contains(entry.first),
                                onCheckedChange = { checked -> onCandidateChange(entry.first, checked) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeaderRow(
    title: String,
    expanded: Boolean,
    onClick: () -> Unit,
    fontWeight: FontWeight = FontWeight.SemiBold
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = fontWeight
        )
        Icon(
            imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
            contentDescription = null
        )
    }
}
