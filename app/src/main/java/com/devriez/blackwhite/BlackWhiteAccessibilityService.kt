package com.devriez.blackwhite

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

class BlackWhiteAccessibilityService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var settingsStore: SettingsStore
    private var currentSettings = BlackWhiteSettings()
    private var currentPackageName: String? = null
    private var usagePackageName: String? = null
    private var usageStartedAtMillis: Long = 0L
    private var lastSelectedPackageName: String? = null
    private var lastSelectedAtMillis: Long = 0L
    private var overlayView: View? = null
    private var fullModeApplied = false
    private var pendingClearJob: Job? = null
    private var protectionStartedAtMillis: Long = 0L
    private var protectionFlushJob: Job? = null
    private var allowedRefreshJob: Job? = null
    private var lastPublishedActivePackageName: String? = null
    private var filterRampPackageName: String? = null
    private var filterRampStartedAtMillis: Long = 0L
    private var filterRampElapsedMillis: Long = 0L
    private data class PausedRamp(val elapsedMillis: Long, val closedAtMillis: Long)
    private val pausedRamps = mutableMapOf<String, PausedRamp>()
    private val overview = OverviewTracker()
    private var overviewJob: Job? = null
    private var screenOff = false
    private var activityWindow = -1
    private var activityPackage: String? = null
    private var activityClass: String? = null
    private val homePackage by lazy {
        packageManager.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY
        )?.activityInfo?.packageName?.takeUnless { it == "android" }
    }
    private var overlayRampJob: Job? = null

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    screenOff = true
                    endOverview()
                    pendingClearJob?.cancel()
                    recordProtectionUntilNow()
                    recordUsageUntilNow()
                    lastSelectedPackageName = null
                    clearFilters()
                }
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                    screenOff = false
                    updateFilterForCurrentPackage()
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        settingsStore = SettingsStore(applicationContext)
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        runCatching { registerReceiver(screenStateReceiver, filter) }
        scope.launch {
            settingsStore.settings.collectLatest { settings ->
                currentSettings = settings
                updateFilterForCurrentPackage()
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            activityWindow = event.windowId
            activityPackage = event.packageName?.toString()
            activityClass = event.className?.toString()
        }
        event?.packageName?.toString()?.let { pkg ->
            recordUsageIfPackageChanged(pkg)
            currentPackageName = pkg
        }
        updateFilterForCurrentPackage()
    }

    override fun onInterrupt() {
        endOverview()
        pendingClearJob?.cancel()
        recordProtectionUntilNow()
        clearFilters()
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(screenStateReceiver) }
        recordUsageUntilNow()
        recordProtectionUntilNow()
        pendingClearJob?.cancel()
        protectionFlushJob?.cancel()
        allowedRefreshJob?.cancel()
        overlayRampJob?.cancel()
        clearFilters()
        scope.cancel()
        super.onDestroy()
    }

    private fun recordUsageIfPackageChanged(nextPackageName: String) {
        if (nextPackageName == usagePackageName) return
        recordUsageUntilNow()
        usagePackageName = nextPackageName
        usageStartedAtMillis = System.currentTimeMillis()
    }

    private fun recordUsageUntilNow() {
        val packageName = usagePackageName ?: return
        val startedAt = usageStartedAtMillis
        if (startedAt <= 0L) return
        val duration = System.currentTimeMillis() - startedAt
        if (duration < 1_000L) return
        scope.launch(Dispatchers.IO) {
            settingsStore.addUsage(packageName, duration)
        }
    }

    private fun startProtectionTimer() {
        if (protectionStartedAtMillis <= 0L) {
            protectionStartedAtMillis = System.currentTimeMillis()
        }
        if (protectionFlushJob?.isActive == true) return
        protectionFlushJob = scope.launch {
            while (true) {
                delay(PROTECTION_FLUSH_INTERVAL_MS)
                flushProtectionProgress()
            }
        }
    }

    private fun recordProtectionUntilNow() {
        protectionFlushJob?.cancel()
        protectionFlushJob = null
        val startedAt = protectionStartedAtMillis
        if (startedAt <= 0L) return
        protectionStartedAtMillis = 0L
        val duration = System.currentTimeMillis() - startedAt
        if (duration < 1_000L) return
        scope.launch(Dispatchers.IO) {
            settingsStore.addProtectionTime(duration)
        }
    }

    private fun flushProtectionProgress() {
        val startedAt = protectionStartedAtMillis
        if (startedAt <= 0L) return
        val now = System.currentTimeMillis()
        val duration = now - startedAt
        if (duration < 1_000L) return
        protectionStartedAtMillis = now
        scope.launch(Dispatchers.IO) {
            settingsStore.addProtectionTime(duration)
        }
    }

    private fun isDeviceLocked(): Boolean {
        val keyguardManager = getSystemService(KEYGUARD_SERVICE) as? KeyguardManager
        return screenOff || keyguardManager?.isKeyguardLocked == true
    }

    private fun endOverview() {
        overview.reset()
        overviewJob?.cancel()
        overviewJob = null
    }

    private fun eligible(pkg: String): Boolean =
        pkg in currentSettings.selectedPackages && currentSettings.isAppEnabled &&
            !currentSettings.isPaused() && !currentSettings.isPackageAllowed(pkg) &&
            currentSettings.isWithinSchedule(LocalTime.now(), LocalDate.now().dayOfWeek.value)

    // Check visible UI structure only. Never read labels, screen text or thumbnails.
    private fun overviewEvidence(root: AccessibilityNodeInfo): String? {
        val signals = OverviewSignals()
        if (activityWindow == root.windowId && activityPackage == root.packageName?.toString()) {
            signals.activityHint(activityClass)
        }
        var budget = 90
        fun visit(node: AccessibilityNodeInfo, depth: Int) {
            if (--budget < 0 || depth > 12 || !node.isVisibleToUser) return
            signals.add(node.viewIdResourceName, node.className?.toString())
            for (index in 0 until node.childCount.coerceAtMost(32)) {
                if (budget <= 0) break
                val child = node.getChild(index) ?: continue
                try { visit(child, depth + 1) } finally { child.recycle() }
            }
        }
        visit(root, 0)
        return signals.evidence
    }

    private fun watchOverview() {
        if (overviewJob?.isActive == true) return
        overviewJob = scope.launch {
            while (overview.watching) {
                val remaining = overview.remaining(SystemClock.elapsedRealtime())
                val interval = if (overview.confirmed) 350L else 150L
                delay(if (remaining > 0) minOf(remaining, interval) else interval)
                updateFilterForCurrentPackage()
            }
        }
    }

    private fun handleOverview(): Boolean {
        val source = overview.source ?: return false
        if (!eligible(source) || currentSettings.filterMode != FilterMode.Quick) {
            endOverview()
            return false
        }
        val root = rootInActiveWindow
        val pkg = root?.packageName?.toString()
        if (pkg != null && !isOverviewHost(pkg, homePackage)) {
            root.recycle()
            if (pkg != source || overview.watching) endOverview()
            return false
        }
        val evidence = if (root == null) null else try {
            if (pkg != null && root.refresh()) overviewEvidence(root) else null
        } finally { root.recycle() }
        val now = SystemClock.elapsedRealtime()
        val visible = overview.observe(now, evidence != null)
        pendingClearJob?.cancel()
        if (overview.watching) watchOverview()
        if (!visible) {
            hideQuickOverlay()
            if (!overview.watching) {
                lastSelectedPackageName = null
                recordProtectionUntilNow()
                stopFilterRamp()
                updateActiveSelectedPackage(null)
            }
            val hint = activityClass?.takeIf { activityPackage == pkg }?.substringAfterLast('.')
            OverviewDiagnostics.record("Нет подтверждения · ${pkg ?: "—"} · ${hint ?: "—"}")
            return true
        }
        // Keep the source app's monotonic clock running even when the overlay is hidden.
        if (overview.remaining(now) > 0L) {
            hideQuickOverlay()
            OverviewDiagnostics.record("Недавние · 5 с · $pkg · $evidence")
        } else {
            showQuickOverlay()
            OverviewDiagnostics.record("Недавние · фильтр · $pkg · $evidence")
        }
        return true
    }

    private fun updateFilterForCurrentPackage() {
        val isDemoActive = currentSettings.demoRampUntilMillis > System.currentTimeMillis()
        scheduleDemoRefreshIfNeeded()
        if (isDeviceLocked() || isDemoActive) endOverview()
        else if (handleOverview()) return
        val foregroundPackageName = selectedForegroundPackageName(allowStickyFallback = true)
        updateActiveSelectedPackage(foregroundPackageName)
        scheduleAllowedRefreshIfNeeded(foregroundPackageName)
        val shouldEnable = !isDeviceLocked() && (isDemoActive ||
            (foregroundPackageName != null && eligible(foregroundPackageName)))
        if (OverviewDiagnostics.enabled.value) {
            val root = activeRootPackageName()
            val label = when {
                isDeviceLocked() -> "Блокировка"
                shouldEnable -> "Фильтр"
                root != null && isOverviewHost(root, homePackage) -> "Лаунчер или система"
                else -> "Без фильтра"
            }
            OverviewDiagnostics.record("$label · ${root ?: "—"}")
        }

        if (!shouldEnable) {
            recordProtectionUntilNow()
            scheduleFilterClear()
            return
        }

        startProtectionTimer()
        lastSelectedPackageName = foregroundPackageName
        lastSelectedAtMillis = System.currentTimeMillis()
        pendingClearJob?.cancel()
        when (currentSettings.filterMode) {
            FilterMode.Quick -> {
                disableFullModeIfNeeded()
                if (!isDemoActive) overview.reset(foregroundPackageName)
                startOrResetFilterRamp(foregroundPackageName ?: "demo")
                showQuickOverlay()
            }

            FilterMode.Full -> {
                stopFilterRamp()
                hideQuickOverlay()
                enableFullModeIfAllowed()
            }
        }
    }

    private fun scheduleFilterClear() {
        pendingClearJob?.cancel()
        pendingClearJob = scope.launch {
            delay(FILTER_CLEAR_DELAY_MS)
            val selectedForegroundPackage = selectedActiveWindowPackageName()
            val shouldStillClear = isDeviceLocked() ||
                !currentSettings.isAppEnabled ||
                currentSettings.isPaused() ||
                currentSettings.isPackageAllowed(selectedForegroundPackage) ||
                !currentSettings.isWithinSchedule(LocalTime.now(), LocalDate.now().dayOfWeek.value) ||
                selectedForegroundPackage == null
            if (shouldStillClear) {
                recordProtectionUntilNow()
                lastSelectedPackageName = null
                clearFilters()
            } else {
                updateFilterForCurrentPackage()
            }
        }
    }

    private fun updateActiveSelectedPackage(packageName: String?) {
        if (packageName == lastPublishedActivePackageName) return
        lastPublishedActivePackageName = packageName
        scope.launch(Dispatchers.IO) {
            settingsStore.setActiveSelectedPackage(packageName)
        }
    }

    private fun scheduleAllowedRefreshIfNeeded(packageName: String?) {
        if (!currentSettings.isPackageAllowed(packageName)) {
            allowedRefreshJob?.cancel()
            allowedRefreshJob = null
            return
        }
        if (allowedRefreshJob?.isActive == true) return
        val delayMillis = (currentSettings.allowedUntilMillis - System.currentTimeMillis()).coerceAtLeast(0L) + 250L
        allowedRefreshJob = scope.launch {
            delay(delayMillis)
            updateFilterForCurrentPackage()
        }
    }

    private fun selectedForegroundPackageName(allowStickyFallback: Boolean): String? {
        if (isDeviceLocked()) {
            return null
        }
        val activeRootPackage = activeRootPackageName()
        if (activeRootPackage.isLauncherPackage()) {
            return null
        }
        if (activeRootPackage.isRegularNonSelectedApp()) {
            return null
        }

        selectedActiveWindowPackageName()?.let { return it }

        val eventPackage = currentPackageName
        if (activeRootPackage.isShortSystemInterruption() && eventPackage in currentSettings.selectedPackages) {
            return eventPackage
        }

        val stickyPackage = lastSelectedPackageName
        if (
            allowStickyFallback &&
            overlayView != null &&
            stickyPackage in currentSettings.selectedPackages &&
            eventPackage.isShortSystemInterruption() &&
            System.currentTimeMillis() - lastSelectedAtMillis < STICKY_FALLBACK_MS
        ) {
            return stickyPackage
        }

        return null
    }

    private fun selectedActiveWindowPackageName(): String? {
        val activeRootPackage = rootInActiveWindow?.packageName?.toString()
        if (activeRootPackage.isLauncherPackage()) {
            return null
        }
        if (activeRootPackage.isRegularNonSelectedApp()) {
            return null
        }
        if (activeRootPackage in currentSettings.selectedPackages) {
            return activeRootPackage
        }

        return windows
            .asSequence()
            .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION && (it.isActive || it.isFocused) }
            .mapNotNull { it.root?.packageName?.toString() }
            .firstOrNull { it in currentSettings.selectedPackages }
    }

    private fun activeRootPackageName(): String? {
        return rootInActiveWindow?.packageName?.toString()
    }

    private fun showQuickOverlay() {
        overlayView?.let {
            it.setBackgroundColor(quickOverlayColor())
            return
        }
        val windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val view = View(this).apply {
            setBackgroundColor(quickOverlayColor())
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        runCatching {
            windowManager.addView(view, params)
            overlayView = view
        }
    }

    private var demoRefreshJob: Job? = null

    private fun scheduleDemoRefreshIfNeeded() {
        val now = System.currentTimeMillis()
        val remaining = currentSettings.demoRampUntilMillis - now
        if (remaining <= 0L) {
            demoRefreshJob?.cancel()
            demoRefreshJob = null
            return
        }
        if (demoRefreshJob?.isActive == true) return
        demoRefreshJob = scope.launch {
            while (System.currentTimeMillis() < currentSettings.demoRampUntilMillis) {
                overlayView?.setBackgroundColor(quickOverlayColor())
                delay(50L)
            }
            demoRefreshJob = null
            updateFilterForCurrentPackage()
        }
    }

    private fun quickOverlayColor(): Int {
        val now = System.currentTimeMillis()
        if (currentSettings.demoRampUntilMillis > now) {
            val demoStart = currentSettings.demoRampUntilMillis - 5_000L
            val elapsed = (now - demoStart).coerceIn(0L, 5_000L)
            val alpha = filterAlpha(elapsed, 5_000L, currentSettings.quickFilterStyle == QuickFilterStyle.Light)
            return when (currentSettings.quickFilterStyle) {
                QuickFilterStyle.Light -> Color.argb(alpha, 166, 166, 166)
                QuickFilterStyle.Dark -> Color.argb(alpha, 24, 24, 24)
            }
        }
        val elapsed = if (filterRampPackageName == null) {
            0L
        } else {
            (filterRampElapsedMillis + SystemClock.elapsedRealtime() - filterRampStartedAtMillis)
                .coerceIn(0L, fadeDurationMs)
        }
        val alpha = calculateAlphaForElapsed(elapsed, currentSettings.quickFilterStyle)
        return when (currentSettings.quickFilterStyle) {
            QuickFilterStyle.Light -> Color.argb(alpha, 166, 166, 166)
            QuickFilterStyle.Dark -> Color.argb(alpha, 24, 24, 24)
        }
    }

    private val fadeDurationMs get() = currentSettings.fadeSeconds * 1_000L

    private fun calculateAlphaForElapsed(elapsedMs: Long, style: QuickFilterStyle): Int =
        filterAlpha(elapsedMs, fadeDurationMs, style == QuickFilterStyle.Light)

    private fun startOrResetFilterRamp(packageName: String) {
        if (filterRampPackageName != packageName) {
            stopFilterRamp()
            val now = SystemClock.elapsedRealtime()
            val previous = pausedRamps.remove(packageName)
            filterRampElapsedMillis = if (previous != null && now - previous.closedAtMillis < RAMP_RESET_DELAY_MS) {
                previous.elapsedMillis
            } else {
                0L
            }
            pausedRamps.entries.removeAll { now - it.value.closedAtMillis >= RAMP_RESET_DELAY_MS }
            filterRampPackageName = packageName
            filterRampStartedAtMillis = now
        }
        if (overlayRampJob?.isActive == true) return
        overlayRampJob = scope.launch {
            while (true) {
                val remaining = fadeDurationMs - filterRampElapsedMillis -
                    (SystemClock.elapsedRealtime() - filterRampStartedAtMillis)
                if (remaining <= 0L) {
                    overlayView?.setBackgroundColor(quickOverlayColor())
                    break
                }
                delay(minOf(remaining, (fadeDurationMs / 60).coerceIn(16L, OVERLAY_RAMP_UPDATE_MS)))
                overlayView?.setBackgroundColor(quickOverlayColor())
            }
        }
    }

    private fun stopFilterRamp() {
        overlayRampJob?.cancel()
        overlayRampJob = null
        val now = SystemClock.elapsedRealtime()
        filterRampPackageName?.let { packageName ->
            val elapsed = (filterRampElapsedMillis + now - filterRampStartedAtMillis)
                .coerceIn(0L, fadeDurationMs)
            pausedRamps[packageName] = PausedRamp(elapsed, now)
        }
        filterRampPackageName = null
        filterRampStartedAtMillis = 0L
        filterRampElapsedMillis = 0L
    }

    private fun hideQuickOverlay() {
        val view = overlayView ?: return
        val windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        runCatching { windowManager.removeView(view) }
        overlayView = null
    }

    private fun enableFullModeIfAllowed() {
        if (checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) != PackageManager.PERMISSION_GRANTED) {
            return
        }
        runCatching {
            Settings.Secure.putInt(contentResolver, SETTING_DALTONIZER, DALTONIZER_MONOCHROMACY)
            Settings.Secure.putInt(contentResolver, SETTING_DALTONIZER_ENABLED, 1)
            fullModeApplied = true
        }
    }

    private fun disableFullModeIfNeeded() {
        if (!fullModeApplied) return
        if (checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) != PackageManager.PERMISSION_GRANTED) {
            fullModeApplied = false
            return
        }
        runCatching {
            Settings.Secure.putInt(contentResolver, SETTING_DALTONIZER_ENABLED, 0)
            fullModeApplied = false
        }
    }

    private fun clearFilters() {
        stopFilterRamp()
        hideQuickOverlay()
        disableFullModeIfNeeded()
    }

    companion object {
        private const val SETTING_DALTONIZER_ENABLED = "accessibility_display_daltonizer_enabled"
        private const val SETTING_DALTONIZER = "accessibility_display_daltonizer"
        private const val DALTONIZER_MONOCHROMACY = 0
        private const val FILTER_CLEAR_DELAY_MS = 100L
        private const val PROTECTION_FLUSH_INTERVAL_MS = 5_000L
        private const val STICKY_FALLBACK_MS = 5_000L
        private const val OVERLAY_RAMP_UPDATE_MS = 250L
        private const val RAMP_RESET_DELAY_MS = 120_000L
    }

    private fun String?.isRegularNonSelectedApp(): Boolean {
        return this != null &&
            this !in currentSettings.selectedPackages &&
            !this.isShortSystemInterruption()
    }
}

private fun String?.isShortSystemInterruption(): Boolean {
    return this == null ||
        this == "android" ||
        this == "com.android.systemui" ||
        this.contains("inputmethod", ignoreCase = true)
}

private fun String?.isLauncherPackage(): Boolean {
    return this?.contains("launcher", ignoreCase = true) == true
}
