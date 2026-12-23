package com.devriez.blackwhite.ui.apps

import com.devriez.blackwhite.data.model.InstalledApp
import org.junit.Assert.assertEquals
import org.junit.Test

class AppGroupTest {
    @Test
    fun selectedRecommendationsAppearOnlyOnceAndSearchIgnoresCase() {
        val selected = InstalledApp("YouTube", "com.google.android.youtube")
        val other = InstalledApp("YouTrack", "example.tracker")
        val apps = listOf(other, selected, InstalledApp("Notes", "example.notes"))
        val groups = groupApps(apps, setOf(selected.packageName), "YOU")
        assertEquals(listOf(listOf(selected), listOf(other)), groups.map { it.apps })
    }
}
