package com.devriez.blackwhite.util

import com.devriez.blackwhite.data.model.AppUsageInterval
import com.devriez.blackwhite.data.model.SystemUsageSnapshot
import com.devriez.blackwhite.domain.BlackWhiteSettings
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

private const val TEST_FACEBOOK_PACKAGE = "com.facebook.katana"
private const val TEST_INSTAGRAM_PACKAGE = "com.instagram.android"
private const val TEST_YOUTUBE_PACKAGE = "com.google.android.youtube"
private const val TEST_DUOCARDS_PACKAGE = "com.duocards.app"
private const val TEST_TELEGRAM_PACKAGE = "org.telegram.messenger"
private const val TEST_TWITTER_PACKAGE = "com.twitter.android"

fun BlackWhiteSettings.withTestStatsSelection(): BlackWhiteSettings = copy(
    isPro = true,
    selectedPackages = setOf(
        TEST_FACEBOOK_PACKAGE,
        TEST_INSTAGRAM_PACKAGE,
        TEST_YOUTUBE_PACKAGE
    )
)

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

private fun testMinutes(epochDay: Long, weekday: Long, weekend: Long): Long {
    val isWeekend = LocalDate.ofEpochDay(epochDay).dayOfWeek.value >= 6
    val minutes = if (isWeekend) weekend else weekday
    return TimeUnit.MINUTES.toMillis(minutes)
}
