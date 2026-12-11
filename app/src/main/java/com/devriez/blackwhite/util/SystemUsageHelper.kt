package com.devriez.blackwhite.util

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStats
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Process
import android.provider.Settings
import com.devriez.blackwhite.BlackWhiteAccessibilityService
import com.devriez.blackwhite.BlackWhiteSettings
import com.devriez.blackwhite.DailyBreakStats
import com.devriez.blackwhite.data.model.AppUsageInterval
import com.devriez.blackwhite.data.model.InstalledApp
import com.devriez.blackwhite.data.model.SystemUsageSnapshot
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

private val BASELINE_LOOKBACK_DAYS = 30L
private const val TEST_FACEBOOK_PACKAGE = "com.facebook.katana"
private const val TEST_INSTAGRAM_PACKAGE = "com.instagram.android"
private const val TEST_YOUTUBE_PACKAGE = "com.google.android.youtube"
private const val TEST_DUOCARDS_PACKAGE = "com.duocards.app"
private const val TEST_TELEGRAM_PACKAGE = "org.telegram.messenger"
private const val TEST_TWITTER_PACKAGE = "com.twitter.android"

private val RecommendedAppPackages = listOf(
    "com.google.android.youtube",
    "com.instagram.android",
    "com.zhiliaoapp.musically",
    "com.ss.android.ugc.trill",
    "com.facebook.katana",
    "com.instagram.barcelona",
    "com.twitter.android",
    "com.snapchat.android",
    "com.reddit.frontpage",
    "com.vkontakte.android"
)

private val SystemAppPackageDenylist = setOf(
    "com.google.android.apps.nexuslauncher",
    "com.google.android.launcher",
    "com.android.launcher",
    "com.android.launcher3",
    "com.google.android.packageinstaller",
    "com.google.android.permissioncontroller",
    "com.android.permissioncontroller",
    "com.google.android.gms",
    "com.android.systemui",
    "android"
)

fun Context.loadLaunchableApps(): List<InstalledApp> {
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return packageManager.queryIntentActivities(intent, 0)
        .map { info ->
            InstalledApp(
                label = info.loadLabel(packageManager).toString(),
                packageName = info.activityInfo.packageName
            )
        }
        .distinctBy { it.packageName }
        .filterNot { it.packageName == packageName }
        .filterNot { it.packageName.isSystemAppPackage() || it.label.isSystemAppLabel() }
        .sortedBy { it.label.lowercase() }
}

fun List<InstalledApp>.sortedForSelection(selectedPackages: Set<String>): List<InstalledApp> {
    return sortedWith(
        compareByDescending<InstalledApp> { selectedPackages.contains(it.packageName) }
            .thenBy { it.label.lowercase() }
    )
}

fun List<InstalledApp>.recommendedForSelection(): List<InstalledApp> {
    val recommendedPackages = RecommendedAppPackages.toSet()
    return filter { it.packageName in recommendedPackages }
        .sortedBy { it.label.lowercase() }
}

fun List<InstalledApp>.alphabeticalExcept(excludedPackages: Set<String>): List<InstalledApp> {
    return filterNot { it.packageName in excludedPackages }
        .sortedBy { it.label.lowercase() }
}

fun String.isSystemAppPackage(): Boolean {
    val lower = lowercase()
    return lower in SystemAppPackageDenylist ||
        "launcher" in lower ||
        lower.startsWith("com.google.android.apps.nexus")
}

fun String.isSystemAppLabel(): Boolean {
    val lower = lowercase()
    return "launcher" in lower ||
        "pixel launcher" in lower ||
        "nexus launcher" in lower
}

fun Context.isAccessibilityServiceEnabled(): Boolean {
    val expected = ComponentName(this, BlackWhiteAccessibilityService::class.java).flattenToString()
    val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
    return enabled?.split(':')?.any { it.equals(expected, ignoreCase = true) } == true
}

fun Context.hasUsageStatsPermission(): Boolean {
    val appOps = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
    val mode = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
        appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            packageName
        )
    } else {
        @Suppress("DEPRECATION")
        appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            packageName
        )
    }
    return mode == AppOpsManager.MODE_ALLOWED
}

