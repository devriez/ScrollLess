package com.devriez.blackwhite

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStats
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerOff
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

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

data class InstalledApp(
    val label: String,
    val packageName: String
)

data class AppUsageInterval(
    val packageName: String,
    val startMillis: Long,
    val endMillis: Long
)

data class SystemUsageSnapshot(
    val last7Days: Map<String, Long> = emptyMap(),
    val last7DaysDaily: Map<Long, Map<String, Long>> = emptyMap(),
    val beforeInstallUsage: Map<String, Long> = emptyMap(),
    val beforeInstallDailyUsage: Map<Long, Map<String, Long>> = emptyMap(),
    val today: Map<String, Long> = emptyMap(),
    val todayIntervals: List<AppUsageInterval> = emptyList(),
    val appInstallEpochDay: Long = LocalDate.now().toEpochDay()
)

private val WeekdayScheduleDays = setOf(1, 2, 3, 4, 5)
private val WeekendScheduleDays = setOf(6, 7)
private const val BASELINE_LOOKBACK_DAYS = 30L
private const val TEST_FACEBOOK_PACKAGE = "com.facebook.katana"
private const val TEST_INSTAGRAM_PACKAGE = "com.instagram.android"
private const val TEST_YOUTUBE_PACKAGE = "com.google.android.youtube"
private const val TEST_DUOCARDS_PACKAGE = "com.duocards.app"
private const val TEST_TELEGRAM_PACKAGE = "org.telegram.messenger"
private const val TEST_TWITTER_PACKAGE = "com.twitter.android"
private val RecommendedAppPackages = listOf(
    "com.google.android.youtube",
    "com.instagram.android",
    "com.zhiliaoapp.musically",
    "com.ss.android.ugc.trill",
    "com.facebook.katana",
    "com.instagram.barcelona",
    "com.twitter.android",
    "com.snapchat.android",
    "com.reddit.frontpage",
    "com.vkontakte.android"
)
private val SystemAppPackageDenylist = setOf(
    "com.google.android.apps.nexuslauncher",
    "com.google.android.launcher",
    "com.android.launcher",
    "com.android.launcher3",
    "com.google.android.packageinstaller",
    "com.google.android.permissioncontroller",
    "com.android.permissioncontroller",
    "com.google.android.gms",
    "com.android.systemui",
    "android"
)

private enum class AppScreen(val title: String) {
    Home("ScrollLess"),
    Settings("Настройки"),
    Pause("Выключение"),
    Progress("Прогресс"),
    Apps("Приложения"),
    Color("Цвет экрана"),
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
    var permissionSnapshot by remember { mutableStateOf(PermissionSnapshot.from(context)) }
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
    val effectiveBreakHistory = remember(settings.testStatsEnabled, settings.breakHistory) {
        if (settings.testStatsEnabled) buildTestBreakHistory() else settings.breakHistory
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
        while (true) {
            nowMillis = System.currentTimeMillis()
            permissionSnapshot = PermissionSnapshot.from(context)
            if (settings.firstLaunchPreview) {
                systemUsage = if (permissionSnapshot.usageStatsGranted && firstLaunchHistoryRequested) {
                    withContext(Dispatchers.IO) { context.loadSystemUsageSnapshot() }
                } else {
                    SystemUsageSnapshot()
                }
            } else if (permissionSnapshot.usageStatsGranted) {
                systemUsage = withContext(Dispatchers.IO) { context.loadSystemUsageSnapshot() }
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

    Scaffold(
        topBar = {
            TopAppBar(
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
                                    AppScreen.Apps, AppScreen.Schedule, AppScreen.Color -> AppScreen.Settings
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
                    .background(Color(0xFFF7F7F2))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (targetScreen) {
                    AppScreen.Home -> {
                        if (!settings.introDismissed) {
                            item(key = "home_intro_card") {
                                IntroCard(onDismiss = { scope.launch { store.dismissIntro() } })
                            }
                        }

                        item(key = "home_hero_card") {
                            HeroCard(
                                settings = settings,
                                nowMillis = nowMillis,
                                accessibilityEnabled = permissionSnapshot.accessibilityEnabled,
                                allowedAppLabel = appLabels[settings.allowedPackageName] ?: settings.allowedPackageName,
                                notice = heroNotice,
                                onEnable = {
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

                        item(key = "home_nav_tickers") {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val appsSubtitle = if (effectiveSettings.isPro) {
                                        "${effectiveSettings.selectedPackages.size}"
                                    } else {
                                        "${effectiveSettings.selectedPackages.size.coerceAtMost(BlackWhiteSettings.FREE_APP_LIMIT)} из ${BlackWhiteSettings.FREE_APP_LIMIT}"
                                    }
                                    Surface(
                                        onClick = { currentScreen = AppScreen.Apps },
                                        color = Color(0xFFF1F1EC),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                "📱 Отслеживаемые приложения",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    appsSubtitle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.Medium,
                                                    color = Color(0xFF666666)
                                                )
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                    contentDescription = null,
                                                    tint = Color(0xFF888888),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }

                                    val scheduleSubtitle = if (effectiveSettings.isPro && effectiveSettings.scheduleEnabled) {
                                        val weekday = effectiveSettings.daySchedules[1] ?: DaySchedule()
                                        weekday.shortRange()
                                    } else {
                                        "Круглосуточно"
                                    }
                                    Surface(
                                        onClick = { currentScreen = AppScreen.Schedule },
                                        color = Color(0xFFF1F1EC),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                "🕒 Расписание защиты",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    scheduleSubtitle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.Medium,
                                                    color = Color(0xFF666666)
                                                )
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                    contentDescription = null,
                                                    tint = Color(0xFF888888),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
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
                            breakHistory = effectiveBreakHistory,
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

                    item(key = "home_developer_pro_card") {
                        Spacer(Modifier.height(282.dp))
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
                                    if (enabled) listState.animateScrollToItem(0)
                                }
                            },
                            onResetPauses = { scope.launch { store.resetBreakCounters() } }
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
                        val modeSubtitle = if (settings.quickFilterStyle == QuickFilterStyle.Dark) "Темный режим" else "Светлый режим"
                        SettingsItemCard(
                            icon = Icons.Default.Visibility,
                            title = "Режим",
                            subtitle = modeSubtitle,
                            onClick = { currentScreen = AppScreen.Color }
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
                            breakHistory = effectiveBreakHistory,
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
                                .background(Color(0xFFF7F7F2))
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
                                title = "Выбранные приложения",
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
                        item {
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
                        item {
                            AppsGroupHeader(
                                title = "Остальные приложения",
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

@Composable
private fun HeroCard(
    settings: BlackWhiteSettings,
    nowMillis: Long,
    accessibilityEnabled: Boolean,
    allowedAppLabel: String,
    notice: String,
    onEnable: () -> Unit,
    onPause15: () -> Unit,
    onPause60: () -> Unit
) {
    val isPaused = settings.isPaused(nowMillis)
    val hasSelectedApps = settings.selectedPackages.isNotEmpty()
    val allowedRemainingLabel = if (settings.allowedUntilMillis > nowMillis) {
        settings.allowedUntilMillis.remainingLabel(
            nowMillis,
            BlackWhiteSettings.ONE_APP_ALLOW_MINUTES * 60_000L
        )
    } else {
        ""
    }
    val pauseCount = settings.pauseCountToday.coerceIn(0, BlackWhiteSettings.DAILY_PAUSE_LIMIT)
    val allowedCount = settings.allowedAppCountToday.coerceIn(0, BlackWhiteSettings.DAILY_ALLOWED_APP_LIMIT)
    val heroMessages = buildList {
        if (settings.isAppEnabled && allowedRemainingLabel.isNotBlank() && allowedAppLabel.isNotBlank()) {
            add("$allowedAppLabel разрешен еще $allowedRemainingLabel")
        }
        if (notice.isNotBlank()) {
            add(notice)
        }
    }
    val modeText = if (settings.isPro && settings.scheduleEnabled) {
        val weekday = settings.daySchedules[1] ?: DaySchedule()
        weekday.shortRange()
    } else {
        "Круглосуточно"
    }

    SectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                when {
                    !hasSelectedApps -> "Выберите приложения"
                    !settings.isAppEnabled -> "Выключено до завтра"
                    isPaused -> "Пауза: ${settings.pauseRemainingLabel(nowMillis)}"
                    settings.isAppEnabled -> "Фильтр включён"
                    else -> "Выключено"
                },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = when {
                    !hasSelectedApps -> Color(0xFF444444)
                    !settings.isAppEnabled -> Color(0xFFB3261E)
                    isPaused -> Color(0xFF8A6D00)
                    settings.isAppEnabled -> Color(0xFF146C43)
                    else -> Color(0xFF444444)
                }
            )
            if (hasSelectedApps && settings.isAppEnabled && !isPaused) {
                Surface(
                    color = Color(0xFFEAF4EE),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        modeText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF146C43)
                    )
                }
            }
        }
        if (!hasSelectedApps) {
            Text(
                if (accessibilityEnabled) {
                    "Фильтр заработает после выбора хотя бы одного приложения."
                } else {
                    "Чтобы фильтр заработал, выбери приложения и включи Accessibility Service."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF444444)
            )
        }
        Spacer(Modifier.height(12.dp))
        val isPowerActive = hasSelectedApps && settings.isAppEnabled && !isPaused
        val isPause15Active = isPaused
        val isPause60Active = allowedRemainingLabel.isNotBlank() || (hasSelectedApps && !settings.isAppEnabled)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                modifier = Modifier.weight(1f).height(58.dp),
                selected = isPowerActive,
                onClick = onEnable,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = Color.Transparent,
                    selectedContainerColor = Color(0xFFEAF4EE),
                    labelColor = Color(0xFF444444),
                    selectedLabelColor = Color(0xFF146C43)
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isPowerActive,
                    borderColor = Color(0xFFCCCCCC),
                    selectedBorderColor = Color(0xFF146C43)
                ),
                label = {
                    HeroButtonContent(
                        icon = Icons.Default.PowerSettingsNew,
                        label = if (isPaused || allowedRemainingLabel.isNotBlank()) "Включить" else "Включён",
                        tint = if (isPowerActive) Color(0xFF146C43) else Color(0xFF444444)
                    )
                }
            )
            FilterChip(
                modifier = Modifier.weight(1f).height(58.dp),
                selected = isPause15Active,
                onClick = onPause15,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = Color.Transparent,
                    selectedContainerColor = Color(0xFFFDF2F2),
                    labelColor = Color(0xFF444444),
                    selectedLabelColor = Color(0xFFB3261E)
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isPause15Active,
                    borderColor = Color(0xFFCCCCCC),
                    selectedBorderColor = Color(0xFFB3261E)
                ),
                label = {
                    HeroButtonContent(
                        icon = Icons.Default.Pause,
                        label = "15 мин",
                        totalSegments = BlackWhiteSettings.DAILY_PAUSE_LIMIT,
                        availableSegments = (BlackWhiteSettings.DAILY_PAUSE_LIMIT - pauseCount).coerceAtLeast(0),
                        tint = if (isPause15Active) Color(0xFFB3261E) else Color(0xFF444444)
                    )
                }
            )
            FilterChip(
                modifier = Modifier.weight(1f).height(58.dp),
                selected = isPause60Active,
                onClick = onPause60,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = Color.Transparent,
                    selectedContainerColor = Color(0xFFFDF2F2),
                    labelColor = Color(0xFF444444),
                    selectedLabelColor = Color(0xFFB3261E)
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isPause60Active,
                    borderColor = Color(0xFFCCCCCC),
                    selectedBorderColor = Color(0xFFB3261E)
                ),
                label = {
                    HeroButtonContent(
                        icon = Icons.Default.Stop,
                        label = "1 час",
                        totalSegments = BlackWhiteSettings.DAILY_ALLOWED_APP_LIMIT,
                        availableSegments = (BlackWhiteSettings.DAILY_ALLOWED_APP_LIMIT - allowedCount).coerceAtLeast(0),
                        iconSize = 24.dp,
                        tint = if (isPause60Active) Color(0xFFB3261E) else Color(0xFF444444)
                    )
                }
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HeroButtonCaption(
                "вкл",
                Modifier.weight(1f)
            )
            HeroButtonCaption(
                "$pauseCount/${BlackWhiteSettings.DAILY_PAUSE_LIMIT}",
                Modifier.weight(1f)
            )
            HeroButtonCaption(
                "$allowedCount/${BlackWhiteSettings.DAILY_ALLOWED_APP_LIMIT}",
                Modifier.weight(1f)
            )
        }
        if (heroMessages.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                heroMessages.forEach { message ->
                    Text(
                        message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF8A6D00)
                    )
                }
            }
        }
    }
}

@Composable
private fun PauseOptionsCard(
    settings: BlackWhiteSettings,
    appLabels: Map<String, String>,
    nowMillis: Long,
    onAllowApp: (String) -> Unit,
    onUsePauseInstead: () -> Unit,
    onKeepEnabled: () -> Unit,
    onConfirmDisableUntilTomorrow: () -> Unit
) {
    var showDisableConfirm by remember { mutableStateOf(false) }
    var disableActionOnLeft by remember { mutableStateOf(false) }
    var appToAllow by remember { mutableStateOf<Pair<String, String>?>(null) }
    val allowedActive = settings.isAppEnabled &&
        settings.allowedUntilMillis > nowMillis &&
        settings.allowedPackageName.isNotBlank()
    val allowedLabel = appLabels[settings.allowedPackageName] ?: settings.allowedPackageName
    val allowedUsed = settings.allowedAppCountToday.coerceIn(0, BlackWhiteSettings.DAILY_ALLOWED_APP_LIMIT)
    val canShowAllowUsage = !allowedActive
    val selectedApps = settings.selectedPackages
        .map { packageName -> packageName to (appLabels[packageName] ?: packageName) }
        .sortedBy { it.second.lowercase() }

    Column {
        PauseOptionBlock(contentPadding = 0.dp) {
            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                Text(
                    "Раз в день можно на час выключать фильтр для одного приложения.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF444444)
                )
                if (canShowAllowUsage) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Использовано сегодня: $allowedUsed из ${BlackWhiteSettings.DAILY_ALLOWED_APP_LIMIT}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF555555)
                    )
                }
                if (allowedActive) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "$allowedLabel разрешено еще ${
                            settings.allowedUntilMillis.remainingLabel(
                                nowMillis,
                                BlackWhiteSettings.ONE_APP_ALLOW_MINUTES * 60_000L
                            )
                        }",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF8A6D00),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Spacer(Modifier.height(6.dp))

            if (selectedApps.isEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Text(
                        "Сначала выбери приложения для отслеживания.",
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF444444)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    selectedApps.forEach { (packageName, label) ->
                        PauseAppRow(
                            label = label,
                            enabled = !settings.isPackageAllowed(packageName, nowMillis),
                            active = settings.isPackageAllowed(packageName, nowMillis),
                            onClick = {
                                if (!settings.canAllowOneAppToday()) {
                                    onAllowApp(packageName)
                                } else {
                                    appToAllow = packageName to label
                                }
                            }
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        val openDisableConfirm = {
            disableActionOnLeft = Random.nextBoolean()
            showDisableConfirm = true
        }
        if (!settings.isAppEnabled) {
            Button(
                onClick = openDisableConfirm,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.PowerOff, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Выключить ScrollLess до завтра")
            }
        } else {
            OutlinedButton(
                onClick = openDisableConfirm,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.PowerOff, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Выключить ScrollLess до завтра")
            }
        }
    }
    if (showDisableConfirm) {
        val canOfferExtraPause = settings.pauseCountToday < BlackWhiteSettings.DAILY_EMERGENCY_PAUSE_LIMIT
        val isExtraPause = settings.pauseCountToday >= BlackWhiteSettings.DAILY_PAUSE_LIMIT
        AlertDialog(
            onDismissRequest = { showDisableConfirm = false },
            text = {
                Text(
                    if (canOfferExtraPause) {
                        if (isExtraPause) {
                            "Паузы помогают сохранить контроль, лучше используйте их.\n\nДадим еще одну паузу на 15 минут."
                        } else {
                            "Паузы помогают сохранить контроль, лучше используйте их."
                        }
                    } else {
                        "Дай себе шанс продержаться до завтра."
                    }
                )
            },
            confirmButton = {
                if (disableActionOnLeft) {
                    Button(
                        onClick = {
                            showDisableConfirm = false
                            if (canOfferExtraPause) {
                                onUsePauseInstead()
                            } else {
                                onKeepEnabled()
                            }
                        }
                    ) {
                        Text(if (canOfferExtraPause) "Пауза" else "Оставить")
                    }
                } else {
                    TextButton(
                        onClick = {
                            showDisableConfirm = false
                            onConfirmDisableUntilTomorrow()
                        }
                    ) {
                        Text("Выключить")
                    }
                }
            },
            dismissButton = {
                if (disableActionOnLeft) {
                    TextButton(
                        onClick = {
                            showDisableConfirm = false
                            onConfirmDisableUntilTomorrow()
                        }
                    ) {
                        Text("Выключить")
                    }
                } else {
                    Button(
                        onClick = {
                            showDisableConfirm = false
                            if (canOfferExtraPause) {
                                onUsePauseInstead()
                            } else {
                                onKeepEnabled()
                            }
                        }
                    ) {
                        Text(if (canOfferExtraPause) "Пауза" else "Оставить")
                    }
                }
            }
        )
    }
    appToAllow?.let { (packageName, label) ->
        AlertDialog(
            onDismissRequest = { appToAllow = null },
            text = {
                Text("Выключить фильтр для $label на 60 минут?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        appToAllow = null
                        onAllowApp(packageName)
                    }
                ) {
                    Text("Выключить")
                }
            },
            dismissButton = {
                Button(onClick = { appToAllow = null }) {
                    Text("Оставить")
                }
            }
        )
    }
}

@Composable
private fun PauseOptionBlock(
    active: Boolean = false,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (active) Color(0xFFEAF4EE) else Color(0xFFF7F7F2)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(contentPadding), content = content)
    }
}

@Composable
private fun PauseIconButton(
    active: Boolean,
    enabled: Boolean,
    inactiveIcon: ImageVector,
    inactiveIconSize: Dp = 24.dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(44.dp),
        contentPadding = PaddingValues(0.dp),
        border = BorderStroke(1.dp, Color(0xFF222222)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.White,
            contentColor = Color(0xFF222222),
            disabledContainerColor = Color.White,
            disabledContentColor = Color(0xFF777777)
        )
    ) {
        Icon(
            imageVector = if (active) Icons.Default.PlayArrow else inactiveIcon,
            contentDescription = null,
            modifier = Modifier.size(if (active) 24.dp else inactiveIconSize)
        )
    }
}

