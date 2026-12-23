package com.devriez.blackwhite.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OverviewTrackerTest {
    @Test
    fun onlyAProtectedAppCanStartTheGracePeriod() {
        val tracker = OverviewTracker()
        assertFalse(tracker.observe(0, true))
        tracker.reset("app")
        assertTrue(tracker.observe(100, true))
        assertTrue(tracker.observe(500, true))
        assertEquals(4600L, tracker.remaining(500))
        assertEquals(0L, tracker.remaining(5100))
    }

    @Test
    fun homeWithoutTaskCardsDoesNotCountAsOverview() {
        val signals = OverviewSignals()
        signals.add("launcher:id/workspace", "RecentsView")
        assertNull(signals.evidence)
    }

    @Test
    fun lostOverviewResetsAfterBriefTolerance() {
        val tracker = OverviewTracker()
        tracker.reset("app")
        tracker.observe(0, true)
        tracker.observe(100, false)
        tracker.observe(499, false)
        assertTrue(tracker.confirmed)
        tracker.observe(500, false)
        assertNull(tracker.source)
    }
}
