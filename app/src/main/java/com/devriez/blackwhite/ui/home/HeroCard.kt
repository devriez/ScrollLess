package com.devriez.blackwhite.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.devriez.blackwhite.BlackWhiteSettings
import com.devriez.blackwhite.ui.components.HeroButtonContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import com.devriez.blackwhite.util.remainingLabel

@Composable
fun HeroCard(
    settings: BlackWhiteSettings,
    nowMillis: Long,
    accessibilityEnabled: Boolean,
    allowedAppLabel: String,
    notice: String,
    onResume: () -> Unit,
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

    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        val withinSchedule = settings.isWithinSchedule()
        val filterActive = hasSelectedApps && accessibilityEnabled &&
            settings.isAppEnabled && !isPaused && withinSchedule
        val status = when {
            !hasSelectedApps -> "Выберите приложения"
            !accessibilityEnabled -> "Фильтр не подключён"
            !settings.isAppEnabled -> "Выключено до завтра"
            isPaused -> "Пауза · ещё ${settings.pauseRemainingLabel(nowMillis)}"
            !withinSchedule -> "Вне расписания"
            else -> "Фильтр включён"
        }
        HorizonMark(filterActive, Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(16.dp))
        Text(
            status,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Serif
        )
        if (settings.isAppEnabled && (isPaused || allowedRemainingLabel.isNotBlank())) {
            TextButton(
                onClick = onResume,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text(if (isPaused) "Завершить паузу" else "Завершить доступ")
            }
        }
        Spacer(Modifier.height(16.dp))
        val isPause15Active = isPaused
        val isPause60Active = allowedRemainingLabel.isNotBlank() || (hasSelectedApps && !settings.isAppEnabled)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                modifier = Modifier.weight(1f).height(68.dp).semantics {
                    stateDescription = "Осталось: ${BlackWhiteSettings.DAILY_PAUSE_LIMIT - pauseCount}"
                },
                selected = isPause15Active,
                onClick = onPause15,
                shape = RoundedCornerShape(18.dp),
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = Color.White,
                    selectedContainerColor = Color(0xFFFFF0D3),
                    labelColor = Color(0xFF444444),
                    selectedLabelColor = Color(0xFF895A0D)
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isPause15Active,
                    borderColor = Color(0xFFCCCCCC),
                    selectedBorderColor = Color(0xFF895A0D)
                ),
                label = {
                    HeroButtonContent(
                        icon = Icons.Default.Pause,
                        label = "15 мин",
                        totalSegments = BlackWhiteSettings.DAILY_PAUSE_LIMIT,
                        availableSegments = (BlackWhiteSettings.DAILY_PAUSE_LIMIT - pauseCount).coerceAtLeast(0),
                        tint = if (isPause15Active) Color(0xFF895A0D) else Color(0xFF444444)
                    )
                }
            )
            FilterChip(
                modifier = Modifier.weight(1f).height(68.dp).semantics {
                    stateDescription = "Осталось: ${BlackWhiteSettings.DAILY_ALLOWED_APP_LIMIT - allowedCount}"
                },
                selected = isPause60Active,
                onClick = onPause60,
                shape = RoundedCornerShape(18.dp),
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = Color.White,
                    selectedContainerColor = Color(0xFFFFF0D3),
                    labelColor = Color(0xFF444444),
                    selectedLabelColor = Color(0xFF895A0D)
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isPause60Active,
                    borderColor = Color(0xFFCCCCCC),
                    selectedBorderColor = Color(0xFF895A0D)
                ),
                label = {
                    HeroButtonContent(
                        icon = Icons.Default.Stop,
                        label = "1 час",
                        totalSegments = BlackWhiteSettings.DAILY_ALLOWED_APP_LIMIT,
                        availableSegments = (BlackWhiteSettings.DAILY_ALLOWED_APP_LIMIT - allowedCount).coerceAtLeast(0),
                        iconSize = 22.dp,
                        tint = if (isPause60Active) Color(0xFF895A0D) else Color(0xFF444444)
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


@Composable
private fun HorizonMark(active: Boolean, modifier: Modifier = Modifier) {
    val landscape by animateColorAsState(
        if (active) Color(0xFFABACA9) else Color(0xFF98AB83),
        animationSpec = tween(750),
        label = "landscape"
    )
    val sun by animateColorAsState(
        if (active) Color(0xFFF3F0E7) else Color(0xFFF6CB7A),
        animationSpec = tween(750),
        label = "sun"
    )
    val transition = rememberInfiniteTransition(label = "horizon")
    val sunHeight by transition.animateFloat(
        initialValue = 0.39f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(8500), RepeatMode.Reverse),
        label = "sun height"
    )
    Canvas(modifier.size(168.dp)) {
        drawCircle(Color(0xFF373937))
        drawArc(landscape, -90f, 180f, useCenter = true)
        drawCircle(sun, size.width * 0.08f, Offset(size.width * 0.73f, size.height * sunHeight))
        val outline = Path().apply {
            addOval(androidx.compose.ui.geometry.Rect(Offset.Zero, size))
        }
        clipPath(outline) {
            val horizon = Path().apply {
                moveTo(0f, size.height * 0.62f)
                cubicTo(size.width * 0.30f, size.height * 0.43f,
                    size.width * 0.37f, size.height * 0.81f, size.width, size.height * 0.64f)
            }
            val ridge = Path().apply {
                moveTo(size.width * 0.46f, size.height * 0.63f)
                cubicTo(size.width * 0.72f, size.height * 0.47f,
                    size.width * 0.75f, size.height * 0.70f, size.width, size.height * 0.57f)
            }
            drawPath(ridge, Color(0xFFF7F7F2), style = Stroke(1.2.dp.toPx()))
            drawPath(horizon, Color(0xFFF7F7F2), style = Stroke(1.5.dp.toPx()))
        }
    }
}
