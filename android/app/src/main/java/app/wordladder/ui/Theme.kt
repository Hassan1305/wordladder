package app.wordladder.ui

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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * "Ink on paper": near-white paper, near-black ink, and one warm accent (terracotta)
 * kept for hearts and wins. The colour comes from the hand-drawn pictures, not the UI.
 * Fixed on purpose: wallpaper colours would fight the drawings.
 */
private val Light = lightColorScheme(
    primary = Color(0xFF1E1E1C), onPrimary = Color(0xFFFAF8F4),
    primaryContainer = Color(0xFFEFEBE4), onPrimaryContainer = Color(0xFF1E1E1C),
    secondary = Color(0xFF5E5A53), onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEFEBE4), onSecondaryContainer = Color(0xFF1E1E1C),
    tertiary = Color(0xFFB4532F), onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF7E0D5), onTertiaryContainer = Color(0xFF5A1D08),
    error = Color(0xFFB3261E), onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC), onErrorContainer = Color(0xFF8C1D18),
    background = Color(0xFFFAF8F4), onBackground = Color(0xFF1E1E1C),
    surface = Color(0xFFFAF8F4), onSurface = Color(0xFF1E1E1C),
    surfaceVariant = Color(0xFFEFEBE4), onSurfaceVariant = Color(0xFF6B665E),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF3F0EA), surfaceContainerHigh = Color(0xFFECE8E1),
    surfaceContainerHighest = Color(0xFFE5E0D8),
    outline = Color(0xFF8C867D), outlineVariant = Color(0xFFE8E3DB),
)
private val Dark = darkColorScheme(
    primary = Color(0xFFF2EFEA), onPrimary = Color(0xFF1E1E1C),
    primaryContainer = Color(0xFF2C2B28), onPrimaryContainer = Color(0xFFF2EFEA),
    secondary = Color(0xFFC9C4BB), onSecondary = Color(0xFF1E1E1C),
    secondaryContainer = Color(0xFF2C2B28), onSecondaryContainer = Color(0xFFF2EFEA),
    tertiary = Color(0xFFF0A487), onTertiary = Color(0xFF4A1A08),
    tertiaryContainer = Color(0xFF6E2E16), onTertiaryContainer = Color(0xFFFFDBCE),
    error = Color(0xFFF2B8B5), onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18), onErrorContainer = Color(0xFFF9DEDC),
    background = Color(0xFF141413), onBackground = Color(0xFFEDEAE4),
    surface = Color(0xFF141413), onSurface = Color(0xFFEDEAE4),
    surfaceVariant = Color(0xFF2C2B28), onSurfaceVariant = Color(0xFFB3AEA5),
    surfaceContainerLowest = Color(0xFF0F0F0E), surfaceContainerLow = Color(0xFF1C1C1A),
    surfaceContainer = Color(0xFF222220), surfaceContainerHigh = Color(0xFF2A2927),
    surfaceContainerHighest = Color(0xFF33322F),
    outline = Color(0xFF8C867D), outlineVariant = Color(0xFF2F2E2B),
)

// Large, plain type: people with aphasia often also read more slowly. Sizes stay big;
// weights stay moderate, so emphasis still means something.
// Headings are set in a book serif (Noto Serif on Android), the rest in the plain
// system sans. The serif gives the "printed card" feel; body text stays sans for speed.
private val Serif = FontFamily.Serif
private val Type = Typography(
    displayLarge = TextStyle(fontFamily = Serif, fontSize = 56.sp, lineHeight = 64.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.5).sp),
    displayMedium = TextStyle(fontFamily = Serif, fontSize = 44.sp, lineHeight = 52.sp, fontWeight = FontWeight.Medium),
    headlineLarge = TextStyle(fontFamily = Serif, fontSize = 34.sp, lineHeight = 42.sp, fontWeight = FontWeight.Medium),
    headlineMedium = TextStyle(fontFamily = Serif, fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Medium),
    titleLarge = TextStyle(fontFamily = Serif, fontSize = 23.sp, lineHeight = 30.sp, fontWeight = FontWeight.Medium),
    titleMedium = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Medium),
    titleSmall = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 20.sp, lineHeight = 29.sp),
    bodyMedium = TextStyle(fontSize = 17.sp, lineHeight = 25.sp),
    bodySmall = TextStyle(fontSize = 15.sp, lineHeight = 21.sp),
    labelLarge = TextStyle(fontSize = 19.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
)

// Material 3 Expressive corner scale.
private val Shape = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun WordLadderTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, typography = Type, shapes = Shape, content = content)
}
