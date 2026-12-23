package com.devriez.blackwhite.ui.apps

import com.devriez.blackwhite.data.model.InstalledApp
import com.devriez.blackwhite.util.alphabeticalExcept
import com.devriez.blackwhite.util.recommendedForSelection

internal data class AppGroup(val title: String, val apps: List<InstalledApp>)

internal fun groupApps(apps: List<InstalledApp>, selected: Set<String>, query: String): List<AppGroup> {
    val matches = apps.filter { query.isBlank() || it.label.contains(query, ignoreCase = true) }
    val chosen = matches.filter { it.packageName in selected }.sortedBy { it.label.lowercase() }
    val recommended = matches.recommendedForSelection().filterNot { it.packageName in selected }
    val other = matches.alphabeticalExcept(selected + recommended.map { it.packageName })
    return listOf(
        AppGroup("Выбранные", chosen),
        AppGroup("Соцсети", recommended),
        AppGroup("Остальные", other)
    ).filter { it.apps.isNotEmpty() }
}
