package com.devriez.blackwhite.data.local

import com.devriez.blackwhite.domain.DaySchedule
import com.devriez.blackwhite.domain.PauseInterval
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsCodecTest {
    @Test
    fun weeklyScheduleRoundTripsWithMinutes() {
        val week = (1..7).associateWith { DaySchedule(it, 15, 20, 45) }
        assertEquals(week, decodeDaySchedules(encodeDaySchedules(week), 9, 22))
    }

    @Test
    fun invalidSettingsUseBoundedDefaults() {
        val days = decodeDaySchedules("broken", -1, 25)
        assertEquals(7, days.size)
        assertEquals(DaySchedule(0, 0, 23, 0), days[1])
        assertTrue(decodeDailyUsageMap("broken").isEmpty())
    }

    @Test
    fun historyPreservesLongDurationsAndIgnoresInvalidValues() {
        val usage = mapOf(1L to mapOf("a" to 5_000_000_000L, "b" to -1L))
        assertEquals(mapOf(1L to mapOf("a" to 5_000_000_000L)), decodeDailyUsageMap(encodeDailyUsageMap(usage)))
    }

    @Test
    fun pausesAreRestoredOnlyOnTheirLocalCalendarDay() {
        val day = LocalDate.of(2025, 6, 10)
        val start = day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val pauses = listOf(PauseInterval(true, start, start + 1000, "app"))
        val json = encodePauseIntervals(pauses)
        assertEquals(pauses, decodePauseIntervals(json, day.toEpochDay()))
        assertTrue(decodePauseIntervals(json, day.plusDays(1).toEpochDay()).isEmpty())
    }
}
