package com.devriez.blackwhite.domain

import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FilterTest {
    private fun scheduled(window: DaySchedule) = BlackWhiteSettings(isPro = true, scheduleEnabled = true, daySchedules = mapOf(1 to window))

    @Test
    fun scheduleIncludesStartButExcludesEnd() {
        val settings = scheduled(DaySchedule(9, 15, 17, 30))
        assertFalse(settings.isWithinSchedule(LocalTime.of(9, 14), 1))
        assertTrue(settings.isWithinSchedule(LocalTime.of(9, 15), 1))
        assertFalse(settings.isWithinSchedule(LocalTime.of(17, 30), 1))
    }

    @Test
    fun overnightWindowCoversBothSidesOfMidnight() {
        val settings = scheduled(DaySchedule(22, 0, 6, 0))
        assertTrue(settings.isWithinSchedule(23, 1))
        assertTrue(settings.isWithinSchedule(0, 1))
        assertFalse(settings.isWithinSchedule(6, 1))
        assertFalse(settings.isWithinSchedule(12, 1))
    }

    @Test
    fun pauseAndAppExceptionExpireIndependently() {
        val settings = BlackWhiteSettings(pausedUntilMillis = 100, allowedPackageName = "a", allowedUntilMillis = 200)
        assertTrue(settings.isPaused(99))
        assertFalse(settings.isPaused(100))
        assertFalse(settings.isPackageAllowed("b", 150))
        assertTrue(settings.isPackageAllowed("a", 150))
        assertFalse(settings.isPackageAllowed("a", 200))
    }

    @Test
    fun limitStillAllowsEditingExistingSelection() {
        val settings = BlackWhiteSettings(selectedPackages = setOf("a", "b"))
        assertTrue(settings.canSelectMore("a"))
        assertFalse(settings.canSelectMore("c"))
        assertTrue(settings.copy(isPro = true).canSelectMore("c"))
    }

    @Test
    fun bothStylesFadeMonotonicallyAndClampAtEndpoints() {
        for (light in listOf(false, true)) {
            val values = (-1L..1001L).map { filterAlpha(it, 1000, light) }
            assertEquals(0, values.first())
            assertEquals(if (light) 220 else 205, values[501])
            assertTrue(values.zipWithNext().all { (a, b) -> a <= b })
            assertEquals(255, values.last())
        }
    }

    @Test
    fun instantaneousFadeDoesNotDivideByZero() {
        assertEquals(255, filterAlpha(0, 0, false))
        assertEquals(0, filterAlpha(0, 1, true))
    }
}
