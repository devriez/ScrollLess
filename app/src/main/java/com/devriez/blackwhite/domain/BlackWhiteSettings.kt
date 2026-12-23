package com.devriez.blackwhite.domain

import java.time.LocalDate
import java.time.LocalTime

enum class QuickFilterStyle {
    Light,
    Dark
}

data class DaySchedule(
    val startHour: Int = BlackWhiteSettings.DEFAULT_SCHEDULE_START_HOUR,
    val startMinute: Int = 0,
    val endHour: Int = BlackWhiteSettings.DEFAULT_SCHEDULE_END_HOUR,
    val endMinute: Int = 0
)

data class PauseInterval(
    val isLongPause: Boolean,
    val startMillis: Long,
    val endMillis: Long,
    val packageName: String = ""
)

data class DailyBreakStats(
    val pauseCount: Int = 0,
    val allowedAppCount: Int = 0
)

data class BlackWhiteSettings(
    val selectedPackages: Set<String> = emptySet(),
    val isPro: Boolean = false,
    val isAppEnabled: Boolean = true,
    val appDisabledDateEpochDay: Long = 0L,
    val scheduleOverrideDateEpochDay: Long = 0L,
    val quickOverlayAlpha: Int = DEFAULT_QUICK_OVERLAY_ALPHA,
    val fadeSeconds: Int = DEFAULT_FADE_SECONDS,
    val quickFilterStyle: QuickFilterStyle = QuickFilterStyle.Dark,
    val pausedUntilMillis: Long = 0L,
    val pauseCountDateEpochDay: Long = 0L,
    val pauseCountToday: Int = 0,
    val pauseTimeTodayMillis: Long = 0L,
    val allowedPackageName: String = "",
    val allowedUntilMillis: Long = 0L,
    val allowedAppDateEpochDay: Long = 0L,
    val allowedAppCountToday: Int = 0,
    val todayPauseIntervals: List<PauseInterval> = emptyList(),
    val activeSelectedPackageName: String = "",
    val breakHistory: Map<Long, DailyBreakStats> = emptyMap(),
    val scheduleEnabled: Boolean = false,
    val scheduleStartHour: Int = DEFAULT_SCHEDULE_START_HOUR,
    val scheduleEndHour: Int = DEFAULT_SCHEDULE_END_HOUR,
    val daySchedules: Map<Int, DaySchedule> = defaultDaySchedules(),
    val usageDateEpochDay: Long = LocalDate.now().toEpochDay(),
    val usageToday: Map<String, Long> = emptyMap(),
    val usageYesterday: Map<String, Long> = emptyMap(),
    val baselineUsage: Map<String, Long> = emptyMap(),
    val baselineDailyUsage: Map<Long, Map<String, Long>> = emptyMap(),
    val baselineVersion: Int = CURRENT_BASELINE_VERSION,
    val archivedUsage: Map<String, Long> = emptyMap(),
    val archivedDays: Int = 0,
    val usageHistory: Map<Long, Map<String, Long>> = emptyMap(),
    val protectionDateEpochDay: Long = LocalDate.now().toEpochDay(),
    val protectionTodayMillis: Long = 0L,
    val introDismissed: Boolean = false,
    val firstLaunchPreview: Boolean = false,
    val testStatsEnabled: Boolean = false,
    val demoRampUntilMillis: Long = 0L,
    val debugStatus: String = ""
) {
    fun canSelectMore(packageName: String): Boolean = isPro || selectedPackages.contains(packageName) || selectedPackages.size < FREE_APP_LIMIT

    fun isPaused(nowMillis: Long = System.currentTimeMillis()): Boolean = pausedUntilMillis > nowMillis

    fun isPackageAllowed(packageName: String?, nowMillis: Long = System.currentTimeMillis()): Boolean = packageName != null &&
        packageName == allowedPackageName &&
        allowedUntilMillis > nowMillis

    fun canAllowOneAppToday(): Boolean = allowedAppCountToday < DAILY_ALLOWED_APP_LIMIT

    fun canPauseToday(): Boolean = pauseCountToday < DAILY_PAUSE_LIMIT

    fun isWithinSchedule(
        time: LocalTime = LocalTime.now(),
        dayOfWeek: Int = LocalDate.now().dayOfWeek.value
    ): Boolean {
        if (!isPro || !scheduleEnabled) return true
        if (scheduleOverrideDateEpochDay == LocalDate.now().toEpochDay()) return true
        val daySchedule = daySchedules[dayOfWeek] ?: DaySchedule(scheduleStartHour, 0, scheduleEndHour, 0)
        val startMinutes = daySchedule.startHour * 60 + daySchedule.startMinute
        val endMinutes = daySchedule.endHour * 60 + daySchedule.endMinute
        val currentMinutes = time.hour * 60 + time.minute
        return if (startMinutes <= endMinutes) {
            currentMinutes in startMinutes until endMinutes
        } else {
            currentMinutes >= startMinutes || currentMinutes < endMinutes
        }
    }

    fun isWithinSchedule(hour: Int, dayOfWeek: Int): Boolean = isWithinSchedule(LocalTime.of(hour.coerceIn(0, 23), 0), dayOfWeek)

    companion object {
        const val FREE_APP_LIMIT = 2
        const val MIN_QUICK_OVERLAY_ALPHA = 204
        const val MAX_QUICK_OVERLAY_ALPHA = 255
        const val DEFAULT_QUICK_OVERLAY_ALPHA = 230
        const val DEFAULT_SCHEDULE_START_HOUR = 9
        const val DEFAULT_SCHEDULE_END_HOUR = 22
        const val CURRENT_BASELINE_VERSION = 2
        const val DAILY_PAUSE_LIMIT = 3
        const val DAILY_EMERGENCY_PAUSE_LIMIT = 4
        const val DAILY_ALLOWED_APP_LIMIT = 1
        const val ONE_APP_ALLOW_MINUTES = 60L

        fun defaultDaySchedules(): Map<Int, DaySchedule> = (1..7).associateWith { DaySchedule() }
    }
}
