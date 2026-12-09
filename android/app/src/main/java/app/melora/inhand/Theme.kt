package app.melora.inhand

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val MeloraPink = Color(0xFFFF4D8D)

private val Scheme = darkColorScheme(
    primary = MeloraPink,
    onPrimary = Color.White,
    background = Color(0xFF0E0E12),
    onBackground = Color(0xFFF2F2F5),
    surface = Color(0xFF16161C),
    onSurface = Color(0xFFF2F2F5),
    surfaceVariant = Color(0xFF22222A),
    onSurfaceVariant = Color(0xFFA6A6B3),
)

@Composable
fun MeloraTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, content = content)
}
