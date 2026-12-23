package com.devriez.blackwhite.util

import com.devriez.blackwhite.data.model.AppUsageInterval
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class UsageMetricsTest {
    @Test
    fun splitsSessionsAtLocalMidnightOnAShortDay() {
        val zone = ZoneId.of("Europe/Berlin")
        val date = LocalDate.of(2025, 3, 30)
        val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val totals = listOf(AppUsageInterval("a", start - 500, end + 300)).dailyTotals(zone)
        assertEquals(500L, totals[date.toEpochDay() - 1]?.get("a"))
        assertEquals(23 * 3_600_000L, totals[date.toEpochDay()]?.get("a"))
        assertEquals(300L, totals[date.toEpochDay() + 1]?.get("a"))
    }

    @Test
    fun excludesPartialAndUnknownDaysButIncludesMeasuredZeroDays() {
        val data = mapOf(
            1L to mapOf("a" to 500L),
            2L to mapOf("a" to 100L),
            3L to mapOf("b" to 500L),
            4L to emptyMap(),
            5L to mapOf("a" to 500L)
        )
        val result = completedUsage(setOf("a"), data, 1, 5, 1, mapOf("a" to 200L))
        assertEquals(3, result.days)
        assertEquals(100L, result.average("a"))
    }

    @Test
    fun overlappingSourcesDoNotDoubleCountUsage() {
        val stored = mapOf(1L to mapOf("a" to 10L))
        val live = mapOf(1L to mapOf("a" to 5L, "b" to 7L))
        assertEquals(mapOf("a" to 10L, "b" to 7L), stored.withDailyFallback(live)[1L])
    }
}
