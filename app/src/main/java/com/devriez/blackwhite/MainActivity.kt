package com.devriez.blackwhite

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import com.devriez.blackwhite.ui.components.HeroButtonContent
import com.devriez.blackwhite.ui.progress.TodayTimelineCard
import com.devriez.blackwhite.data.model.AppUsageInterval
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devriez.blackwhite.data.model.InstalledApp
import com.devriez.blackwhite.data.model.PermissionSnapshot
import com.devriez.blackwhite.data.model.SystemUsageSnapshot
import com.devriez.blackwhite.ui.apps.AppRow
import com.devriez.blackwhite.ui.apps.AppsGroupHeader
import com.devriez.blackwhite.ui.apps.AppsHeader
import com.devriez.blackwhite.ui.color.FadeDurationCard
import com.devriez.blackwhite.ui.color.ModeCard
import com.devriez.blackwhite.ui.components.DeveloperProCard
import com.devriez.blackwhite.ui.components.PermissionsCard
import com.devriez.blackwhite.ui.components.ProUpgradeCard
import com.devriez.blackwhite.ui.components.SettingsItemCard
import com.devriez.blackwhite.ui.home.HeroCard
import com.devriez.blackwhite.ui.home.PauseOptionsCard
import com.devriez.blackwhite.ui.progress.UsageCard
import com.devriez.blackwhite.ui.schedule.ScheduleCard
import com.devriez.blackwhite.ui.theme.BlackWhiteTheme
import com.devriez.blackwhite.util.alphabeticalExcept
import com.devriez.blackwhite.util.buildTestUsageSnapshot
import com.devriez.blackwhite.util.hasUsageStatsPermission
import com.devriez.blackwhite.util.isAccessibilityServiceEnabled
import com.devriez.blackwhite.util.loadLaunchableApps
import com.devriez.blackwhite.util.loadSystemUsageSnapshot
import com.devriez.blackwhite.util.recommendedForSelection
import com.devriez.blackwhite.util.shortRange
import com.devriez.blackwhite.util.withTestStatsSelection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            BlackWhiteTheme {
                BlackWhiteApp()
            }
        }
    }
}