@Composable
private fun PauseAppRow(
    label: String,
    enabled: Boolean,
    active: Boolean,
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (active) Color(0xFFF0E7FF) else Color.White
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Apps,
                contentDescription = null,
                tint = if (active) Color(0xFF5E35B1) else Color(0xFF222222)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
            ) {
                Text(label, fontWeight = FontWeight.Medium)
            }
            Box(
                modifier = Modifier.width(56.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                PauseIconButton(
                    active = active,
                    enabled = enabled && !active,
                    inactiveIcon = Icons.Default.Stop,
                    inactiveIconSize = 30.dp,
                    modifier = Modifier.width(56.dp),
                    onClick = onClick
                )
            }
        }
    }
}

@Composable
private fun SettingsItemCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = Color(0xFFF1F1EC),
                shape = RoundedCornerShape(12.dp)
            ) {
                Box(
                    modifier = Modifier.padding(10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color(0xFF222222),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF222222)
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF666666)
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = Color(0xFF888888)
            )
        }
    }
}

@Composable
private fun ProUpgradeCard(
    settings: BlackWhiteSettings,
    onBack: () -> Unit
) {
    SectionCard {
        Text(
            if (settings.isPro) "Pro включен" else "ScrollLess Pro",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            if (settings.isPro) {
                "Сейчас открыт тестовый Pro-режим: можно выбирать больше двух приложений и пользоваться расписанием."
            } else {
                "Pro нужен, когда хочется настроить ScrollLess под себя и не ограничиваться двумя приложениями."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFF444444)
        )
        Spacer(Modifier.height(16.dp))
        ProBenefitRow(
            title = "Без лимита приложений",
            description = "Добавляй все соцсети, мессенджеры и видео-приложения, где хочется меньше залипать."
        )
        ProBenefitRow(
            title = "Расписание",
            description = "Включай фильтр только в нужные часы: например, в рабочее время или вечером."
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (settings.isPro) "Вернуться" else "Понятно")
        }
    }
}

@Composable
private fun ProBenefitRow(
    title: String,
    description: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = Icons.Default.Lock,
            contentDescription = null,
            tint = Color(0xFF3A6652),
            modifier = Modifier.padding(top = 1.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(
                description,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF555555)
            )
        }
    }
}

@Composable
private fun AppsButtonContent() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "Apps",
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.SemiBold,
            fontSize = 17.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun HeroButtonContent(
    icon: ImageVector,
    label: String,
    totalSegments: Int = 0,
    availableSegments: Int = 0,
    iconSize: Dp = 24.dp,
    tint: Color = Color.Unspecified
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
        if (label.isNotBlank()) {
            Text(
                label,
                textAlign = TextAlign.Center,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
        if (totalSegments > 0) {
            SegmentedIndicator(
                totalSegments = totalSegments,
                availableSegments = availableSegments
            )
        }
    }
}

@Composable
private fun SegmentedIndicator(
    totalSegments: Int,
    availableSegments: Int,
    activeColor: Color = Color(0xFF555555),
    inactiveColor: Color = Color(0xFFE0E0DA)
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = 2.dp)
    ) {
        repeat(totalSegments) { index ->
            val isFilled = index < availableSegments
            Box(
                modifier = Modifier
                    .width(10.dp)
                    .height(3.dp)
                    .background(
                        color = if (isFilled) activeColor else inactiveColor,
                        shape = RoundedCornerShape(2.dp)
                    )
            )
        }
    }
}

@Composable
private fun HeroButtonCaption(label: String, modifier: Modifier = Modifier) {
    Text(
        label,
        modifier = modifier,
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.Medium,
        color = Color(0xFF444444),
        maxLines = 1
    )
}

@Composable
private fun IntroCard(onDismiss: () -> Unit) {
    SectionCard {
        Text("Добро пожаловать", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(
            "Насыщенные цвета, контрастные элементы и быстрые визуальные награды помогают приложениям удерживать внимание. ScrollLess снижает визуальную привлекательность выбранных приложений, чтобы ими было легче пользоваться осознанно.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFF444444)
        )
        Spacer(Modifier.height(4.dp))
        Button(
            onClick = onDismiss,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFFFF1B8),
                contentColor = Color(0xFF222222)
            )
        ) {
            Text("Понятно")
        }
    }
}

