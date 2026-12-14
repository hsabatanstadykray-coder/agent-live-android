package app.agentlive.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import app.agentlive.data.ThemeMode

val AgentViolet = Color(0xFF7C9CFF)
val AgentMint = Color(0xFF22D3A6)
val AgentAmber = Color(0xFFFFB454)
val AgentCoral = Color(0xFFFF7089)
val AgentBlue = Color(0xFF4EA7FF)
val AgentBg = Color(0xFF070A12)
val AgentSurface = Color(0xFF0F1420)
val AgentSurfaceVariant = Color(0xFF171E2D)
val AgentText = Color(0xFFF5F7FC)
val AgentMuted = Color(0xFF8F98AC)
val AgentLine = Color(0x1FFFFFFF)

private val DarkColors = darkColorScheme(
    primary = AgentViolet,
    onPrimary = Color(0xFF071127),
    primaryContainer = Color(0xFF1E2D57),
    onPrimaryContainer = Color(0xFFE5ECFF),
    secondary = AgentMint,
    onSecondary = Color(0xFF002118),
    secondaryContainer = Color(0xFF06382F),
    onSecondaryContainer = Color(0xFFB9FFE9),
    tertiary = AgentAmber,
    onTertiary = Color(0xFF2B1A00),
    background = AgentBg,
    onBackground = AgentText,
    surface = AgentSurface,
    onSurface = AgentText,
    surfaceVariant = AgentSurfaceVariant,
    onSurfaceVariant = Color(0xFFC5CCDC),
    outline = Color(0xFF343C51),
    outlineVariant = AgentLine,
    error = AgentCoral,
    onError = Color(0xFF2B0710),
    errorContainer = Color(0xFF4B1726),
    onErrorContainer = Color(0xFFFFD9E0)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF4A63D8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE4E8FF),
    onPrimaryContainer = Color(0xFF101C4C),
    secondary = Color(0xFF087F68),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFC8F7EB),
    onSecondaryContainer = Color(0xFF00251D),
    tertiary = Color(0xFF8B5B00),
    onTertiary = Color.White,
    background = Color(0xFFF5F7FC),
    onBackground = Color(0xFF171A24),
    surface = Color.White,
    onSurface = Color(0xFF171A24),
    surfaceVariant = Color(0xFFECEFF7),
    onSurfaceVariant = Color(0xFF50586C),
    outline = Color(0xFFC1C7D6),
    outlineVariant = Color(0xFFE2E6F0),
    error = Color(0xFFB3263E),
    onError = Color.White,
    errorContainer = Color(0xFFFFD9E0),
    onErrorContainer = Color(0xFF41000E)
)

private val AgentTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 44.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 36.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 30.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 27.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 22.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 18.sp
    )
)

@Composable
fun AgentLiveTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val useDark = when (mode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = if (useDark) DarkColors else LightColors,
            typography = AgentTypography,
            content = content
        )
    }
}
