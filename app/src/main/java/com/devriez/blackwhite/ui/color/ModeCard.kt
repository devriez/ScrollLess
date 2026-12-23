package com.devriez.blackwhite.ui.color

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.devriez.blackwhite.domain.BlackWhiteSettings
import com.devriez.blackwhite.domain.MAX_FADE_SECONDS
import com.devriez.blackwhite.domain.QuickFilterStyle
import com.devriez.blackwhite.domain.fadeLabel
import com.devriez.blackwhite.domain.filterAlpha
import com.devriez.blackwhite.ui.components.SectionCard
import com.devriez.blackwhite.util.overlayColor
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ModeCard(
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
                val alpha = filterAlpha(elapsed, totalDemoTimeMs, settings.quickFilterStyle == QuickFilterStyle.Light)
                demoAlphaProgress = alpha / 255f
                demoPercent = ((alpha / 255f) * 100f).toInt().coerceIn(0, 100)
                delay(30L)
            }
            isDemonstrating = false
        }
    }

    SectionCard {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = settings.quickFilterStyle == QuickFilterStyle.Light,
                onClick = { onQuickFilterStyleChange(QuickFilterStyle.Light) },
                label = { Text("Светлый") }
            )
            FilterChip(
                selected = settings.quickFilterStyle == QuickFilterStyle.Dark,
                onClick = { onQuickFilterStyleChange(QuickFilterStyle.Dark) },
                label = { Text("Тёмный") }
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
            Text(if (isDemonstrating) "Идет демо на экране ($demoPercent%)" else "Демо на весь экран · 5 с")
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
internal fun FadeDurationCard(fadeSeconds: Int, onFadeChange: (Int) -> Unit) {
    SectionCard {
        var seconds by remember(fadeSeconds) { mutableIntStateOf(fadeSeconds) }
        fun adjust(delta: Int) {
            seconds = (seconds + delta).coerceIn(1, MAX_FADE_SECONDS)
            onFadeChange(seconds)
        }
        Text(
            "За это время фильтр плавно усиливается, пока полностью не скроет содержимое приложения.",
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(20.dp))
        Text(
            fadeLabel(seconds),
            modifier = Modifier.align(Alignment.CenterHorizontally),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = { adjust(-1) },
                enabled = seconds > 1,
                modifier = Modifier.semantics { contentDescription = "Уменьшить на секунду" }
            ) { Text("−") }
            Slider(
                value = seconds.toFloat(),
                onValueChange = { seconds = it.roundToInt() },
                onValueChangeFinished = { onFadeChange(seconds) },
                valueRange = 1f..MAX_FADE_SECONDS.toFloat(),
                modifier = Modifier.weight(1f).semantics {
                    contentDescription = "Время усиления фильтра"
                    stateDescription = fadeLabel(seconds)
                }
            )
            IconButton(
                onClick = { adjust(1) },
                enabled = seconds < MAX_FADE_SECONDS,
                modifier = Modifier.semantics { contentDescription = "Увеличить на секунду" }
            ) { Text("+") }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 44.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("1 с", style = MaterialTheme.typography.bodySmall)
            Text(fadeLabel(MAX_FADE_SECONDS), style = MaterialTheme.typography.bodySmall)
        }
    }
}
