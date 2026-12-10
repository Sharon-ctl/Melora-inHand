package app.melora.inhand

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import java.io.IOException
import uniffi.melora_ffi.MeloraException

/**
 * Owns the player and the MediaSession.
 *
 * Every queue item carries full metadata (title, artist, square artwork,
 * duration). Android builds the notification and the lock-screen / quick
 * settings media card from that session, so no custom notification layout
 * is needed: on Android 13+ the system draws the cover full-bleed behind the
 * title, artist and play button.
 */
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private var retriedId: String? = null
    private val handler = Handler(Looper.getMainLooper())
    private var sleepTimerTask: Runnable? = null

    override fun onCreate() {
        super.onCreate()
        val streams = (application as MeloraApp).streams

        val http = DefaultHttpDataSource.Factory()
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)
            .setAllowCrossProtocolRedirects(true)

        // melora://track/<videoId> becomes the real stream URL at load time.
        val defaultDataSource = DefaultDataSource.Factory(this, http)
        val resolving = ResolvingDataSource.Factory(
            defaultDataSource,
            ResolvingDataSource.Resolver { spec ->
                if (spec.uri.scheme != SCHEME) {
                    spec
                } else {
                    val id = spec.uri.lastPathSegment ?: throw IOException("bad track uri")
                    val stream = try {
                        streams.resolve(id)
                    } catch (e: MeloraException.Unplayable) {
                        throw IOException("Can't play this: ${e.reason}", e)
                    } catch (e: MeloraException) {
                        throw IOException("Stream lookup failed", e)
                    }
                    // googlevideo wants the user agent that asked for the URL.
                    spec.buildUpon()
                        .setUri(Uri.parse(stream.url))
                        .setHttpRequestHeaders(spec.httpRequestHeaders + ("User-Agent" to stream.userAgent))
                        .build()
                }
            },
        )

        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(resolving))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        // A stream URL can go stale mid-song: look it up again and retry once.
        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                val id = player.currentMediaItem?.mediaId ?: return
                if (retriedId != id) {
                    retriedId = id
                    streams.invalidate(id)
                    player.prepare()
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (mediaItem?.mediaId != retriedId) retriedId = null
            }
        })

        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        session = MediaSession.Builder(this, player)
            .setSessionActivity(openApp)
            .setCallback(Callback())
            .build()

        getSharedPreferences("melora_settings", Context.MODE_PRIVATE)
            .getLong("sleep_timer_deadline", 0L)
            .takeIf { it > System.currentTimeMillis() }
            ?.let(::scheduleSleepTimer)

        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this).build().apply {
                setSmallIcon(R.drawable.ic_notification)
            },
        )
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    @OptIn(UnstableApi::class)
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SET_SLEEP_TIMER -> scheduleSleepTimer(intent.getLongExtra(EXTRA_SLEEP_TIMER_DEADLINE, 0L))
            ACTION_CANCEL_SLEEP_TIMER -> cancelSleepTimer()
            ACTION_SELECT_AUDIO_OUTPUT -> {
                val deviceId = intent.getIntExtra(EXTRA_AUDIO_DEVICE_ID, -1)
                val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
                val device = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                    .firstOrNull { it.id == deviceId }
                val player = session?.player as? ExoPlayer
                if (device != null) player?.setPreferredAudioDevice(device)
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun scheduleSleepTimer(deadline: Long) {
        cancelSleepTimer()
        if (deadline <= 0L) return
        val task = Runnable {
            if (System.currentTimeMillis() < deadline) {
                scheduleSleepTimer(deadline)
            } else {
                session?.player?.pause()
                persistPlaybackState()
                getSharedPreferences("melora_settings", Context.MODE_PRIVATE).edit().remove("sleep_timer_deadline").apply()
                sleepTimerTask = null
            }
        }
        sleepTimerTask = task
        handler.postDelayed(task, (deadline - System.currentTimeMillis()).coerceAtLeast(0L).coerceAtMost(60_000L))
    }

    private fun cancelSleepTimer() {
        sleepTimerTask?.let(handler::removeCallbacks)
        sleepTimerTask = null
    }

    private fun persistPlaybackState() {
        val item = session?.player?.currentMediaItem ?: return
        val metadata = item.mediaMetadata
        getSharedPreferences("melora_playback", Context.MODE_PRIVATE).edit()
            .putString("id", item.mediaId)
            .putString("title", metadata.title?.toString().orEmpty())
            .putString("artist", metadata.artist?.toString().orEmpty())
            .putString("art", metadata.artworkUri?.toString().orEmpty())
            .putLong("duration", metadata.durationMs?.coerceAtLeast(0L) ?: 0L)
            .putLong("position", session?.player?.currentPosition?.coerceAtLeast(0L) ?: 0L)
            .apply()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        // Keep the session and its paused media item alive after the activity is swiped away.
        // The notification's Play action must still have a prepared player to control.
        if (player == null || player.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        cancelSleepTimer()
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    @UnstableApi
    private inner class Callback : MediaSession.Callback {
        /** Controllers send ids and metadata only; the service decides how to play them. */
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> {
            val playable = mediaItems.map {
                if (it.localConfiguration?.uri?.scheme == "content") it
                else it.buildUpon()
                        .setUri("$SCHEME://track/${it.mediaId}")
                        .setMimeType(MimeTypes.AUDIO_MP4)
                        .build()
            }
            return Futures.immediateFuture(ImmutableList.copyOf(playable))
        }

        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val prefs = this@PlaybackService.getSharedPreferences("melora_playback", Context.MODE_PRIVATE)
            val id = prefs.getString("id", null)?.takeIf(String::isNotBlank)
                ?: return Futures.immediateFailedFuture(IllegalStateException("No song to resume"))
            val metadataBuilder = androidx.media3.common.MediaMetadata.Builder()
                .setTitle(prefs.getString("title", "").orEmpty())
                .setArtist(prefs.getString("artist", "").orEmpty())
                .setArtworkUri(Uri.parse(prefs.getString("art", "").orEmpty()))
                .setMediaType(androidx.media3.common.MediaMetadata.MEDIA_TYPE_MUSIC)
                .setIsPlayable(true)
            prefs.getLong("duration", 0L).takeIf { it > 0L }?.let(metadataBuilder::setDurationMs)
            val metadata = metadataBuilder.build()
            val itemBuilder = MediaItem.Builder()
                .setMediaId(id)
                .setUri(if (id.startsWith("local:")) Uri.parse(id.removePrefix("local:")) else Uri.parse("$SCHEME://track/$id"))
                .setMediaMetadata(metadata)
            if (!id.startsWith("local:")) itemBuilder.setMimeType(MimeTypes.AUDIO_MP4)
            val item = itemBuilder.build()
            val position = prefs.getLong("position", 0L).coerceAtLeast(0L)
            return Futures.immediateFuture(MediaSession.MediaItemsWithStartPosition(listOf(item), 0, position))
        }
    }

    companion object Actions {
        const val SCHEME = "melora"
        const val ACTION_SET_SLEEP_TIMER = "app.melora.inhand.action.SET_SLEEP_TIMER"
        const val ACTION_CANCEL_SLEEP_TIMER = "app.melora.inhand.action.CANCEL_SLEEP_TIMER"
        const val ACTION_SELECT_AUDIO_OUTPUT = "app.melora.inhand.action.SELECT_AUDIO_OUTPUT"
        const val EXTRA_SLEEP_TIMER_DEADLINE = "sleep_timer_deadline"
        const val EXTRA_AUDIO_DEVICE_ID = "audio_device_id"
    }
}