@Composable
private fun UsageCard(
    settings: BlackWhiteSettings,
    breakHistory: Map<Long, DailyBreakStats>,
    appLabels: Map<String, String>,
    systemUsage: SystemUsageSnapshot,
    usageStatsGranted: Boolean,
    firstLaunchPreview: Boolean,
    detailed: Boolean,
    candidateNotice: String,
    onOpenDetails: () -> Unit,
    onOpenPro: () -> Unit,
    onCandidateChange: (String, Boolean) -> Unit,
    onOpenUsageAccess: () -> Unit
) {
    val todayUsage = settings.usageToday.maxMergedWith(systemUsage.today)
    val selectedToday = settings.selectedPackages.sumOf { todayUsage[it] ?: 0L }
    val selectedYesterday = settings.selectedPackages.sumOf { settings.usageYesterday[it] ?: 0L }
    val baselineDailyUsage = bestBaselineDailyUsage(
        selectedPackages = settings.selectedPackages,
        storedDailyUsage = settings.baselineDailyUsage,
        liveDailyUsage = systemUsage.beforeInstallDailyUsage
    )
    val baselineUsage = when {
        baselineDailyUsage.isNotEmpty() -> baselineDailyUsage.totalUsageByPackage()
        settings.baselineUsage.isNotEmpty() -> settings.baselineUsage
        else -> systemUsage.beforeInstallUsage
    }
    val chartDailyUsage = systemUsage.last7DaysDaily.withDailyFallback(settings.usageHistory)
    val progressDays = buildCompletedProgressDays(
        selectedPackages = settings.selectedPackages,
        baselineDailyUsage = baselineDailyUsage,
        dailyUsage = chartDailyUsage,
        appInstallEpochDay = systemUsage.appInstallEpochDay
    )
    val baselineMeasuredEpochDays = measuredUsageEpochDays(settings.selectedPackages, baselineDailyUsage)
    val selectedBaselineDaily = averageUsageOnDays(
        selectedPackages = settings.selectedPackages,
        dailyUsage = baselineDailyUsage,
        totalUsage = baselineUsage,
        days = baselineMeasuredEpochDays
    )
    val selectedAfterDaily = if (progressDays.isNotEmpty()) {
        progressDays.sumOf { it.duration } / progressDays.size
    } else {
        0L
    }
    val baselineMeasuredDays = baselineMeasuredEpochDays.size
    val displayedBaselineDaily = selectedBaselineDaily.toDisplayedMinuteMillis()
    val displayedAfterDaily = selectedAfterDaily.toDisplayedMinuteMillis()
    val averageDelta = displayedBaselineDaily - displayedAfterDaily
    val averageSaved = averageDelta.coerceAtLeast(0L)
    val candidatePackages = appLabels.keys
        .filterNot { it.isSystemAppPackage() }
        .toSet()
    val currentTopCandidates = todayUsage
        .filterKeys { it !in settings.selectedPackages && it in candidatePackages }
        .filterValues { it >= 60_000L }
        .entries
        .sortedByDescending { it.value }
        .take(5)
    val historicalTopCandidates = baselineUsage.keys
        .filter { it !in settings.selectedPackages && it in candidatePackages }
        .mapNotNull { packageName ->
            val duration = averageUsageOnMeasuredDays(setOf(packageName), baselineDailyUsage, baselineUsage)
            if (duration >= TimeUnit.MINUTES.toMillis(5)) packageName to duration else null
        }
        .sortedByDescending { it.second }
        .take(5)
    val currentCandidatePairs = currentTopCandidates.map { it.key to it.value }
    val topCandidates = historicalTopCandidates.ifEmpty { currentCandidatePairs }
    var pinnedCandidates by remember { mutableStateOf<List<Pair<String, Long>>>(emptyList()) }
    var candidatesExpanded by remember { mutableStateOf(false) }
    LaunchedEffect(detailed, topCandidates) {
        if (!detailed) {
            pinnedCandidates = emptyList()
            candidatesExpanded = false
        } else if (pinnedCandidates.isEmpty()) {
            pinnedCandidates = topCandidates
        }
    }
    val displayedCandidates = if (detailed && pinnedCandidates.isNotEmpty()) pinnedCandidates else topCandidates
    val summaryText = if (settings.selectedPackages.isEmpty()) {
        "Выбери приложения, и ScrollLess начнет считать время в них."
    } else if (firstLaunchPreview && usageStatsGranted && selectedBaselineDaily > 0L) {
        "История подключена.\n\nВы можете посмотреть, сколько выбранные приложения использовались до ScrollLess. Статистику \"После\" сейчас собираем."
    } else if (firstLaunchPreview && usageStatsGranted) {
        "История подключена. Выбери приложения, чтобы увидеть их использование до ScrollLess."
    } else if (firstLaunchPreview) {
        "Подключи историю Android, чтобы увидеть прогресс."
    } else if (usageStatsGranted && selectedBaselineDaily > 0L && selectedAfterDaily > 0L && averageDelta >= 0L) {
        "С подключенным ScrollLess выбранные приложения используются в среднем на ${averageSaved.formatDuration()} меньше в день. Это примерно ${(averageDelta * 7L).formatDuration()} в неделю."
    } else if (usageStatsGranted && selectedBaselineDaily > 0L && selectedAfterDaily > 0L) {
        "Сейчас выбранные приложения используются на ${(-averageDelta).formatDuration()} больше старой нормы."
    } else if (usageStatsGranted && selectedBaselineDaily > 0L && selectedAfterDaily <= 0L) {
        "Ниже видно, сколько выбранные приложения использовались до ScrollLess. Статистику после этого пока собираем."
    } else if (usageStatsGranted && (selectedToday > 0L || selectedYesterday > 0L)) {
        "ScrollLess уже считает время в выбранных приложениях. Сравнение с прошлой привычкой появится после накопления первых данных."
    } else if (usageStatsGranted) {
        "История подключена. Когда появятся первые данные по выбранным приложениям, ScrollLess покажет, стали ли они забирать меньше времени."
    } else {
        "Подключи историю Android, чтобы увидеть прогресс."
    }

    SectionCard {
        if (!detailed) {
            Text("Результат за день", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
        }
        if (!usageStatsGranted) {
            Text(
                summaryText,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF444444)
            )
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onOpenUsageAccess,
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color(0xFFFFF1B8),
                    contentColor = Color(0xFF222222)
                ),
                border = BorderStroke(1.dp, Color(0xFFE0A800))
            ) {
                Text("Подключить историю")
            }
        } else {
            if (settings.selectedPackages.isEmpty() || selectedBaselineDaily <= 0L || selectedAfterDaily <= 0L) {
                Text(
                    summaryText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF444444)
                )
            } else {
                UsageDashboard(
                    settings = settings,
                    breakHistory = breakHistory,
                    todayUsage = todayUsage,
                    systemUsage = systemUsage,
                    appLabels = appLabels,
                    baselineAverageDaily = displayedBaselineDaily,
                    selectedAfterDaily = displayedAfterDaily,
                    averageDelta = averageDelta,
                    baselineMeasuredDays = baselineMeasuredDays,
                    showTrend = detailed,
                    trackedAppsContent = {
                        ProgressTable(
                            settings = settings,
                            appLabels = appLabels,
                            baselineUsage = baselineUsage,
                            baselineDailyUsage = baselineDailyUsage,
                            baselineMeasuredDays = baselineMeasuredEpochDays,
                            dailyUsage = chartDailyUsage,
                            appInstallEpochDay = systemUsage.appInstallEpochDay
                        )
                    }
                )
            }
            if (!detailed) {
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = onOpenDetails, modifier = Modifier.fillMaxWidth()) {
                    Text("Подробнее")
                }
                return@SectionCard
            }
            if (settings.selectedPackages.isNotEmpty() && (selectedBaselineDaily <= 0L || selectedAfterDaily <= 0L)) {
                Spacer(Modifier.height(26.dp))
                ProgressTable(
                    settings = settings,
                    appLabels = appLabels,
                    baselineUsage = baselineUsage,
                    baselineDailyUsage = baselineDailyUsage,
                    baselineMeasuredDays = baselineMeasuredEpochDays,
                    dailyUsage = chartDailyUsage,
                    appInstallEpochDay = systemUsage.appInstallEpochDay
                )
            }
            if (displayedCandidates.isNotEmpty()) {
                Spacer(Modifier.height(26.dp))
                SectionHeaderRow(
                    title = "На какие еще приложения уходит время",
                    expanded = candidatesExpanded,
                    onClick = { candidatesExpanded = !candidatesExpanded }
                )
                if (candidatesExpanded) {
                    Spacer(Modifier.height(8.dp))
                    if (candidateNotice.isNotBlank()) {
                        Text(
                            candidateNotice,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF8A6D00)
                        )
                        Spacer(Modifier.height(8.dp))
                        if (!settings.isPro && settings.selectedPackages.size >= BlackWhiteSettings.FREE_APP_LIMIT) {
                            OutlinedButton(onClick = onOpenPro) {
                                Text("Снять лимит")
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        displayedCandidates.forEach { entry ->
                            CandidateRow(
                                label = appLabels[entry.first] ?: entry.first,
                                duration = entry.second,
                                checked = settings.selectedPackages.contains(entry.first),
                                onCheckedChange = { checked -> onCandidateChange(entry.first, checked) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UsageDashboard(
    settings: BlackWhiteSettings,
    breakHistory: Map<Long, DailyBreakStats>,
    todayUsage: Map<String, Long>,
    systemUsage: SystemUsageSnapshot,
    appLabels: Map<String, String>,
    baselineAverageDaily: Long,
    selectedAfterDaily: Long,
    averageDelta: Long,
    baselineMeasuredDays: Int,
    showTrend: Boolean,
    trackedAppsContent: @Composable () -> Unit
) {
    if (settings.selectedPackages.isEmpty()) return
    if (baselineAverageDaily <= 0L) return

    val selectedToday = settings.selectedPackages.sumOf { todayUsage[it] ?: 0L }
    val averageSaved = averageDelta.coerceAtLeast(0L)

    if (!showTrend) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "Было: ${baselineAverageDaily.formatDuration()}",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF666666)
            )
            Text(
                "Сейчас: ${selectedAfterDaily.formatDuration()}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF146C43)
            )
        }
        if (averageSaved > 0L) {
            Spacer(Modifier.height(8.dp))
            Surface(
                color = Color(0xFFEAF4EE),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "🟢 -${averageSaved.formatDuration()} в день",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF146C43),
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    // --- PART 1: Overall Savings & Comparison ("Было / Стало") ---
    val savedTitle = when {
        averageDelta > 0L -> "На ${averageDelta.formatDuration()} в день меньше"
        averageDelta < 0L -> "На ${(-averageDelta).formatDuration()} в день больше"
        else -> "Примерно столько же, как раньше"
    }
    val progressColor = when {
        averageDelta > 0L -> Color(0xFF146C43)
        averageDelta < 0L -> Color(0xFFB3261E)
        else -> Color(0xFF444444)
    }
    Text(
        savedTitle,
        modifier = Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.SemiBold,
        color = progressColor,
        textAlign = TextAlign.Center
    )
    Text(
        "в выбранных приложениях со ScrollLess",
        modifier = Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodyMedium,
        color = Color(0xFF444444),
        textAlign = TextAlign.Center
    )

    Spacer(Modifier.height(16.dp))
    ProgressComparisonCard(
        beforeDuration = baselineAverageDaily,
        afterDuration = selectedAfterDaily
    )
    if (baselineMeasuredDays > 0) {
        Spacer(Modifier.height(8.dp))
        Text(
            "Старая норма рассчитана по $baselineMeasuredDays дням истории Android.",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF666666)
        )
    }

    if (!showTrend) return

    // --- PART 2: Detailed Progress Screen (Per-App Table & Today's Timeline Card) ---
    Spacer(Modifier.height(16.dp))
    trackedAppsContent()

    Spacer(Modifier.height(24.dp))
    TodayTimelineCard(
        totalTodayDuration = selectedToday,
        intervals = systemUsage.todayIntervals,
        settings = settings,
        nowMillis = System.currentTimeMillis()
    )
}

@Composable
private fun TodayTimelineCard(
    totalTodayDuration: Long,
    intervals: List<AppUsageInterval>,
    settings: BlackWhiteSettings,
    nowMillis: Long
) {
    val pauseIntervals = settings.todayPauseIntervals
    val selectedPackages = settings.selectedPackages
    val todayStartMillis = remember {
        LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }
    val filteredIntervals = remember(intervals, selectedPackages) {
        intervals.filter { it.packageName in selectedPackages }
            .sortedByDescending { it.startMillis }
    }

    val allPauseIntervals = remember(pauseIntervals, settings.pauseCountToday, settings.allowedAppCountToday, settings.pausedUntilMillis, settings.allowedUntilMillis, nowMillis) {
        val result = pauseIntervals.toMutableList()

        if (settings.pausedUntilMillis > nowMillis) {
            val pStart = (settings.pausedUntilMillis - 15 * 60_000L).coerceAtMost(nowMillis)
            if (result.none { !it.isLongPause && Math.abs(it.startMillis - pStart) < 30_000L }) {
                result.add(PauseInterval(isLongPause = false, startMillis = pStart, endMillis = settings.pausedUntilMillis))
            }
        }

        if (settings.allowedUntilMillis > nowMillis && settings.allowedPackageName.isNotBlank()) {
            val aStart = (settings.allowedUntilMillis - BlackWhiteSettings.ONE_APP_ALLOW_MINUTES * 60_000L).coerceAtMost(nowMillis)
            if (result.none { it.isLongPause && Math.abs(it.startMillis - aStart) < 30_000L }) {
                result.add(PauseInterval(isLongPause = true, startMillis = aStart, endMillis = settings.allowedUntilMillis, packageName = settings.allowedPackageName))
            }
        }

        val recordedShortPauses = result.count { !it.isLongPause }
        if (recordedShortPauses < settings.pauseCountToday) {
            val missingCount = settings.pauseCountToday - recordedShortPauses
            repeat(missingCount) { idx ->
                val anchorSession = filteredIntervals.getOrNull(idx)
                val pStart = anchorSession?.startMillis ?: (nowMillis - TimeUnit.HOURS.toMillis(idx.toLong() + 1L))
                result.add(PauseInterval(isLongPause = false, startMillis = pStart, endMillis = pStart + 15 * 60_000L))
            }
        }

        val recordedLongPauses = result.count { it.isLongPause }
        if (recordedLongPauses < settings.allowedAppCountToday) {
            val missingCount = settings.allowedAppCountToday - recordedLongPauses
            repeat(missingCount) { idx ->
                val anchorSession = filteredIntervals.getOrNull(idx)
                val aStart = anchorSession?.startMillis ?: (nowMillis - TimeUnit.HOURS.toMillis(idx.toLong() + 2L))
                result.add(PauseInterval(isLongPause = true, startMillis = aStart, endMillis = aStart + 60 * 60_000L))
            }
        }

        result
    }

    val earliestStartMillis = remember(filteredIntervals, allPauseIntervals) {
        val appMin = filteredIntervals.minOfOrNull { it.startMillis }
        val pauseMin = allPauseIntervals.minOfOrNull { it.startMillis }
        when {
            appMin != null && pauseMin != null -> minOf(appMin, pauseMin)
            appMin != null -> appMin
            pauseMin != null -> pauseMin
            else -> null
        }
    }

    val dynamicStartHour = remember(earliestStartMillis) {
        if (earliestStartMillis != null) {
            val hour = Instant.ofEpochMilli(earliestStartMillis)
                .atZone(ZoneId.systemDefault())
                .toLocalTime()
                .hour
            minOf(hour, 8).coerceIn(0, 12)
        } else {
            8
        }
    }

    val startRangeMillis = todayStartMillis + dynamicStartHour * 3600_000L
    val endRangeMillis = todayStartMillis + 24 * 3600_000L
    val totalRangeMillis = (endRangeMillis - startRangeMillis).coerceAtLeast(1L)

    val sessionCount = filteredIntervals.size
    val totalMillis = remember(filteredIntervals) {
        filteredIntervals.sumOf { (it.endMillis - it.startMillis).coerceAtLeast(0L) }
    }
    val avgMillis = if (sessionCount > 0) totalMillis / sessionCount else 0L

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F1EC)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    "Активность в приложениях за сегодня",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    color = Color.White,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text("Всего сегодня", style = MaterialTheme.typography.bodySmall, color = Color(0xFF666666), fontSize = 11.sp, maxLines = 1)
                        Text(
                            totalTodayDuration.formatDuration(),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF222222),
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    modifier = Modifier.weight(1f),
                    color = Color.White,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text("Заходов сегодня", style = MaterialTheme.typography.bodySmall, color = Color(0xFF666666), fontSize = 11.sp, maxLines = 1)
                        Text(
                            formatOpensCount(sessionCount),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF222222),
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    modifier = Modifier.weight(1f),
                    color = Color.White,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text("Средний подход", style = MaterialTheme.typography.bodySmall, color = Color(0xFF666666), fontSize = 11.sp, maxLines = 1)
                        Text(
                            if (sessionCount > 0) formatShortDuration(avgMillis) else "0с",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF222222),
                            maxLines = 1
                        )
                    }
                }
            }

            Box(modifier = Modifier.fillMaxWidth().height(36.dp)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val width = size.width
                    val totalHeight = size.height
                    val trackMarginY = 4.dp.toPx()
                    val trackHeight = totalHeight - trackMarginY * 2f
                    val cornerRadius = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx(), 6.dp.toPx())

                    // Background track
                    drawRoundRect(
                        color = Color(0xFFE0E0DA),
                        topLeft = androidx.compose.ui.geometry.Offset(0f, trackMarginY),
                        size = androidx.compose.ui.geometry.Size(width, trackHeight),
                        cornerRadius = cornerRadius
                    )

                    // Draw Pause Intervals (15-min and 60-min)
                    allPauseIntervals.forEach { pause ->
                        val startX = ((pause.startMillis - startRangeMillis).toFloat() / totalRangeMillis) * width
                        val endX = ((pause.endMillis - startRangeMillis).toFloat() / totalRangeMillis) * width
                        val barWidth = maxOf(endX - startX, 3.dp.toPx())

                        if (startX < width && endX > 0f) {
                            drawRoundRect(
                                color = if (pause.isLongPause) Color(0xFF8E24AA) else Color(0xFFD81B60),
                                topLeft = androidx.compose.ui.geometry.Offset(startX.coerceAtLeast(0f), trackMarginY),
                                size = androidx.compose.ui.geometry.Size(barWidth, trackHeight),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx(), 2.dp.toPx())
                            )
                        }
                    }

                    // Draw App Usage Intervals (full track height, narrow 1dp width)
                    filteredIntervals.forEach { interval ->
                        val startX = ((interval.startMillis - startRangeMillis).toFloat() / totalRangeMillis) * width
                        val endX = ((interval.endMillis - startRangeMillis).toFloat() / totalRangeMillis) * width
                        val barWidth = maxOf(endX - startX, 1.dp.toPx())

                        if (startX < width && endX > 0f) {
                            drawRoundRect(
                                color = Color(0xFF3A6652),
                                topLeft = androidx.compose.ui.geometry.Offset(startX.coerceAtLeast(0f), trackMarginY),
                                size = androidx.compose.ui.geometry.Size(barWidth, trackHeight),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.dp.toPx(), 1.dp.toPx())
                            )
                        }
                    }

                    // Draw Current time line (Gray line protruding top and bottom beyond track)
                    val currentX = ((nowMillis - startRangeMillis).toFloat() / totalRangeMillis) * width
                    if (currentX in 0f..width) {
                        drawLine(
                            color = Color(0xFF666666),
                            start = androidx.compose.ui.geometry.Offset(currentX, 0f),
                            end = androidx.compose.ui.geometry.Offset(currentX, totalHeight),
                            strokeWidth = 2.dp.toPx()
                        )
                    }
                }
            }

            val tickHours = remember(dynamicStartHour) {
                val step = (24 - dynamicStartHour) / 4
                listOf(
                    dynamicStartHour,
                    dynamicStartHour + step,
                    dynamicStartHour + step * 2,
                    dynamicStartHour + step * 3,
                    24
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                tickHours.forEach { h ->
                    val label = "${h.toString().padStart(2, '0')}:00"
                    Text(label, style = MaterialTheme.typography.bodySmall, fontSize = 10.sp, color = Color(0xFF888888))
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(modifier = Modifier.size(10.dp).background(Color(0xFF3A6652), RoundedCornerShape(2.dp)))
                    Text("Приложения", style = MaterialTheme.typography.bodySmall, fontSize = 11.sp, color = Color(0xFF555555))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(modifier = Modifier.size(10.dp).background(Color(0xFFD81B60), RoundedCornerShape(2.dp)))
                    Text("Пауза 15м", style = MaterialTheme.typography.bodySmall, fontSize = 11.sp, color = Color(0xFF555555))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(modifier = Modifier.size(10.dp).background(Color(0xFF8E24AA), RoundedCornerShape(2.dp)))
                    Text("Пауза 60м", style = MaterialTheme.typography.bodySmall, fontSize = 11.sp, color = Color(0xFF555555))
                }
            }
        }
    }
}

