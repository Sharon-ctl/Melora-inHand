package app.melora.inhand

import android.os.SystemClock
import java.util.LinkedHashMap
import uniffi.melora_ffi.MeloraEngine
import uniffi.melora_ffi.StreamInfo

/**
 * Looks up a playable stream for a video id, right when the player needs it
 * (stream URLs expire, so queue items only carry the video id).
 * Results are kept briefly because ExoPlayer re-opens the stream on every seek.
 */
class StreamResolver(private val engine: MeloraEngine) {
    private class Entry(val info: StreamInfo, val at: Long)

    private val cache = LinkedHashMap<String, Entry>(16, 0.75f, true)

    /** Blocking; called from ExoPlayer's loading thread. */
    fun resolve(videoId: String): StreamInfo {
        val now = SystemClock.elapsedRealtime()
        synchronized(cache) {
            cache[videoId]?.let { if (now - it.at < TTL_MS) return it.info }
        }
        val info = engine.stream(videoId)
        synchronized(cache) {
            cache[videoId] = Entry(info, now)
            while (cache.size > MAX_ENTRIES) cache.remove(cache.entries.first().key)
        }
        return info
    }

    fun invalidate(videoId: String) {
        synchronized(cache) { cache.remove(videoId) }
    }

    private companion object {
        const val TTL_MS = 20 * 60 * 1000L
        const val MAX_ENTRIES = 48
    }
}
