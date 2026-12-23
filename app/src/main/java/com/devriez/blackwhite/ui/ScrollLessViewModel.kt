package com.devriez.blackwhite.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.devriez.blackwhite.data.local.SettingsStore
import com.devriez.blackwhite.data.model.InstalledApp
import com.devriez.blackwhite.data.model.PermissionSnapshot
import com.devriez.blackwhite.data.model.SystemUsageSnapshot
import com.devriez.blackwhite.domain.BlackWhiteSettings
import com.devriez.blackwhite.domain.QuickFilterStyle
import com.devriez.blackwhite.util.hasUsageStatsPermission
import com.devriez.blackwhite.util.isAccessibilityServiceEnabled
import com.devriez.blackwhite.util.loadLaunchableApps
import com.devriez.blackwhite.util.loadSystemUsageSnapshot
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal data class DeviceState(
    val apps: List<InstalledApp> = emptyList(),
    val permissions: PermissionSnapshot = PermissionSnapshot(false, false),
    val usage: SystemUsageSnapshot = SystemUsageSnapshot()
)

internal class ScrollLessViewModel(application: Application) : AndroidViewModel(application) {
    private val store = SettingsStore(application)
    val settings = store.settings.stateIn(viewModelScope, SharingStarted.Eagerly, BlackWhiteSettings())

    // Collect only while the UI is started. Returning from Android Settings refreshes grants immediately.
    fun deviceState(preview: Boolean, historyRequested: Boolean) = flow {
        val context = getApplication<Application>()
        val apps = context.loadLaunchableApps()
        var savedDay: Long? = null
        while (true) {
            val permissions = PermissionSnapshot(context.isAccessibilityServiceEnabled(), context.hasUsageStatsPermission())
            val usage = if (permissions.usageStatsGranted && (!preview || historyRequested)) {
                try {
                    context.loadSystemUsageSnapshot()
                } catch (_: SecurityException) {
                    // Android may revoke usage access between the permission check and the query.
                    SystemUsageSnapshot()
                }
            } else {
                SystemUsageSnapshot()
            }
            emit(DeviceState(apps, permissions, usage))
            val today = LocalDate.now().toEpochDay()
            if (!preview && savedDay != today && usage.last7DaysDaily.isNotEmpty()) {
                store.saveCompletedUsage(usage.last7DaysDaily, usage.appInstallEpochDay)
                savedDay = today
            }
            if (!preview) store.captureBaselineIfEmpty(usage.beforeInstallUsage, usage.beforeInstallDailyUsage)
            delay(REFRESH_INTERVAL_MS)
        }
    }.flowOn(Dispatchers.IO)

    fun resumeFilter() = viewModelScope.launch {
        store.clearPause()
        store.clearAllowedApp()
        store.setAppEnabled(true)
    }

    fun pause(emergency: Boolean = false) = viewModelScope.launch {
        val limit = if (emergency) BlackWhiteSettings.DAILY_EMERGENCY_PAUSE_LIMIT else BlackWhiteSettings.DAILY_PAUSE_LIMIT
        if (settings.value.pauseCountToday < limit) {
            store.setAppEnabled(true)
            store.pauseFor(15, limit)
        }
    }

    fun allowApp(packageName: String) = viewModelScope.launch {
        store.clearPause()
        store.setAppEnabled(true)
        store.allowOneApp(packageName)
    }

    fun disableUntilTomorrow() = viewModelScope.launch {
        store.clearPause()
        store.clearAllowedApp()
        store.setAppEnabled(false)
    }

    fun togglePackage(name: String, checked: Boolean) = viewModelScope.launch { store.togglePackage(name, checked) }
    fun setPro(enabled: Boolean) = viewModelScope.launch { store.setPro(enabled) }
    fun setTestStatsEnabled(enabled: Boolean) = viewModelScope.launch { store.setTestStatsEnabled(enabled) }
    fun setFirstLaunchPreview(enabled: Boolean) = viewModelScope.launch { store.setFirstLaunchPreview(enabled) }
    fun resetBreakCounters() = viewModelScope.launch { store.resetBreakCounters() }
    fun setQuickFilterStyle(style: QuickFilterStyle) = viewModelScope.launch { store.setQuickFilterStyle(style) }
    fun triggerDemoRamp() = viewModelScope.launch { store.triggerDemoRamp() }
    fun setFadeSeconds(seconds: Int) = viewModelScope.launch { store.setFadeSeconds(seconds) }
    fun setScheduleEnabled(enabled: Boolean) = viewModelScope.launch { store.setScheduleEnabled(enabled) }
    fun setScheduleForDays(days: Set<Int>, startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) = viewModelScope.launch { store.setScheduleForDays(days, startHour, startMinute, endHour, endMinute) }

    private companion object {
        const val REFRESH_INTERVAL_MS = 15_000L
    }
}
