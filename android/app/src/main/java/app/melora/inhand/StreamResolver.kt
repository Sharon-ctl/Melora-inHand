package app.melora.inhand

import android.os.SystemClock
import java.util.concurrent.ConcurrentHashMap
import uniffi.melora_ffi.MeloraEngine
import uniffi.melora_ffi.StreamInfo

/**
 * Looks up a playable stream for a video id, right when the player needs it
 * (stream URLs expire, so queue items only carry the video id).
 * Results are kept briefly because ExoPlayer re-opens the stream on every seek.
 */
class StreamResolver(private val engine: MeloraEngine) {
    private class Entry(val info: StreamInfo, val at: Long)

    private val cache = ConcurrentHashMap<String, Entry>()

    /** Blocking; called from ExoPlayer's loading thread. */
    fun resolve(videoId: String): StreamInfo {
        val now = SystemClock.elapsedRealtime()
        cache[videoId]?.let { if (now - it.at < TTL_MS) return it.info }
        val info = engine.stream(videoId)
        cache[videoId] = Entry(info, now)
        return info
    }

    fun invalidate(videoId: String) {
        cache.remove(videoId)
    }

    private companion object {
        const val TTL_MS = 20 * 60 * 1000L
    }
}
