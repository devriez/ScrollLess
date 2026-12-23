package com.devriez.blackwhite.ui.home

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.devriez.blackwhite.domain.BlackWhiteSettings
import com.devriez.blackwhite.ui.components.HeroButtonContent
import com.devriez.blackwhite.util.remainingLabel

@Composable
fun HeroCard(
    settings: BlackWhiteSettings,
    nowMillis: Long,
    accessibilityEnabled: Boolean,
    filterActive: Boolean,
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
        val status = when {
            !hasSelectedApps -> "Выберите приложения"
            !accessibilityEnabled -> "Фильтр не подключён"
            !settings.isAppEnabled -> "Выключено до завтра"
            isPaused -> "Пауза ${settings.pauseRemainingLabel(nowMillis)}"
            !filterActive -> "Вне расписания"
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

private fun BlackWhiteSettings.pauseRemainingLabel(nowMillis: Long): String = pausedUntilMillis.remainingLabel(nowMillis)

@Composable
private fun HorizonMark(active: Boolean, modifier: Modifier = Modifier) {
    val night by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = tween(1500),
        label = "Day and night"
    )
    val transition = rememberInfiniteTransition(label = "Horizon")
    val height by transition.animateFloat(
        initialValue = 38f,
        targetValue = 35f,
        animationSpec = infiniteRepeatable(tween(8500), RepeatMode.Reverse),
        label = "Sun and moon height"
    )
    // The launcher shares these paths and colors in a 100-unit coordinate system.
    Canvas(modifier.size(204.dp)) {
        fun shade(day: Long, dark: Long) = lerp(Color(day), Color(dark), night)
        val factor = size.minDimension / 100f
        scale(factor, factor, Offset.Zero) {
            val outline = Path().apply {
                addOval(androidx.compose.ui.geometry.Rect(0f, 0f, 100f, 100f))
            }
            clipPath(outline) {
                val center = Offset(50f, 66f)
                drawCircle(
                    Brush.radialGradient(
                        listOf(
                            shade(0xFFC9C9C9, 0xFF646464),
                            shade(0xFF969696, 0xFF333333)
                        ),
                        center,
                        65f
                    ),
                    50f,
                    Offset(50f, 50f)
                )
                clipRect(50f, 0f, 100f, 100f) {
                    drawCircle(
                        Brush.radialGradient(
                            listOf(
                                shade(0xFFAADE82, 0xFF704074),
                                shade(0xFF459659, 0xFF371E45)
                            ),
                            center,
                            65f
                        ),
                        50f,
                        Offset(50f, 50f)
                    )
                    val orb = Offset(73f, height)
                    val glow = shade(0xFFFFDC45, 0xFFFF7338)
                    drawCircle(
                        Brush.radialGradient(
                            0.38f to glow.copy(alpha = 0.72f),
                            0.56f to glow.copy(alpha = 0.35f),
                            1f to glow.copy(alpha = 0f),
                            center = orb,
                            radius = 23f
                        ),
                        23f,
                        orb
                    )
                    drawCircle(
                        Brush.verticalGradient(
                            0f to shade(0xFFFFF3A3, 0xFF942F25),
                            0.6f to shade(0xFFFFD81A, 0xFFD4512A),
                            1f to shade(0xFFFFE941, 0xFFFFBC67),
                            startY = height - 10f,
                            endY = height + 10f
                        ),
                        10f,
                        orb
                    )
                }
                val horizon = Path().apply {
                    moveTo(0f, 72f)
                    cubicTo(36f, 53f, 54f, 89f, 100f, 79f)
                }
                val ridge = Path().apply {
                    moveTo(55f, 75.28f)
                    cubicTo(65f, 70f, 81f, 66f, 100f, 71f)
                }
                drawPath(horizon, Color.White, style = Stroke(0.8f))
                drawPath(ridge, Color.White, style = Stroke(0.7f))
            }
        }
    }
}
