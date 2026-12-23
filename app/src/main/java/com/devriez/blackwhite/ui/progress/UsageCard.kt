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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.devriez.blackwhite.data.model.SystemUsageSnapshot
import com.devriez.blackwhite.domain.BlackWhiteSettings
import com.devriez.blackwhite.util.averageUsageOnDays
import com.devriez.blackwhite.util.averageUsageOnMeasuredDays
import com.devriez.blackwhite.util.bestBaselineDailyUsage
import com.devriez.blackwhite.util.completedUsage
import com.devriez.blackwhite.util.formatDuration
import com.devriez.blackwhite.util.isSystemAppPackage
import com.devriez.blackwhite.util.maxMergedWith
import com.devriez.blackwhite.util.measuredUsageEpochDays
import com.devriez.blackwhite.util.toDisplayedMinuteMillis
import com.devriez.blackwhite.util.totalUsageByPackage
import com.devriez.blackwhite.util.withDailyFallback
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlin.math.abs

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
    val today = LocalDate.now().toEpochDay()
    val installDay = systemUsage.appInstallEpochDay
    val history = if (settings.testStatsEnabled) emptyMap() else settings.usageHistory
    val chartDailyUsage = systemUsage.last7DaysDaily.filterKeys { it >= today - 6 }
        .withDailyFallback(history)
    val completed = completedUsage(
        settings.selectedPackages,
        chartDailyUsage,
        installDay,
        today,
        archivedDays = if (settings.testStatsEnabled) 0 else settings.archivedDays,
        archivedUsage = if (settings.testStatsEnabled) emptyMap() else settings.archivedUsage
    )
    val measuredDays = completed.days
    val totalUsage = completed.totals.values.sum()
    val baselineMeasuredEpochDays = measuredUsageEpochDays(settings.selectedPackages, baselineDailyUsage)
    val selectedBaselineDaily = averageUsageOnDays(
        selectedPackages = settings.selectedPackages,
        dailyUsage = baselineDailyUsage,
        totalUsage = baselineUsage,
        days = baselineMeasuredEpochDays
    )
    val selectedAfterDaily = totalUsage / measuredDays.coerceAtLeast(1)
    val totalDelta = selectedBaselineDaily * measuredDays - totalUsage
    val baselineMeasuredDays = baselineMeasuredEpochDays.size
    val displayedBaselineDaily = selectedBaselineDaily.toDisplayedMinuteMillis()
    val displayedAfterDaily = selectedAfterDaily.toDisplayedMinuteMillis()
    val averageDelta = totalDelta / measuredDays.coerceAtLeast(1)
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
    val hasComparison = usageStatsGranted && selectedBaselineDaily > 0L && measuredDays > 0
    if (!detailed) {
        val compare = hasComparison && displayedBaselineDaily > 0L
        val period = if (measuredDays.toLong() == today - installDay - 1) {
            "с момента установки"
        } else {
            "· учтено дней: $measuredDays"
        }
        val headline = when {
            settings.selectedPackages.isEmpty() -> "Выбери приложения"
            !usageStatsGranted -> "Подключи историю"
            !compare -> selectedToday.formatDuration()
            totalDelta > 0 -> "↓ ${totalDelta.cardDuration()}"
            totalDelta < 0 -> "↑ ${totalDelta.cardDuration()}"
            else -> "Без изменений"
        }
        val caption = when {
            settings.selectedPackages.isEmpty() -> "Настройки → Отслеживаемые приложения"
            !usageStatsGranted -> "Посмотри, как изменилось время в приложениях"
            !compare -> "Сегодня"
            totalDelta == 0L -> "В среднем за день $period"
            else -> {
                val sign = if (totalDelta > 0) "−" else "+"
                if (abs(averageDelta) < 30_000L) {
                    "Менее минуты в день $period"
                } else {
                    "$sign${averageDelta.cardDuration()} в день $period"
                }
            }
        }
        Card(
            onClick = if (usageStatsGranted || settings.selectedPackages.isEmpty()) onOpenDetails else onOpenUsageAccess,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                Modifier.fillMaxWidth().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Время в отслеживаемых приложениях", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                }
                Text(
                    headline,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF304626)
                )
                Text(caption, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF485642))
            }
        }
        return
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!usageStatsGranted) {
            ProgressSection {
                Text(
                    "Подключи историю Android, чтобы увидеть прогресс.",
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
            }
            return@Column
        }

        if (settings.selectedPackages.isEmpty()) {
            ProgressSection {
                Text(
                    if (firstLaunchPreview) {
                        "Выбери приложения, чтобы увидеть их использование до ScrollLess."
                    } else {
                        "Выбери приложения, и ScrollLess начнет считать время в них."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF444444)
                )
            }
        } else {
            if (hasComparison && displayedBaselineDaily > 0L) {
                ProgressSection {
                    UsageDashboard(
                        baselineAverageDaily = displayedBaselineDaily,
                        selectedAfterDaily = displayedAfterDaily,
                        averageDelta = averageDelta,
                        baselineMeasuredDays = baselineMeasuredDays
                    )
                }
            }
            ProgressSection {
                Text("По приложениям", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "В среднем за день",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF666666)
                )
                Spacer(Modifier.height(8.dp))
                ProgressTable(
                    settings = settings,
                    appLabels = appLabels,
                    baselineUsage = baselineUsage,
                    baselineDailyUsage = baselineDailyUsage,
                    baselineMeasuredDays = baselineMeasuredEpochDays,
                    completed = completed
                )
            }
            ProgressSection {
                TodayTimelineCard(selectedToday, systemUsage.todayIntervals, settings, appLabels, nowMillis)
            }
            WeeklyUsageChart(chartDailyUsage, settings.selectedPackages, nowMillis)
        }

        if (displayedCandidates.isNotEmpty()) {
            ProgressSection {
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
internal fun ProgressSection(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) { content() }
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
            .padding(vertical = 4.dp),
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

private fun Long.cardDuration(): String {
    val minutes = (abs(this) + 30_000L) / 60_000L
    return when {
        minutes == 0L -> "<1 мин"
        minutes < 60L -> "$minutes мин"
        minutes % 60L == 0L -> "${minutes / 60} ч"
        else -> "${minutes / 60} ч ${minutes % 60} мин"
    }
}
