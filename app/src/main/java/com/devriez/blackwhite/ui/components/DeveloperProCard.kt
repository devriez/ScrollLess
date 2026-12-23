package com.devriez.blackwhite.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.devriez.blackwhite.domain.BlackWhiteSettings
import com.devriez.blackwhite.service.OverviewDiagnostics

@Composable
fun DeveloperProCard(
    settings: BlackWhiteSettings,
    onProChange: (Boolean) -> Unit,
    onTestStatsChange: (Boolean) -> Unit,
    onFirstLaunchPreviewChange: (Boolean) -> Unit,
    onResetPauses: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Spacer(Modifier.height(16.dp))
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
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

                Spacer(Modifier.height(12.dp))
                val logging by OverviewDiagnostics.enabled.collectAsState()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Диагностика экранов", Modifier.weight(1f), fontWeight = FontWeight.Medium)
                    Switch(checked = logging, onCheckedChange = OverviewDiagnostics::toggle)
                }
                if (logging) {
                    val entries by OverviewDiagnostics.entries.collectAsState()
                    Text(
                        "Последние 15 переходов. Журнал очищается при отключении.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    entries.forEach { entry ->
                        Spacer(Modifier.height(5.dp))
                        Text(entry, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
