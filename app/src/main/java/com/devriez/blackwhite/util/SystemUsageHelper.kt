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
import com.devriez.blackwhite.data.model.AppUsageInterval
import com.devriez.blackwhite.data.model.InstalledApp
import com.devriez.blackwhite.data.model.SystemUsageSnapshot
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

internal const val BASELINE_LOOKBACK_DAYS = 30L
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

fun List<InstalledApp>.recommendedForSelection(): List<InstalledApp> {
    val recommendedPackages = RecommendedAppPackages.toSet()
    return filter { it.packageName in recommendedPackages }
        .sortedBy { it.label.lowercase() }
}

fun List<InstalledApp>.alphabeticalExcept(excludedPackages: Set<String>): List<InstalledApp> = filterNot { it.packageName in excludedPackages }
    .sortedBy { it.label.lowercase() }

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
    val sessions = usageStatsManager.querySessions(start, now)
    val dailyUsage = sessions.dailyTotals(ZoneId.systemDefault())
    val beforeInstallDailyUsage = usageStatsManager.queryDailyUsageStats(beforeInstallStart, installDayStart)
    val usage = dailyUsage.totalUsageByPackage()
    val beforeInstallUsage = beforeInstallDailyUsage.totalUsageByPackage()
    val todayIntervals = sessions.filter { it.endMillis > todayStart }.map {
        it.copy(startMillis = maxOf(it.startMillis, todayStart))
    }
    return SystemUsageSnapshot(
        last7Days = usage,
        last7DaysDaily = dailyUsage,
        beforeInstallUsage = beforeInstallUsage,
        beforeInstallDailyUsage = beforeInstallDailyUsage,
        today = todayIntervals.groupBy { it.packageName }.mapValues { (_, sessions) ->
            sessions.sumOf { it.endMillis - it.startMillis }
        },
        todayIntervals = todayIntervals.filter { it.endMillis - it.startMillis >= 3_000L },
        appInstallEpochDay = installEpochDay
    )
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

fun List<UsageStats>.toDailyUsageByPackage(): Map<Long, Map<String, Long>> = groupBy { usageStat ->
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

fun Context.appInstallEpochDay(): Long {
    val firstInstallTime = runCatching {
        packageManager.getPackageInfo(packageName, 0).firstInstallTime
    }.getOrDefault(System.currentTimeMillis())
    return Instant.ofEpochMilli(firstInstallTime)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
        .toEpochDay()
}

// MOVE_TO_* are the API 26 names for the same event values as ACTIVITY_RESUMED/PAUSED.
@Suppress("DEPRECATION")
private fun UsageStatsManager.querySessions(startMillis: Long, endMillis: Long): List<AppUsageInterval> {
    val events = queryEvents(startMillis, endMillis) ?: return emptyList()
    val event = UsageEvents.Event()
    val intervals = mutableListOf<AppUsageInterval>()
    var foregroundPackageName: String? = null
    var foregroundStartedAt = 0L

    fun closeForeground(atMillis: Long) {
        val packageName = foregroundPackageName ?: return
        val start = foregroundStartedAt.coerceAtLeast(startMillis)
        val end = atMillis.coerceAtMost(endMillis)
        if (end > start) {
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
            UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                if (foregroundPackageName != packageName) {
                    closeForeground(eventTime)
                    foregroundPackageName = packageName
                    foregroundStartedAt = eventTime
                }
            }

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
