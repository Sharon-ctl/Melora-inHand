package app.melora.inhand

import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class MeterFrame(val low: FloatArray, val high: FloatArray, val levels: FloatArray)

internal class PlaybackMeter {
    private val current = MutableStateFlow<MeterFrame?>(null)
    val frames = current.asStateFlow()

    @OptIn(UnstableApi::class)
    fun processor() = TeeAudioProcessor(object : TeeAudioProcessor.AudioBufferSink {
        private var channels = 0
        private var encoding = C.ENCODING_INVALID
        private var lastFrameAt = 0L

        override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
            channels = channelCount
            this.encoding = encoding
            lastFrameAt = 0L
            current.value = null
        }

        override fun handleBuffer(buffer: ByteBuffer) {
            if (current.subscriptionCount.value == 0) return
            val now = SystemClock.elapsedRealtime()
            if (channels <= 0 || now - lastFrameAt < 40L) return
            val bytesPerSample = when (encoding) {
                C.ENCODING_PCM_16BIT -> 2
                C.ENCODING_PCM_FLOAT -> 4
                else -> return
            }
            val stride = channels * bytesPerSample
            val totalFrames = buffer.remaining() / stride
            if (totalFrames < 48) return
            lastFrameAt = now
            val pcm = buffer.order(ByteOrder.nativeOrder())
            val low = FloatArray(48)
            val high = FloatArray(48)
            val levels = FloatArray(12)
            for (bin in low.indices) {
                val start = bin * totalFrames / low.size
                val end = (bin + 1) * totalFrames / low.size
                val step = ((end - start) / 12).coerceAtLeast(1)
                for (frame in start until end step step) {
                    val index = pcm.position() + frame * stride
                    for (channel in 0 until channels) {
                        val offset = index + channel * bytesPerSample
                        val sample = if (encoding == C.ENCODING_PCM_16BIT) pcm.getShort(offset) / 32768f
                        else pcm.getFloat(offset).coerceIn(-1f, 1f)
                        low[bin] = minOf(low[bin], sample)
                        high[bin] = maxOf(high[bin], sample)
                    }
                }
                val bar = bin * levels.size / low.size
                levels[bar] = maxOf(levels[bar], sqrt(maxOf(high[bin], -low[bin])))
            }
            current.value = MeterFrame(low, high, levels)
        }
    })
}
