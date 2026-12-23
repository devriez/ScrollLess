package com.devriez.blackwhite.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.devriez.blackwhite.domain.BlackWhiteSettings

@Composable
fun ProUpgradeCard(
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
fun ProBenefitRow(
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
