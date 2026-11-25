package app.wordladder.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Calm and warm: soft paper background, white cards, deep teal for "go", warm yellow for joy.
private val Light = lightColorScheme(
    primary = Color(0xFF1C6B58), onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEFE8), onPrimaryContainer = Color(0xFF0B2E25),
    secondary = Color(0xFFF2B53A), onSecondary = Color(0xFF2B2006),
    secondaryContainer = Color(0xFFFFF1CC), onSecondaryContainer = Color(0xFF3A2C05),
    tertiary = Color(0xFFE0685A), tertiaryContainer = Color(0xFFFDE3DF), onTertiaryContainer = Color(0xFF5A1A12),
    background = Color(0xFFF6F2EC), onBackground = Color(0xFF1B2230),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF1B2230),
    surfaceVariant = Color(0xFFEFEAE2), onSurfaceVariant = Color(0xFF5E6676),
    surfaceContainer = Color(0xFFF1ECE4), surfaceContainerHigh = Color(0xFFE9E3D9),
    outline = Color(0xFFE2DBCF), outlineVariant = Color(0xFFECE6DC),
    error = Color(0xFFB3261E),
)
private val Dark = darkColorScheme(
    primary = Color(0xFF5CC6A7), onPrimary = Color(0xFF06201A),
    primaryContainer = Color(0xFF1B4A3E), onPrimaryContainer = Color(0xFFD6EDE5),
    secondary = Color(0xFFF2C14E), onSecondary = Color(0xFF2B2006),
    secondaryContainer = Color(0xFF4A3B12), onSecondaryContainer = Color(0xFFFCEFC9),
    tertiary = Color(0xFFF08C7F), tertiaryContainer = Color(0xFF5A2620), onTertiaryContainer = Color(0xFFFDE3DF),
    background = Color(0xFF12161E), onBackground = Color(0xFFF1F3F7),
    surface = Color(0xFF1C222D), onSurface = Color(0xFFF1F3F7),
    surfaceVariant = Color(0xFF262D3A), onSurfaceVariant = Color(0xFFA9B2C2),
    surfaceContainer = Color(0xFF181D27), surfaceContainerHigh = Color(0xFF242B38),
    outline = Color(0xFF323B4C), outlineVariant = Color(0xFF2A3241),
)

// Large, plain type: people with aphasia often also read more slowly.
private val Type = Typography(
    displayLarge = TextStyle(fontSize = 56.sp, lineHeight = 62.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp),
    displayMedium = TextStyle(fontSize = 44.sp, lineHeight = 52.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp),
    headlineLarge = TextStyle(fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp),
    titleLarge = TextStyle(fontSize = 23.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 20.sp, lineHeight = 29.sp),
    bodyMedium = TextStyle(fontSize = 17.sp, lineHeight = 25.sp),
    bodySmall = TextStyle(fontSize = 15.sp, lineHeight = 21.sp),
    labelLarge = TextStyle(fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold),
    labelMedium = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
)

/** Darker shade under chunky buttons, so they look pressable. */
object Shade {
    val primary @Composable @ReadOnlyComposable get() =
        if (isSystemInDarkTheme()) Color(0xFF2E8A70) else Color(0xFF124A3D)
    val outline @Composable @ReadOnlyComposable get() =
        if (isSystemInDarkTheme()) Color(0xFF0B0E14) else Color(0xFFD6CEC0)
}

@Composable
fun WordLadderTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, typography = Type, content = content)
}
