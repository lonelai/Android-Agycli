package com.antigravity.client.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.antigravity.client.data.ThemeMode

private val LightColors = lightColorScheme(
    primary = Color(0xFF1A6DFF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE3EEFF),
    onPrimaryContainer = Color(0xFF0A2E73),
    secondary = Color(0xFF4C566A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8ECF4),
    onSecondaryContainer = Color(0xFF1F2633),
    background = Color(0xFFF3F5F9),
    onBackground = Color(0xFF10131A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF10131A),
    surfaceVariant = Color(0xFFE9EDF5),
    onSurfaceVariant = Color(0xFF555E70),
    outline = Color(0x2210131A),
    outlineVariant = Color(0x1410131A),
    error = Color(0xFFD93025),
    onError = Color.White
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF6BA5FF),
    onPrimary = Color(0xFF07214D),
    primaryContainer = Color(0xFF16315E),
    onPrimaryContainer = Color(0xFFD6E6FF),
    secondary = Color(0xFF9AA5BA),
    onSecondary = Color(0xFF181E29),
    secondaryContainer = Color(0xFF232938),
    onSecondaryContainer = Color(0xFFE2E7F2),
    background = Color(0xFF0C0E14),
    onBackground = Color(0xFFF1F4FA),
    surface = Color(0xFF151923),
    onSurface = Color(0xFFF1F4FA),
    surfaceVariant = Color(0xFF1E2433),
    onSurfaceVariant = Color(0xFF9AA3B5),
    outline = Color(0x2AFFFFFF),
    outlineVariant = Color(0x16FFFFFF),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF3F0A0A)
)

/**
 * 标准圆弧非连续曲率圆角矩形（G1 切线连续，直线与圆弧交界处曲率由 0 阶跃至 1/R）。
 */
val DiscontinuousCurvatureShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun AntigravityTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        shapes = DiscontinuousCurvatureShapes,
        content = content
    )
}
