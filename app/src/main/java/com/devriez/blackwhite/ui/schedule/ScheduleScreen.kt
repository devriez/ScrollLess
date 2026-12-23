package com.devriez.blackwhite.ui.schedule

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import com.devriez.blackwhite.domain.BlackWhiteSettings
import com.devriez.blackwhite.domain.DaySchedule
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

        Spacer(Modifier.height(16.dp))
        ScheduleGroupRow(
            label = "Будни",
            schedule = weekdaySchedule,
            enabled = isEnabled,
            onScheduleChange = { startHour, startMinute, endHour, endMinute ->
                onScheduleForDaysChange(WeekdayScheduleDays, startHour, startMinute, endHour, endMinute)
            }
        )
        Spacer(Modifier.height(16.dp))
        ScheduleGroupRow(
            label = "Выходные",
            schedule = weekendSchedule,
            enabled = isEnabled,
            onScheduleChange = { startHour, startMinute, endHour, endMinute ->
                onScheduleForDaysChange(WeekendScheduleDays, startHour, startMinute, endHour, endMinute)
            }
        )
    }
}

@Composable
private fun ScheduleGroupRow(
    label: String,
    schedule: DaySchedule,
    enabled: Boolean,
    onScheduleChange: (Int, Int, Int, Int) -> Unit
) {
    var activeTimePickerTarget by remember { mutableStateOf<TimePickerTarget?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (enabled) Color(0xFF222222) else Color(0xFF888888)
        )

        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (enabled) Color.White else Color(0xFFF1F1EC)
            ),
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
                    enabled = enabled,
                    modifier = Modifier.weight(1f),
                    onClick = { if (enabled) activeTimePickerTarget = TimePickerTarget.Start }
                )
                Text(
                    " – ",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (enabled) Color(0xFF666666) else Color(0xFFAAAAAA),
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                ScheduleTimePill(
                    timeText = formatTime(schedule.endHour, schedule.endMinute),
                    enabled = enabled,
                    modifier = Modifier.weight(1f),
                    onClick = { if (enabled) activeTimePickerTarget = TimePickerTarget.End }
                )
            }
        }
    }

    if (enabled) {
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
}

@Composable
private fun ScheduleTimePill(
    timeText: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        color = if (enabled) Color.White else Color(0xFFF1F1EC),
        border = BorderStroke(1.dp, Color(0xFFE0E0DA)),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier.padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                timeText,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = if (enabled) Color(0xFF222222) else Color(0xFF999999)
            )
        }
    }
}
