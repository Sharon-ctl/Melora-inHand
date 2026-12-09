package app.melora.inhand

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import uniffi.melora_ffi.MeloraException
import uniffi.melora_ffi.TrackInfo

class PlayerViewModel(app: Application) : AndroidViewModel(app) {
    private val engine = (app as MeloraApp).engine

    // Search
    var query by mutableStateOf("")
        private set
    var results by mutableStateOf<List<TrackInfo>>(emptyList())
        private set
    var searching by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set

    // Home and library
    var recommendations by mutableStateOf<List<TrackInfo>>(emptyList())
        private set
    var loadingRecommendations by mutableStateOf(false)
        private set
    var likedTracks by mutableStateOf<List<TrackInfo>>(emptyList())
        private set
    var playlists by mutableStateOf<Map<String, List<TrackInfo>>>(emptyMap())
        private set

    // Playback (mirrors the MediaController)
    var current by mutableStateOf<MediaItem?>(null)
        private set
    var playing by mutableStateOf(false)
        private set
    var buffering by mutableStateOf(false)
        private set
    var positionMs by mutableLongStateOf(0L)
        private set
    var durationMs by mutableLongStateOf(0L)
        private set
    var queue by mutableStateOf<List<MediaItem>>(emptyList())
        private set
    var queueIndex by mutableIntStateOf(0)
        private set
    var shuffle by mutableStateOf(false)
        private set
    var repeatMode by mutableIntStateOf(Player.REPEAT_MODE_OFF)
        private set

    private var controller: MediaController? = null
    private var searchJob: Job? = null

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = sync(player)

