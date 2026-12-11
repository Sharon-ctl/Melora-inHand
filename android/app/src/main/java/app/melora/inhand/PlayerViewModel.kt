package app.melora.inhand

import android.app.Application
import android.app.DownloadManager
import android.app.PendingIntent
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.content.pm.PackageInstaller
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.common.util.concurrent.ListenableFuture
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.PlaybackParameters
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import android.util.AtomicFile
import java.io.File
import uniffi.melora_ffi.MeloraException
import uniffi.melora_ffi.TrackInfo
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

data class AppUpdate(
    val tag: String,
    val versionName: String,
    val downloadUrl: String,
    val releaseUrl: String,
    val notes: String,
)

data class PlaybackDiagnostic(
    val timestampMs: Long,
    val title: String,
    val code: String,
    val detail: String,
)

data class AudioOutputDevice(val id: Int, val name: String)

data class TrackLyrics(
    val trackId: String,
    val lines: List<LyricLine>,
    val isSynced: Boolean,
    val isInstrumental: Boolean = false,
)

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
    var similarTracks by mutableStateOf<List<TrackInfo>>(emptyList())
        private set
    var loadingRecommendations by mutableStateOf(false)
        private set
    var likedTracks by mutableStateOf<List<TrackInfo>>(emptyList())
        private set
    var playlists by mutableStateOf<Map<String, List<TrackInfo>>>(emptyMap())
        private set
    var recentTracks by mutableStateOf<List<TrackInfo>>(emptyList())
        private set
    var localTracks by mutableStateOf<List<TrackInfo>>(emptyList())
        private set
    var playbackDiagnostics by mutableStateOf<List<PlaybackDiagnostic>>(emptyList())
        private set
    var libraryStorageError by mutableStateOf<String?>(null)
        private set
    var sleepTimerRemainingMs by mutableLongStateOf(0L)
        private set
    var audioOutputs by mutableStateOf<List<AudioOutputDevice>>(emptyList())
        private set
    var selectedAudioOutputId by mutableStateOf<Int?>(null)
        private set
    var lyrics by mutableStateOf<TrackLyrics?>(null)
        private set
    var lyricsLoading by mutableStateOf(false)
        private set
    var lyricsMessage by mutableStateOf("")
        private set
    var accentColorIndex by mutableIntStateOf(0)
        private set
    val accentColor get() = MeloraAccentOptions[accentColorIndex].color

    // GitHub release updates
    var checkingUpdates by mutableStateOf(false)
        private set
    var availableUpdate by mutableStateOf<AppUpdate?>(null)
        private set
    var updateBannerDismissed by mutableStateOf(false)
        private set
    var updateMessage by mutableStateOf("Check GitHub for the latest version.")
        private set
    var downloadingUpdate by mutableStateOf(false)
        private set
    var updateDownloadProgress by mutableFloatStateOf(0f)
        private set
    private var waitingForInstallPermission by mutableStateOf(false)
    private var updateDownloadJob: Job? = null
    private var updateDownloadId = -1L
    private var sleepTimerJob: Job? = null
    private var lyricsJob: Job? = null
    private var lyricsLoadingTrackId: String? = null
    private val lyricsCache = linkedMapOf<String, TrackLyrics>()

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
    var volume by mutableFloatStateOf(1f)
        private set
    var playbackSpeed by mutableFloatStateOf(1f)
        private set

    private var controller: MediaController? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var cleared = false
    private var searchJob: Job? = null
    private var recommendationJob: Job? = null
    private var similarJob: Job? = null
    private var recommendationQuery = "popular songs"
    private var lastPersistedId = ""
    private var lastPersistedPositionMs = -1L
    private var retryingErrorForId: String? = null
    private var savedVolume = 1f
    private var autoplayEnabled = false
    private var autoplayJob: Job? = null
    private var autoplayGeneration = 0
    private var autoplayRequestForId: String? = null
    private var autoplayCandidateForId: String? = null
    private var autoplayCandidate: TrackInfo? = null
    private var autoplaySkipRequestedForId: String? = null
    private val priorityQueueIds = mutableListOf<String>()
    private val autoplaySessionIds = mutableSetOf<String>()
    private val autoplaySessionSongs = mutableSetOf<String>()

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            sync(player)
            if (player.playbackState == Player.STATE_READY && retryingErrorForId == player.currentMediaItem?.mediaId) {
                retryingErrorForId = null
                if (message == "Reconnecting to the audio stream…") message = null
            }
            if (player.playbackState != Player.STATE_READY || !player.isPlaying) persistPlayback(player)
        }

        override fun onVolumeChanged(volume: Float) {
            this@PlayerViewModel.volume = volume
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val c = controller ?: return
            retryingErrorForId = null
            mediaItem?.mediaId?.let { id ->
                priorityQueueIds.remove(id)
                mediaItem.toTrackInfo()?.let {
                    autoplaySessionIds += it.id
                    autoplayTrackKey(it)?.let(autoplaySessionSongs::add)
                    rememberRecentlyPlayed(it)
                }
                if (autoplaySkipRequestedForId != id) autoplaySkipRequestedForId = null
                if (autoplayEnabled && autoplayCandidateForId != id && autoplayRequestForId != id) {
                    cancelAutoplayRequest()
                    prefetchAutoplay(id)
                }
            }
            sync(c)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState != Player.STATE_ENDED) return
            val c = controller ?: return
            if (!autoplayEnabled || hasQueuedNextItem(c)) return
            val id = c.currentMediaItem?.mediaId ?: return
            if (autoplayCandidateForId == id) {
                autoplayCandidate?.let { startAutoplayTrack(c, id, it, requireEnded = true) }
            } else if (autoplayRequestForId != id) {
                prefetchAutoplay(id)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val id = controller?.currentMediaItem?.mediaId
            if (id != null && retryingErrorForId != id) {
                retryingErrorForId = id
                message = "Reconnecting to the audio stream…"
            } else {
                reportPlaybackError(error)
            }
        }
    }

    init {
        accentColorIndex = getApplication<Application>()
            .getSharedPreferences("melora_settings", Context.MODE_PRIVATE)
            .getInt("accent_color", 0)
            .coerceIn(MeloraAccentOptions.indices)
        savedVolume = getApplication<Application>()
            .getSharedPreferences("melora_settings", Context.MODE_PRIVATE)
            .getFloat("player_volume", 1f)
            .coerceIn(0f, 1f)
        volume = savedVolume
        playbackSpeed = getApplication<Application>().getSharedPreferences("melora_settings", Context.MODE_PRIVATE)
            .getFloat("playback_speed", 1f).coerceIn(0.5f, 2f)
        loadLibrary()
        loadPlaybackDiagnostics()
        restoreSleepTimer()
        loadRecommendations()
        loadSimilarSongs()
        connectController()

        // Keep the seek thumb and floating player progress visually smooth.
        viewModelScope.launch {
            var lastSavedAt = 0L
            while (isActive) {
                controller?.let {
                    if (it.isPlaying) positionMs = it.currentPosition
                    val now = System.currentTimeMillis()
                    if (now - lastSavedAt >= 1_000L) {
                        persistPlayback(it)
                        lastSavedAt = now
                    }
                }
                delay(33)
            }
        }
    }

    private fun connectController() {
        if (cleared || controller != null || controllerFuture != null) return
        val context = getApplication<Application>()
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                controllerFuture = null
                val c = runCatching { future.get() }.getOrNull() ?: return@addListener
                if (cleared) {
                    c.release()
                    return@addListener
                }
                controller = c
                c.addListener(listener)
                c.volume = savedVolume
                c.setPlaybackParameters(PlaybackParameters(playbackSpeed))
                if (c.mediaItemCount == 0) restoreLastPlayback(c)
                sync(c)
            },
            ContextCompat.getMainExecutor(context),
        )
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
        volume = p.volume
    }

    private fun persistPlayback(player: Player) {
        val item = player.currentMediaItem ?: return
        val id = item.mediaId
        val position = player.currentPosition.coerceAtLeast(0L)
        if (id == lastPersistedId && kotlin.math.abs(position - lastPersistedPositionMs) < 1_000L) return
        val metadata = item.mediaMetadata
        getApplication<Application>().getSharedPreferences("melora_playback", Context.MODE_PRIVATE)
            .edit()
            .putString("id", id)
            .putString("title", metadata.title?.toString().orEmpty())
            .putString("artist", metadata.artist?.toString().orEmpty())
            .putString("art", metadata.artworkUri?.toString().orEmpty())
            .putLong("duration", metadata.durationMs?.coerceAtLeast(0L) ?: 0L)
            .putLong("position", position)
            .apply()
        lastPersistedId = id
        lastPersistedPositionMs = position
    }

    private fun restoreLastPlayback(player: Player) {
        val prefs = getApplication<Application>().getSharedPreferences("melora_playback", Context.MODE_PRIVATE)
        val id = prefs.getString("id", null)?.takeIf { it.isNotBlank() } ?: return
        val durationMs = prefs.getLong("duration", 0L).coerceAtLeast(0L)
        val track = TrackInfo(
            id = id,
            title = prefs.getString("title", "") ?: "",
            artist = prefs.getString("artist", "") ?: "",
            durationSecs = durationMs.takeIf { it > 0L }?.div(1000L)?.toUInt(),
            artUrl = prefs.getString("art", "") ?: "",
        )
        val position = prefs.getLong("position", 0L).coerceAtLeast(0L)
        player.setMediaItem(track.toItem())
        player.prepare()
        player.seekTo(position)
        lastPersistedId = id
        lastPersistedPositionMs = position
    }

    fun persistCurrentPlayback() {
        controller?.let(::persistPlayback)
    }

    fun updatePlayerVolume(value: Float) {
        val normalized = value.coerceIn(0f, 1f)
        controller?.volume = normalized
        volume = normalized
        savedVolume = normalized
    }

    fun persistVolume() {
        getApplication<Application>().getSharedPreferences("melora_settings", Context.MODE_PRIVATE)
            .edit().putFloat("player_volume", volume).apply()
    }

    fun openAudioOutputPicker() {
        selectedAudioOutputId = null
        refreshAudioOutputs()
    }

    private fun refreshAudioOutputs() {
        val audioManager = getApplication<Application>().getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioOutputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            // SCO is for call audio. Sending media to it can accept a preferred
            // route but produce silence; use A2DP/LE Audio for Bluetooth music.
            .filter { it.type != AudioDeviceInfo.TYPE_BLUETOOTH_SCO }
            .sortedBy(::audioOutputPriority)
            .distinctBy(::audioOutputIdentity)
            .map { device ->
                AudioOutputDevice(
                    id = device.id,
                    name = device.productName?.toString()?.takeIf(String::isNotBlank) ?: outputTypeName(device.type),
                )
            }
    }

    private fun audioOutputPriority(device: AudioDeviceInfo): Int = when (device.type) {
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> 0
        AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER -> 1
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> 2
        AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE -> 3
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> 4
        AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> 5
        else -> 6
    }

    private fun audioOutputIdentity(device: AudioDeviceInfo): String {
        val address = device.address.trim().lowercase()
        val name = device.productName?.toString().orEmpty().trim().lowercase()
        val isBluetooth = device.type in setOf(
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLE_SPEAKER,
        )
        return if (isBluetooth) "bluetooth:${address.ifBlank { name }}"
        else "${device.type}:${address.ifBlank { name }}"
    }

    fun selectAudioOutput(deviceId: Int) {
        if (audioOutputs.any { it.id == deviceId }) selectedAudioOutputId = deviceId
    }

    fun applySelectedAudioOutput() {
        val selectedId = selectedAudioOutputId ?: return
        refreshAudioOutputs()
        val device = audioOutputs.firstOrNull { it.id == selectedId }
        if (device == null) {
            selectedAudioOutputId = null
            message = "That audio device is no longer available. Choose another device."
            return
        }
        val context = getApplication<Application>()
        runCatching {
            context.startService(
                Intent(context, PlaybackService::class.java)
                    .setAction(PlaybackService.ACTION_SELECT_AUDIO_OUTPUT)
                    .putExtra(PlaybackService.EXTRA_AUDIO_DEVICE_ID, device.id),
            )
        }.onSuccess {
            message = "Changing audio output to ${device.name}"
        }.onFailure {
            message = "Could not change the audio output. Try again."
        }
    }

    fun openSystemAudioOutputPicker() {
        val context = getApplication<Application>()
        val intent = Intent("com.android.settings.panel.action.MEDIA_OUTPUT")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
            .onFailure { message = "Android’s audio output picker is unavailable on this device" }
    }

    fun setSleepTimer(minutes: Int) {
        if (minutes <= 0) {
            val context = getApplication<Application>()
            sleepTimerJob?.cancel()
            sleepTimerJob = null
            sleepTimerRemainingMs = 0L
            context.getSharedPreferences("melora_settings", Context.MODE_PRIVATE).edit()
                .remove("sleep_timer_deadline").apply()
            context.startService(Intent(context, PlaybackService::class.java).setAction(PlaybackService.ACTION_CANCEL_SLEEP_TIMER))
            return
        }
        setSleepTimerDeadline(System.currentTimeMillis() + minutes * 60_000L)
    }

    private fun setSleepTimerDeadline(deadline: Long) {
        val context = getApplication<Application>()
        if (deadline <= System.currentTimeMillis()) return
        context.getSharedPreferences("melora_settings", Context.MODE_PRIVATE).edit()
            .putLong("sleep_timer_deadline", deadline).apply()
        context.startService(
            Intent(context, PlaybackService::class.java)
                .setAction(PlaybackService.ACTION_SET_SLEEP_TIMER)
                .putExtra(PlaybackService.EXTRA_SLEEP_TIMER_DEADLINE, deadline),
        )
        sleepTimerJob?.cancel()
        sleepTimerJob = viewModelScope.launch {
            while (isActive) {
                sleepTimerRemainingMs = (deadline - System.currentTimeMillis()).coerceAtLeast(0L)
                if (sleepTimerRemainingMs == 0L) {
                    context.getSharedPreferences("melora_settings", Context.MODE_PRIVATE).edit()
                        .remove("sleep_timer_deadline").apply()
                    break
                }
                delay(1_000L)
            }
        }
    }

    private fun restoreSleepTimer() {
        val deadline = getApplication<Application>()
            .getSharedPreferences("melora_settings", Context.MODE_PRIVATE)
            .getLong("sleep_timer_deadline", 0L)
        if (deadline <= System.currentTimeMillis()) return
        setSleepTimerDeadline(deadline)
    }

    private fun outputTypeName(type: Int) = when (type) {
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Phone speaker"
        AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "Earpiece"
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired headphones"
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER -> "Bluetooth audio"
        else -> "Audio output"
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
        searching = true
        searchJob = viewModelScope.launch {
            delay(250) // debounce short enough to keep typing responsive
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

    fun clearSearch() {
        searchJob?.cancel()
        query = ""
        results = emptyList()
        searching = false
    }

    fun showLibraryMessage() {
        message = "Open Library to create a playlist"
    }

    fun selectAccentColor(index: Int) {
        if (index !in MeloraAccentOptions.indices) return
        accentColorIndex = index
        getApplication<Application>().getSharedPreferences("melora_settings", Context.MODE_PRIVATE)
            .edit().putInt("accent_color", index).apply()
    }

    fun applyPlaybackSpeed(speed: Float) {
        val normalized = speed.coerceIn(0.5f, 2f)
        playbackSpeed = normalized
        getApplication<Application>().getSharedPreferences("melora_settings", Context.MODE_PRIVATE)
            .edit().putFloat("playback_speed", normalized).apply()
        controller?.setPlaybackParameters(PlaybackParameters(normalized))
    }

    fun checkForUpdates() {
        if (checkingUpdates) return
        viewModelScope.launch {
            checkingUpdates = true
            updateMessage = "Checking for updates…"
            availableUpdate = null
            updateBannerDismissed = false
            try {
                val update = withContext(Dispatchers.IO) {
                    val connection = URL("https://api.github.com/repos/Sharon-ctl/Melora-inHand/releases/latest")
                        .openConnection() as HttpURLConnection
                    connection.connectTimeout = 12_000
                    connection.readTimeout = 12_000
                    connection.setRequestProperty("Accept", "application/vnd.github+json")
                    connection.setRequestProperty("User-Agent", "Melora-inHand-Android")
                    try {
                        if (connection.responseCode !in 200..299) error("GitHub returned HTTP ${connection.responseCode}")
                        val release = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                        val tag = release.optString("tag_name")
                        val versionComparison = compareVersionTags(tag, BuildConfig.VERSION_NAME)
                            ?: error("The latest release has an invalid version tag")
                        if (versionComparison <= 0) return@withContext null
                        val assets = release.optJSONArray("assets") ?: JSONArray()
                        val apk = (0 until assets.length()).map { assets.getJSONObject(it) }
                            .firstOrNull { it.optString("name") == "Melora-inHand.apk" }
                            ?: error("The latest release does not include an APK")
                        val downloadUrl = apk.optString("browser_download_url")
                        val uri = URI(downloadUrl)
                        if (uri.scheme != "https" || uri.host != "github.com" ||
                            !uri.path.startsWith("/Sharon-ctl/Melora-inHand/releases/download/")
                        ) error("The release APK URL is not trusted")
                        AppUpdate(
                            tag = tag,
                            versionName = tag.removePrefix("v"),
                            downloadUrl = downloadUrl,
                            releaseUrl = release.optString("html_url"),
                            notes = release.optString("body").trim(),
                        )
                    } finally {
                        connection.disconnect()
                    }
                }
                availableUpdate = update
                updateBannerDismissed = update?.let { dismissedUpdateTag() == it.tag } ?: false
                updateMessage = if (update == null) "You’re up to date (version ${BuildConfig.VERSION_NAME})." else "Version ${update.versionName} is ready to install."
            } catch (e: Exception) {
                updateMessage = "Couldn’t check for updates. Check your connection and try again."
            } finally {
                checkingUpdates = false
            }
        }
    }

    fun dismissUpdateBanner() {
        val update = availableUpdate ?: return
        updateBannerDismissed = true
        getApplication<Application>()
            .getSharedPreferences("melora_settings", Context.MODE_PRIVATE)
            .edit().putString("dismissed_update_tag", update.tag).apply()
    }

    private fun dismissedUpdateTag(): String? = getApplication<Application>()
        .getSharedPreferences("melora_settings", Context.MODE_PRIVATE)
        .getString("dismissed_update_tag", null)

    fun loadLyrics(track: TrackInfo) {
        if (lyricsLoadingTrackId == track.id) return
        lyricsJob?.cancel()
        lyricsLoading = false
        lyricsLoadingTrackId = null
        lyrics = null
        lyricsMessage = ""
        lyricsCache.remove(track.id)?.let { cached ->
            lyricsCache[track.id] = cached
            lyrics = cached
            lyricsMessage = if (cached.isInstrumental) "Instrumental track" else ""
            return
        }
        lyricsLoadingTrackId = track.id
        lyricsLoading = true
        lyricsJob = viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) { fetchLyrics(track) }
                if (result != null) {
                    lyricsCache[track.id] = result
                    while (lyricsCache.size > MAX_LYRICS_CACHE_SIZE) {
                        lyricsCache.remove(lyricsCache.keys.first())
                    }
                }
                lyrics = result
                lyricsMessage = when {
                    result == null -> "Lyrics aren’t available for this song."
                    result.isInstrumental -> "Instrumental track"
                    else -> ""
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                lyricsMessage = "Lyrics couldn’t be loaded. Check your connection and try again."
            } finally {
                if (isActive && lyricsLoadingTrackId == track.id) {
                    lyricsLoadingTrackId = null
                    lyricsLoading = false
                }
            }
        }
    }

    private fun fetchLyrics(track: TrackInfo): TrackLyrics? {
        val exactUrl = buildString {
            append("https://lrclib.net/api/get?track_name=${Uri.encode(track.title)}")
            append("&artist_name=${Uri.encode(track.artist)}")
            track.durationSecs?.let { append("&duration=$it") }
        }
        val exact = requestLyrics(exactUrl)
        val result = exact ?: searchLyrics(track)
        return result?.let { parseLyricsResult(track, it) }
    }

    private fun searchLyrics(track: TrackInfo): JSONObject? {
        val url = "https://lrclib.net/api/search?track_name=${Uri.encode(track.title)}&artist_name=${Uri.encode(track.artist)}"
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", LYRICS_USER_AGENT)
        }
        try {
            if (connection.responseCode !in 200..299) return null
            val matches = JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
            val title = normalizeLyricsText(track.title)
            val artist = normalizeLyricsText(track.artist)
            return (0 until matches.length()).mapNotNull { matches.optJSONObject(it) }
                .filter { record ->
                    val candidateTitle = normalizeLyricsText(record.optString("trackName"))
                    val candidateArtist = normalizeLyricsText(record.optString("artistName"))
                    candidateTitle == title && (
                        artist.isBlank() ||
                            (candidateArtist.isNotBlank() &&
                                (candidateArtist.contains(artist) || artist.contains(candidateArtist)))
                        )
                }
                .minByOrNull { record ->
                    val duration = record.optDouble("duration", -1.0)
                    val trackDurationSecs = track.durationSecs?.toDouble()
                    if (duration >= 0 && trackDurationSecs != null) kotlin.math.abs(duration - trackDurationSecs) else 0.0
                }
        } finally {
            connection.disconnect()
        }
    }

    private fun requestLyrics(url: String): JSONObject? {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", LYRICS_USER_AGENT)
        }
        try {
            val status = connection.responseCode
            if (status == HttpURLConnection.HTTP_NOT_FOUND) return null
            if (status !in 200..299) throw java.io.IOException("LRCLIB returned HTTP $status")
            return JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    private fun parseLyricsResult(track: TrackInfo, record: JSONObject): TrackLyrics? {
        if (record.optBoolean("instrumental")) return TrackLyrics(track.id, emptyList(), false, isInstrumental = true)
        val syncedText = record.optString("syncedLyrics").takeIf(String::isNotBlank)
        val timed = syncedText?.let(::parseTimedLyrics).orEmpty()
        if (timed.isNotEmpty()) return TrackLyrics(track.id, timed, isSynced = true)
        val plainText = record.optString("plainLyrics").takeIf(String::isNotBlank) ?: return null
        val lines = plainText.lineSequence().map(String::trim).filter(String::isNotBlank)
            .map { LyricLine(null, it) }.toList()
        return TrackLyrics(track.id, lines, isSynced = false)
    }

    private fun normalizeLyricsText(value: String): String = value.lowercase().replace(Regex("[^\\p{L}\\p{N}]"), "")

    fun downloadAndInstallUpdate() {
        val update = availableUpdate ?: return
        val context = getApplication<Application>()
        if (!context.packageManager.canRequestPackageInstalls()) {
            waitingForInstallPermission = true
            updateMessage = "Allow Melora to install APK updates, then return here."
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            return
        }
        queueUpdateDownload(update)
    }

    fun onHostResume() {
        val preferences = getApplication<Application>().getSharedPreferences("melora_settings", Context.MODE_PRIVATE)
        preferences.getString("update_install_status", null)?.let { status ->
            updateMessage = status
            preferences.edit().remove("update_install_status").apply()
        }
        if (!waitingForInstallPermission) {
            resumePendingUpdateDownload()
            connectController()
            return
        }
        waitingForInstallPermission = false
        if (getApplication<Application>().packageManager.canRequestPackageInstalls()) {
            availableUpdate?.let(::queueUpdateDownload)
        } else {
            updateMessage = "Install permission is still off. Enable it to continue."
        }
    }

    fun cancelUpdateDownload() {
        updateDownloadJob?.cancel()
        if (updateDownloadId >= 0L) removeDownloadedUpdate(
            getApplication<Application>().getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager,
            updateDownloadId,
        )
        downloadingUpdate = false
        updateDownloadProgress = 0f
        updateMessage = "Update download cancelled."
    }

    private fun queueUpdateDownload(update: AppUpdate) {
        if (downloadingUpdate) return
        val context = getApplication<Application>()
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val request = DownloadManager.Request(Uri.parse(update.downloadUrl))
            .setTitle("Melora ${update.versionName}")
            .setDescription("Downloading the update APK")
            .setMimeType("application/vnd.android.package-archive")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, "Melora-${update.tag}.apk")
        val downloadId = manager.enqueue(request)
        updateDownloadId = downloadId
        context.getSharedPreferences("melora_settings", Context.MODE_PRIVATE).edit()
            .putLong(UPDATE_DOWNLOAD_ID_KEY, downloadId).apply()
        downloadingUpdate = true
        updateDownloadProgress = 0f
        updateMessage = "Downloading version ${update.versionName}…"
        monitorUpdateDownload(manager, downloadId)
    }

    private fun resumePendingUpdateDownload() {
        if (downloadingUpdate || updateDownloadId >= 0L) return
        val context = getApplication<Application>()
        val id = context.getSharedPreferences("melora_settings", Context.MODE_PRIVATE)
            .getLong(UPDATE_DOWNLOAD_ID_KEY, -1L)
        if (id < 0L) return
        updateDownloadId = id
        updateMessage = "Resuming update download…"
        monitorUpdateDownload(context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager, id)
    }

    private fun monitorUpdateDownload(manager: DownloadManager, downloadId: Long) {
        updateDownloadJob?.cancel()
        downloadingUpdate = true
        updateDownloadJob = viewModelScope.launch {
            while (isActive) {
                val status = withContext(Dispatchers.IO) {
                    val cursor = manager.query(DownloadManager.Query().setFilterById(downloadId))
                    cursor.use {
                        if (it == null || !it.moveToFirst()) return@withContext null
                        val result = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                        val total = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                        val downloaded = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                        Triple(result, downloaded, total)
                    }
                }
                if (status == null) {
                    removeDownloadedUpdate(manager, downloadId)
                    downloadingUpdate = false
                    updateMessage = "The update download could not be found. Try again."
                    return@launch
                }
                if (status.third > 0) updateDownloadProgress = status.second.toFloat() / status.third.toFloat()
                when (status.first) {
                    DownloadManager.STATUS_SUCCESSFUL -> {
                        downloadingUpdate = false
                        updateMessage = "Download complete. Opening Android installer…"
                        installDownloadedUpdate(manager, downloadId)
                        return@launch
                    }
                    DownloadManager.STATUS_FAILED -> {
                        removeDownloadedUpdate(manager, downloadId)
                        downloadingUpdate = false
                        updateMessage = "Download failed. Check your connection and try again."
                        return@launch
                    }
                }
                delay(500)
            }
        }
    }

    private fun installDownloadedUpdate(manager: DownloadManager, id: Long) {
        val context = getApplication<Application>()
        val apkUri = manager.getUriForDownloadedFile(id)
        if (apkUri == null) {
            removeDownloadedUpdate(manager, id)
            updateMessage = "The downloaded APK could not be opened. Download it again."
            return
        }
        updateDownloadJob?.cancel()
        updateMessage = "Preparing the update for Android…"
        viewModelScope.launch {
            var staged: StagedInstall? = null
            try {
                withContext(Dispatchers.IO) { staged = stageUpdate(manager, id, apkUri) }
                val prepared = staged ?: error("The update installer session could not be created")
                stopPlaybackForInstaller()
                updateMessage = "Playback is paused while Android installs the update. Follow the installer prompts."
                val callback = Intent(context, UpdateInstallReceiver::class.java)
                    .setAction(UpdateInstallReceiver.ACTION_INSTALL_STATUS)
                    .setData(Uri.parse("melora://install/${prepared.sessionId}"))
                val pending = PendingIntent.getBroadcast(
                    context,
                    prepared.sessionId,
                    callback,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                )
                prepared.installer.openSession(prepared.sessionId).use { it.commit(pending.intentSender) }
                staged = null // PackageInstaller owns the committed session.
                // PackageInstaller has copied the APK into its private session.
                // Remove DownloadManager's copy now, even if the installer UI is pending.
                removeDownloadedUpdate(manager, id)
            } catch (e: Exception) {
                staged?.let { runCatching { it.installer.abandonSession(it.sessionId) } }
                removeDownloadedUpdate(manager, id)
                updateMessage = "Android couldn’t install this update: ${e.message ?: "try downloading it again"}."
            }
        }
    }

    private fun removeDownloadedUpdate(manager: DownloadManager, id: Long) {
        runCatching { manager.remove(id) }
        if (updateDownloadId == id) updateDownloadId = -1L
        getApplication<Application>().getSharedPreferences("melora_settings", Context.MODE_PRIVATE)
            .edit().remove(UPDATE_DOWNLOAD_ID_KEY).apply()
    }

    private suspend fun stageUpdate(manager: DownloadManager, id: Long, apkUri: Uri): StagedInstall {
        val context = getApplication<Application>()
        val size = manager.query(DownloadManager.Query().setFilterById(id)).use { cursor ->
            if (cursor != null && cursor.moveToFirst()) {
                cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            } else -1L
        }
        require(size in 1..MAX_UPDATE_APK_BYTES) { "Update APK has an unexpected size" }
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(size)
        }
        val sessionId = installer.createSession(params)
        try {
            installer.openSession(sessionId).use { session ->
                val input = context.contentResolver.openInputStream(apkUri)
                    ?: error("Downloaded APK is not readable")
                input.use { source ->
                    session.openWrite("base.apk", 0L, size).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var copied = 0L
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val count = source.read(buffer)
                            if (count < 0) break
                            copied += count
                            require(copied <= MAX_UPDATE_APK_BYTES) { "Update APK exceeded the size limit" }
                            output.write(buffer, 0, count)
                        }
                        require(copied == size) { "Downloaded APK was incomplete" }
                        session.fsync(output)
                    }
                }
            }
        } catch (e: Exception) {
            installer.abandonSession(sessionId)
            throw e
        }
        return StagedInstall(installer, sessionId)
    }

    private fun stopPlaybackForInstaller() {
        autoplayEnabled = false
        cancelAutoplayRequest()
        controllerFuture?.cancel(true)
        controllerFuture = null
        controller?.let { c ->
            persistPlayback(c)
            c.pause()
            persistPlayback(c)
            c.removeListener(listener)
            c.release()
        }
        controller = null
        getApplication<Application>().stopService(Intent(getApplication(), PlaybackService::class.java))
        playing = false
        buffering = false
    }

    private fun compareVersionTags(tag: String, currentVersion: String): Int? {
        val versionPattern = Regex("^v?(\\d+)\\.(\\d+)\\.(\\d+)$")
        val latest = versionPattern.matchEntire(tag)?.groupValues ?: return null
        val current = versionPattern.matchEntire(currentVersion)?.groupValues ?: return null
        for (index in 1..3) {
            val latestPart = latest[index].toIntOrNull() ?: return null
            val currentPart = current[index].toIntOrNull() ?: return null
            val comparison = latestPart.compareTo(currentPart)
            if (comparison != 0) return comparison
        }
        return 0
    }

    private companion object {
        const val MAX_UPDATE_APK_BYTES = 150L * 1024L * 1024L
        const val MAX_LIBRARY_IMPORT_CHARS = 8 * 1024 * 1024
        const val MAX_LYRICS_CACHE_SIZE = 32
        const val MAX_RECENT_TRACKS = 500
        const val UPDATE_DOWNLOAD_ID_KEY = "update_download_id"
        const val LYRICS_USER_AGENT = "Melora-inHand Android music player"
    }

    private data class StagedInstall(val installer: PackageInstaller, val sessionId: Int)

    private fun loadRecommendations() {
        recommendationJob?.cancel()
        val query = recommendationQuery
        recommendationJob = viewModelScope.launch {
            loadingRecommendations = true
            try {
                recommendations = withContext(Dispatchers.IO) { engine.search(query) }
            } catch (_: MeloraException) {
                // Keep the home screen useful if the service is temporarily offline.
            } finally {
                if (isActive) loadingRecommendations = false
            }
        }
    }

    fun searchRecommendations(query: String) {
        recommendationQuery = query.trim().ifBlank { "popular songs" }
        loadRecommendations()
    }

    fun refreshRecommendations() {
        if (!loadingRecommendations) loadRecommendations()
    }

    fun isLiked(id: String): Boolean = likedTracks.any { it.id == id }

    fun toggleLiked(track: TrackInfo) {
        val removing = isLiked(track.id)
        likedTracks = if (removing) likedTracks.filterNot { it.id == track.id }
        else listOf(track) + likedTracks
        saveLibrary()
        loadSimilarSongs()
        message = if (removing) "Removed from liked songs" else "Added to liked songs"
    }

    private fun loadSimilarSongs() {
        similarJob?.cancel()
        val liked = likedTracks.take(3)
        if (liked.isEmpty()) {
            similarTracks = emptyList()
            return
        }
        similarJob = viewModelScope.launch {
            similarTracks = withContext(Dispatchers.IO) {
                val likedIds = likedTracks.mapTo(mutableSetOf()) { it.id }
                val seen = likedIds.toMutableSet()
                buildList {
                    liked.forEach { track ->
                        val similar = runCatching { engine.upNext(track.id) }.getOrDefault(emptyList())
                        similar.forEach { candidate ->
                            if (seen.add(candidate.id)) add(candidate)
                        }
                    }
                }.take(12)
            }
        }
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
        message = "Created $clean"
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

    fun renamePlaylist(oldName: String, newName: String) {
        val clean = newName.trim()
        if (clean.isBlank() || oldName !in playlists) return
        if (clean != oldName && playlists.keys.any { it.equals(clean, ignoreCase = true) }) {
            message = "A playlist with that name already exists"
            return
        }
        val reordered = linkedMapOf<String, List<TrackInfo>>()
        playlists.forEach { (name, tracks) -> reordered[if (name == oldName) clean else name] = tracks }
        playlists = reordered
        saveLibrary()
        message = "Renamed playlist to $clean"
    }

    fun movePlaylistTrack(name: String, from: Int, to: Int) {
        val tracks = playlists[name].orEmpty()
        if (from !in tracks.indices || to !in tracks.indices || from == to) return
        val moved = tracks.toMutableList().apply { add(to, removeAt(from)) }
        playlists = playlists + (name to moved)
        saveLibrary()
    }

    fun addLocalFiles(uris: List<Uri>) {
        val currentIds = localTracks.mapTo(mutableSetOf()) { it.id }
        val added = uris.mapNotNull { uri ->
            val id = "local:$uri"
            if (!currentIds.add(id)) return@mapNotNull null
            val displayName = runCatching {
                getApplication<Application>().contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
                }
            }.getOrNull()
            TrackInfo(
                id = id,
                title = displayName?.substringBeforeLast('.', displayName)?.ifBlank { displayName } ?: "Audio track",
                artist = "On this device",
                durationSecs = null,
                artUrl = "",
            )
        }
        if (added.isNotEmpty()) {
            localTracks = localTracks + added
            saveLibrary()
            message = "Added ${added.size} local ${if (added.size == 1) "track" else "tracks"}"
        }
    }

    fun removeLocalTrack(track: TrackInfo) {
        localTracks = localTracks.filterNot { it.id == track.id }
        playlists = playlists.mapValues { (_, tracks) -> tracks.filterNot { it.id == track.id } }
        saveLibrary()
    }

    fun exportLibrary(uri: Uri) {
        runCatching {
            val stream = getApplication<Application>().contentResolver.openOutputStream(uri)
                ?: error("Could not open the export destination")
            stream.bufferedWriter(Charsets.UTF_8).use { it.write(libraryJson().toString(2)) }
            message = "Library exported"
        }.onFailure { message = "Could not export library: ${it.message ?: "storage error"}" }
    }

    fun importLibrary(uri: Uri) {
        runCatching {
            val text = readLibraryFile(uri)
            val root = JSONObject(text)
            require(root.optInt("formatVersion", 1) in 1..2) { "Unsupported library file version" }
            val importedLikes = decodeTracks(root.optJSONArray("liked")?.toString())
            val importedPlaylists = decodePlaylists(root.optJSONObject("playlists"))
            val importedRecent = decodeTracks(root.optJSONArray("recent")?.toString()).take(MAX_RECENT_TRACKS)
            val importedLocal = decodeTracks(root.optJSONArray("local")?.toString())
            likedTracks = importedLikes
            playlists = importedPlaylists
            recentTracks = importedRecent
            localTracks = importedLocal
            saveLibrary()
            message = "Library imported"
        }.onFailure { message = "Could not import library: ${it.message ?: "invalid file"}" }
    }

    private fun libraryJson() = JSONObject()
        .put("formatVersion", 2)
        .put("liked", encodeTracks(likedTracks))
        .put("playlists", JSONObject().apply { playlists.forEach { (name, tracks) -> put(name, encodeTracks(tracks)) } })
        .put("recent", encodeTracks(recentTracks))
        .put("local", encodeTracks(localTracks))

    private fun readLibraryFile(uri: Uri): String {
        val input = getApplication<Application>().contentResolver.openInputStream(uri)
            ?: error("Could not read the selected file")
        return input.bufferedReader(Charsets.UTF_8).use { reader ->
            val text = StringBuilder()
            val buffer = CharArray(8_192)
            while (true) {
                val read = reader.read(buffer)
                if (read < 0) break
                require(text.length + read <= MAX_LIBRARY_IMPORT_CHARS) { "Library file is too large" }
                text.append(buffer, 0, read)
            }
            text.toString()
        }
    }

    private fun loadPlaybackDiagnostics() {
        val file = AtomicFile(File(getApplication<Application>().filesDir, "melora_diagnostics.json"))
        playbackDiagnostics = runCatching {
            val array = org.json.JSONArray(file.openRead().bufferedReader().use { it.readText() })
            List(array.length()) { i ->
                val row = array.getJSONObject(i)
                PlaybackDiagnostic(row.optLong("time"), row.optString("title"), row.optString("code"), row.optString("detail"))
            }
        }.getOrDefault(emptyList())
    }

    private fun reportPlaybackError(error: PlaybackException) {
        val title = controller?.currentMediaItem?.mediaMetadata?.title?.toString().orEmpty().ifBlank { "This song" }
        val causes = generateSequence<Throwable>(error) { it.cause }.mapNotNull { it.message }.filter { it.isNotBlank() }.toList()
        val causeText = causes.firstOrNull { it.contains("can't play", ignoreCase = true) }
            ?: causes.firstOrNull { it.contains("timeout", ignoreCase = true) || it.contains("network", ignoreCase = true) }
            ?: causes.firstOrNull().orEmpty()
        val detail = when {
            causeText.contains("can't play this:", ignoreCase = true) -> {
                val reason = causeText.substringAfter(':').trim().substringBefore('\n')
                "This track isn't available${reason.takeIf { it.isNotBlank() }?.let { ": $it"}.orEmpty()}"
            }
            causeText.contains("timeout", ignoreCase = true) || causeText.contains("network", ignoreCase = true) -> "Check your internet connection and try again."
            causeText.contains("stream lookup failed", ignoreCase = true) -> "The streaming service couldn't find an audio stream. Try again later."
            error.errorCodeName.contains("NETWORK", ignoreCase = true) -> "Check your internet connection and try again."
            error.errorCodeName.contains("DECODING", ignoreCase = true) -> "This audio format could not be decoded."
            else -> "Playback stopped. Tap Play to retry."
        }
        message = "$title: $detail"
        val safeDetail = (causeText.ifBlank { detail })
            .replace(Regex("https?://[^\\s]+"), "[stream URL]")
            .take(300)
        playbackDiagnostics = (listOf(PlaybackDiagnostic(System.currentTimeMillis(), title, error.errorCodeName, safeDetail)) + playbackDiagnostics).take(30)
        persistPlaybackDiagnostics()
    }

    fun clearPlaybackDiagnostics() {
        playbackDiagnostics = emptyList()
        persistPlaybackDiagnostics()
        message = "Playback diagnostics cleared"
    }

    private fun persistPlaybackDiagnostics() {
        val file = AtomicFile(File(getApplication<Application>().filesDir, "melora_diagnostics.json"))
        val stream = runCatching { file.startWrite() }.getOrNull() ?: return
        runCatching {
            val array = JSONArray().apply {
                playbackDiagnostics.forEach { entry ->
                    put(JSONObject().put("time", entry.timestampMs).put("title", entry.title).put("code", entry.code).put("detail", entry.detail))
                }
            }
            stream.write(array.toString().toByteArray(Charsets.UTF_8))
            file.finishWrite(stream)
        }.onFailure { file.failWrite(stream) }
    }

    private fun loadLibrary() {
        val data = dataFile()
        if (data.baseFile.exists()) {
            runCatching {
                val root = JSONObject(data.openRead().bufferedReader().use { it.readText() })
                likedTracks = decodeTracks(root.optJSONArray("liked")?.toString())
                playlists = decodePlaylists(root.optJSONObject("playlists"))
                val savedRecent = decodeTracks(root.optJSONArray("recent")?.toString())
                recentTracks = savedRecent.take(MAX_RECENT_TRACKS)
                localTracks = decodeTracks(root.optJSONArray("local")?.toString())
                if (savedRecent.size > MAX_RECENT_TRACKS) saveLibrary()
            }.onFailure { libraryStorageError = "Saved library could not be read. The file was kept so it can be recovered." }
            return
        }
        val prefs = getApplication<Application>().getSharedPreferences("melora_library", Context.MODE_PRIVATE)
        likedTracks = decodeTracks(prefs.getString("liked", null))
        val encoded = prefs.getString("playlists", null)
        runCatching {
            playlists = decodePlaylists(encoded?.let(::JSONObject))
        }
        saveLibrary()
    }

    private fun saveLibrary() {
        val encodedPlaylists = JSONObject()
        playlists.forEach { (name, tracks) -> encodedPlaylists.put(name, encodeTracks(tracks)) }
        val root = JSONObject().put("version", 2).put("liked", encodeTracks(likedTracks))
            .put("playlists", encodedPlaylists).put("recent", encodeTracks(recentTracks))
            .put("local", encodeTracks(localTracks))
        val result = runCatching {
            val data = dataFile()
            val stream = data.startWrite()
            try {
                stream.write(root.toString().toByteArray(Charsets.UTF_8))
                data.finishWrite(stream)
            } catch (error: Exception) {
                data.failWrite(stream)
                throw error
            }
        }
        libraryStorageError = result.exceptionOrNull()?.let { "Library could not be saved: ${it.message ?: "storage error"}" }
        if (result.isSuccess) {
            val context = getApplication<Application>()
            context.sendBroadcast(Intent(PlaybackService.ACTION_LIBRARY_CHANGED).setPackage(context.packageName))
        }
    }

    private fun dataFile() = AtomicFile(File(getApplication<Application>().filesDir, "melora_data.json"))

    private fun decodePlaylists(source: JSONObject?): Map<String, List<TrackInfo>> = source?.let {
        buildMap {
            source.keys().forEach { name ->
                val value = source.opt(name)
                put(name, decodeTracks(if (value is JSONArray) value.toString() else value?.toString()))
            }
        }
    }.orEmpty()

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

    /** Starts [t]. Suggestions are prepared in memory and enter the queue only at track end. */
    fun play(t: TrackInfo) {
        val c = controller ?: return
        autoplayEnabled = true
        autoplaySessionIds.clear()
        autoplaySessionSongs.clear()
        priorityQueueIds.clear()
        cancelAutoplayRequest()
        c.setMediaItem(t.toItem())
        c.prepare()
        c.play()
        prefetchAutoplay(t.id)
    }

    /** Plays a saved playlist in its own order, without YouTube autoplay tracks. */
    fun playCollection(tracks: List<TrackInfo>, startIndex: Int = 0) {
        val c = controller ?: return
        if (tracks.isEmpty()) return
        autoplayEnabled = false
        autoplaySessionIds.clear()
        autoplaySessionSongs.clear()
        cancelAutoplayRequest()
        priorityQueueIds.clear()
        val items = tracks.map { it.toItem() }
        val index = startIndex.coerceIn(items.indices)
        c.setMediaItems(items, index, 0L)
        c.prepare()
        c.play()
    }

    private fun prefetchAutoplay(videoId: String) {
        if (!autoplayEnabled || autoplayCandidateForId == videoId || autoplayRequestForId == videoId) return
        cancelAutoplayRequest()
        val generation = autoplayGeneration
        val currentItem = controller?.currentMediaItem?.takeIf { it.mediaId == videoId }
        val excludedIds = recentTracks.mapTo(mutableSetOf()) { it.id }.apply {
            addAll(autoplaySessionIds)
            add(videoId)
            controller?.let { player ->
                repeat(player.mediaItemCount) { index -> add(player.getMediaItemAt(index).mediaId) }
            }
        }
        val excludedSongs = recentTracks.mapNotNullTo(mutableSetOf(), ::autoplayTrackKey).apply {
            addAll(autoplaySessionSongs)
            currentItem?.toTrackInfo()?.let { autoplayTrackKey(it)?.let(::add) }
            controller?.let { player ->
                repeat(player.mediaItemCount) { index ->
                    player.getMediaItemAt(index).toTrackInfo()?.let { autoplayTrackKey(it)?.let(::add) }
                }
            }
        }
        autoplayRequestForId = videoId
        autoplayJob = viewModelScope.launch {
            try {
                val next = withContext(Dispatchers.IO) {
                    findFreshAutoplayCandidate(videoId, currentItem, excludedIds, excludedSongs)
                }
                val c = controller ?: return@launch
                if (generation == autoplayGeneration && autoplayEnabled && c.currentMediaItem?.mediaId == videoId) {
                    autoplayCandidateForId = videoId
                    autoplayCandidate = next
                    if (next != null && autoplaySkipRequestedForId == videoId && !hasQueuedNextItem(c)) {
                        startAutoplayTrack(c, videoId, next, requireEnded = false)
                    } else if (next != null && c.playbackState == Player.STATE_ENDED && !hasQueuedNextItem(c)) {
                        startAutoplayTrack(c, videoId, next, requireEnded = true)
                    } else if (next != null && !hasQueuedNextItem(c)) {
                        // Put the prefetched item in the real Media3 timeline so
                        // Android enables Next in the notification and lock screen.
                        c.addMediaItem(next.toItem())
                    } else if (next == null && autoplaySkipRequestedForId == videoId) {
                        autoplaySkipRequestedForId = null
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: MeloraException) {
                // Keep the current playback intact if suggestion lookup fails.
                if (autoplaySkipRequestedForId == videoId) autoplaySkipRequestedForId = null
            } finally {
                if (generation == autoplayGeneration) {
                    autoplayJob = null
                    autoplayRequestForId = null
                    val c = controller
                    val currentId = c?.currentMediaItem?.mediaId
                    if (autoplayEnabled && currentId != null && currentId != videoId && c != null &&
                        c.playbackState == Player.STATE_ENDED && !hasQueuedNextItem(c)
                    ) {
                        prefetchAutoplay(currentId)
                    }
                }
            }
        }
    }

    private suspend fun findFreshAutoplayCandidate(
        videoId: String,
        currentItem: MediaItem?,
        excludedIds: Set<String>,
        excludedSongs: Set<String>,
    ): TrackInfo? {
        fun fresh(track: TrackInfo) = track.id != videoId && track.id !in excludedIds &&
            autoplayTrackKey(track)?.let { it !in excludedSongs } != false
        fun choose(tracks: List<TrackInfo>) = tracks.firstOrNull(::fresh)

        val upNext = try {
            engine.upNext(videoId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: MeloraException) {
            emptyList()
        }
        choose(upNext)?.let { return it }

        val artist = currentItem?.mediaMetadata?.artist?.toString().orEmpty().trim()
        val title = currentItem?.mediaMetadata?.title?.toString().orEmpty().trim()
        val queries = listOf(
            artist.takeIf { it.isNotBlank() }?.let { "$it songs" },
            title.takeIf { it.isNotBlank() && artist.isNotBlank() }?.let { "$it $artist" },
            "popular songs",
        ).filterNotNull().distinct()
        for (query in queries) {
            val results = try {
                engine.search(query)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: MeloraException) {
                emptyList()
            }
            choose(results)?.let { return it }
        }
        return null
    }

    private fun autoplayTrackKey(track: TrackInfo): String? {
        fun normalize(value: String): String = value.lowercase()
            .replace(Regex("\\s*[-–—]\\s*(official\\s*)?(audio|video|lyrics?|visuali[sz]er|topic)\\b.*$"), "")
            .replace(Regex("\\((official\\s*)?(audio|video|lyrics?|visuali[sz]er|remaster(ed)?[^)]*)\\)"), "")
            .replace(Regex("[^\\p{L}\\p{N}]"), "")
        val title = normalize(track.title)
        val artist = normalize(track.artist.replace(Regex("\\b(feat(uring)?|ft)\\b.*$", RegexOption.IGNORE_CASE), ""))
        return title.takeIf(String::isNotBlank)?.let { "$it|$artist" }
    }

    private fun startAutoplayTrack(
        player: Player,
        videoId: String,
        track: TrackInfo,
        requireEnded: Boolean,
    ) {
        if (!autoplayEnabled || (requireEnded && player.playbackState != Player.STATE_ENDED) ||
            player.currentMediaItem?.mediaId != videoId || hasQueuedNextItem(player)
        ) return

        autoplayCandidate = null
        autoplayCandidateForId = null
        autoplaySkipRequestedForId = null
        val nextIndex = player.mediaItemCount
        player.addMediaItem(track.toItem())
        player.seekToDefaultPosition(nextIndex)
        player.play()
    }

    private fun hasQueuedNextItem(player: Player): Boolean =
        player.currentMediaItemIndex >= 0 && player.currentMediaItemIndex < player.mediaItemCount - 1

    private fun rememberRecentlyPlayed(track: TrackInfo) {
        recentTracks = (listOf(track) + recentTracks.filterNot { it.id == track.id }).take(MAX_RECENT_TRACKS)
        saveLibrary()
    }

    private fun cancelAutoplayRequest() {
        autoplayGeneration++
        autoplayJob?.cancel()
        autoplayJob = null
        autoplayRequestForId = null
        autoplayCandidateForId = null
        autoplayCandidate = null
        autoplaySkipRequestedForId = null
    }

    fun playNext(t: TrackInfo) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) {
            play(t)
            return
        }
        autoplayEnabled = true
        c.addMediaItem(playNextInsertionIndex(c), t.toItem())
        priorityQueueIds.add(t.id)
    }

    fun enqueue(t: TrackInfo) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) {
            play(t)
        } else {
            // Adding a manual item should extend a single-track or playlist
            // session with autoplay once the user's queue has finished.
            autoplayEnabled = true
            val candidateIndex = autoplayCandidate?.id?.let { candidateId ->
                (c.currentMediaItemIndex + 1 until c.mediaItemCount)
                    .firstOrNull { c.getMediaItemAt(it).mediaId == candidateId }
            } ?: c.mediaItemCount
            c.addMediaItem(candidateIndex, t.toItem())
        }
    }

    private fun playNextInsertionIndex(player: Player): Int {
        val firstUpcomingIndex = (player.currentMediaItemIndex + 1).coerceAtLeast(0)
        val candidateId = autoplayCandidate?.id
        val candidateIndex = if (candidateId == null) player.mediaItemCount else {
            (firstUpcomingIndex until player.mediaItemCount)
                .firstOrNull { player.getMediaItemAt(it).mediaId == candidateId }
                ?: player.mediaItemCount
        }
        val lastPriorityIndex = (firstUpcomingIndex until candidateIndex)
            .lastOrNull { player.getMediaItemAt(it).mediaId in priorityQueueIds }
        return (lastPriorityIndex?.plus(1) ?: firstUpcomingIndex).coerceAtMost(candidateIndex)
    }

    fun togglePlay() {
        val c = controller ?: return
        if (c.playWhenReady && c.playbackState != Player.STATE_ENDED) {
            c.pause()
        } else {
            when (c.playbackState) {
                Player.STATE_IDLE -> c.prepare()
                Player.STATE_ENDED -> {
                    c.seekToDefaultPosition()
                    c.prepare()
                }
            }
            c.play()
        }
    }

    fun next() {
        val c = controller ?: return
        if (hasQueuedNextItem(c)) {
            c.seekToNextMediaItem()
            return
        }
        if (!autoplayEnabled) return
        val id = c.currentMediaItem?.mediaId ?: return
        if (autoplayCandidateForId == id && autoplayCandidate != null) {
            startAutoplayTrack(c, id, autoplayCandidate!!, requireEnded = false)
            return
        }
        autoplayCandidateForId = null
        autoplayCandidate = null
        autoplaySkipRequestedForId = id
        if (autoplayRequestForId != id) prefetchAutoplay(id)
    }

    fun previous() = controller?.seekToPrevious() ?: Unit

    val canGoPrevious: Boolean
        get() = queueIndex > 0 || (current != null && positionMs > 3_000L)

    fun seekTo(ms: Long) {
        controller?.seekTo(ms)
        positionMs = ms
    }

    fun skipTo(index: Int) {
        controller?.seekToDefaultPosition(index)
        controller?.play()
    }

    fun removeFromQueue(index: Int) {
        val c = controller ?: return
        if (index !in 0 until c.mediaItemCount) return
        val removedId = c.getMediaItemAt(index).mediaId
        c.removeMediaItem(index)
        priorityQueueIds.remove(removedId)
        if (autoplayCandidate?.id == removedId) {
            autoplayCandidate = null
            autoplayCandidateForId = null
            c.currentMediaItem?.mediaId?.let(::prefetchAutoplay)
        }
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
        cleared = true
        controllerFuture?.cancel(false)
        controllerFuture = null
        autoplayEnabled = false
        autoplaySessionIds.clear()
        autoplaySessionSongs.clear()
        cancelAutoplayRequest()
        persistCurrentPlayback()
        controller?.removeListener(listener)
        controller?.release()
        controller = null
        lyricsJob?.cancel()
        lyricsCache.clear()
    }
}

private fun MediaItem.toTrackInfo(): TrackInfo? {
    val metadata = mediaMetadata
    if (mediaId.isBlank()) return null
    return TrackInfo(
        id = mediaId,
        title = metadata.title?.toString().orEmpty(),
        artist = metadata.artist?.toString().orEmpty(),
        durationSecs = metadata.durationMs?.takeIf { it > 0L }?.div(1000L)?.toUInt(),
        artUrl = metadata.artworkUri?.toString().orEmpty(),
    )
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
    val builder = MediaItem.Builder().setMediaId(id).setMediaMetadata(meta.build())
    if (id.startsWith("local:")) builder.setUri(Uri.parse(id.removePrefix("local:")))
    return builder.build()
}

private fun MeloraException.reason(): String = when (this) {
    is MeloraException.Failed -> reason
    is MeloraException.Unplayable -> reason
}
