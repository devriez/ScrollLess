package com.devriez.blackwhite.ui

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.devriez.blackwhite.BuildConfig
import com.devriez.blackwhite.domain.BlackWhiteSettings
import com.devriez.blackwhite.domain.DaySchedule
import com.devriez.blackwhite.domain.QuickFilterStyle
import com.devriez.blackwhite.domain.fadeLabel
import com.devriez.blackwhite.ui.apps.AppRow
import com.devriez.blackwhite.ui.apps.AppsGroupHeader
import com.devriez.blackwhite.ui.apps.AppsHeader
import com.devriez.blackwhite.ui.apps.groupApps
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
import com.devriez.blackwhite.util.buildTestUsageSnapshot
import com.devriez.blackwhite.util.shortRange
import com.devriez.blackwhite.util.withTestStatsSelection
import java.time.LocalDate
import kotlinx.coroutines.delay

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
internal fun ScrollLessApp(model: ScrollLessViewModel = viewModel()) {
    val context = LocalContext.current
    val settings by model.settings.collectAsStateWithLifecycle()
    var firstLaunchHistoryRequested by rememberSaveable(settings.firstLaunchPreview) { mutableStateOf(false) }
    val deviceFlow = remember(settings.firstLaunchPreview, firstLaunchHistoryRequested) {
        model.deviceState(settings.firstLaunchPreview, firstLaunchHistoryRequested)
    }
    val device by deviceFlow.collectAsStateWithLifecycle(initialValue = DeviceState())
    val apps = device.apps
    val permissionSnapshot = device.permissions
    val systemUsage = device.usage
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var currentScreen by rememberSaveable { mutableStateOf(AppScreen.Home) }
    var candidateNotice by remember { mutableStateOf("") }
    var heroNotice by remember { mutableStateOf("") }
    var appsSearchQuery by rememberSaveable { mutableStateOf("") }
    val appLabels = remember(apps) { apps.associate { it.packageName to it.label } }
    val effectiveSettings = remember(settings) {
        if (settings.testStatsEnabled) settings.withTestStatsSelection() else settings
    }
    val groups = remember(apps, settings.selectedPackages, appsSearchQuery) {
        groupApps(apps, settings.selectedPackages, appsSearchQuery)
    }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    LaunchedEffect(settings.selectedPackages) {
        if (settings.selectedPackages.isNotEmpty()) {
            heroNotice = ""
        }
    }

    val filterActive = settings.selectedPackages.isNotEmpty() &&
        permissionSnapshot.accessibilityEnabled &&
        settings.isAppEnabled &&
        !settings.isPaused(nowMillis) &&
        settings.isWithinSchedule()
    fun goBack() {
        currentScreen = when (currentScreen) {
            AppScreen.Apps, AppScreen.Schedule, AppScreen.Color, AppScreen.FadeDuration -> AppScreen.Settings
            else -> AppScreen.Home
        }
    }
    BackHandler(enabled = currentScreen != AppScreen.Home) { goBack() }
    val sectionBackground = MaterialTheme.colorScheme.background
    val usage: @Composable (Boolean) -> Unit = { detailed ->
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
                systemUsage.copy(appInstallEpochDay = LocalDate.now().toEpochDay())
            } else {
                systemUsage
            },
            usageStatsGranted = previewUsageStatsGranted,
            firstLaunchPreview = settings.firstLaunchPreview,
            detailed = detailed,
            nowMillis = nowMillis,
            candidateNotice = candidateNotice,
            onOpenDetails = { if (!detailed) currentScreen = AppScreen.Progress },
            onOpenPro = { currentScreen = AppScreen.Pro },
            onCandidateChange = { packageName, checked ->
                if (!checked || settings.canSelectMore(packageName)) {
                    candidateNotice = ""
                    model.togglePackage(packageName, checked)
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
                            onClick = ::goBack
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
                                        model.resumeFilter()
                                    }
                                },
                                onPause15 = {
                                    if (settings.selectedPackages.isEmpty()) {
                                        heroNotice = "Сначала выбери хотя бы одно приложение в настройках."
                                    } else if (!settings.canPauseToday()) {
                                        heroNotice = "Все паузы на 15 мин сегодня использованы."
                                    } else {
                                        heroNotice = ""
                                        model.pause()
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

                        item(key = "home_usage_card") { usage(false) }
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
                        if (BuildConfig.DEBUG) {
                            item(key = "settings_developer_pro_card") {
                                DeveloperProCard(
                                    settings = settings,
                                    onProChange = { enabled -> model.setPro(enabled) },
                                    onTestStatsChange = { enabled -> model.setTestStatsEnabled(enabled) },
                                    onFirstLaunchPreviewChange = { enabled ->
                                        heroNotice = ""
                                        candidateNotice = ""
                                        firstLaunchHistoryRequested = false
                                        model.setFirstLaunchPreview(enabled)
                                        if (enabled) currentScreen = AppScreen.Home
                                    },
                                    onResetPauses = { model.resetBreakCounters() }
                                )
                            }
                        }
                    }

                    AppScreen.Progress -> {
                        item(key = "progress_usage_card") { usage(true) }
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
                                            model.allowApp(packageName)
                                            currentScreen = AppScreen.Home
                                        }
                                    }
                                },
                                onUsePauseInstead = {
                                    heroNotice = ""
                                    if (settings.pauseCountToday < BlackWhiteSettings.DAILY_EMERGENCY_PAUSE_LIMIT) {
                                        model.pause(emergency = true)
                                        if (settings.pauseCountToday >= BlackWhiteSettings.DAILY_PAUSE_LIMIT) {
                                            heroNotice = "Дали дополнительную паузу на 15 минут вместо выключения до завтра."
                                        }
                                    }
                                    currentScreen = AppScreen.Home
                                },
                                onKeepEnabled = {
                                    heroNotice = ""
                                    currentScreen = AppScreen.Home
                                },
                                onConfirmDisableUntilTomorrow = {
                                    heroNotice = ""
                                    model.disableUntilTomorrow()
                                    currentScreen = AppScreen.Home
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
                        groups.forEach { group ->
                            item(key = group.title) { AppsGroupHeader(title = group.title, description = null) }
                            items(group.apps, key = { it.packageName }) { app ->
                                val checked = app.packageName in settings.selectedPackages
                                AppRow(
                                    app = app,
                                    checked = checked,
                                    locked = !checked && !effectiveSettings.canSelectMore(app.packageName),
                                    onCheckedChange = { next -> model.togglePackage(app.packageName, next) }
                                )
                            }
                        }
                    }

                    AppScreen.Color -> {
                        item(key = "color_card") {
                            ModeCard(
                                settings = settings,
                                onQuickFilterStyleChange = { style -> model.setQuickFilterStyle(style) },
                                onTriggerDemoRamp = { model.triggerDemoRamp() }
                            )
                        }
                    }

                    AppScreen.FadeDuration -> {
                        item(key = "fade_duration") {
                            FadeDurationCard(settings.fadeSeconds) { seconds ->
                                model.setFadeSeconds(seconds)
                            }
                        }
                    }

                    AppScreen.Schedule -> {
                        item(key = "schedule_card") {
                            ScheduleCard(
                                settings = settings,
                                onOpenPro = { currentScreen = AppScreen.Pro },
                                onScheduleChange = { enabled -> model.setScheduleEnabled(enabled) },
                                onScheduleForDaysChange = { days, startHour, startMinute, endHour, endMinute ->
                                    model.setScheduleForDays(days, startHour, startMinute, endHour, endMinute)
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
