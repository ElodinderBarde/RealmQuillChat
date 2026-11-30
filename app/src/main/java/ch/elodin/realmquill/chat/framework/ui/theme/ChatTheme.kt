package ch.elodin.realmquill.chat.framework.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Colours of the standard theme of the web app (theme.css): dark background, violet accent.
private val ChatColors = darkColorScheme(
    primary = Color(0xFF646CFF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF393E8C),
    onPrimaryContainer = Color.White,
    secondaryContainer = Color(0xFF393E8C),
    onSecondaryContainer = Color.White,
    background = Color(0xFF242424),
    onBackground = Color(0xFFEAEAEA),
    surface = Color(0xFF242424),
    onSurface = Color(0xFFEAEAEA),
    surfaceVariant = Color(0xFF333333),
    onSurfaceVariant = Color(0xFFB4B4B4),
    surfaceContainer = Color(0xFF2C2C2C),
    outline = Color(0xFF555555),
)

@Composable
fun ChatTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = ChatColors, content = content)
}