        override fun onPlayerError(error: PlaybackException) {
            message = "Couldn't play that track"
            controller?.let { if (it.hasNextMediaItem()) it.seekToNextMediaItem() }
        }
    }

    init {
        loadLibrary()
        loadRecommendations()
        val context = getApplication<Application>()
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            {
                val c = runCatching { future.get() }.getOrNull() ?: return@addListener
                controller = c
                c.addListener(listener)
                sync(c)
            },
            ContextCompat.getMainExecutor(context),
        )

        // Smooth progress while playing.
        viewModelScope.launch {
            while (isActive) {
                controller?.let { if (it.isPlaying) positionMs = it.currentPosition }
                delay(250)
            }
        }
    }

    private fun sync(p: Player) {
        current = p.currentMediaItem
        playing = p.playWhenReady && p.playbackState != Player.STATE_ENDED
        buffering = p.playbackState == Player.STATE_BUFFERING
        durationMs = when {
            p.duration != C.TIME_UNSET -> p.duration
            else -> p.currentMediaItem?.mediaMetadata?.durationMs ?: 0L
        }
        positionMs = p.currentPosition
        queue = List(p.mediaItemCount) { p.getMediaItemAt(it) }
        queueIndex = p.currentMediaItemIndex
        shuffle = p.shuffleModeEnabled
        repeatMode = p.repeatMode
    }

    // ---- search ----

    fun onQueryChange(q: String) {
        query = q
        searchJob?.cancel()
        if (q.isBlank()) {
            results = emptyList()
            searching = false
            return
        }
        searchJob = viewModelScope.launch {
            delay(350) // debounce
            searching = true
            try {
                results = withContext(Dispatchers.IO) { engine.search(q) }
                message = if (results.isEmpty()) "No songs found" else null
            } catch (e: MeloraException) {
                message = e.reason()
            } finally {
                if (isActive) searching = false
            }
        }
    }

    fun dismissMessage() {
        message = null
    }

    fun showLibraryMessage() {
        message = "Open Library to create a playlist"
    }

    private fun loadRecommendations() {
        viewModelScope.launch {
            loadingRecommendations = true
            try {
                recommendations = withContext(Dispatchers.IO) { engine.search("popular songs") }
            } catch (_: MeloraException) {
                // Keep the home screen useful if the service is temporarily offline.
            } finally {
                loadingRecommendations = false
            }
        }
    }

    fun refreshRecommendations() {
        if (!loadingRecommendations) loadRecommendations()
    }

    fun isLiked(id: String): Boolean = likedTracks.any { it.id == id }

    fun toggleLiked(track: TrackInfo) {
        likedTracks = if (isLiked(track.id)) likedTracks.filterNot { it.id == track.id }
        else listOf(track) + likedTracks
        saveLibrary()
    }

    fun createPlaylist(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        if (playlists.keys.any { it.equals(clean, ignoreCase = true) }) {
            message = "A playlist with that name already exists"
            return
        }
        playlists = playlists + (clean to emptyList())
        saveLibrary()
    }

    fun addToPlaylist(name: String, track: TrackInfo) {
        val currentTracks = playlists[name] ?: return
        if (currentTracks.any { it.id == track.id }) {
            message = "Already in $name"
            return
        }
        playlists = playlists + (name to (currentTracks + track))
        saveLibrary()
        message = "Added to $name"
    }

    fun removeFromPlaylist(name: String, track: TrackInfo) {
        playlists = playlists + (name to (playlists[name].orEmpty().filterNot { it.id == track.id }))
        saveLibrary()
    }

    fun deletePlaylist(name: String) {
        playlists = playlists - name
        saveLibrary()
    }

    private fun loadLibrary() {
        val prefs = getApplication<Application>().getSharedPreferences("melora_library", Context.MODE_PRIVATE)
        likedTracks = decodeTracks(prefs.getString("liked", null))
        val encoded = prefs.getString("playlists", null) ?: return
        runCatching {
            val source = JSONObject(encoded)
            playlists = buildMap {
                source.keys().forEach { name -> put(name, decodeTracks(source.optString(name))) }
            }
        }
    }

    private fun saveLibrary() {
        val encodedPlaylists = JSONObject()
        playlists.forEach { (name, tracks) -> encodedPlaylists.put(name, encodeTracks(tracks)) }
        getApplication<Application>().getSharedPreferences("melora_library", Context.MODE_PRIVATE)
            .edit()
            .putString("liked", encodeTracks(likedTracks).toString())
            .putString("playlists", encodedPlaylists.toString())
            .apply()
    }

    private fun encodeTracks(tracks: List<TrackInfo>) = JSONArray().apply {
        tracks.forEach { track ->
            put(JSONObject().apply {
                put("id", track.id)
                put("title", track.title)
                put("artist", track.artist)
                put("duration", track.durationSecs?.toLong() ?: JSONObject.NULL)
                put("art", track.artUrl)
            })
        }
    }

    private fun decodeTracks(json: String?): List<TrackInfo> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(json)
            List(array.length()) { i ->
                val row = array.getJSONObject(i)
                val duration = row.optLong("duration", -1L).takeIf { it >= 0L }?.toUInt()
                TrackInfo(
                    id = row.optString("id"),
                    title = row.optString("title"),
                    artist = row.optString("artist"),
                    durationSecs = duration,
                    artUrl = row.optString("art"),
                )
            }
        }.getOrDefault(emptyList())
    }

    // ---- playback ----

    /** Plays [t] now and fills the queue with what YouTube Music would play next. */
    fun play(t: TrackInfo) {
        val c = controller ?: return
        c.setMediaItem(t.toItem())
        c.prepare()
        c.play()
        viewModelScope.launch {
            try {
                val next = withContext(Dispatchers.IO) { engine.upNext(t.id) }
                val cc = controller ?: return@launch
                if (cc.currentMediaItem?.mediaId == t.id) {
                    cc.addMediaItems(next.filter { it.id != t.id }.map { it.toItem() })
                }
            } catch (_: MeloraException) {
                // The song still plays; the queue just stays short.
            }
        }
    }

    fun playNext(t: TrackInfo) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) play(t) else c.addMediaItem(c.currentMediaItemIndex + 1, t.toItem())
    }

    fun enqueue(t: TrackInfo) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) play(t) else c.addMediaItem(t.toItem())
    }

    fun togglePlay() {
        val c = controller ?: return
        if (c.playWhenReady && c.playbackState != Player.STATE_ENDED) c.pause() else c.play()
    }

    fun next() = controller?.seekToNextMediaItem() ?: Unit

    fun previous() = controller?.seekToPrevious() ?: Unit

    fun seekTo(ms: Long) {
        controller?.seekTo(ms)
        positionMs = ms
    }

    fun skipTo(index: Int) {
        controller?.seekToDefaultPosition(index)
        controller?.play()
    }

    fun removeFromQueue(index: Int) {
        controller?.removeMediaItem(index)
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val c = controller ?: return
        if (fromIndex in 0 until c.mediaItemCount && toIndex in 0 until c.mediaItemCount && fromIndex != toIndex) {
            c.moveMediaItem(fromIndex, toIndex)
        }
    }

    fun toggleShuffle() {
        controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    }

    fun cycleRepeat() {
        controller?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    override fun onCleared() {
        controller?.removeListener(listener)
        controller?.release()
        controller = null
    }
}

/** Queue items carry only the id and metadata; the service adds the playable URI. */
private fun TrackInfo.toItem(): MediaItem {
    val meta = MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(artist)
        .setArtworkUri(Uri.parse(artUrl))
        .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
        .setIsPlayable(true)
        .setIsBrowsable(false)
    durationSecs?.let { meta.setDurationMs(it.toLong() * 1000L) }
    return MediaItem.Builder()
        .setMediaId(id)
        .setMediaMetadata(meta.build())
        .build()
}

private fun MeloraException.reason(): String = when (this) {
    is MeloraException.Failed -> reason
    is MeloraException.Unplayable -> reason
}
