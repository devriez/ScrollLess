package com.devriez.blackwhite.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.devriez.blackwhite.BlackWhiteSettings
import com.devriez.blackwhite.DaySchedule
import com.devriez.blackwhite.ui.components.HeroButtonContent
import com.devriez.blackwhite.ui.components.SectionCard
import com.devriez.blackwhite.util.remainingLabel
import com.devriez.blackwhite.util.shortRange

@Composable
fun HeroCard(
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
                modifier = Modifier.weight(1f).height(60.dp),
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
                modifier = Modifier.weight(1f).height(60.dp),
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
                modifier = Modifier.weight(1f).height(60.dp),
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
                        iconSize = 22.dp,
                        tint = if (isPause60Active) Color(0xFFB3261E) else Color(0xFF444444)
                    )
                }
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

private fun BlackWhiteSettings.pauseRemainingLabel(nowMillis: Long): String {
    return pausedUntilMillis.remainingLabel(nowMillis)
}
