package app.melora.inhand

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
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

    override fun onCreate() {
        super.onCreate()
        val streams = (application as MeloraApp).streams

        val http = DefaultHttpDataSource.Factory()
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)
            .setAllowCrossProtocolRedirects(true)

        // melora://track/<videoId> becomes the real stream URL at load time.
        val resolving = ResolvingDataSource.Factory(
            http,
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

        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this).build().apply {
                setSmallIcon(R.drawable.ic_notification)
            },
        )
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        // Keep the session and its paused media item alive after the activity is swiped away.
        // The notification's Play action must still have a prepared player to control.
        if (player == null || player.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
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
                it.buildUpon()
                    .setUri("$SCHEME://track/${it.mediaId}")
                    .setMimeType(MimeTypes.AUDIO_MP4)
                    .build()
            }
            return Futures.immediateFuture(ImmutableList.copyOf(playable))
        }

        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            isForPlayback: Boolean,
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
            val item = MediaItem.Builder()
                .setMediaId(id)
                .setUri("$SCHEME://track/$id")
                .setMimeType(MimeTypes.AUDIO_MP4)
                .setMediaMetadata(metadata)
                .build()
            val position = prefs.getLong("position", 0L).coerceAtLeast(0L)
            return Futures.immediateFuture(MediaSession.MediaItemsWithStartPosition(listOf(item), 0, position))
        }
    }

    private companion object {
        const val SCHEME = "melora"
    }
}