fun Context.loadSystemUsageSnapshot(): SystemUsageSnapshot {
    val installEpochDay = appInstallEpochDay()
    if (!hasUsageStatsPermission()) {
        return SystemUsageSnapshot(appInstallEpochDay = installEpochDay)
    }
    val usageStatsManager = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    val now = System.currentTimeMillis()
    val start = now - TimeUnit.DAYS.toMillis(7)
    val installDayStart = LocalDate.ofEpochDay(installEpochDay)
        .atStartOfDay(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()
    val beforeInstallStart = installDayStart - TimeUnit.DAYS.toMillis(BASELINE_LOOKBACK_DAYS)
    val todayStart = LocalDate.now()
        .atStartOfDay(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()
    val dailyUsage = usageStatsManager.queryForegroundUsageByEventsDaily(start, now)
    val beforeInstallDailyUsage = usageStatsManager.queryDailyUsageStats(beforeInstallStart, installDayStart)
    val usage = dailyUsage.totalUsageByPackage()
    val beforeInstallUsage = beforeInstallDailyUsage.totalUsageByPackage()
    val todayUsage = usageStatsManager.queryForegroundUsageByEvents(todayStart, now)
    val todayIntervals = usageStatsManager.queryTodayAppIntervals(todayStart, now)
    return SystemUsageSnapshot(
        last7Days = usage,
        last7DaysDaily = dailyUsage,
        beforeInstallUsage = beforeInstallUsage,
        beforeInstallDailyUsage = beforeInstallDailyUsage,
        today = todayUsage,
        todayIntervals = todayIntervals,
        appInstallEpochDay = installEpochDay
    )
}

fun Map<Long, Map<String, Long>>.totalUsageByPackage(): Map<String, Long> {
    return values
        .flatMap { it.entries }
        .groupBy { it.key }
        .mapValues { entry -> entry.value.sumOf { it.value } }
        .filterValues { it > 0L }
}

fun UsageStatsManager.queryDailyUsageStats(
    startMillis: Long,
    endMillis: Long
): Map<Long, Map<String, Long>> {
    val startDay = Instant.ofEpochMilli(startMillis)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
        .toEpochDay()
    val endDayExclusive = Instant.ofEpochMilli(endMillis)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
        .toEpochDay()
    return queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startMillis, endMillis)
        .orEmpty()
        .toDailyUsageByPackage()
        .filterKeys { it in startDay until endDayExclusive }
}

fun List<UsageStats>.toDailyUsageByPackage(): Map<Long, Map<String, Long>> {
    return groupBy { usageStat ->
        Instant.ofEpochMilli(usageStat.firstTimeStamp)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .toEpochDay()
    }
        .mapValues { dayEntry ->
            dayEntry.value
                .groupBy { it.packageName }
                .mapValues { packageEntry -> packageEntry.value.sumOf { it.totalTimeInForeground } }
                .filterValues { it > 0L }
        }
        .filterValues { it.isNotEmpty() }
}

fun Context.appInstallEpochDay(): Long {
    val firstInstallTime = runCatching {
        packageManager.getPackageInfo(packageName, 0).firstInstallTime
    }.getOrDefault(System.currentTimeMillis())
    return Instant.ofEpochMilli(firstInstallTime)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
        .toEpochDay()
}

fun UsageStatsManager.queryForegroundUsageByEvents(startMillis: Long, endMillis: Long): Map<String, Long> {
    val events = queryEvents(startMillis, endMillis)
    val event = UsageEvents.Event()
    val totals = mutableMapOf<String, Long>()
    var foregroundPackageName: String? = null
    var foregroundStartedAt = 0L

    fun closeForeground(atMillis: Long) {
        val packageName = foregroundPackageName ?: return
        val duration = (atMillis.coerceAtMost(endMillis) - foregroundStartedAt).coerceAtLeast(0L)
        if (duration > 0L) {
            totals[packageName] = (totals[packageName] ?: 0L) + duration
        }
        foregroundPackageName = null
        foregroundStartedAt = 0L
    }

    while (events.hasNextEvent()) {
        events.getNextEvent(event)
        val packageName = event.packageName ?: continue
        val eventTime = event.timeStamp.coerceIn(startMillis, endMillis)
        when (event.eventType) {
            UsageEvents.Event.ACTIVITY_RESUMED,
            UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                if (foregroundPackageName != packageName) {
                    closeForeground(eventTime)
                    foregroundPackageName = packageName
                    foregroundStartedAt = eventTime
                }
            }

            UsageEvents.Event.ACTIVITY_PAUSED,
            UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                if (foregroundPackageName == packageName) {
                    closeForeground(eventTime)
                }
            }
        }
    }

    closeForeground(endMillis)
    return totals.filterValues { it > 0L }
}

