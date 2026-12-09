package app.melora.inhand

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

data class MeloraAccentOption(val name: String, val color: Color)

val MeloraAccentOptions = listOf(
    MeloraAccentOption("Melora pink", Color(0xFFFF4D8D)),
    MeloraAccentOption("Ocean blue", Color(0xFF5C9DFF)),
    MeloraAccentOption("Mint green", Color(0xFF46CFA6)),
    MeloraAccentOption("Soft violet", Color(0xFFAA83FF)),
)

@Composable
fun MeloraTheme(accent: Color, content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = accent,
        onPrimary = Color.White,
        background = Color(0xFF0E0E12),
        onBackground = Color(0xFFF2F2F5),
        surface = Color(0xFF16161C),
        onSurface = Color(0xFFF2F2F5),
        surfaceVariant = Color(0xFF22222A),
        onSurfaceVariant = Color(0xFFA6A6B3),
    )
    MaterialTheme(colorScheme = scheme, content = content)
}
