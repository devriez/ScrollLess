package com.devriez.blackwhite.ui.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devriez.blackwhite.data.model.AppUsageInterval
import com.devriez.blackwhite.domain.BlackWhiteSettings
import com.devriez.blackwhite.domain.PauseInterval
import com.devriez.blackwhite.util.formatDuration
import com.devriez.blackwhite.util.formatOpensCount
import com.devriez.blackwhite.util.formatShortDuration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

@Composable
fun TodayTimelineCard(
    totalTodayDuration: Long,
    intervals: List<AppUsageInterval>,
    settings: BlackWhiteSettings,
    appLabels: Map<String, String> = emptyMap(),
    nowMillis: Long
) {
    val pauseIntervals = settings.todayPauseIntervals
    val selectedPackages = settings.selectedPackages
    val todayStartMillis = remember {
        LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }
    val filteredIntervals = remember(intervals, selectedPackages) {
        intervals.filter { it.packageName in selectedPackages }
            .sortedByDescending { it.startMillis }
    }

    val allPauseIntervals = remember(pauseIntervals, settings.pauseCountToday, settings.allowedAppCountToday, settings.pausedUntilMillis, settings.allowedUntilMillis, nowMillis) {
        val result = pauseIntervals.toMutableList()

        if (settings.pausedUntilMillis > nowMillis) {
            val pStart = (settings.pausedUntilMillis - 15 * 60_000L).coerceAtMost(nowMillis)
            if (result.none { !it.isLongPause && Math.abs(it.startMillis - pStart) < 30_000L }) {
                result.add(PauseInterval(isLongPause = false, startMillis = pStart, endMillis = settings.pausedUntilMillis))
            }
        }

        if (settings.allowedUntilMillis > nowMillis && settings.allowedPackageName.isNotBlank()) {
            val aStart = (settings.allowedUntilMillis - BlackWhiteSettings.ONE_APP_ALLOW_MINUTES * 60_000L).coerceAtMost(nowMillis)
            if (result.none { it.isLongPause && Math.abs(it.startMillis - aStart) < 30_000L }) {
                result.add(PauseInterval(isLongPause = true, startMillis = aStart, endMillis = settings.allowedUntilMillis, packageName = settings.allowedPackageName))
            }
        }

        val recordedShortPauses = result.count { !it.isLongPause }
        if (recordedShortPauses < settings.pauseCountToday) {
            val missingCount = settings.pauseCountToday - recordedShortPauses
            repeat(missingCount) { idx ->
                val anchorSession = filteredIntervals.getOrNull(idx)
                val pStart = anchorSession?.startMillis ?: (nowMillis - TimeUnit.HOURS.toMillis(idx.toLong() + 1L))
                result.add(PauseInterval(isLongPause = false, startMillis = pStart, endMillis = pStart + 15 * 60_000L))
            }
        }

        val recordedLongPauses = result.count { it.isLongPause }
        if (recordedLongPauses < settings.allowedAppCountToday) {
            val missingCount = settings.allowedAppCountToday - recordedLongPauses
            repeat(missingCount) { idx ->
                val anchorSession = filteredIntervals.getOrNull(idx)
                val aStart = anchorSession?.startMillis ?: (nowMillis - TimeUnit.HOURS.toMillis(idx.toLong() + 2L))
                result.add(PauseInterval(isLongPause = true, startMillis = aStart, endMillis = aStart + 60 * 60_000L))
            }
        }

        result
    }

    val earliestStartMillis = remember(filteredIntervals, allPauseIntervals) {
        val appMin = filteredIntervals.minOfOrNull { it.startMillis }
        val pauseMin = allPauseIntervals.minOfOrNull { it.startMillis }
        when {
            appMin != null && pauseMin != null -> minOf(appMin, pauseMin)
            appMin != null -> appMin
            pauseMin != null -> pauseMin
            else -> null
        }
    }

    val dynamicStartHour = remember(earliestStartMillis) {
        if (earliestStartMillis != null) {
            val hour = Instant.ofEpochMilli(earliestStartMillis)
                .atZone(ZoneId.systemDefault())
                .toLocalTime()
                .hour
            minOf(hour, 8).coerceIn(0, 12)
        } else {
            8
        }
    }

    val startRangeMillis = todayStartMillis + dynamicStartHour * 3600_000L
    val endRangeMillis = todayStartMillis + 24 * 3600_000L
    val totalRangeMillis = (endRangeMillis - startRangeMillis).coerceAtLeast(1L)

    val sessionCount = filteredIntervals.size
    val totalMillis = remember(filteredIntervals) {
        filteredIntervals.sumOf { (it.endMillis - it.startMillis).coerceAtLeast(0L) }
    }
    val avgMillis = if (sessionCount > 0) totalMillis / sessionCount else 0L

    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                "Активность в приложениях за сегодня",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    color = Color.White,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text("Всего сегодня", style = MaterialTheme.typography.bodySmall, color = Color(0xFF666666), fontSize = 11.sp, maxLines = 1)
                        Text(
                            totalTodayDuration.formatDuration(),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF222222),
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    modifier = Modifier.weight(1f),
                    color = Color.White,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text("Заходов сегодня", style = MaterialTheme.typography.bodySmall, color = Color(0xFF666666), fontSize = 11.sp, maxLines = 1)
                        Text(
                            formatOpensCount(sessionCount),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF222222),
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    modifier = Modifier.weight(1f),
                    color = Color.White,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text("Средний подход", style = MaterialTheme.typography.bodySmall, color = Color(0xFF666666), fontSize = 11.sp, maxLines = 1)
                        Text(
                            if (sessionCount > 0) formatShortDuration(avgMillis) else "0с",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF222222),
                            maxLines = 1
                        )
                    }
                }
            }

            Box(modifier = Modifier.fillMaxWidth().height(36.dp)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val width = size.width
                    val totalHeight = size.height
                    val trackMarginY = 4.dp.toPx()
                    val trackHeight = totalHeight - trackMarginY * 2f
                    val cornerRadius = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx(), 6.dp.toPx())

                    drawRoundRect(
                        color = Color(0xFFE0E0DA),
                        topLeft = androidx.compose.ui.geometry.Offset(0f, trackMarginY),
                        size = androidx.compose.ui.geometry.Size(width, trackHeight),
                        cornerRadius = cornerRadius
                    )

                    allPauseIntervals.forEach { pause ->
                        val startX = ((pause.startMillis - startRangeMillis).toFloat() / totalRangeMillis) * width
                        val endX = ((pause.endMillis - startRangeMillis).toFloat() / totalRangeMillis) * width
                        val barWidth = maxOf(endX - startX, 3.dp.toPx())

                        if (startX < width && endX > 0f) {
                            drawRoundRect(
                                color = if (pause.isLongPause) Color(0xFF8E24AA) else Color(0xFFD81B60),
                                topLeft = androidx.compose.ui.geometry.Offset(startX.coerceAtLeast(0f), trackMarginY),
                                size = androidx.compose.ui.geometry.Size(barWidth, trackHeight),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx(), 2.dp.toPx())
                            )
                        }
                    }

                    filteredIntervals.forEach { interval ->
                        val startX = ((interval.startMillis - startRangeMillis).toFloat() / totalRangeMillis) * width
                        val endX = ((interval.endMillis - startRangeMillis).toFloat() / totalRangeMillis) * width
                        val barWidth = maxOf(((interval.endMillis - interval.startMillis).toFloat() / totalRangeMillis) * width, 1.dp.toPx())

                        if (startX < width && endX > 0f) {
                            drawRoundRect(
                                color = Color(0xFF3A6652),
                                topLeft = androidx.compose.ui.geometry.Offset(startX.coerceAtLeast(0f), trackMarginY),
                                size = androidx.compose.ui.geometry.Size(barWidth, trackHeight),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.dp.toPx(), 1.dp.toPx())
                            )
                        }
                    }

                    val currentX = ((nowMillis - startRangeMillis).toFloat() / totalRangeMillis) * width
                    if (currentX in 0f..width) {
                        drawLine(
                            color = Color(0xFF666666),
                            start = androidx.compose.ui.geometry.Offset(currentX, 0f),
                            end = androidx.compose.ui.geometry.Offset(currentX, totalHeight),
                            strokeWidth = 2.dp.toPx()
                        )
                    }
                }
            }

            val tickHours = remember(dynamicStartHour) {
                val step = (24 - dynamicStartHour) / 4
                listOf(
                    dynamicStartHour,
                    dynamicStartHour + step,
                    dynamicStartHour + step * 2,
                    dynamicStartHour + step * 3,
                    24
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                tickHours.forEach { h ->
                    val label = "${h.toString().padStart(2, '0')}:00"
                    Text(label, style = MaterialTheme.typography.bodySmall, fontSize = 10.sp, color = Color(0xFF888888))
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(modifier = Modifier.size(10.dp).background(Color(0xFF3A6652), RoundedCornerShape(2.dp)))
                    Text("Приложения", style = MaterialTheme.typography.bodySmall, fontSize = 11.sp, color = Color(0xFF555555))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(modifier = Modifier.size(10.dp).background(Color(0xFFD81B60), RoundedCornerShape(2.dp)))
                    Text("Пауза 15м", style = MaterialTheme.typography.bodySmall, fontSize = 11.sp, color = Color(0xFF555555))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(modifier = Modifier.size(10.dp).background(Color(0xFF8E24AA), RoundedCornerShape(2.dp)))
                    Text("Пауза 60м", style = MaterialTheme.typography.bodySmall, fontSize = 11.sp, color = Color(0xFF555555))
                }
            }
        }
    }
}