fun UsageStatsManager.queryTodayAppIntervals(startMillis: Long, endMillis: Long): List<AppUsageInterval> {
    val events = queryEvents(startMillis, endMillis)
    val event = UsageEvents.Event()
    val intervals = mutableListOf<AppUsageInterval>()
    var foregroundPackageName: String? = null
    var foregroundStartedAt = 0L

    fun closeForeground(atMillis: Long) {
        val packageName = foregroundPackageName ?: return
        val start = foregroundStartedAt.coerceAtLeast(startMillis)
        val end = atMillis.coerceAtMost(endMillis)
        if (end - start >= 3_000L) {
            intervals.add(AppUsageInterval(packageName, start, end))
        }
        foregroundPackageName = null
        foregroundStartedAt = 0L
    }

    while (events.hasNextEvent()) {
        events.getNextEvent(event)
        val packageName = event.packageName ?: continue
        val eventTime = event.timeStamp.coerceIn(startMillis, endMillis)
        when (event.eventType) {
            UsageEvents.Event.ACTIVITY_RESUMED,
            UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                if (foregroundPackageName != packageName) {
                    closeForeground(eventTime)
                    foregroundPackageName = packageName
                    foregroundStartedAt = eventTime
                }
            }

            UsageEvents.Event.ACTIVITY_PAUSED,
            UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                if (foregroundPackageName == packageName) {
                    closeForeground(eventTime)
                }
            }
        }
    }

    closeForeground(endMillis)
    return intervals
}

fun UsageStatsManager.queryForegroundUsageByEventsDaily(
    startMillis: Long,
    endMillis: Long
): Map<Long, Map<String, Long>> {
    val events = queryEvents(startMillis, endMillis)
    val event = UsageEvents.Event()
    val totals = mutableMapOf<Long, MutableMap<String, Long>>()
    var foregroundPackageName: String? = null
    var foregroundStartedAt = 0L

    fun addDuration(packageName: String, fromMillis: Long, toMillis: Long) {
        var from = fromMillis.coerceAtLeast(startMillis)
        val to = toMillis.coerceAtMost(endMillis)
        while (from < to) {
            val fromDate = Instant.ofEpochMilli(from).atZone(ZoneId.systemDefault()).toLocalDate()
            val nextDayStart = fromDate.plusDays(1)
                .atStartOfDay(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
            val chunkEnd = minOf(to, nextDayStart)
            val duration = (chunkEnd - from).coerceAtLeast(0L)
            if (duration > 0L) {
                val day = fromDate.toEpochDay()
                val dayTotals = totals.getOrPut(day) { mutableMapOf() }
                dayTotals[packageName] = (dayTotals[packageName] ?: 0L) + duration
            }
            from = chunkEnd
        }
    }

    fun closeForeground(atMillis: Long) {
        val packageName = foregroundPackageName ?: return
        addDuration(packageName, foregroundStartedAt, atMillis)
        foregroundPackageName = null
        foregroundStartedAt = 0L
    }

    while (events.hasNextEvent()) {
        events.getNextEvent(event)
        val packageName = event.packageName ?: continue
        val eventTime = event.timeStamp.coerceIn(startMillis, endMillis)
        when (event.eventType) {
            UsageEvents.Event.ACTIVITY_RESUMED,
            UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                if (foregroundPackageName != packageName) {
                    closeForeground(eventTime)
                    foregroundPackageName = packageName
                    foregroundStartedAt = eventTime
                }
            }

            UsageEvents.Event.ACTIVITY_PAUSED,
            UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                if (foregroundPackageName == packageName) {
                    closeForeground(eventTime)
                }
            }
        }
    }

    closeForeground(endMillis)
    return totals
        .mapValues { dayEntry -> dayEntry.value.filterValues { it > 0L } }
        .filterValues { it.isNotEmpty() }
}