private fun formatOpensCount(count: Int): String {
    if (count <= 0) return "0 раз"
    val rem10 = count % 10
    val rem100 = count % 100
    return when {
        rem100 in 11..14 -> "$count раз"
        rem10 == 1 -> "$count раз"
        rem10 in 2..4 -> "$count раза"
        else -> "$count раз"
    }
}

private fun formatShortDuration(millis: Long): String {
    val totalSeconds = (millis / 1_000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return when {
        minutes > 0L && seconds > 0L -> "${minutes}м ${seconds}с"
        minutes > 0L -> "${minutes}м"
        else -> "${seconds}с"
    }
}

@Composable
private fun ProgressComparisonCard(
    beforeDuration: Long,
    afterDuration: Long
) {
    val maxDuration = maxOf(beforeDuration, afterDuration).coerceAtLeast(1L)
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F1EC)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ProgressComparisonRow(
                label = "До ScrollLess",
                duration = beforeDuration,
                maxDuration = maxDuration,
                color = Color(0xFF9A9A94)
            )
            ProgressComparisonRow(
                label = "Со ScrollLess",
                duration = afterDuration,
                maxDuration = maxDuration,
                color = Color(0xFF3A6652)
            )
        }
    }
}

@Composable
private fun ProgressComparisonRow(
    label: String,
    duration: Long,
    maxDuration: Long,
    color: Color
) {
    val fillFraction = (duration.toFloat() / maxDuration.toFloat())
        .coerceIn(0f, 1f)
        .let { if (duration > 0L) it.coerceAtLeast(0.05f) else 0f }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            modifier = Modifier.width(96.dp),
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF444444)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(16.dp)
                .background(Color(0xFFE0E0DA))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fillFraction)
                    .height(16.dp)
                    .background(color)
            )
        }
        Text(
            duration.formatDuration(),
            modifier = Modifier.width(56.dp),
            textAlign = TextAlign.End,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium
        )
    }
}