private enum class AppScreen(val title: String) {
    Home("ScrollLess"),
    Settings("Настройки"),
    Pause("Выключение"),
    Progress("Прогресс"),
    Apps("Приложения"),
    Color("Режим"),
    FadeDuration("Время усиления фильтра"),
    Schedule("Расписание"),
    Pro("ScrollLess Pro")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun BlackWhiteApp() {
    val context = LocalContext.current
    val store = remember { SettingsStore(context.applicationContext) }
    val settings by store.settings.collectAsState(initial = BlackWhiteSettings())
    val scope = rememberCoroutineScope()
    var apps by remember { mutableStateOf<List<InstalledApp>>(emptyList()) }
    var permissionSnapshot by remember { mutableStateOf(PermissionSnapshot(
        accessibilityEnabled = context.isAccessibilityServiceEnabled(),
        usageStatsGranted = context.hasUsageStatsPermission()
    )) }
    var systemUsage by remember { mutableStateOf(SystemUsageSnapshot()) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var currentScreen by remember { mutableStateOf(AppScreen.Home) }
    var candidateNotice by remember { mutableStateOf("") }
    var heroNotice by remember { mutableStateOf("") }
    var pendingSelectedPackage by remember { mutableStateOf<String?>(null) }
    var firstLaunchHistoryRequested by remember { mutableStateOf(false) }
    var appsSearchQuery by remember { mutableStateOf("") }
    val appLabels = remember(apps) { apps.associate { it.packageName to it.label } }
    val effectiveSettings = remember(settings) {
        if (settings.testStatsEnabled) settings.withTestStatsSelection() else settings
    }
    val selectedApps = remember(apps, settings.selectedPackages) {
        apps.filter { it.packageName in settings.selectedPackages }
            .sortedBy { it.label.lowercase() }
    }
    val selectedPackageNames = remember(settings.selectedPackages) { settings.selectedPackages }
    val recommendedApps = remember(apps, selectedPackageNames) {
        apps.recommendedForSelection()
            .filterNot { it.packageName in selectedPackageNames }
    }
    val recommendedPackageNames = remember(recommendedApps) { recommendedApps.map { it.packageName }.toSet() }
    val otherApps = remember(apps, selectedPackageNames, recommendedPackageNames) {
        apps.alphabeticalExcept(selectedPackageNames + recommendedPackageNames)
    }

    val filteredSelectedApps = remember(selectedApps, appsSearchQuery) {
        if (appsSearchQuery.isBlank()) selectedApps
        else selectedApps.filter { it.label.contains(appsSearchQuery, ignoreCase = true) }
    }
    val filteredRecommendedApps = remember(recommendedApps, appsSearchQuery) {
        if (appsSearchQuery.isBlank()) recommendedApps
        else recommendedApps.filter { it.label.contains(appsSearchQuery, ignoreCase = true) }
    }
    val filteredOtherApps = remember(otherApps, appsSearchQuery) {
        if (appsSearchQuery.isBlank()) otherApps
        else otherApps.filter { it.label.contains(appsSearchQuery, ignoreCase = true) }
    }

    LaunchedEffect(settings.firstLaunchPreview, firstLaunchHistoryRequested) {
        apps = withContext(Dispatchers.IO) { context.loadLaunchableApps() }
        var lastSavedDay: Long? = null
        while (true) {
            nowMillis = System.currentTimeMillis()
            permissionSnapshot = PermissionSnapshot(
                accessibilityEnabled = context.isAccessibilityServiceEnabled(),
                usageStatsGranted = context.hasUsageStatsPermission()
            )
            if (settings.firstLaunchPreview) {
                systemUsage = if (permissionSnapshot.usageStatsGranted && firstLaunchHistoryRequested) {
                    withContext(Dispatchers.IO) { context.loadSystemUsageSnapshot() }
                } else {
                    SystemUsageSnapshot()
                }
            } else if (permissionSnapshot.usageStatsGranted) {
                systemUsage = withContext(Dispatchers.IO) { context.loadSystemUsageSnapshot() }
                val today = LocalDate.now().toEpochDay()
                if (today != lastSavedDay && systemUsage.last7DaysDaily.isNotEmpty()) {
                    store.saveCompletedUsage(systemUsage.last7DaysDaily, systemUsage.appInstallEpochDay)
                    lastSavedDay = today
                }
                scope.launch {
                    store.captureBaselineIfEmpty(
                        systemUsage.beforeInstallUsage,
                        systemUsage.beforeInstallDailyUsage
                    )
                }
            }
            delay(1_000L)
        }
    }

    LaunchedEffect(settings.pausedUntilMillis) {
        while (settings.isPaused(nowMillis)) {
            nowMillis = System.currentTimeMillis()
            delay(1_000L)
        }
        nowMillis = System.currentTimeMillis()
    }

    LaunchedEffect(settings.filterMode) {
        if (settings.filterMode == FilterMode.Full) {
            store.setFilterMode(FilterMode.Quick)
        }
    }

    LaunchedEffect(settings.selectedPackages) {
        if (settings.selectedPackages.isNotEmpty()) {
            heroNotice = ""
        }
    }

    LaunchedEffect(settings.firstLaunchPreview) {
        firstLaunchHistoryRequested = false
    }

    val filterActive = settings.selectedPackages.isNotEmpty() &&
        permissionSnapshot.accessibilityEnabled && settings.isAppEnabled &&
        !settings.isPaused(nowMillis) && settings.isWithinSchedule()
    BackHandler(enabled = currentScreen == AppScreen.FadeDuration) {
        currentScreen = AppScreen.Settings
    }
    val sectionBackground = MaterialTheme.colorScheme.background
    Scaffold(
        containerColor = sectionBackground,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = sectionBackground),
                title = {
                    val title = if (currentScreen == AppScreen.Apps) {
                        if (settings.isPro) {
                            "Приложения (${settings.selectedPackages.size})"
                        } else {
                            "Приложения (${settings.selectedPackages.size.coerceAtMost(BlackWhiteSettings.FREE_APP_LIMIT)}/${BlackWhiteSettings.FREE_APP_LIMIT})"
                        }
                    } else {
                        currentScreen.title
                    }
                    Text(title, fontWeight = FontWeight.SemiBold)
                },
                navigationIcon = {
                    if (currentScreen != AppScreen.Home) {
                        IconButton(
                            onClick = {
                                currentScreen = when (currentScreen) {
                                    AppScreen.Apps, AppScreen.Schedule, AppScreen.Color, AppScreen.FadeDuration -> AppScreen.Settings
                                    else -> AppScreen.Home
                                }
                            }
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                        }
                    }
                },
                actions = {
                    if (currentScreen == AppScreen.Home) {
                        IconButton(onClick = { currentScreen = AppScreen.Settings }) {
                            Icon(Icons.Default.Settings, contentDescription = "Настройки")
                        }
                    }
                }
            )
        }
    ) { padding ->
        AnimatedContent(
            targetState = currentScreen,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "screen_transition",
            modifier = Modifier.padding(padding)
        ) { targetScreen ->
            val listState = rememberLazyListState()
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(targetScreen) {
                        if (targetScreen == AppScreen.FadeDuration) return@pointerInput
                        var totalDragX = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { totalDragX = 0f },
                            onHorizontalDrag = { _, dragAmount -> totalDragX += dragAmount },
                            onDragEnd = {
                                if (targetScreen != AppScreen.Home && totalDragX > 140f) {
                                    currentScreen = AppScreen.Home
                                }
                            }
                        )
                    }
                    .background(sectionBackground)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (targetScreen) {
                    AppScreen.Home -> {
                        item(key = "home_hero_card") {
                            HeroCard(
                                filterActive = filterActive,
                                settings = settings,
                                nowMillis = nowMillis,
                                accessibilityEnabled = permissionSnapshot.accessibilityEnabled,
                                allowedAppLabel = appLabels[settings.allowedPackageName] ?: settings.allowedPackageName,
                                notice = heroNotice,
                                onResume = {
                                    if (settings.selectedPackages.isEmpty()) {
                                        heroNotice = "Сначала выбери хотя бы одно приложение в настройках."
                                    } else {
                                        heroNotice = ""
                                        scope.launch {
                                            store.clearPause()
                                            store.clearAllowedApp()
                                            store.setAppEnabled(true)
                                        }
                                    }
                                },
                                onPause15 = {
                                    if (settings.selectedPackages.isEmpty()) {
                                        heroNotice = "Сначала выбери хотя бы одно приложение в настройках."
                                    } else if (!settings.canPauseToday()) {
                                        heroNotice = "Все паузы на 15 мин сегодня использованы."
                                    } else {
                                        heroNotice = ""
                                        scope.launch {
                                            store.setAppEnabled(true)
                                            store.pauseFor(15)
                                        }
                                    }
                                },
                                onPause60 = {
                                    if (settings.selectedPackages.isEmpty()) {
                                        heroNotice = "Сначала выбери хотя бы одно приложение в настройках."
                                    } else {
                                        heroNotice = ""
                                        currentScreen = AppScreen.Pause
                                    }
                                }
                            )
                        }

                        if (permissionSnapshot.shouldShow()) {
                            item(key = "home_permissions_card") {
                                PermissionsCard(
                                    snapshot = permissionSnapshot,
                                    onOpenAccessibility = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                                )
                            }
                        }



                        item(key = "home_usage_card") {
                            val previewUsageStatsGranted = if (settings.testStatsEnabled) {
                                true
                            } else if (settings.firstLaunchPreview) {
                                permissionSnapshot.usageStatsGranted && firstLaunchHistoryRequested
                            } else {
                                permissionSnapshot.usageStatsGranted
                            }
                            UsageCard(
                                settings = effectiveSettings,
                                appLabels = appLabels,
                                systemUsage = if (settings.testStatsEnabled) {
                                    buildTestUsageSnapshot()
                                } else if (settings.firstLaunchPreview) {
                                    SystemUsageSnapshot(
                                        last7Days = systemUsage.last7Days,
                                        last7DaysDaily = systemUsage.last7DaysDaily,
                                        beforeInstallUsage = systemUsage.beforeInstallUsage,
                                        beforeInstallDailyUsage = systemUsage.beforeInstallDailyUsage,
                                        today = systemUsage.today,
                                        todayIntervals = systemUsage.todayIntervals,
                                        appInstallEpochDay = LocalDate.now().toEpochDay()
                                    )
                                } else {
                                    systemUsage
                                },
                                usageStatsGranted = previewUsageStatsGranted,
                                firstLaunchPreview = settings.firstLaunchPreview,
                                detailed = false,
                                nowMillis = nowMillis,
                                candidateNotice = candidateNotice,
                                onOpenDetails = { currentScreen = AppScreen.Progress },
                                onOpenPro = { currentScreen = AppScreen.Pro },
                                onCandidateChange = { packageName, checked ->
                                    if (!checked || settings.canSelectMore(packageName)) {
                                        candidateNotice = ""
                                        scope.launch { store.togglePackage(packageName, checked, settings) }
                                    } else {
                                        candidateNotice = "В Free можно выбрать 2 приложения. Pro снимает лимит."
                                    }
                                },
                                onOpenUsageAccess = {
                                    firstLaunchHistoryRequested = true
                                    context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                                }
                            )
                        }
                    }

                    AppScreen.Settings -> {
                        item(key = "settings_apps_item") {
                            val appsSubtitle = if (settings.isPro) {
                                "${settings.selectedPackages.size} выбрано"
                            } else {
                                "${settings.selectedPackages.size.coerceAtMost(BlackWhiteSettings.FREE_APP_LIMIT)}/${BlackWhiteSettings.FREE_APP_LIMIT} выбрано"
                            }
                            SettingsItemCard(
                                icon = Icons.Default.Apps,
                                title = "Отслеживаемые приложения",
                                subtitle = appsSubtitle,
                                onClick = { currentScreen = AppScreen.Apps }
                            )
                        }
                        item(key = "settings_schedule_item") {
                            val scheduleSubtitle = if (settings.isPro && settings.scheduleEnabled) {
                                val weekday = settings.daySchedules[1] ?: DaySchedule()
                                weekday.shortRange()
                            } else {
                                "Круглосуточно"
                            }
                            SettingsItemCard(
                                icon = Icons.Default.Schedule,
                                title = "Расписание",
                                subtitle = scheduleSubtitle,
                                onClick = { currentScreen = AppScreen.Schedule }
                            )
                        }
                        item(key = "settings_color_item") {
                            val modeSubtitle = if (settings.quickFilterStyle == QuickFilterStyle.Dark) "Тёмный" else "Светлый"
                            SettingsItemCard(
                                icon = Icons.Default.Visibility,
                                title = "Режим",
                                subtitle = modeSubtitle,
                                onClick = { currentScreen = AppScreen.Color }
                            )
                        }
                        item(key = "settings_fade_duration") {
                            SettingsItemCard(
                                icon = Icons.Default.Timer,
                                title = AppScreen.FadeDuration.title,
                                subtitle = fadeLabel(settings.fadeSeconds),
                                onClick = { currentScreen = AppScreen.FadeDuration }
                            )
                        }
                        item(key = "settings_developer_pro_card") {
                            DeveloperProCard(
                                settings = settings,
                                onProChange = { enabled -> scope.launch { store.setPro(enabled) } },
                                onTestStatsChange = { enabled -> scope.launch { store.setTestStatsEnabled(enabled) } },
                                onFirstLaunchPreviewChange = { enabled ->
                                    heroNotice = ""
                                    candidateNotice = ""
                                    firstLaunchHistoryRequested = false
                                    scope.launch {
                                        store.setFirstLaunchPreview(enabled)
                                        if (enabled) currentScreen = AppScreen.Home
                                    }
                                },
                                onResetPauses = { scope.launch { store.resetBreakCounters() } }
                            )
                        }
                    }

                    AppScreen.Progress -> {
                        item(key = "progress_usage_card") {
                            val previewUsageStatsGranted = if (settings.testStatsEnabled) {
                                true
                            } else if (settings.firstLaunchPreview) {
                                permissionSnapshot.usageStatsGranted && firstLaunchHistoryRequested
                            } else {
                                permissionSnapshot.usageStatsGranted
                            }
                            UsageCard(
                                settings = effectiveSettings,
                                appLabels = appLabels,
                                systemUsage = if (settings.testStatsEnabled) {
                                    buildTestUsageSnapshot()
                                } else if (settings.firstLaunchPreview) {
                                    SystemUsageSnapshot(
                                        last7Days = systemUsage.last7Days,
                                        last7DaysDaily = systemUsage.last7DaysDaily,
                                        beforeInstallUsage = systemUsage.beforeInstallUsage,
                                        beforeInstallDailyUsage = systemUsage.beforeInstallDailyUsage,
                                        today = systemUsage.today,
                                        todayIntervals = systemUsage.todayIntervals,
                                        appInstallEpochDay = LocalDate.now().toEpochDay()
                                    )
                                } else {
                                    systemUsage
                                },
                                usageStatsGranted = previewUsageStatsGranted,
                                firstLaunchPreview = settings.firstLaunchPreview,
                                detailed = true,
                                nowMillis = nowMillis,
                                candidateNotice = candidateNotice,
                                onOpenDetails = {},
                                onOpenPro = { currentScreen = AppScreen.Pro },
                                onCandidateChange = { packageName, checked ->
                                    if (!checked || settings.canSelectMore(packageName)) {
                                        candidateNotice = ""
                                        scope.launch { store.togglePackage(packageName, checked, settings) }
                                    } else {
                                        candidateNotice = "В Free можно выбрать 2 приложения. Pro снимает лимит."
                                    }
                                },
                                onOpenUsageAccess = {
                                    firstLaunchHistoryRequested = true
                                    context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                                }
                            )
                        }
                    }

                    AppScreen.Pause -> {
                        item(key = "pause_card") {
                            PauseOptionsCard(
                                settings = settings,
                                appLabels = appLabels,
                                nowMillis = nowMillis,
                                onAllowApp = { packageName ->
                                    when {
                                        !settings.canAllowOneAppToday() -> {
                                            heroNotice = "Пауза на 60 минут сегодня уже использована."
                                            currentScreen = AppScreen.Home
                                        }

                                        packageName.isBlank() -> {
                                            heroNotice = "Выбери приложение из списка."
                                        }

                                        else -> {
                                            heroNotice = ""
                                            scope.launch {
                                                store.clearPause()
                                                store.setAppEnabled(true)
                                                store.allowOneApp(packageName)
                                                currentScreen = AppScreen.Home
                                            }
                                        }
                                    }
                                },
                                onUsePauseInstead = {
                                    heroNotice = ""
                                    scope.launch {
                                        if (settings.pauseCountToday < BlackWhiteSettings.DAILY_EMERGENCY_PAUSE_LIMIT) {
                                            store.setAppEnabled(true)
                                            store.pauseFor(15, BlackWhiteSettings.DAILY_EMERGENCY_PAUSE_LIMIT)
                                            if (settings.pauseCountToday >= BlackWhiteSettings.DAILY_PAUSE_LIMIT) {
                                                heroNotice = "Дали дополнительную паузу на 15 минут вместо выключения до завтра."
                                            }
                                        }
                                        currentScreen = AppScreen.Home
                                    }
                                },
                                onKeepEnabled = {
                                    heroNotice = ""
                                    currentScreen = AppScreen.Home
                                },
                                onConfirmDisableUntilTomorrow = {
                                    heroNotice = ""
                                    scope.launch {
                                        store.clearPause()
                                        store.clearAllowedApp()
                                        store.setAppEnabled(false)
                                        currentScreen = AppScreen.Home
                                    }
                                }
                            )
                        }
                    }

                    AppScreen.Apps -> {
                        stickyHeader {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(sectionBackground)
                                    .padding(bottom = 4.dp)
                            ) {
                                AppsHeader(
                                    settings = effectiveSettings,
                                    searchQuery = appsSearchQuery,
                                    onSearchQueryChange = { appsSearchQuery = it },
                                    onOpenPro = { currentScreen = AppScreen.Pro }
                                )
                            }
                        }
                        if (filteredSelectedApps.isNotEmpty()) {
                            item {
                                AppsGroupHeader(
                                    title = "Выбранные",
                                    description = null
                                )
                            }
                            items(filteredSelectedApps, key = { "selected_${it.packageName}" }) { app ->
                                AppRow(
                                    app = app,
                                    checked = true,
                                    locked = false,
                                    onCheckedChange = { next ->
                                        scope.launch { store.togglePackage(app.packageName, next, settings) }
                                    }
                                )
                            }
                        }
                        if (filteredRecommendedApps.isNotEmpty()) {
                            item(key = "header_recommended") {
                                AppsGroupHeader(
                                    title = "Соцсети",
                                    description = null
                                )
                            }
                            items(filteredRecommendedApps, key = { "recommended_${it.packageName}" }) { app ->
                                val checked = settings.selectedPackages.contains(app.packageName) ||
                                    pendingSelectedPackage == app.packageName
                                val locked = !checked && !effectiveSettings.canSelectMore(app.packageName)
                                AppRow(
                                    app = app,
                                    checked = checked,
                                    locked = locked,
                                    onCheckedChange = { next ->
                                        scope.launch {
                                            if (next && app.packageName !in settings.selectedPackages) {
                                                pendingSelectedPackage = app.packageName
                                                delay(450L)
                                            }
                                            store.togglePackage(app.packageName, next, settings)
                                            if (pendingSelectedPackage == app.packageName) {
                                                pendingSelectedPackage = null
                                            }
                                        }
                                    }
                                )
                            }
                        }
                        if (filteredOtherApps.isNotEmpty()) {
                            item(key = "header_other") {
                                AppsGroupHeader(
                                    title = "Остальные",
                                    description = null
                                )
                            }
                        }
                        items(filteredOtherApps, key = { it.packageName }) { app ->
                            val checked = settings.selectedPackages.contains(app.packageName) ||
                                pendingSelectedPackage == app.packageName
                            val locked = !checked && !effectiveSettings.canSelectMore(app.packageName)
                            AppRow(
                                app = app,
                                checked = checked,
                                locked = locked,
                                onCheckedChange = { next ->
                                    scope.launch {
                                        if (next && app.packageName !in settings.selectedPackages) {
                                            pendingSelectedPackage = app.packageName
                                            delay(450L)
                                        }
                                        store.togglePackage(app.packageName, next, settings)
                                        if (pendingSelectedPackage == app.packageName) {
                                            pendingSelectedPackage = null
                                        }
                                    }
                                }
                            )
                        }
                    }

                    AppScreen.Color -> {
                        item(key = "color_card") {
                            ModeCard(
                                settings = settings,
                                onQuickFilterStyleChange = { style -> scope.launch { store.setQuickFilterStyle(style) } },
                                onTriggerDemoRamp = { scope.launch { store.triggerDemoRamp(5000L) } }
                            )
                        }
                    }

                    AppScreen.FadeDuration -> {
                        item(key = "fade_duration") {
                            FadeDurationCard(settings.fadeSeconds) { seconds ->
                                scope.launch { store.setFadeSeconds(seconds) }
                            }
                        }
                    }

                    AppScreen.Schedule -> {
                        item(key = "schedule_card") {
                            ScheduleCard(
                                settings = settings,
                                onOpenPro = { currentScreen = AppScreen.Pro },
                                onScheduleChange = { enabled -> scope.launch { store.setScheduleEnabled(enabled) } },
                                onScheduleForDaysChange = { days, startHour, startMinute, endHour, endMinute ->
                                    scope.launch { store.setScheduleForDays(days, startHour, startMinute, endHour, endMinute) }
                                }
                            )
                        }
                    }

                    AppScreen.Pro -> {
                        item(key = "pro_card") {
                            ProUpgradeCard(
                                settings = settings,
                                onBack = { currentScreen = AppScreen.Home }
                            )
                        }
                    }
                }
            }
        }
    }
}


















