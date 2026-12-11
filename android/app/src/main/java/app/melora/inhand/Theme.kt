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
        onPrimary = inkOnAccent(accent),
        primaryContainer = androidx.compose.ui.graphics.lerp(Color(0xFF24222A), accent, 0.23f),
        onPrimaryContainer = Color(0xFFFFF5FD),
        background = Color(0xFF101116),
        onBackground = Color(0xFFF6F2F7),
        surface = Color(0xFF191A21),
        onSurface = Color(0xFFF6F2F7),
        surfaceVariant = Color(0xFF24252F),
        onSurfaceVariant = Color(0xFFC5BFCD),
        surfaceContainer = Color(0xFF1E1F28),
        surfaceContainerHigh = Color(0xFF262731),
        outline = Color(0xFF8A8594),
        outlineVariant = Color(0xFF484451),
    )
    MaterialTheme(colorScheme = scheme, content = content)
}
