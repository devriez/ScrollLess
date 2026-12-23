package com.devriez.blackwhite.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val typography = Typography().run {
    copy(
        titleLarge = titleLarge.copy(fontFamily = FontFamily.Serif),
        headlineSmall = headlineSmall.copy(fontFamily = FontFamily.Serif),
        headlineMedium = headlineMedium.copy(fontFamily = FontFamily.Serif)
    )
}

@Composable
fun BlackWhiteTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        typography = typography,
        shapes = Shapes(medium = RoundedCornerShape(18.dp)),
        colorScheme = lightColorScheme(
            primary = Color(0xFF222222),
            onPrimary = Color.White,
            secondary = Color(0xFF3A6652),
            background = Color(0xFFFCF8F3),
            surfaceVariant = Color(0xFFE6EBDD),
            onSurfaceVariant = Color(0xFF222222),
            surface = Color.White
        ),
        content = {
            Surface(color = MaterialTheme.colorScheme.background) {
                content()
            }
        }
    )
}