@Composable
private fun UsageBarChart(
    bars: List<UsageBar>,
    baselineAverageDaily: Long
) {
    val visibleBars = bars.ifEmpty { listOf(UsageBar("Пока", 0L, 0L)) }
    val maxDuration = visibleBars.maxOfOrNull { maxOf(it.duration, it.baselineDuration) }
        ?.coerceAtLeast(baselineAverageDaily)
        ?: baselineAverageDaily
    if (maxDuration <= 0L) return
    val baselineColor = Color(0xFF777777)
    val afterColor = Color(0xFF3A6652)
    val emptyColor = Color(0xFFD8D8D2)
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(132.dp)
            .background(Color(0xFFF1F1EC))
            .padding(10.dp)
    ) {
        val chartTop = 8.dp.toPx()
        val chartBottom = size.height - 26.dp.toPx()
        val chartHeight = (chartBottom - chartTop).coerceAtLeast(1f)
        val slot = size.width / visibleBars.size
        val barWidth = (slot * 0.52f).coerceAtMost(22.dp.toPx())
        visibleBars.forEachIndexed { index, bar ->
            val barHeight = chartHeight * (bar.duration.toFloat() / maxDuration.toFloat())
            val left = index * slot + (slot - barWidth) / 2f
            val top = chartBottom - barHeight
            drawRoundRect(
                color = when {
                    bar.duration <= 0L -> emptyColor
                    else -> afterColor
                },
                topLeft = androidx.compose.ui.geometry.Offset(left, top),
                size = androidx.compose.ui.geometry.Size(barWidth, barHeight.coerceAtLeast(2.dp.toPx())),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
            if (bar.baselineDuration > 0L) {
                val baselineY = chartBottom - chartHeight * (bar.baselineDuration.toFloat() / maxDuration.toFloat())
                drawLine(
                    color = baselineColor,
                    start = androidx.compose.ui.geometry.Offset(left - 3.dp.toPx(), baselineY),
                    end = androidx.compose.ui.geometry.Offset(left + barWidth + 3.dp.toPx(), baselineY),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        visibleBars.forEach { bar ->
            Text(
                bar.label,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF666666)
            )
        }
    }
}

@Composable
private fun UsageChartLegend() {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ChartLegendItem(
            label = "старая норма до ScrollLess",
            color = Color(0xFF777777),
            isLine = true
        )
        ChartLegendItem(
            label = "дни со ScrollLess",
            color = Color(0xFF3A6652),
            isLine = false
        )
    }
}

@Composable
private fun ChartLegendItem(
    label: String,
    color: Color,
    isLine: Boolean
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .width(28.dp)
                .height(12.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(if (isLine) 24.dp else 12.dp)
                    .height(if (isLine) 2.dp else 8.dp)
                    .background(color)
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF555555)
        )
    }
}

private data class UsageBar(
    val label: String,
    val duration: Long,
    val baselineDuration: Long
)

@Composable
private fun SectionHeaderRow(
    title: String,
    expanded: Boolean,
    onClick: () -> Unit,
    fontWeight: FontWeight = FontWeight.SemiBold
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = fontWeight
        )
        Icon(
            imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
            contentDescription = null
        )
    }
}

@Composable
private fun CandidateRow(
    label: String,
    duration: Long,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Apps, contentDescription = null, tint = Color(0xFF222222))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp)
            ) {
                Text(label, fontWeight = FontWeight.Medium)
                Text(
                    "${duration.formatDuration()} в день",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF666666)
                )
            }
            Box(
                modifier = Modifier.width(56.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Switch(
                    checked = checked,
                    onCheckedChange = onCheckedChange
                )
            }
        }
    }
}

@Composable
private fun ProgressTable(
    settings: BlackWhiteSettings,
    appLabels: Map<String, String>,
    baselineUsage: Map<String, Long>,
    baselineDailyUsage: Map<Long, Map<String, Long>>,
    baselineMeasuredDays: List<Long>,
    dailyUsage: Map<Long, Map<String, Long>>,
    appInstallEpochDay: Long
) {
    if (settings.selectedPackages.isEmpty()) return
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F1EC)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Приложение",
                    modifier = Modifier.weight(1.25f),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF666666)
                )
                Text(
                    "Было",
                    modifier = Modifier.weight(0.62f),
                    textAlign = TextAlign.End,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF666666)
                )
                Text(
                    "Стало",
                    modifier = Modifier.weight(0.72f),
                    textAlign = TextAlign.End,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF666666)
                )
            }
            settings.selectedPackages
                .sortedBy { appLabels[it] ?: it }
                .forEach { packageName ->
                    val beforeDuration = averageUsageOnDays(
                        selectedPackages = setOf(packageName),
                        dailyUsage = baselineDailyUsage,
                        totalUsage = baselineUsage,
                        days = baselineMeasuredDays
                    )
                    val afterDuration = averageScrollLessUsage(
                        setOf(packageName),
                        dailyUsage,
                        appInstallEpochDay = appInstallEpochDay
                    )
                    ProgressTableRow(
                        appName = appLabels[packageName] ?: packageName,
                        before = beforeDuration.formatDuration(),
                        after = afterDuration.formatDuration()
                    )
                }
        }
    }
}

@Composable
private fun ProgressTableRow(
    appName: String,
    before: String,
    after: String
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                appName,
                modifier = Modifier.weight(1.25f),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
            ProgressTableValue(before, Modifier.weight(0.62f), Color(0xFF666666))
            ProgressTableValue(after, Modifier.weight(0.72f), Color(0xFF3A6652))
        }
    }
}

@Composable
private fun ProgressTableValue(
    value: String,
    modifier: Modifier,
    color: Color
) {
    Text(
        value,
        modifier = modifier,
        textAlign = TextAlign.End,
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.Medium,
        color = color,
        maxLines = 1
    )
}

@Composable
private fun AppsHeader(
    settings: BlackWhiteSettings,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onOpenPro: () -> Unit
) {
    val appsCountLabel = if (settings.isPro) {
        "${settings.selectedPackages.size}"
    } else {
        "${settings.selectedPackages.size.coerceAtMost(BlackWhiteSettings.FREE_APP_LIMIT)}/${BlackWhiteSettings.FREE_APP_LIMIT}"
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!settings.isPro && settings.selectedPackages.size >= BlackWhiteSettings.FREE_APP_LIMIT) {
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "В Free можно выбрать 2 приложения. Pro снимает лимит.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF8A6D00),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = onOpenPro) {
                        Text("Снять лимит")
                    }
                }
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Поиск приложений...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                Surface(
                    color = Color(0xFFFFF1B8),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.padding(end = 8.dp)
                ) {
                    Text(
                        appsCountLabel,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF222222)
                    )
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color(0xFF222222),
                unfocusedBorderColor = Color(0xFFCCCCCC),
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White
            )
        )
    }
}

@Composable
private fun AppsGroupHeader(
    title: String,
    description: String?
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 8.dp)
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF444444)
        )
        if (description != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                description,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF555555)
            )
        }
    }
}

@Composable
private fun ModeCard(
    settings: BlackWhiteSettings,
    onQuickFilterStyleChange: (QuickFilterStyle) -> Unit,
    onTriggerDemoRamp: () -> Unit
) {
    var isDemonstrating by remember { mutableStateOf(false) }
    var demoAlphaProgress by remember { mutableFloatStateOf(1f) }
    var demoPercent by remember { mutableIntStateOf(100) }
    val coroutineScope = rememberCoroutineScope()

    fun startDemo() {
        if (isDemonstrating) return
        isDemonstrating = true
        onTriggerDemoRamp()
        coroutineScope.launch {
            val totalDemoTimeMs = 5000L
            val startTime = System.currentTimeMillis()
            while (true) {
                val elapsed = System.currentTimeMillis() - startTime
                if (elapsed >= totalDemoTimeMs) {
                    demoAlphaProgress = 1f
                    demoPercent = 100
                    break
                }
                val simulatedMs = (elapsed.toFloat() / totalDemoTimeMs.toFloat()) * 120_000f
                val midAlpha = if (settings.quickFilterStyle == QuickFilterStyle.Light) 220f else 205f
                val alpha = if (simulatedMs <= 30_000f) {
                    val p = (simulatedMs / 30_000f).coerceIn(0f, 1f)
                    val sp = p * p * (3f - 2f * p)
                    sp * midAlpha
                } else {
                    val p = ((simulatedMs - 30_000f) / 90_000f).coerceIn(0f, 1f)
                    val sp = p * p * (3f - 2f * p)
                    midAlpha + sp * (255f - midAlpha)
                }
                demoAlphaProgress = alpha / 255f
                demoPercent = ((alpha / 255f) * 100f).toInt().coerceIn(0, 100)
                delay(30L)
            }
            isDemonstrating = false
        }
    }

    SectionCard {
        Text(
            text = if (settings.quickFilterStyle == QuickFilterStyle.Dark) {
                "Темный режим"
            } else {
                "Светлый режим"
            },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = settings.quickFilterStyle == QuickFilterStyle.Light,
                onClick = { onQuickFilterStyleChange(QuickFilterStyle.Light) },
                label = { Text("Светлый") }
            )
            FilterChip(
                selected = settings.quickFilterStyle == QuickFilterStyle.Dark,
                onClick = { onQuickFilterStyleChange(QuickFilterStyle.Dark) },
                label = { Text("Темный") }
            )
        }
        Spacer(Modifier.height(12.dp))
        FilterPreview(
            style = settings.quickFilterStyle,
            customAlphaFraction = if (isDemonstrating) demoAlphaProgress else null
        )
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = { startDemo() },
            enabled = !isDemonstrating,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (isDemonstrating) "Идет демо на экране ($demoPercent%)" else "Попробовать на всем экране")
        }
    }
}

@Composable
private fun FilterPreview(
    style: QuickFilterStyle,
    customAlphaFraction: Float? = null
) {
    val overlayColor = remember(style, customAlphaFraction) {
        if (customAlphaFraction != null) {
            val alpha = (customAlphaFraction * 255f).toInt().coerceIn(0, 255)
            when (style) {
                QuickFilterStyle.Light -> Color(166, 166, 166, alpha)
                QuickFilterStyle.Dark -> Color(24, 24, 24, alpha)
            }
        } else {
            style.overlayColor()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(76.dp)
            .background(Color(0xFFEDEDE7))
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ColorPreviewBlock(Color(0xFFE53935), Modifier.weight(1f))
            ColorPreviewBlock(Color(0xFF43A047), Modifier.weight(1f))
            ColorPreviewBlock(Color(0xFF1E88E5), Modifier.weight(1f))
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(overlayColor)
        )
    }
}

@Composable
private fun ColorPreviewBlock(color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(48.dp)
            .background(color)
    )
}

@Composable
private fun PermissionsCard(
    snapshot: PermissionSnapshot,
    onOpenAccessibility: () -> Unit
) {
    SectionCard {
        Text("Готовность", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))
        if (!snapshot.accessibilityEnabled) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFF8A6D00))
                Text(
                    "Нужно включить Accessibility Service",
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp),
                    color = Color(0xFF8A6D00)
                )
                Button(onClick = onOpenAccessibility) {
                    Icon(Icons.Default.Settings, contentDescription = null)
                    Text("Включить")
                }
            }
        }
    }
}

@Composable
private fun ScheduleCard(
    settings: BlackWhiteSettings,
    onOpenPro: () -> Unit,
    onScheduleChange: (Boolean) -> Unit,
    onScheduleForDaysChange: (Set<Int>, Int, Int, Int, Int) -> Unit
) {
    val weekdaySchedule = settings.daySchedules[1] ?: DaySchedule()
    val weekendSchedule = settings.daySchedules[6] ?: DaySchedule()
    val isEnabled = settings.isPro && settings.scheduleEnabled

    SectionCard {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (isEnabled) Color(0xFFEAF4EE) else Color(0xFFF1F1EC)
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp)) {
                Text(
                    text = if (isEnabled) "Фильтр по расписанию" else "Фильтр 24/7",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isEnabled) Color(0xFF146C43) else Color(0xFF222222)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (isEnabled) {
                        "Фильтр включается автоматически только в указанные ниже часы."
                    } else {
                        "Фильтр работает круглые сутки. Включите расписание, чтобы ограничить время защиты."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF555555)
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        if (!settings.isPro) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Расписание доступно в Pro", fontWeight = FontWeight.Medium)
                    Text(
                        "Позволяет настроить отдельные часы работы для будней и выходных.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF666666)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Button(onClick = onOpenPro) {
                    Text("Pro")
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Использовать расписание",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Switch(
                    checked = isEnabled,
                    onCheckedChange = onScheduleChange
                )
            }
        }

        if (isEnabled) {
            Spacer(Modifier.height(16.dp))
            ScheduleGroupRow(
                label = "Будни",
                schedule = weekdaySchedule,
                onScheduleChange = { startHour, startMinute, endHour, endMinute ->
                    onScheduleForDaysChange(WeekdayScheduleDays, startHour, startMinute, endHour, endMinute)
                }
            )
            Spacer(Modifier.height(20.dp))
            ScheduleGroupRow(
                label = "Выходные",
                schedule = weekendSchedule,
                onScheduleChange = { startHour, startMinute, endHour, endMinute ->
                    onScheduleForDaysChange(WeekendScheduleDays, startHour, startMinute, endHour, endMinute)
                }
            )
        }
    }
}

