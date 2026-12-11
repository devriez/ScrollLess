package com.devriez.blackwhite.util

import androidx.compose.ui.graphics.Color
import com.devriez.blackwhite.DaySchedule
import com.devriez.blackwhite.QuickFilterStyle
import java.time.LocalDate

fun formatTime(hour: Int, minute: Int): String {
    val h = hour.coerceIn(0, 23).toString().padStart(2, '0')
    val m = minute.coerceIn(0, 59).toString().padStart(2, '0')
    return "$h:$m"
}

fun DaySchedule.shortRange(): String {
    return "${formatTime(startHour, startMinute)} – ${formatTime(endHour, endMinute)}"
}

fun Long.remainingLabel(nowMillis: Long, maxRemainingMillis: Long? = null): String {
    val remainingMillis = (this - nowMillis).coerceAtLeast(0L)
    val cappedRemainingMillis = maxRemainingMillis?.let { remainingMillis.coerceAtMost(it) } ?: remainingMillis
    val remainingSeconds = (cappedRemainingMillis + 999L) / 1_000L
    val minutes = remainingSeconds / 60L
    val seconds = remainingSeconds % 60L
    return "${minutes}:${seconds.toString().padStart(2, '0')}"
}

fun Long.formatDuration(): String {
    val totalMinutes = (this / 60_000L).coerceAtLeast(0L)
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
        hours > 0L && minutes > 0L -> "${hours}ч ${minutes}м"
        hours > 0L -> "${hours}ч"
        else -> "${minutes}м"
    }
}

fun formatShortDuration(millis: Long): String {
    val totalSeconds = (millis / 1_000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return when {
        minutes > 0L && seconds > 0L -> "${minutes}м ${seconds}с"
        minutes > 0L -> "${minutes}м"
        else -> "${seconds}с"
    }
}

fun formatOpensCount(count: Int): String {
    if (count <= 0) return "0 раз"
    val rem10 = count % 10
    val rem100 = count % 100
    return when {
        rem100 in 11..14 -> "$count раз"
        rem10 == 1 -> "$count раз"
        rem10 in 2..4 -> "$count раза"
        else -> "$count раз"
    }
}

fun Long.shortDayLabel(): String {
    return when (LocalDate.ofEpochDay(this).dayOfWeek.value) {
        1 -> "Пн"
        2 -> "Вт"
        3 -> "Ср"
        4 -> "Чт"
        5 -> "Пт"
        6 -> "Сб"
        else -> "Вс"
    }
}

fun Long.toDisplayedMinuteMillis(): Long {
    return (this / 60_000L).coerceAtLeast(0L) * 60_000L
}

fun QuickFilterStyle.overlayColor(): Color {
    return when (this) {
        QuickFilterStyle.Light -> Color(166, 166, 166, 220)
        QuickFilterStyle.Dark -> Color(24, 24, 24, 205)
    }
}