fun averageUsageOnMeasuredDays(
    selectedPackages: Set<String>,
    dailyUsage: Map<Long, Map<String, Long>>,
    totalUsage: Map<String, Long>
): Long {
    if (selectedPackages.isEmpty()) return 0L
    val dailyTotals = dailyUsage.values.map { dayUsage ->
        selectedPackages.sumOf { dayUsage[it] ?: 0L }
    }
    val measuredDays = dailyTotals.filter { it > 0L }
    if (measuredDays.isNotEmpty()) {
        return measuredDays.sum() / measuredDays.size
    }
    return selectedPackages.sumOf { totalUsage[it] ?: 0L } / BASELINE_LOOKBACK_DAYS
}

fun averageUsageOnDays(
    selectedPackages: Set<String>,
    dailyUsage: Map<Long, Map<String, Long>>,
    totalUsage: Map<String, Long>,
    days: List<Long>
): Long {
    if (selectedPackages.isEmpty()) return 0L
    if (days.isEmpty()) {
        return averageUsageOnMeasuredDays(selectedPackages, dailyUsage, totalUsage)
    }
    return days.sumOf { day ->
        selectedPackages.sumOf { packageName -> dailyUsage[day]?.get(packageName) ?: 0L }
    } / days.size
}

fun measuredUsageEpochDays(
    selectedPackages: Set<String>,
    dailyUsage: Map<Long, Map<String, Long>>
): List<Long> {
    if (selectedPackages.isEmpty()) return emptyList()
    return dailyUsage
        .filterValues { dayUsage -> selectedPackages.sumOf { dayUsage[it] ?: 0L } > 0L }
        .keys
        .sorted()
}

fun measuredUsageDays(
    selectedPackages: Set<String>,
    dailyUsage: Map<Long, Map<String, Long>>
): Int {
    return measuredUsageEpochDays(selectedPackages, dailyUsage).size
}

fun bestBaselineDailyUsage(
    selectedPackages: Set<String>,
    storedDailyUsage: Map<Long, Map<String, Long>>,
    liveDailyUsage: Map<Long, Map<String, Long>>
): Map<Long, Map<String, Long>> {
    if (storedDailyUsage.isEmpty()) return liveDailyUsage
    if (liveDailyUsage.isEmpty()) return storedDailyUsage
    val liveMeasuredDays = measuredUsageDays(selectedPackages, liveDailyUsage)
    val storedMeasuredDays = measuredUsageDays(selectedPackages, storedDailyUsage)
    return if (liveMeasuredDays > storedMeasuredDays) liveDailyUsage else storedDailyUsage
}

fun baselineForWeekday(
    selectedPackages: Set<String>,
    baselineDailyUsage: Map<Long, Map<String, Long>>,
    targetEpochDay: Long
): Long {
    val targetDayOfWeek = LocalDate.ofEpochDay(targetEpochDay).dayOfWeek
    val matchingDays = baselineDailyUsage
        .filterKeys { LocalDate.ofEpochDay(it).dayOfWeek == targetDayOfWeek }
        .values
        .map { dayUsage -> selectedPackages.sumOf { dayUsage[it] ?: 0L } }
        .filter { it > 0L }
    return if (matchingDays.isNotEmpty()) matchingDays.sum() / matchingDays.size else 0L
}

data class UsageBar(
    val label: String,
    val duration: Long,
    val baselineDuration: Long
)

