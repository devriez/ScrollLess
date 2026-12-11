package com.devriez.blackwhite.data.model

import java.time.LocalDate

data class InstalledApp(
    val label: String,
    val packageName: String
)

data class AppUsageInterval(
    val packageName: String,
    val startMillis: Long,
    val endMillis: Long
)

data class SystemUsageSnapshot(
    val last7Days: Map<String, Long> = emptyMap(),
    val last7DaysDaily: Map<Long, Map<String, Long>> = emptyMap(),
    val beforeInstallUsage: Map<String, Long> = emptyMap(),
    val beforeInstallDailyUsage: Map<Long, Map<String, Long>> = emptyMap(),
    val today: Map<String, Long> = emptyMap(),
    val todayIntervals: List<AppUsageInterval> = emptyList(),
    val appInstallEpochDay: Long = LocalDate.now().toEpochDay()
)

data class PermissionSnapshot(
    val accessibilityEnabled: Boolean,
    val usageStatsGranted: Boolean
) {
    fun shouldShow(): Boolean = !accessibilityEnabled
}
