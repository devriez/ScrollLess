package com.devriez.blackwhite.ui.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.devriez.blackwhite.domain.BlackWhiteSettings
import com.devriez.blackwhite.util.CompletedUsage
import com.devriez.blackwhite.util.averageUsageOnDays
import com.devriez.blackwhite.util.formatDuration

@Composable
fun ProgressTable(
    settings: BlackWhiteSettings,
    appLabels: Map<String, String>,
    baselineUsage: Map<String, Long>,
    baselineDailyUsage: Map<Long, Map<String, Long>>,
    baselineMeasuredDays: List<Long>,
    completed: CompletedUsage
) {
    if (settings.selectedPackages.isEmpty()) return
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Приложение",
                    modifier = Modifier.weight(1.25f),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF666666)
                )
                Text(
                    "До ScrollLess",
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.End,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF666666)
                )
                Text(
                    "Со ScrollLess",
                    modifier = Modifier.weight(1f),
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
                    val afterDuration = completed.average(packageName)
                    ProgressTableRow(
                        appName = appLabels[packageName] ?: packageName,
                        before = beforeDuration.formatDuration(),
                        after = if (completed.days == 0) "—" else afterDuration.formatDuration()
                    )
                }
            if (completed.days == 0) {
                Text(
                    "Собираем данные.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF666666)
                )
            }
        }
    }
}

@Composable
fun ProgressTableRow(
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
            ProgressTableValue(before, Modifier.weight(1f), Color(0xFF666666))
            ProgressTableValue(after, Modifier.weight(1f), Color(0xFF3A6652))
        }
    }
}

@Composable
fun ProgressTableValue(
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
fun CandidateRow(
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
