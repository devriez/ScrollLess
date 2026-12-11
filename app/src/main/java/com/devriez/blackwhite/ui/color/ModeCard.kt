package com.devriez.blackwhite.ui.color

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.devriez.blackwhite.BlackWhiteSettings
import com.devriez.blackwhite.QuickFilterStyle
import com.devriez.blackwhite.ui.components.SectionCard
import com.devriez.blackwhite.util.overlayColor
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