fun buildCompletedProgressDays(
    selectedPackages: Set<String>,
    baselineDailyUsage: Map<Long, Map<String, Long>>,
    dailyUsage: Map<Long, Map<String, Long>>,
    appInstallEpochDay: Long
): List<UsageBar> {
    if (selectedPackages.isEmpty()) return emptyList()
    val todayEpochDay = LocalDate.now().toEpochDay()
    val firstScrollLessDay = (appInstallEpochDay + 1L).coerceAtMost(todayEpochDay)
    val firstChartDay = maxOf(firstScrollLessDay, todayEpochDay - 6L)
    return (firstChartDay until todayEpochDay).map { day ->
        val duration = selectedPackages.sumOf { dailyUsage[day]?.get(it) ?: 0L }
        UsageBar(
            label = day.shortDayLabel(),
            duration = duration,
            baselineDuration = baselineForWeekday(
                selectedPackages = selectedPackages,
                baselineDailyUsage = baselineDailyUsage,
                targetEpochDay = day
            )
        )
    }
}

fun averageScrollLessUsage(
    selectedPackages: Set<String>,
    dailyUsage: Map<Long, Map<String, Long>>,
    appInstallEpochDay: Long
): Long {
    if (selectedPackages.isEmpty()) return 0L
    val todayEpochDay = LocalDate.now().toEpochDay()
    val firstScrollLessDay = (appInstallEpochDay + 1L).coerceAtMost(todayEpochDay)
    val firstChartDay = maxOf(firstScrollLessDay, todayEpochDay - 6L)
    if (firstChartDay >= todayEpochDay) return 0L
    val dailyTotals = (firstChartDay until todayEpochDay).map { day ->
        selectedPackages.sumOf { dailyUsage[day]?.get(it) ?: 0L }
    }
    return dailyTotals.sum() / dailyTotals.size
}

fun BlackWhiteSettings.withTestStatsSelection(): BlackWhiteSettings {
    return copy(
        isPro = true,
        selectedPackages = setOf(
            TEST_FACEBOOK_PACKAGE,
            TEST_INSTAGRAM_PACKAGE,
            TEST_YOUTUBE_PACKAGE
        )
    )
}

fun buildTestUsageSnapshot(): SystemUsageSnapshot {
    val today = LocalDate.now().toEpochDay()
    val installDay = today - 6L
    val beforeInstallDaily = ((BASELINE_LOOKBACK_DAYS + 6L) downTo 7L).associate { daysAgo ->
        val day = today - daysAgo
        day to mapOf(
            TEST_FACEBOOK_PACKAGE to testMinutes(day, weekday = 50, weekend = 95),
            TEST_INSTAGRAM_PACKAGE to testMinutes(day, weekday = 105, weekend = 155),
            TEST_YOUTUBE_PACKAGE to testMinutes(day, weekday = 85, weekend = 145),
            TEST_DUOCARDS_PACKAGE to testMinutes(day, weekday = 42, weekend = 55),
            TEST_TELEGRAM_PACKAGE to testMinutes(day, weekday = 38, weekend = 50),
            TEST_TWITTER_PACKAGE to testMinutes(day, weekday = 28, weekend = 65)
        )
    }
    val scrollLessDaily = (6L downTo 1L).associate { daysAgo ->
        val day = today - daysAgo
        day to mapOf(
            TEST_FACEBOOK_PACKAGE to testMinutes(day, weekday = 28, weekend = 58),
            TEST_INSTAGRAM_PACKAGE to testMinutes(day, weekday = 62, weekend = 100),
            TEST_YOUTUBE_PACKAGE to testMinutes(day, weekday = 55, weekend = 92),
            TEST_DUOCARDS_PACKAGE to testMinutes(day, weekday = 40, weekend = 52),
            TEST_TELEGRAM_PACKAGE to testMinutes(day, weekday = 34, weekend = 44),
            TEST_TWITTER_PACKAGE to testMinutes(day, weekday = 15, weekend = 32)
        )
    }
    val todayUsage = mapOf(
        TEST_FACEBOOK_PACKAGE to TimeUnit.MINUTES.toMillis(18),
        TEST_INSTAGRAM_PACKAGE to TimeUnit.MINUTES.toMillis(41),
        TEST_YOUTUBE_PACKAGE to TimeUnit.MINUTES.toMillis(36),
        TEST_DUOCARDS_PACKAGE to TimeUnit.MINUTES.toMillis(31),
        TEST_TELEGRAM_PACKAGE to TimeUnit.MINUTES.toMillis(22),
        TEST_TWITTER_PACKAGE to TimeUnit.MINUTES.toMillis(9)
    )
    val todayStart = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val demoIntervals = listOf(
        AppUsageInterval(TEST_YOUTUBE_PACKAGE, todayStart + TimeUnit.HOURS.toMillis(10) + TimeUnit.MINUTES.toMillis(15), todayStart + TimeUnit.HOURS.toMillis(10) + TimeUnit.MINUTES.toMillis(51)),
        AppUsageInterval(TEST_INSTAGRAM_PACKAGE, todayStart + TimeUnit.HOURS.toMillis(14) + TimeUnit.MINUTES.toMillis(20), todayStart + TimeUnit.HOURS.toMillis(15) + TimeUnit.MINUTES.toMillis(0)),
        AppUsageInterval(TEST_FACEBOOK_PACKAGE, todayStart + TimeUnit.HOURS.toMillis(18) + TimeUnit.MINUTES.toMillis(10), todayStart + TimeUnit.HOURS.toMillis(18) + TimeUnit.MINUTES.toMillis(28)),
        AppUsageInterval(TEST_INSTAGRAM_PACKAGE, todayStart + TimeUnit.HOURS.toMillis(21) + TimeUnit.MINUTES.toMillis(5), todayStart + TimeUnit.HOURS.toMillis(21) + TimeUnit.MINUTES.toMillis(46))
    )
    return SystemUsageSnapshot(
        last7Days = scrollLessDaily.totalUsageByPackage(),
        last7DaysDaily = scrollLessDaily,
        beforeInstallUsage = beforeInstallDaily.totalUsageByPackage(),
        beforeInstallDailyUsage = beforeInstallDaily,
        today = todayUsage,
        todayIntervals = demoIntervals,
        appInstallEpochDay = installDay
    )
}