@Composable
private fun DeveloperProCard(
    settings: BlackWhiteSettings,
    onProChange: (Boolean) -> Unit,
    onTestStatsChange: (Boolean) -> Unit,
    onFirstLaunchPreviewChange: (Boolean) -> Unit,
    onResetPauses: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Spacer(Modifier.height(16.dp))
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFFEDEDE8)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, Color(0xFFDDDDCB))
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "🛠️ Инструменты разработчика",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF555555),
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = Color(0xFF666666)
                )
            }

            if (expanded) {
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Pro режим", fontWeight = FontWeight.Medium)
                        Text(
                            if (settings.isPro) "Платная версия: без лимита и с расписанием." else "Бесплатная версия: лимит 2 приложения.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF555555)
                        )
                    }
                    Switch(checked = settings.isPro, onCheckedChange = onProChange)
                }

                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Тестовая статистика", fontWeight = FontWeight.Medium)
                        Text(
                            "Подставляет демо-данные для графиков и прогресса.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF555555)
                        )
                    }
                    Switch(checked = settings.testStatsEnabled, onCheckedChange = onTestStatsChange)
                }

                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Первый запуск", fontWeight = FontWeight.Medium)
                        Text(
                            "Симулирует приветствие первого входа.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF555555)
                        )
                    }
                    Switch(checked = settings.firstLaunchPreview, onCheckedChange = onFirstLaunchPreviewChange)
                }

                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Сбросить количество пауз", fontWeight = FontWeight.Medium)
                        Text(
                            "Использовано сегодня: ${settings.pauseCountToday}/${BlackWhiteSettings.DAILY_PAUSE_LIMIT}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF555555)
                        )
                    }
                    OutlinedButton(onClick = onResetPauses) {
                        Text("Сбросить")
                    }
                }
            }
        }
    }
}

private enum class TimePickerTarget {
    Start,
    End
}

@Composable
private fun ScheduleGroupRow(
    label: String,
    schedule: DaySchedule,
    onScheduleChange: (Int, Int, Int, Int) -> Unit
) {
    var activeTimePickerTarget by remember { mutableStateOf<TimePickerTarget?>(null) }
    val startMin = schedule.startHour * 60 + schedule.startMinute
    val endMin = schedule.endHour * 60 + schedule.endMinute

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F1EC)),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                ScheduleTimePill(
                    timeText = formatTime(schedule.startHour, schedule.startMinute),
                    onClick = { activeTimePickerTarget = TimePickerTarget.Start }
                )
                Text(
                    " – ",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF666666),
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                ScheduleTimePill(
                    timeText = formatTime(schedule.endHour, schedule.endMinute),
                    onClick = { activeTimePickerTarget = TimePickerTarget.End }
                )
            }
        }

        ScheduleTimelineBar(
            startMin = startMin,
            endMin = endMin
        )
    }

    when (activeTimePickerTarget) {
        TimePickerTarget.Start -> {
            WheelTimePickerDialog(
                title = "$label · Время начала",
                initialHour = schedule.startHour,
                initialMinute = schedule.startMinute,
                onDismiss = { activeTimePickerTarget = null },
                onConfirm = { h, m ->
                    activeTimePickerTarget = null
                    onScheduleChange(h, m, schedule.endHour, schedule.endMinute)
                }
            )
        }
        TimePickerTarget.End -> {
            WheelTimePickerDialog(
                title = "$label · Время окончания",
                initialHour = schedule.endHour,
                initialMinute = schedule.endMinute,
                onDismiss = { activeTimePickerTarget = null },
                onConfirm = { h, m ->
                    activeTimePickerTarget = null
                    onScheduleChange(schedule.startHour, schedule.startMinute, h, m)
                }
            )
        }
        null -> {}
    }
}

@Composable
private fun ScheduleTimePill(
    timeText: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE0E0DA))
    ) {
        Text(
            timeText,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF222222)
        )
    }
}

@Composable
private fun ScheduleTimelineBar(
    startMin: Int,
    endMin: Int
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 2.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .background(Color(0xFFE0E0DA), RoundedCornerShape(4.dp))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val barWidth = size.width
                val barHeight = size.height
                val cornerRadius = androidx.compose.ui.geometry.CornerRadius(barHeight / 2f, barHeight / 2f)
                val activeColor = Color(0xFF3A6652)

                if (startMin <= endMin) {
                    val startX = (startMin / 1440f) * barWidth
                    val widthX = ((endMin - startMin) / 1440f) * barWidth
                    if (widthX > 0f) {
                        drawRoundRect(
                            color = activeColor,
                            topLeft = androidx.compose.ui.geometry.Offset(startX, 0f),
                            size = androidx.compose.ui.geometry.Size(widthX, barHeight),
                            cornerRadius = cornerRadius
                        )
                    }
                } else {
                    val width1 = (endMin / 1440f) * barWidth
                    val start2 = (startMin / 1440f) * barWidth
                    val width2 = barWidth - start2
                    if (width1 > 0f) {
                        drawRoundRect(
                            color = activeColor,
                            topLeft = androidx.compose.ui.geometry.Offset(0f, 0f),
                            size = androidx.compose.ui.geometry.Size(width1, barHeight),
                            cornerRadius = cornerRadius
                        )
                    }
                    if (width2 > 0f) {
                        drawRoundRect(
                            color = activeColor,
                            topLeft = androidx.compose.ui.geometry.Offset(start2, 0f),
                            size = androidx.compose.ui.geometry.Size(width2, barHeight),
                            cornerRadius = cornerRadius
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(3.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("00:00", style = MaterialTheme.typography.bodySmall, fontSize = 10.sp, color = Color(0xFF888888))
            Text("12:00", style = MaterialTheme.typography.bodySmall, fontSize = 10.sp, color = Color(0xFF888888))
            Text("24:00", style = MaterialTheme.typography.bodySmall, fontSize = 10.sp, color = Color(0xFF888888))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WheelTimePickerDialog(
    title: String,
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (hour: Int, minute: Int) -> Unit
) {
    var selectedHour by remember { mutableIntStateOf(initialHour.coerceIn(0, 23)) }
    var selectedMinute by remember { mutableIntStateOf(initialMinute.coerceIn(0, 59)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .background(Color(0xFFEFEFEF))
                )
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WheelPickerColumn(
                        items = (0..23).toList(),
                        initialValue = initialHour,
                        onValueChange = { selectedHour = it },
                        formatItem = { it.toString().padStart(2, '0') },
                        label = "ч",
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        ":",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    WheelPickerColumn(
                        items = (0..59).toList(),
                        initialValue = initialMinute,
                        onValueChange = { selectedMinute = it },
                        formatItem = { it.toString().padStart(2, '0') },
                        label = "мин",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedHour, selectedMinute) }
            ) {
                Text("Готово")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WheelPickerColumn(
    items: List<Int>,
    initialValue: Int,
    onValueChange: (Int) -> Unit,
    formatItem: (Int) -> String,
    label: String,
    modifier: Modifier = Modifier
) {
    val initialIndex = items.indexOf(initialValue).coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val snapFlingBehavior = rememberSnapFlingBehavior(listState)
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.isScrollInProgress }
            .collect { (firstIndex, isScrolling) ->
                if (!isScrolling) {
                    val selectedIndex = firstIndex.coerceIn(0, items.lastIndex)
                    onValueChange(items[selectedIndex])
                }
            }
    }

    Row(
        modifier = modifier.fillMaxHeight(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        LazyColumn(
            state = listState,
            flingBehavior = snapFlingBehavior,
            contentPadding = PaddingValues(vertical = 58.dp),
            modifier = Modifier
                .width(64.dp)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            itemsIndexed(items) { index, item ->
                val isSelected = listState.firstVisibleItemIndex == index
                Box(
                    modifier = Modifier
                        .height(44.dp)
                        .fillMaxWidth()
                        .clickable {
                            coroutineScope.launch {
                                listState.animateScrollToItem(index)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = formatItem(item),
                        fontSize = if (isSelected) 22.sp else 16.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) Color(0xFF222222) else Color(0xFF999999)
                    )
                }
            }
        }
        if (label.isNotBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF666666),
                modifier = Modifier.padding(start = 2.dp)
            )
        }
    }
}

@Composable
private fun AppRow(
    app: InstalledApp,
    checked: Boolean,
    locked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (locked) Icons.Default.Lock else Icons.Default.Apps,
                contentDescription = null,
                tint = if (locked) Color(0xFF8A6D00) else Color(0xFF222222)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
            ) {
                Text(app.label, fontWeight = FontWeight.Medium)
            }
            Box(
                modifier = Modifier.width(56.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Switch(
                    checked = checked,
                    onCheckedChange = { if (!locked) onCheckedChange(it) },
                    enabled = !locked || checked
                )
            }
        }
    }
}











@Composable
private fun SectionCard(
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), content = content)
    }
}

@Composable
private fun BlackWhiteTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF222222),
            onPrimary = Color.White,
            secondary = Color(0xFF3A6652),
            background = Color(0xFFF7F7F2),
            surface = Color.White
        ),
        content = {
            Surface(color = Color(0xFFF7F7F2)) {
                content()
            }
        }
    )
}

private fun Context.loadLaunchableApps(): List<InstalledApp> {
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return packageManager.queryIntentActivities(intent, 0)
        .map { info ->
            InstalledApp(
                label = info.loadLabel(packageManager).toString(),
                packageName = info.activityInfo.packageName
            )
        }
        .distinctBy { it.packageName }
        .filterNot { it.packageName == packageName }
        .filterNot { it.packageName.isSystemAppPackage() || it.label.isSystemAppLabel() }
        .sortedBy { it.label.lowercase() }
}

private fun List<InstalledApp>.sortedForSelection(selectedPackages: Set<String>): List<InstalledApp> {
    return sortedWith(
        compareByDescending<InstalledApp> { selectedPackages.contains(it.packageName) }
            .thenBy { it.label.lowercase() }
    )
}

private fun List<InstalledApp>.recommendedForSelection(): List<InstalledApp> {
    val recommendedPackages = RecommendedAppPackages.toSet()
    return filter { it.packageName in recommendedPackages }
        .sortedBy { it.label.lowercase() }
}

private fun List<InstalledApp>.alphabeticalExcept(excludedPackages: Set<String>): List<InstalledApp> {
    return filterNot { it.packageName in excludedPackages }
        .sortedBy { it.label.lowercase() }
}

private fun String.isSystemAppPackage(): Boolean {
    val lower = lowercase()
    return lower in SystemAppPackageDenylist ||
        "launcher" in lower ||
        lower.startsWith("com.google.android.apps.nexus")
}

private fun String.isSystemAppLabel(): Boolean {
    val lower = lowercase()
    return "launcher" in lower ||
        "pixel launcher" in lower ||
        "nexus launcher" in lower
}

