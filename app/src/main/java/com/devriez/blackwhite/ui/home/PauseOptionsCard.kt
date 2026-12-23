package com.devriez.blackwhite.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerOff
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devriez.blackwhite.domain.BlackWhiteSettings
import com.devriez.blackwhite.util.remainingLabel
import kotlin.random.Random

@Composable
fun PauseOptionsCard(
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
            containerColor = if (active) Color(0xFFEAF4EE) else MaterialTheme.colorScheme.surfaceVariant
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
