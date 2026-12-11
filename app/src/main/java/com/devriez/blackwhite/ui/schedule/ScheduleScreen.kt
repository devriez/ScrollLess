package com.devriez.blackwhite.ui.schedule

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devriez.blackwhite.BlackWhiteSettings
import com.devriez.blackwhite.DaySchedule
import com.devriez.blackwhite.ui.components.SectionCard
import com.devriez.blackwhite.ui.components.WheelTimePickerDialog
import com.devriez.blackwhite.util.formatTime

private val WeekdayScheduleDays = setOf(1, 2, 3, 4, 5)
private val WeekendScheduleDays = setOf(6, 7)

private enum class TimePickerTarget {
    Start,
    End
}

@Composable
fun ScheduleCard(
    settings: BlackWhiteSettings,
    onOpenPro: () -> Unit,
    onScheduleChange: (Boolean) -> Unit,
    onScheduleForDaysChange: (Set<Int>, Int, Int, Int, Int) -> Unit
) {
    val weekdaySchedule = settings.daySchedules[1] ?: DaySchedule()
    val weekendSchedule = settings.daySchedules[6] ?: DaySchedule()
    val isEnabled = settings.isPro && settings.scheduleEnabled

    SectionCard {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (isEnabled) Color(0xFFEAF4EE) else Color(0xFFF1F1EC)
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp)) {
                Text(
                    text = if (isEnabled) "Фильтр по расписанию" else "Фильтр 24/7",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isEnabled) Color(0xFF146C43) else Color(0xFF222222)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (isEnabled) {
                        "Фильтр включается автоматически только в указанные ниже часы."
                    } else {
                        "Фильтр работает круглые сутки. Включите расписание, чтобы ограничить время защиты."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF555555)
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        if (!settings.isPro) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Расписание доступно в Pro", fontWeight = FontWeight.Medium)
                    Text(
                        "Позволяет настроить отдельные часы работы для будней и выходных.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF666666)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Button(onClick = onOpenPro) {
                    Text("Pro")
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Использовать расписание",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Switch(
                    checked = isEnabled,
                    onCheckedChange = onScheduleChange
                )
            }
        }

        if (isEnabled) {
            Spacer(Modifier.height(16.dp))
            ScheduleGroupRow(
                label = "Будни",
                schedule = weekdaySchedule,
                onScheduleChange = { startHour, startMinute, endHour, endMinute ->
                    onScheduleForDaysChange(WeekdayScheduleDays, startHour, startMinute, endHour, endMinute)
                }
            )
            Spacer(Modifier.height(20.dp))
            ScheduleGroupRow(
                label = "Выходные",
                schedule = weekendSchedule,
                onScheduleChange = { startHour, startMinute, endHour, endMinute ->
                    onScheduleForDaysChange(WeekendScheduleDays, startHour, startMinute, endHour, endMinute)
                }
            )
        }
    }
}

@Composable
private fun ScheduleGroupRow(
    label: String,
    schedule: DaySchedule,
    onScheduleChange: (Int, Int, Int, Int) -> Unit
) {
    var activeTimePickerTarget by remember { mutableStateOf<TimePickerTarget?>(null) }
    val startMin = schedule.startHour * 60 + schedule.startMinute
    val endMin = schedule.endHour * 60 + schedule.endMinute

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F1EC)),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                ScheduleTimePill(
                    timeText = formatTime(schedule.startHour, schedule.startMinute),
                    onClick = { activeTimePickerTarget = TimePickerTarget.Start }
                )
                Text(
                    " – ",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF666666),
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                ScheduleTimePill(
                    timeText = formatTime(schedule.endHour, schedule.endMinute),
                    onClick = { activeTimePickerTarget = TimePickerTarget.End }
                )
            }
        }

        ScheduleTimelineBar(
            startMin = startMin,
            endMin = endMin
        )
    }

    when (activeTimePickerTarget) {
        TimePickerTarget.Start -> {
            WheelTimePickerDialog(
                title = "$label · Время начала",
                initialHour = schedule.startHour,
                initialMinute = schedule.startMinute,
                onDismiss = { activeTimePickerTarget = null },
                onConfirm = { h, m ->
                    activeTimePickerTarget = null
                    onScheduleChange(h, m, schedule.endHour, schedule.endMinute)
                }
            )
        }
        TimePickerTarget.End -> {
            WheelTimePickerDialog(
                title = "$label · Время окончания",
                initialHour = schedule.endHour,
                initialMinute = schedule.endMinute,
                onDismiss = { activeTimePickerTarget = null },
                onConfirm = { h, m ->
                    activeTimePickerTarget = null
                    onScheduleChange(schedule.startHour, schedule.startMinute, h, m)
                }
            )
        }
        null -> {}
    }
}

@Composable
private fun ScheduleTimePill(
    timeText: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE0E0DA))
    ) {
        Text(
            timeText,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF222222)
        )
    }
}

@Composable
private fun ScheduleTimelineBar(
    startMin: Int,
    endMin: Int
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 2.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .background(Color(0xFFE0E0DA), RoundedCornerShape(4.dp))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val barWidth = size.width
                val barHeight = size.height
                val cornerRadius = androidx.compose.ui.geometry.CornerRadius(barHeight / 2f, barHeight / 2f)
                val activeColor = Color(0xFF3A6652)

                if (startMin <= endMin) {
                    val startX = (startMin / 1440f) * barWidth
                    val widthX = ((endMin - startMin) / 1440f) * barWidth
                    if (widthX > 0f) {
                        drawRoundRect(
                            color = activeColor,
                            topLeft = androidx.compose.ui.geometry.Offset(startX, 0f),
                            size = androidx.compose.ui.geometry.Size(widthX, barHeight),
                            cornerRadius = cornerRadius
                        )
                    }
                } else {
                    val width1 = (endMin / 1440f) * barWidth
                    val start2 = (startMin / 1440f) * barWidth
                    val width2 = barWidth - start2
                    if (width1 > 0f) {
                        drawRoundRect(
                            color = activeColor,
                            topLeft = androidx.compose.ui.geometry.Offset(0f, 0f),
                            size = androidx.compose.ui.geometry.Size(width1, barHeight),
                            cornerRadius = cornerRadius
                        )
                    }
                    if (width2 > 0f) {
                        drawRoundRect(
                            color = activeColor,
                            topLeft = androidx.compose.ui.geometry.Offset(start2, 0f),
                            size = androidx.compose.ui.geometry.Size(width2, barHeight),
                            cornerRadius = cornerRadius
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(3.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("00:00", style = MaterialTheme.typography.bodySmall, fontSize = 10.sp, color = Color(0xFF888888))
            Text("12:00", style = MaterialTheme.typography.bodySmall, fontSize = 10.sp, color = Color(0xFF888888))
            Text("24:00", style = MaterialTheme.typography.bodySmall, fontSize = 10.sp, color = Color(0xFF888888))
        }
    }
}