data class PermissionSnapshot(
    val accessibilityEnabled: Boolean,
    val usageStatsGranted: Boolean
) {
    companion object {
        fun from(context: Context): PermissionSnapshot {
            return PermissionSnapshot(
                accessibilityEnabled = context.isAccessibilityServiceEnabled(),
                usageStatsGranted = context.hasUsageStatsPermission()
            )
        }
    }
}

private fun PermissionSnapshot.shouldShow(): Boolean {
    val needsAccessibility = !accessibilityEnabled
    return needsAccessibility
}

private fun Context.isAccessibilityServiceEnabled(): Boolean {
    val expected = ComponentName(this, BlackWhiteAccessibilityService::class.java).flattenToString()
    val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
    return enabled?.split(':')?.any { it.equals(expected, ignoreCase = true) } == true
}

private fun Context.hasUsageStatsPermission(): Boolean {
    val appOps = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
    val mode = appOps.checkOpNoThrow(
        AppOpsManager.OPSTR_GET_USAGE_STATS,
        Process.myUid(),
        packageName
    )
    return mode == AppOpsManager.MODE_ALLOWED
}

private fun Context.loadSystemUsageSnapshot(): SystemUsageSnapshot {
    val installEpochDay = appInstallEpochDay()
    if (!hasUsageStatsPermission()) {
        return SystemUsageSnapshot(appInstallEpochDay = installEpochDay)
    }
    val usageStatsManager = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    val now = System.currentTimeMillis()
    val start = now - TimeUnit.DAYS.toMillis(7)
    val installDayStart = LocalDate.ofEpochDay(installEpochDay)
        .atStartOfDay(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()
    val beforeInstallStart = installDayStart - TimeUnit.DAYS.toMillis(BASELINE_LOOKBACK_DAYS)
    val todayStart = LocalDate.now()
        .atStartOfDay(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()
    val dailyUsage = usageStatsManager.queryForegroundUsageByEventsDaily(start, now)
    val beforeInstallDailyUsage = usageStatsManager.queryDailyUsageStats(beforeInstallStart, installDayStart)
    val usage = dailyUsage.totalUsageByPackage()
    val beforeInstallUsage = beforeInstallDailyUsage.totalUsageByPackage()
    val todayUsage = usageStatsManager.queryForegroundUsageByEvents(todayStart, now)
    val todayIntervals = usageStatsManager.queryTodayAppIntervals(todayStart, now)
    return SystemUsageSnapshot(
        last7Days = usage,
        last7DaysDaily = dailyUsage,
        beforeInstallUsage = beforeInstallUsage,
        beforeInstallDailyUsage = beforeInstallDailyUsage,
        today = todayUsage,
        todayIntervals = todayIntervals,
        appInstallEpochDay = installEpochDay
    )
}

private fun Map<Long, Map<String, Long>>.totalUsageByPackage(): Map<String, Long> {
    return values
        .flatMap { it.entries }
        .groupBy { it.key }
        .mapValues { entry -> entry.value.sumOf { it.value } }
        .filterValues { it > 0L }
}

private fun UsageStatsManager.queryDailyUsageStats(
    startMillis: Long,
    endMillis: Long
): Map<Long, Map<String, Long>> {
    val startDay = Instant.ofEpochMilli(startMillis)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
        .toEpochDay()
    val endDayExclusive = Instant.ofEpochMilli(endMillis)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
        .toEpochDay()
    return queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startMillis, endMillis)
        .orEmpty()
        .toDailyUsageByPackage()
        .filterKeys { it in startDay until endDayExclusive }
}

private fun List<UsageStats>.toDailyUsageByPackage(): Map<Long, Map<String, Long>> {
    return groupBy { usageStat ->
        Instant.ofEpochMilli(usageStat.firstTimeStamp)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .toEpochDay()
    }
        .mapValues { dayEntry ->
            dayEntry.value
                .groupBy { it.packageName }
                .mapValues { packageEntry -> packageEntry.value.sumOf { it.totalTimeInForeground } }
                .filterValues { it > 0L }
        }
        .filterValues { it.isNotEmpty() }
}



private fun Context.appInstallEpochDay(): Long {
    val firstInstallTime = runCatching {
        packageManager.getPackageInfo(packageName, 0).firstInstallTime
    }.getOrDefault(System.currentTimeMillis())
    return Instant.ofEpochMilli(firstInstallTime)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
        .toEpochDay()
}

private fun UsageStatsManager.queryForegroundUsageByEvents(startMillis: Long, endMillis: Long): Map<String, Long> {
    val events = queryEvents(startMillis, endMillis)
    val event = UsageEvents.Event()
    val totals = mutableMapOf<String, Long>()
    var foregroundPackageName: String? = null
    var foregroundStartedAt = 0L

    fun closeForeground(atMillis: Long) {
        val packageName = foregroundPackageName ?: return
        val duration = (atMillis.coerceAtMost(endMillis) - foregroundStartedAt).coerceAtLeast(0L)
        if (duration > 0L) {
            totals[packageName] = (totals[packageName] ?: 0L) + duration
        }
        foregroundPackageName = null
        foregroundStartedAt = 0L
    }

    while (events.hasNextEvent()) {
        events.getNextEvent(event)
        val packageName = event.packageName ?: continue
        val eventTime = event.timeStamp.coerceIn(startMillis, endMillis)
        when (event.eventType) {
            UsageEvents.Event.ACTIVITY_RESUMED,
            UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                if (foregroundPackageName != packageName) {
                    closeForeground(eventTime)
                    foregroundPackageName = packageName
                    foregroundStartedAt = eventTime
                }
            }

            UsageEvents.Event.ACTIVITY_PAUSED,
            UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                if (foregroundPackageName == packageName) {
                    closeForeground(eventTime)
                }
            }
        }
    }

    closeForeground(endMillis)
    return totals.filterValues { it > 0L }
}

private fun UsageStatsManager.queryTodayAppIntervals(startMillis: Long, endMillis: Long): List<AppUsageInterval> {
    val events = queryEvents(startMillis, endMillis)
    val event = UsageEvents.Event()
    val intervals = mutableListOf<AppUsageInterval>()
    var foregroundPackageName: String? = null
    var foregroundStartedAt = 0L

    fun closeForeground(atMillis: Long) {
        val packageName = foregroundPackageName ?: return
        val start = foregroundStartedAt.coerceAtLeast(startMillis)
        val end = atMillis.coerceAtMost(endMillis)
        if (end - start >= 3_000L) {
            intervals.add(AppUsageInterval(packageName, start, end))
        }
        foregroundPackageName = null
        foregroundStartedAt = 0L
    }

    while (events.hasNextEvent()) {
        events.getNextEvent(event)
        val packageName = event.packageName ?: continue
        val eventTime = event.timeStamp.coerceIn(startMillis, endMillis)
        when (event.eventType) {
            UsageEvents.Event.ACTIVITY_RESUMED,
            UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                if (foregroundPackageName != packageName) {
                    closeForeground(eventTime)
                    foregroundPackageName = packageName
                    foregroundStartedAt = eventTime
                }
            }

            UsageEvents.Event.ACTIVITY_PAUSED,
            UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                if (foregroundPackageName == packageName) {
                    closeForeground(eventTime)
                }
            }
        }
    }

    closeForeground(endMillis)
    return intervals
}

private fun UsageStatsManager.queryForegroundUsageByEventsDaily(
    startMillis: Long,
    endMillis: Long
): Map<Long, Map<String, Long>> {
    val events = queryEvents(startMillis, endMillis)
    val event = UsageEvents.Event()
    val totals = mutableMapOf<Long, MutableMap<String, Long>>()
    var foregroundPackageName: String? = null
    var foregroundStartedAt = 0L

    fun addDuration(packageName: String, fromMillis: Long, toMillis: Long) {
        var from = fromMillis.coerceAtLeast(startMillis)
        val to = toMillis.coerceAtMost(endMillis)
        while (from < to) {
            val fromDate = Instant.ofEpochMilli(from).atZone(ZoneId.systemDefault()).toLocalDate()
            val nextDayStart = fromDate.plusDays(1)
                .atStartOfDay(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
            val chunkEnd = minOf(to, nextDayStart)
            val duration = (chunkEnd - from).coerceAtLeast(0L)
            if (duration > 0L) {
                val day = fromDate.toEpochDay()
                val dayTotals = totals.getOrPut(day) { mutableMapOf() }
                dayTotals[packageName] = (dayTotals[packageName] ?: 0L) + duration
            }
            from = chunkEnd
        }
    }

    fun closeForeground(atMillis: Long) {
        val packageName = foregroundPackageName ?: return
        addDuration(packageName, foregroundStartedAt, atMillis)
        foregroundPackageName = null
        foregroundStartedAt = 0L
    }

    while (events.hasNextEvent()) {
        events.getNextEvent(event)
        val packageName = event.packageName ?: continue
        val eventTime = event.timeStamp.coerceIn(startMillis, endMillis)
        when (event.eventType) {
            UsageEvents.Event.ACTIVITY_RESUMED,
            UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                if (foregroundPackageName != packageName) {
                    closeForeground(eventTime)
                    foregroundPackageName = packageName
                    foregroundStartedAt = eventTime
                }
            }

            UsageEvents.Event.ACTIVITY_PAUSED,
            UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                if (foregroundPackageName == packageName) {
                    closeForeground(eventTime)
                }
            }
        }
    }

    closeForeground(endMillis)
    return totals
        .mapValues { dayEntry -> dayEntry.value.filterValues { it > 0L } }
        .filterValues { it.isNotEmpty() }
}

private fun formatTime(hour: Int, minute: Int): String {
    val h = hour.coerceIn(0, 23).toString().padStart(2, '0')
    val m = minute.coerceIn(0, 59).toString().padStart(2, '0')
    return "$h:$m"
}

private fun DaySchedule.shortRange(): String {
    return "${formatTime(startHour, startMinute)}-${formatTime(endHour, endMinute)}"
}

private fun BlackWhiteSettings.withTestStatsSelection(): BlackWhiteSettings {
    return copy(
        isPro = true,
        selectedPackages = setOf(
            TEST_FACEBOOK_PACKAGE,
            TEST_INSTAGRAM_PACKAGE,
            TEST_YOUTUBE_PACKAGE
        )
    )
}

