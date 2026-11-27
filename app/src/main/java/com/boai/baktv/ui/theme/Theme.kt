package com.boai.baktv.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Typography
import androidx.tv.material3.darkColorScheme
import androidx.compose.runtime.Composable

/** 深色影院风配色：近黑蓝背景 + 品红/青色霓虹 + 金色点缀。 */
val BaktvBackground = Color(0xFF0B0D14)
val BaktvSurface = Color(0xFF161925)
val BaktvSurfaceVariant = Color(0xFF232838)
val NeonMagenta = Color(0xFFFF3D81)
val NeonCyan = Color(0xFF22D3EE)
val BaktvGold = Color(0xFFFFD166)
val BaktvTextPrimary = Color(0xFFF5F5FA)
val BaktvTextSecondary = Color(0xFFB8BED0)

private val BaktvColorScheme = darkColorScheme(
    primary = NeonMagenta,
    onPrimary = Color.White,
    secondary = NeonCyan,
    onSecondary = Color(0xFF001318),
    tertiary = BaktvGold,
    onTertiary = Color(0xFF1A1400),
    background = BaktvBackground,
    onBackground = BaktvTextPrimary,
    surface = BaktvSurface,
    onSurface = BaktvTextPrimary,
    surfaceVariant = BaktvSurfaceVariant,
    onSurfaceVariant = BaktvTextSecondary,
    error = Color(0xFFFF6B6B),
    onError = Color.White,
)

/** 电视端字号整体放大：正文不小于 18sp。 */
private val BaktvTypography = Typography(
    displayLarge = Typography().displayLarge.copy(fontSize = 64.sp),
    displayMedium = Typography().displayMedium.copy(fontSize = 48.sp),
    headlineLarge = Typography().headlineLarge.copy(fontSize = 36.sp),
    headlineMedium = Typography().headlineMedium.copy(fontSize = 30.sp),
    titleLarge = Typography().titleLarge.copy(fontSize = 26.sp),
    titleMedium = Typography().titleMedium.copy(fontSize = 22.sp),
    bodyLarge = Typography().bodyLarge.copy(fontSize = 20.sp),
    bodyMedium = Typography().bodyMedium.copy(fontSize = 18.sp),
    labelLarge = Typography().labelLarge.copy(fontSize = 18.sp),
)

@Composable
fun BaktvTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BaktvColorScheme,
        typography = BaktvTypography,
        content = content,
    )
}
