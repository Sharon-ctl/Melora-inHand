package app.melora.inhand

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
internal fun VisualizerPanel(playing: Boolean, accent: Color) {
    val meter = (LocalContext.current.applicationContext as MeloraApp).playbackMeter
    var waveform by rememberSaveable { mutableStateOf(true) }
    val opacity = animateFloatAsState(if (playing) 1f else 0f, tween(240), label = "visualizer playback")
    val frame = meter.frames.collectAsStateWithLifecycle()
    GlassPanel(accent, Modifier.fillMaxSize(), corner = 30.dp) {
        Column(Modifier.fillMaxSize().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 8.dp)) {
                    val middle = size.height / 2f
                    val baseline = accent.copy(alpha = 0.20f)
                    drawLine(baseline, Offset(0f, middle), Offset(size.width, middle), 1.dp.toPx())
                    val data = frame.value ?: return@Canvas
                    val strength = opacity.value
                    if (waveform) {
                        val spacing = size.width / data.high.size
                        val range = middle * 0.91f * strength
                        for (index in data.high.indices) {
                            val x = (index + 0.5f) * spacing
                            drawLine(
                                accent.copy(alpha = 0.86f * strength),
                                Offset(x, middle - data.high[index] * range),
                                Offset(x, middle - data.low[index] * range),
                                strokeWidth = spacing * 0.46f,
                                cap = StrokeCap.Round,
                            )
                        }
                    } else {
                        val spacing = size.width / data.levels.size
                        val barWidth = spacing * 0.59f
                        val colors = Brush.verticalGradient(listOf(accent, accent.copy(alpha = 0.32f)), 0f, size.height)
                        for ((index, level) in data.levels.withIndex()) {
                            val height = (level * size.height * 0.84f * strength).coerceAtLeast(1.dp.toPx())
                            val top = middle - height / 2f
                            drawRoundRect(
                                brush = colors,
                                topLeft = Offset((index + 0.5f) * spacing - barWidth / 2f, top),
                                size = Size(barWidth, height),
                                cornerRadius = CornerRadius(barWidth / 2f),
                                alpha = strength,
                            )
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(waveform, { waveform = true }, label = { Text("Waveform") })
                FilterChip(!waveform, { waveform = false }, label = { Text("Levels") })
            }
        }
    }
}
