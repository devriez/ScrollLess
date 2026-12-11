package com.devriez.blackwhite.ui.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.devriez.blackwhite.BlackWhiteSettings
import com.devriez.blackwhite.DailyBreakStats
import com.devriez.blackwhite.data.model.SystemUsageSnapshot
import com.devriez.blackwhite.util.formatDuration

@Composable
fun UsageDashboard(
    settings: BlackWhiteSettings,
    breakHistory: Map<Long, DailyBreakStats>,
    todayUsage: Map<String, Long>,
    systemUsage: SystemUsageSnapshot,
    appLabels: Map<String, String>,
    baselineAverageDaily: Long,
    selectedAfterDaily: Long,
    averageDelta: Long,
    baselineMeasuredDays: Int,
    showTrend: Boolean,
    trackedAppsContent: @Composable () -> Unit
) {
    if (settings.selectedPackages.isEmpty()) return
    if (baselineAverageDaily <= 0L) return

    val selectedToday = settings.selectedPackages.sumOf { todayUsage[it] ?: 0L }
    val averageSaved = averageDelta.coerceAtLeast(0L)

    if (!showTrend) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "Было: ${baselineAverageDaily.formatDuration()}",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF666666)
            )
            Text(
                "Сейчас: ${selectedAfterDaily.formatDuration()}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF146C43)
            )
        }
        return
    }

    val savedTitle = when {
        averageDelta > 0L -> "На ${averageDelta.formatDuration()} в день меньше"
        averageDelta < 0L -> "На ${(-averageDelta).formatDuration()} в день больше"
        else -> "Примерно столько же, как раньше"
    }
    val progressColor = when {
        averageDelta > 0L -> Color(0xFF146C43)
        averageDelta < 0L -> Color(0xFFB3261E)
        else -> Color(0xFF444444)
    }
    Text(
        savedTitle,
        modifier = Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.SemiBold,
        color = progressColor,
        textAlign = TextAlign.Center
    )
    Text(
        "в выбранных приложениях со ScrollLess",
        modifier = Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodyMedium,
        color = Color(0xFF444444),
        textAlign = TextAlign.Center
    )

    Spacer(Modifier.height(16.dp))
    ProgressComparisonCard(
        beforeDuration = baselineAverageDaily,
        afterDuration = selectedAfterDaily
    )
    if (baselineMeasuredDays > 0) {
        Spacer(Modifier.height(8.dp))
        Text(
            "Старая норма рассчитана по $baselineMeasuredDays дням истории Android.",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF666666)
        )
    }

    if (!showTrend) return

    Spacer(Modifier.height(16.dp))
    trackedAppsContent()

    Spacer(Modifier.height(24.dp))
    TodayTimelineCard(
        totalTodayDuration = selectedToday,
        intervals = systemUsage.todayIntervals,
        settings = settings,
        nowMillis = System.currentTimeMillis()
    )
}

@Composable
fun ProgressComparisonCard(
    beforeDuration: Long,
    afterDuration: Long
) {
    val maxDuration = maxOf(beforeDuration, afterDuration).coerceAtLeast(1L)
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F1EC)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ProgressComparisonRow(
                label = "До ScrollLess",
                duration = beforeDuration,
                maxDuration = maxDuration,
                color = Color(0xFF9A9A94)
            )
            ProgressComparisonRow(
                label = "Со ScrollLess",
                duration = afterDuration,
                maxDuration = maxDuration,
                color = Color(0xFF3A6652)
            )
        }
    }
}

@Composable
fun ProgressComparisonRow(
    label: String,
    duration: Long,
    maxDuration: Long,
    color: Color
) {
    val fillFraction = (duration.toFloat() / maxDuration.toFloat())
        .coerceIn(0f, 1f)
        .let { if (duration > 0L) it.coerceAtLeast(0.05f) else 0f }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            modifier = Modifier.width(96.dp),
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF444444)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(16.dp)
                .background(Color(0xFFE0E0DA))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fillFraction)
                    .height(16.dp)
                    .background(color)
            )
        }
        Text(
            duration.formatDuration(),
            modifier = Modifier.width(56.dp),
            textAlign = TextAlign.End,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium
        )
    }
}
