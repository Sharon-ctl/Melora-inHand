package app.melora.inhand

import android.app.Application
import uniffi.melora_ffi.MeloraEngine

class MeloraApp : Application() {
    /** One engine for the whole process: it keeps YouTube's visitor id between calls. */
    val engine: MeloraEngine by lazy { MeloraEngine() }
    val streams: StreamResolver by lazy { StreamResolver(engine) }
    internal val playbackMeter = PlaybackMeter()
}
