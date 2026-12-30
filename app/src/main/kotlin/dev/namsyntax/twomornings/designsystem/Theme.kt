package dev.namsyntax.twomornings.designsystem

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
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.namsyntax.twomornings.R

private val Pine = Color(0xFF18483B)
private val Ink = Color(0xFF16392E)
private val Paper = Color(0xFFFBF8F0)
private val Night = Color(0xFF14251F)

private val Daylight = lightColorScheme(
    primary = Pine,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE6EEE2),
    onPrimaryContainer = Ink,
    secondary = Color(0xFFA44523),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0EDDC),
    onSecondaryContainer = Pine,
    surfaceContainerHigh = Color(0xFFF0EDE3),
    surfaceContainerHighest = Color(0xFFE9E7DD),
    surface = Paper,
    background = Paper,
    onBackground = Ink,
    onSurface = Ink,
    onSurfaceVariant = Color(0xFF50655B),
    surfaceContainerLow = Color(0xFFFFFEF9),
    surfaceContainer = Color(0xFFF2EFE5),
    outline = Color(0xFF74857A),
    outlineVariant = Color(0xFFD9DCD1),
)

private val Moonlight = darkColorScheme(
    primary = Color(0xFFB2E2C7),
    onPrimary = Night,
    primaryContainer = Color(0xFF263E33),
    onPrimaryContainer = Color(0xFFE6EFE6),
    secondary = Color(0xFFFFB28D),
    onSecondary = Night,
    secondaryContainer = Color(0xFF305442),
    onSecondaryContainer = Color(0xFFD7F6DB),
    surfaceContainerHigh = Color(0xFF293E35),
    surfaceContainerHighest = Color(0xFF30483B),
    surface = Night,
    background = Night,
    onBackground = Paper,
    onSurface = Paper,
    onSurfaceVariant = Color(0xFFB9CABE),
    surfaceContainerLow = Color(0xFF20322B),
    surfaceContainer = Color(0xFF233A2F),
    outline = Color(0xFF8A9E91),
    outlineVariant = Color(0xFF41584B),
)

val Lora = FontFamily(
    Font(R.font.lora),
    Font(R.font.lora_italic, style = FontStyle.Italic),
)

private val BeVietnam = FontFamily(
    Font(R.font.be_vietnam_regular),
    Font(R.font.be_vietnam_medium, FontWeight.Medium),
    Font(R.font.be_vietnam_semibold, FontWeight.SemiBold),
)

private fun sans(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = BeVietnam, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight)

private fun serif(size: Int, line: Int) =
    TextStyle(fontFamily = Lora, fontSize = size.sp, lineHeight = line.sp, letterSpacing = (-0.9).sp)

private val Type = Typography(
    displaySmall = serif(38, 43),
    headlineLarge = serif(33, 40),
    headlineMedium = serif(26, 32),
    headlineSmall = serif(22, 29),
    titleLarge = sans(19, 26, FontWeight.SemiBold),
    titleMedium = sans(16, 23, FontWeight.SemiBold),
    titleSmall = sans(14, 21, FontWeight.SemiBold),
    bodyLarge = sans(16, 25),
    bodyMedium = sans(14, 22),
    bodySmall = sans(12, 18),
    labelLarge = sans(14, 20, FontWeight.SemiBold),
    labelMedium = sans(13, 19, FontWeight.Medium),
    labelSmall = sans(11, 16, FontWeight.SemiBold).copy(letterSpacing = 1.4.sp),
)

private val Corners = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun TwoMorningsTheme(
    dark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (dark) Moonlight else Daylight,
        typography = Type,
        shapes = Corners,
        content = content,
    )
}