@Composable
fun WeeklyUsageChart(
    daily: Map<Long, Map<String, Long>>,
    packages: Set<String>,
    nowMillis: Long
) {
    val today = Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault()).toLocalDate()
    val days = (6L downTo 0L).map(today::minusDays)
    val totals = days.map { date -> daily[date.toEpochDay()]?.let { usage -> packages.sumOf { usage[it] ?: 0L } } }
    val maximum = totals.filterNotNull().maxOrNull()?.coerceAtLeast(1L) ?: return
    val names = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
    ProgressSection {
        Text("За неделю", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            days.zip(totals).forEach { (date, duration) ->
                val label = names[date.dayOfWeek.value - 1]
                Column(
                    Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(Modifier.fillMaxWidth().height(64.dp), contentAlignment = Alignment.BottomCenter) {
                        if (duration != null) {
                            Box(
                                Modifier.fillMaxWidth().height((64f * duration / maximum).coerceAtLeast(2f).dp)
                                    .background(Color(0xFF3A6652), RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                            )
                        }
                    }
                    Text(label, style = MaterialTheme.typography.bodySmall, fontSize = 10.sp)
                    Text(duration?.formatDuration() ?: "—", style = MaterialTheme.typography.bodySmall, fontSize = 10.sp)
                }
            }
        }
    }
}