private fun buildTestUsageSnapshot(): SystemUsageSnapshot {
    val today = LocalDate.now().toEpochDay()
    val installDay = today - 6L
    val beforeInstallDaily = ((BASELINE_LOOKBACK_DAYS + 6L) downTo 7L).associate { daysAgo ->
        val day = today - daysAgo
        day to mapOf(
            TEST_FACEBOOK_PACKAGE to testMinutes(day, weekday = 50, weekend = 95),
            TEST_INSTAGRAM_PACKAGE to testMinutes(day, weekday = 105, weekend = 155),
            TEST_YOUTUBE_PACKAGE to testMinutes(day, weekday = 85, weekend = 145),
            TEST_DUOCARDS_PACKAGE to testMinutes(day, weekday = 42, weekend = 55),
            TEST_TELEGRAM_PACKAGE to testMinutes(day, weekday = 38, weekend = 50),
            TEST_TWITTER_PACKAGE to testMinutes(day, weekday = 28, weekend = 65)
        )
    }
    val scrollLessDaily = (6L downTo 1L).associate { daysAgo ->
        val day = today - daysAgo
        day to mapOf(
            TEST_FACEBOOK_PACKAGE to testMinutes(day, weekday = 28, weekend = 58),
            TEST_INSTAGRAM_PACKAGE to testMinutes(day, weekday = 62, weekend = 100),
            TEST_YOUTUBE_PACKAGE to testMinutes(day, weekday = 55, weekend = 92),
            TEST_DUOCARDS_PACKAGE to testMinutes(day, weekday = 40, weekend = 52),
            TEST_TELEGRAM_PACKAGE to testMinutes(day, weekday = 34, weekend = 44),
            TEST_TWITTER_PACKAGE to testMinutes(day, weekday = 15, weekend = 32)
        )
    }
    val todayUsage = mapOf(
        TEST_FACEBOOK_PACKAGE to TimeUnit.MINUTES.toMillis(18),
        TEST_INSTAGRAM_PACKAGE to TimeUnit.MINUTES.toMillis(41),
        TEST_YOUTUBE_PACKAGE to TimeUnit.MINUTES.toMillis(36),
        TEST_DUOCARDS_PACKAGE to TimeUnit.MINUTES.toMillis(31),
        TEST_TELEGRAM_PACKAGE to TimeUnit.MINUTES.toMillis(22),
        TEST_TWITTER_PACKAGE to TimeUnit.MINUTES.toMillis(9)
    )
    val todayStart = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val demoIntervals = listOf(
        AppUsageInterval(TEST_YOUTUBE_PACKAGE, todayStart + TimeUnit.HOURS.toMillis(10) + TimeUnit.MINUTES.toMillis(15), todayStart + TimeUnit.HOURS.toMillis(10) + TimeUnit.MINUTES.toMillis(51)),
        AppUsageInterval(TEST_INSTAGRAM_PACKAGE, todayStart + TimeUnit.HOURS.toMillis(14) + TimeUnit.MINUTES.toMillis(20), todayStart + TimeUnit.HOURS.toMillis(15) + TimeUnit.MINUTES.toMillis(0)),
        AppUsageInterval(TEST_FACEBOOK_PACKAGE, todayStart + TimeUnit.HOURS.toMillis(18) + TimeUnit.MINUTES.toMillis(10), todayStart + TimeUnit.HOURS.toMillis(18) + TimeUnit.MINUTES.toMillis(28)),
        AppUsageInterval(TEST_INSTAGRAM_PACKAGE, todayStart + TimeUnit.HOURS.toMillis(21) + TimeUnit.MINUTES.toMillis(5), todayStart + TimeUnit.HOURS.toMillis(21) + TimeUnit.MINUTES.toMillis(46))
    )
    return SystemUsageSnapshot(
        last7Days = scrollLessDaily.totalUsageByPackage(),
        last7DaysDaily = scrollLessDaily,
        beforeInstallUsage = beforeInstallDaily.totalUsageByPackage(),
        beforeInstallDailyUsage = beforeInstallDaily,
        today = todayUsage,
        todayIntervals = demoIntervals,
        appInstallEpochDay = installDay
    )
}

private fun buildTestBreakHistory(): Map<Long, DailyBreakStats> {
    val today = LocalDate.now().toEpochDay()
    return mapOf(
        today - 6L to DailyBreakStats(pauseCount = 1, allowedAppCount = 0),
        today - 5L to DailyBreakStats(pauseCount = 2, allowedAppCount = 1),
        today - 4L to DailyBreakStats(pauseCount = 1, allowedAppCount = 0),
        today - 3L to DailyBreakStats(pauseCount = 3, allowedAppCount = 1),
        today - 2L to DailyBreakStats(pauseCount = 1, allowedAppCount = 0),
        today - 1L to DailyBreakStats(pauseCount = 2, allowedAppCount = 1)
    )
}

private fun testMinutes(epochDay: Long, weekday: Long, weekend: Long): Long {
    val isWeekend = LocalDate.ofEpochDay(epochDay).dayOfWeek.value >= 6
    val minutes = if (isWeekend) weekend else weekday
    return TimeUnit.MINUTES.toMillis(minutes)
}

private fun Long.shortDayLabel(): String {
    return when (LocalDate.ofEpochDay(this).dayOfWeek.value) {
        1 -> "Пн"
        2 -> "Вт"
        3 -> "Ср"
        4 -> "Чт"
        5 -> "Пт"
        6 -> "Сб"
        else -> "Вс"
    }
}

private fun Map<String, Long>.maxMergedWith(other: Map<String, Long>): Map<String, Long> {
    if (isEmpty()) return other
    if (other.isEmpty()) return this
    return (keys + other.keys).associateWith { key ->
        maxOf(this[key] ?: 0L, other[key] ?: 0L)
    }.filterValues { it > 0L }
}

private fun Map<String, Long>.withFallback(fallback: Map<String, Long>): Map<String, Long> {
    if (isEmpty()) return fallback
    if (fallback.isEmpty()) return this
    return (keys + fallback.keys).associateWith { key ->
        val storedValue = this[key] ?: 0L
        if (storedValue > 0L) storedValue else fallback[key] ?: 0L
    }.filterValues { it > 0L }
}

private fun Map<Long, Map<String, Long>>.withDailyFallback(
    fallback: Map<Long, Map<String, Long>>
): Map<Long, Map<String, Long>> {
    if (isEmpty()) return fallback
    if (fallback.isEmpty()) return this
    return (keys + fallback.keys).associateWith { day ->
        (this[day].orEmpty()).withFallback(fallback[day].orEmpty())
    }.filterValues { it.isNotEmpty() }
}

private fun BlackWhiteSettings.pauseRemainingLabel(nowMillis: Long): String {
    return pausedUntilMillis.remainingLabel(nowMillis)
}

private fun Long.remainingLabel(nowMillis: Long, maxRemainingMillis: Long? = null): String {
    val remainingMillis = (this - nowMillis).coerceAtLeast(0L)
    val cappedRemainingMillis = maxRemainingMillis?.let { remainingMillis.coerceAtMost(it) } ?: remainingMillis
    val remainingSeconds = (cappedRemainingMillis + 999L) / 1_000L
    val minutes = remainingSeconds / 60L
    val seconds = remainingSeconds % 60L
    return "${minutes}:${seconds.toString().padStart(2, '0')}"
}

private fun Long.formatDuration(): String {
    val totalMinutes = (this / 60_000L).coerceAtLeast(0L)
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
        hours > 0L && minutes > 0L -> "${hours}ч ${minutes}м"
        hours > 0L -> "${hours}ч"
        else -> "${minutes}м"
    }
}

private fun Double.formatAverageCount(): String {
    val tenths = (this.coerceAtLeast(0.0) * 10.0 + 0.5).toInt()
    val whole = tenths / 10
    val fraction = tenths % 10
    return if (fraction == 0) whole.toString() else "$whole,$fraction"
}

private fun Map<Long, DailyBreakStats>.hasCompletedBreakDay(): Boolean {
    val today = LocalDate.now().toEpochDay()
    return keys.any { it < today }
}

private fun Long.toDisplayedMinuteMillis(): Long {
    return (this / 60_000L).coerceAtLeast(0L) * 60_000L
}

private fun averageUsageOnMeasuredDays(
    selectedPackages: Set<String>,
    dailyUsage: Map<Long, Map<String, Long>>,
    totalUsage: Map<String, Long>
): Long {
    if (selectedPackages.isEmpty()) return 0L
    val dailyTotals = dailyUsage.values.map { dayUsage ->
        selectedPackages.sumOf { dayUsage[it] ?: 0L }
    }
    val measuredDays = dailyTotals.filter { it > 0L }
    if (measuredDays.isNotEmpty()) {
        return measuredDays.sum() / measuredDays.size
    }
    return selectedPackages.sumOf { totalUsage[it] ?: 0L } / BASELINE_LOOKBACK_DAYS
}

private fun averageUsageOnDays(
    selectedPackages: Set<String>,
    dailyUsage: Map<Long, Map<String, Long>>,
    totalUsage: Map<String, Long>,
    days: List<Long>
): Long {
    if (selectedPackages.isEmpty()) return 0L
    if (days.isEmpty()) {
        return averageUsageOnMeasuredDays(selectedPackages, dailyUsage, totalUsage)
    }
    return days.sumOf { day ->
        selectedPackages.sumOf { packageName -> dailyUsage[day]?.get(packageName) ?: 0L }
    } / days.size
}

private fun measuredUsageEpochDays(
    selectedPackages: Set<String>,
    dailyUsage: Map<Long, Map<String, Long>>
): List<Long> {
    if (selectedPackages.isEmpty()) return emptyList()
    return dailyUsage
        .filterValues { dayUsage -> selectedPackages.sumOf { dayUsage[it] ?: 0L } > 0L }
        .keys
        .sorted()
}

private fun measuredUsageDays(
    selectedPackages: Set<String>,
    dailyUsage: Map<Long, Map<String, Long>>
): Int {
    return measuredUsageEpochDays(selectedPackages, dailyUsage).size
}

private fun bestBaselineDailyUsage(
    selectedPackages: Set<String>,
    storedDailyUsage: Map<Long, Map<String, Long>>,
    liveDailyUsage: Map<Long, Map<String, Long>>
): Map<Long, Map<String, Long>> {
    if (storedDailyUsage.isEmpty()) return liveDailyUsage
    if (liveDailyUsage.isEmpty()) return storedDailyUsage
    val liveMeasuredDays = measuredUsageDays(selectedPackages, liveDailyUsage)
    val storedMeasuredDays = measuredUsageDays(selectedPackages, storedDailyUsage)
    return if (liveMeasuredDays > storedMeasuredDays) liveDailyUsage else storedDailyUsage
}

private fun buildCompletedProgressDays(
    selectedPackages: Set<String>,
    baselineDailyUsage: Map<Long, Map<String, Long>>,
    dailyUsage: Map<Long, Map<String, Long>>,
    appInstallEpochDay: Long
): List<UsageBar> {
    if (selectedPackages.isEmpty()) return emptyList()
    val todayEpochDay = LocalDate.now().toEpochDay()
    val firstScrollLessDay = (appInstallEpochDay + 1L).coerceAtMost(todayEpochDay)
    val firstChartDay = maxOf(firstScrollLessDay, todayEpochDay - 6L)
    return (firstChartDay until todayEpochDay).map { day ->
        val duration = selectedPackages.sumOf { dailyUsage[day]?.get(it) ?: 0L }
        UsageBar(
            label = day.shortDayLabel(),
            duration = duration,
            baselineDuration = baselineForWeekday(
                selectedPackages = selectedPackages,
                baselineDailyUsage = baselineDailyUsage,
                targetEpochDay = day
            )
        )
    }
}

private fun baselineForWeekday(
    selectedPackages: Set<String>,
    baselineDailyUsage: Map<Long, Map<String, Long>>,
    targetEpochDay: Long
): Long {
    val targetDayOfWeek = LocalDate.ofEpochDay(targetEpochDay).dayOfWeek
    val matchingDays = baselineDailyUsage
        .filterKeys { LocalDate.ofEpochDay(it).dayOfWeek == targetDayOfWeek }
        .values
        .map { dayUsage -> selectedPackages.sumOf { dayUsage[it] ?: 0L } }
        .filter { it > 0L }
    return if (matchingDays.isNotEmpty()) matchingDays.sum() / matchingDays.size else 0L
}

private fun averageScrollLessUsage(
    selectedPackages: Set<String>,
    dailyUsage: Map<Long, Map<String, Long>>,
    appInstallEpochDay: Long
): Long {
    if (selectedPackages.isEmpty()) return 0L
    val todayEpochDay = LocalDate.now().toEpochDay()
    val firstScrollLessDay = (appInstallEpochDay + 1L).coerceAtMost(todayEpochDay)
    val firstChartDay = maxOf(firstScrollLessDay, todayEpochDay - 6L)
    if (firstChartDay >= todayEpochDay) return 0L
    val dailyTotals = (firstChartDay until todayEpochDay).map { day ->
        selectedPackages.sumOf { dailyUsage[day]?.get(it) ?: 0L }
    }
    return dailyTotals.sum() / dailyTotals.size
}

private fun QuickFilterStyle.overlayColor(): Color {
    return when (this) {
        QuickFilterStyle.Light -> Color(166, 166, 166, 220)
        QuickFilterStyle.Dark -> Color(24, 24, 24, 205)
    }
}
