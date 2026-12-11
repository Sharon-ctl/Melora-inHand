package app.melora.inhand

import android.content.Context
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val ArtworkBase = Color(0xFF101116)

@Composable
internal fun rememberArtworkAccent(artworkUrl: String?, fallback: Color): Color {
    val context = LocalContext.current
    val sampled by produceState<Color?>(null, artworkUrl, context) {
        value = artworkUrl?.takeIf(String::isNotBlank)?.let { url ->
            withContext(Dispatchers.Default) { sampleArtwork(context, url) }
        }
    }
    val accent by animateColorAsState(
        sampled?.let { lerp(fallback, it, 0.74f) } ?: fallback,
        tween(360),
        label = "artwork accent",
    )
    return accent
}

private suspend fun sampleArtwork(context: Context, url: String): Color? {
    val request = ImageRequest.Builder(context).data(url).size(48, 48).allowHardware(false).build()
    val result = SingletonImageLoader.get(context).execute(request) as? SuccessResult ?: return null
    val bitmap = result.image.toBitmap(48, 48)
    val counts = IntArray(12)
    val hues = FloatArray(12)
    val saturation = FloatArray(12)
    val hsv = FloatArray(3)
    for (y in 2 until 46 step 2) {
        for (x in 2 until 46 step 2) {
            val pixel = bitmap.getPixel(x, y)
            if (android.graphics.Color.alpha(pixel) < 224) continue
            android.graphics.Color.colorToHSV(pixel, hsv)
            if (hsv[1] < 0.24f || hsv[2] < 0.24f) continue
            val bucket = (hsv[0] / 30f).toInt().coerceIn(counts.indices)
            counts[bucket]++
            hues[bucket] += hsv[0]
            saturation[bucket] += hsv[1]
        }
    }
    val best = counts.indices.maxBy { counts[it] }
    val count = counts[best]
    if (count < 25) return null
    return Color.hsl(hues[best] / count, (saturation[best] / count * 0.72f).coerceIn(0.30f, 0.63f), 0.74f)
}

internal fun inkOnAccent(accent: Color) = if (accent.luminance() > 0.18f) Color(0xFF16131B) else Color.White

@Composable
internal fun ArtworkAtmosphere(artworkUrl: String?, accent: Color, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Box(modifier.background(ArtworkBase)) {
        Crossfade(artworkUrl, animationSpec = tween(420), label = "artwork atmosphere") { artwork ->
            if (!artwork.isNullOrBlank()) {
                val backdrop = remember(context, artwork) {
                    val resolution = if (Build.VERSION.SDK_INT >= 31) 144 else 32
                    ImageRequest.Builder(context).data(artwork).size(resolution, resolution).build()
                }
                AsyncImage(
                    model = backdrop,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = androidx.compose.ui.Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize().blur(36.dp, BlurredEdgeTreatment.Unbounded),
                )
            }
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to ArtworkBase.copy(alpha = 0.51f),
                    0.48f to lerp(ArtworkBase, accent, 0.10f).copy(alpha = 0.73f),
                    1f to ArtworkBase,
                ),
            ),
        )
    }
}

@Composable
internal fun GlassPanel(
    accent: Color,
    modifier: Modifier = Modifier,
    corner: Dp = 28.dp,
    artworkUrl: String? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val shape = remember(corner) { RoundedCornerShape(corner) }
    Box(
        modifier.clip(shape).background(lerp(ArtworkBase, accent, 0.12f).copy(alpha = 0.94f))
            .border(
                1.dp,
                Brush.linearGradient(listOf(Color.White.copy(alpha = 0.37f), Color.White.copy(alpha = 0.08f), accent.copy(alpha = 0.29f))),
                shape,
            ),
    ) {
        if (!artworkUrl.isNullOrBlank()) {
            val backdrop = remember(context, artworkUrl) {
                val resolution = if (Build.VERSION.SDK_INT >= 31) 144 else 32
                ImageRequest.Builder(context).data(artworkUrl).size(resolution, resolution).build()
            }
            AsyncImage(
                model = backdrop,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize().refractArtwork(corner),
            )
        }
        Box(
            Modifier.matchParentSize().background(
                Brush.linearGradient(
                    listOf(lerp(ArtworkBase, accent, 0.16f).copy(alpha = 0.72f), ArtworkBase.copy(alpha = 0.88f)),
                ),
            ),
        )
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface, content = content)
    }
}

@Composable
private fun Modifier.refractArtwork(corner: Dp): Modifier = if (Build.VERSION.SDK_INT >= 33) {
    artworkLens(corner)
} else {
    blur(24.dp, BlurredEdgeTreatment.Unbounded)
}

@RequiresApi(33)
@Composable
private fun Modifier.artworkLens(corner: Dp): Modifier {
    val shader = remember { runCatching { RuntimeShader(ArtworkLensShader) }.getOrNull() }
        ?: return blur(24.dp, BlurredEdgeTreatment.Unbounded)
    return graphicsLayer {
        if (size.width > 0 && size.height > 0) {
            shader.setFloatUniform("bounds", size.width, size.height)
            shader.setFloatUniform("radius", corner.toPx().coerceAtMost(size.minDimension / 2f))
            renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "artwork").asComposeRenderEffect()
        }
    }
}

// The effect samples only the panel's artwork layer. Foreground labels and hit targets stay sharp.
private const val ArtworkLensShader = """
    uniform shader artwork;
    uniform float2 bounds;
    uniform float radius;

    half4 main(float2 position) {
        float2 center = bounds * 0.5;
        float2 local = position - center;
        float2 q = abs(local) - center + radius;
        float distance = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
        float edge = smoothstep(-radius * 0.72, 0.0, distance);
        float2 shift = local / max(length(local), 1.0) * edge * radius * 0.28;
        float2 p = position - shift;
        float spread = max(1.0, radius * 0.46);
        float2 lower = float2(0.0);
        float2 upper = max(bounds - 1.0, lower);
        return artwork.eval(clamp(p, lower, upper)) * 0.28
             + artwork.eval(clamp(p + float2(spread, 0.0), lower, upper)) * 0.18
             + artwork.eval(clamp(p - float2(spread, 0.0), lower, upper)) * 0.18
             + artwork.eval(clamp(p + float2(0.0, spread), lower, upper)) * 0.18
             + artwork.eval(clamp(p - float2(0.0, spread), lower, upper)) * 0.18;
    }
"""
