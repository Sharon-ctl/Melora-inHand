package app.melora.inhand

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

data class MeloraAccentOption(val name: String, val color: Color)

val MeloraAccentOptions = listOf(
    MeloraAccentOption("Rose", Color(0xFFD98A9B)),
    MeloraAccentOption("Blue", Color(0xFF7DADD2)),
    MeloraAccentOption("Sage", Color(0xFF8FB89A)),
    MeloraAccentOption("Violet", Color(0xFFA99BCF)),
    MeloraAccentOption("Amber", Color(0xFFD2AD75)),
    MeloraAccentOption("Teal", Color(0xFF74B6AE)),
    MeloraAccentOption("Coral", Color(0xFFD78A72)),
    MeloraAccentOption("Slate", Color(0xFF9BAFC2)),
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
