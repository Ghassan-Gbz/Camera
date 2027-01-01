package com.gbz.spycamera.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val ObsidianBg = Color(0xFF09090D)
val CharcoalSurface = Color(0xFF12131A)
val ElevatedSurface = Color(0xFF191B26)
val ElectricBlue = Color(0xFF3B82F6)
val MutedViolet = Color(0xFF8B5CF6)
val CrispText = Color(0xFFEEF1F7)
val MutedText = Color(0xFF94A3B8)

private val GbzDarkColors = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = Color.White,
    secondary = MutedViolet,
    onSecondary = Color.White,
    background = ObsidianBg,
    onBackground = CrispText,
    surface = CharcoalSurface,
    onSurface = CrispText,
    surfaceVariant = ElevatedSurface,
    onSurfaceVariant = MutedText,
    outline = Color(0xFF282C3A),
    error = Color(0xFFEF4444)
)

private val GbzLightColors = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color.White,
    secondary = Color(0xFF7C3AED),
    onSecondary = Color.White,
    background = Color(0xFFF4F5F8),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE8ECF4),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFD0D7E3),
    error = Color(0xFFDC2626)
)

private val GbzTypography = Typography(
    headlineMedium = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun GbzSpyCameraTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) GbzDarkColors else GbzLightColors,
        typography = GbzTypography,
        content = content
    )
}
