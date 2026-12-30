package app.naizust.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import app.naizust.R

/** Paper and a burgundy binding. */
private val Light = lightColorScheme(
    primary = Color(0xFF8A2F3B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF3D9D6),
    onPrimaryContainer = Color(0xFF4A1019),
    secondary = Color(0xFF7A5138),
    secondaryContainer = Color(0xFFF0DCCB),
    onSecondaryContainer = Color(0xFF45291A),
    background = Color(0xFFFAF5EC),
    onBackground = Color(0xFF29211C),
    surface = Color(0xFFFAF5EC),
    onSurface = Color(0xFF29211C),
    surfaceVariant = Color(0xFFEADFCF),
    onSurfaceVariant = Color(0xFF6A5A4D),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFCF6),
    surfaceContainer = Color(0xFFF3EBDD),
    surfaceContainerHigh = Color(0xFFEFE6D6),
    surfaceContainerHighest = Color(0xFFEADFCF),
    outline = Color(0xFF93816F),
    outlineVariant = Color(0xFFDDCFBC),
)

/** The same book by lamplight. */
private val Dark = darkColorScheme(
    primary = Color(0xFFE9B872),
    onPrimary = Color(0xFF402A08),
    primaryContainer = Color(0xFF5B4119),
    onPrimaryContainer = Color(0xFFFFE2B8),
    secondary = Color(0xFFE3C3A2),
    secondaryContainer = Color(0xFF51402E),
    onSecondaryContainer = Color(0xFFF7DFC4),
    background = Color(0xFF181310),
    onBackground = Color(0xFFEFE4D6),
    surface = Color(0xFF181310),
    onSurface = Color(0xFFEFE4D6),
    surfaceVariant = Color(0xFF40352C),
    onSurfaceVariant = Color(0xFFC4B3A1),
    surfaceContainerLowest = Color(0xFF120E0B),
    surfaceContainerLow = Color(0xFF251E19),
    surfaceContainer = Color(0xFF221B17),
    surfaceContainerHigh = Color(0xFF2E2620),
    surfaceContainerHighest = Color(0xFF3A3029),
    outline = Color(0xFF8F7E6E),
    outlineVariant = Color(0xFF453A31),
)

private val Literata = FontFamily(
    Font(R.font.literata_regular),
    Font(R.font.literata_semibold, FontWeight.SemiBold),
)

private fun TextStyle.book() = copy(fontFamily = Literata, fontWeight = FontWeight.SemiBold)

private val BookTypography = Typography().run {
    copy(headlineMedium = headlineMedium.book(), headlineSmall = headlineSmall.book(), titleLarge = titleLarge.book(), titleMedium = titleMedium.book())
}

@Composable
fun NaizustTheme(poemScale: Float = 1f, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalPoemScale provides poemScale) {
        MaterialTheme(if (isSystemInDarkTheme()) Dark else Light, typography = BookTypography, content = content)
    }
}

private val LocalPoemScale = staticCompositionLocalOf { 1f }

/** Poem text when reading and writing. The rest of a line that does not fit is indented, as in books, not to look like a new line. */
val PoemText: TextStyle @Composable get() = poemText(18.sp, 28.sp)

/** The line being written is larger than the ones above it. */
val CurrentLine: TextStyle @Composable get() = poemText(22.sp, 32.sp).copy(fontWeight = FontWeight.SemiBold)

@Composable
private fun poemText(size: TextUnit, line: TextUnit) = LocalPoemScale.current.let {
    TextStyle(fontFamily = Literata, fontSize = size * it, lineHeight = line * it, textIndent = TextIndent(restLine = 32.sp))
}
