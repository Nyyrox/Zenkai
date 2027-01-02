package com.zenkai.v2.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkai.v2.data.ThemeMode

private val DarkMonoColors = darkColorScheme(
    surfaceContainerLowest = Color(0xFF101012),
    surfaceContainerLow = Color(0xFF101012),
    surfaceContainer = Color(0xFF101012),
    surfaceContainerHigh = Color(0xFF1C1C20),
    surfaceContainerHighest = Color(0xFF1C1C20),
    secondaryContainer = Color(0xFF2E2E33),
    onSecondaryContainer = Color(0xFFFFFFFF),
    surfaceTint = Color.Transparent,
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF0A0A0C),
    secondary = Color(0xFFD4D4D8),
    onSecondary = Color(0xFF111114),
    tertiary = Color(0xFFA1A1AA),
    background = Color(0xFF09090B),
    onBackground = Color(0xFFFAFAFA),
    surface = Color(0xFF111114),
    onSurface = Color(0xFFFAFAFA),
    surfaceVariant = Color(0xFF1A1A1F),
    onSurfaceVariant = Color(0xFFA1A1AA),
    outline = Color(0xFF27272D)
)

private val LightMonoColors = lightColorScheme(
    surfaceContainerLowest = Color(0xFFF4F4F5),
    surfaceContainerLow = Color(0xFFF4F4F5),
    surfaceContainer = Color(0xFFF4F4F5),
    surfaceContainerHigh = Color(0xFFE9E9EC),
    surfaceContainerHighest = Color(0xFFE9E9EC),
    secondaryContainer = Color(0xFFDCDCE0),
    onSecondaryContainer = Color(0xFF09090B),
    surfaceTint = Color.Transparent,
    primary = Color(0xFF111114),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF3F3F46),
    onSecondary = Color(0xFFFFFFFF),
    tertiary = Color(0xFF71717A),
    background = Color(0xFFFAFAFA),
    onBackground = Color(0xFF09090B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF09090B),
    surfaceVariant = Color(0xFFF1F1F4),
    onSurfaceVariant = Color(0xFF52525B),
    outline = Color(0xFFE4E4E7)
)

object ZenkaiSpacing {
    val xs = 6.dp
    val sm = 12.dp
    val md = 18.dp
    val lg = 24.dp
    val xl = 32.dp
}

private val ZenkaiShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp)
)

private val ZenkaiTypography = Typography(
    headlineMedium = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, lineHeight = 32.sp),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 26.sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, lineHeight = 20.sp),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, lineHeight = 16.sp)
)

@Composable
fun ZenkaiTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (dark) DarkMonoColors else LightMonoColors,
        shapes = ZenkaiShapes,
        typography = ZenkaiTypography,
        content = content
    )
}