fun buildTestBreakHistory(): Map<Long, DailyBreakStats> {
    val today = LocalDate.now().toEpochDay()
    return mapOf(
        today - 6L to DailyBreakStats(pauseCount = 1, allowedAppCount = 0),
        today - 5L to DailyBreakStats(pauseCount = 2, allowedAppCount = 1),
        today - 4L to DailyBreakStats(pauseCount = 1, allowedAppCount = 0),
        today - 3L to DailyBreakStats(pauseCount = 3, allowedAppCount = 1),
        today - 2L to DailyBreakStats(pauseCount = 1, allowedAppCount = 0),
        today - 1L to DailyBreakStats(pauseCount = 2, allowedAppCount = 1)
    )
}

private fun testMinutes(epochDay: Long, weekday: Long, weekend: Long): Long {
    val isWeekend = LocalDate.ofEpochDay(epochDay).dayOfWeek.value >= 6
    val minutes = if (isWeekend) weekend else weekday
    return TimeUnit.MINUTES.toMillis(minutes)
}

fun Map<String, Long>.maxMergedWith(other: Map<String, Long>): Map<String, Long> {
    if (isEmpty()) return other
    if (other.isEmpty()) return this
    return (keys + other.keys).associateWith { key ->
        maxOf(this[key] ?: 0L, other[key] ?: 0L)
    }.filterValues { it > 0L }
}

fun Map<String, Long>.withFallback(fallback: Map<String, Long>): Map<String, Long> {
    if (isEmpty()) return fallback
    if (fallback.isEmpty()) return this
    return (keys + fallback.keys).associateWith { key ->
        val storedValue = this[key] ?: 0L
        if (storedValue > 0L) storedValue else fallback[key] ?: 0L
    }.filterValues { it > 0L }
}

fun Map<Long, Map<String, Long>>.withDailyFallback(
    fallback: Map<Long, Map<String, Long>>
): Map<Long, Map<String, Long>> {
    if (isEmpty()) return fallback
    if (fallback.isEmpty()) return this
    return (keys + fallback.keys).associateWith { day ->
        (this[day].orEmpty()).withFallback(fallback[day].orEmpty())
    }.filterValues { it.isNotEmpty() }
}
