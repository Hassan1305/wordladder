package app.wordladder.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Same palette as the web app: calm cream, deep teal, warm yellow accent.
private val Light = lightColorScheme(
    primary = Color(0xFF1F6F5C), onPrimary = Color.White,
    primaryContainer = Color(0xFFD6EDE5), onPrimaryContainer = Color(0xFF0B2E25),
    secondary = Color(0xFFF2C14E), onSecondary = Color(0xFF2B2006),
    secondaryContainer = Color(0xFFFCEFC9), onSecondaryContainer = Color(0xFF3A2C05),
    background = Color(0xFFFBF8F3), onBackground = Color(0xFF1D2433),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF1D2433),
    surfaceVariant = Color(0xFFF3EEE5), onSurfaceVariant = Color(0xFF5B6475),
    surfaceContainer = Color(0xFFF6F1E9), surfaceContainerHigh = Color(0xFFF0EADF),
    outline = Color(0xFFE3DDD2), outlineVariant = Color(0xFFEDE7DC),
)
private val Dark = darkColorScheme(
    primary = Color(0xFF59C3A4), onPrimary = Color(0xFF0B1A15),
    primaryContainer = Color(0xFF1C4A3E), onPrimaryContainer = Color(0xFFD6EDE5),
    secondary = Color(0xFFF2C14E), onSecondary = Color(0xFF2B2006),
    secondaryContainer = Color(0xFF4A3B12), onSecondaryContainer = Color(0xFFFCEFC9),
    background = Color(0xFF141821), onBackground = Color(0xFFF1F3F7),
    surface = Color(0xFF1D2330), onSurface = Color(0xFFF1F3F7),
    surfaceVariant = Color(0xFF242B3A), onSurfaceVariant = Color(0xFFA7B0C0),
    surfaceContainer = Color(0xFF1A202C), surfaceContainerHigh = Color(0xFF232A38),
    outline = Color(0xFF2E3646), outlineVariant = Color(0xFF283040),
)

// Large, plain type: people with aphasia often also read more slowly.
private val Type = Typography(
    displayMedium = TextStyle(fontSize = 44.sp, lineHeight = 52.sp, fontWeight = FontWeight.Bold),
    headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 20.sp, lineHeight = 30.sp),
    bodyMedium = TextStyle(fontSize = 17.sp, lineHeight = 25.sp),
    bodySmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontSize = 19.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
)

@Composable
fun WordLadderTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, typography = Type, content = content)
}
