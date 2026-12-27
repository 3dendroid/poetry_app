package app.naizust.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp

private val Light = lightColorScheme(
    primary = Color(0xFF5B4B8A),
    secondaryContainer = Color(0xFFE7DFF7),
    onSecondaryContainer = Color(0xFF241A45),
)
private val Dark = darkColorScheme(
    primary = Color(0xFFCDBDFF),
    secondaryContainer = Color(0xFF43376B),
    onSecondaryContainer = Color(0xFFE7DFF7),
)

@Composable
fun NaizustTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}

/** Текст стихотворения при чтении и записи. */
val PoemText = TextStyle(fontFamily = FontFamily.Serif, fontSize = 20.sp, lineHeight = 30.sp)
