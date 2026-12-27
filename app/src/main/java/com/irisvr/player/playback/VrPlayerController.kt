package com.irisvr.player.playback

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.view.Surface
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer

/**
 * Lifecycle-aware Media3 (ExoPlayer) controller.
 *
 * - Accepts local content URIs and network streams; `.m3u8` URLs are mapped to HLS.
 * - Persists the last playback position per URI so sessions resume where they left off.
 * - The owning Activity is expected to call [pause] from onStop and [release] from onDestroy.
 */
class VrPlayerController(context: Context) {

    private val appContext = context.applicationContext

    var player: ExoPlayer? = null
        private set

    /** Called with the decoded video size (0,0 when unknown); used for AUTO format detection. */
    var onVideoSizeChanged: ((width: Int, height: Int) -> Unit)? = null

    /** True while the player is buffering; false when ready, idle or ended. */
    var onBufferingChanged: ((buffering: Boolean) -> Unit)? = null

    /** Called with a short error label when playback fails. */
    var onPlayerError: ((message: String) -> Unit)? = null

    private val prefs: SharedPreferences by lazy {
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private var currentUri: Uri? = null

    private val listener = object : Player.Listener {
        override fun onVideoSizeChanged(videoSize: VideoSize) {
            onVideoSizeChanged?.invoke(videoSize.width, videoSize.height)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            onBufferingChanged?.invoke(playbackState == Player.STATE_BUFFERING)
        }

        override fun onPlayerError(error: PlaybackException) {
            onPlayerError?.invoke(error.errorCodeName)
        }
    }

    /**
     * Creates the player against the GL-provided [surface], prepares [config].uri and starts
     * playback. Call once after the GL surface is ready.
     */
    fun start(surface: Surface, config: PlaybackConfig) {
        currentUri = config.uri

        val exoPlayer = player ?: ExoPlayer.Builder(appContext).build().also { created ->
            created.addListener(listener)
            player = created
        }

        exoPlayer.setVideoSurface(surface)

        val uriString = config.uri.toString()
        val mediaItemBuilder = MediaItem.Builder().setUri(config.uri)
        if (uriString.substringBefore('?').endsWith(".m3u8", ignoreCase = true)) {
            mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }
        exoPlayer.setMediaItem(mediaItemBuilder.build())

        val savedPosition = prefs.getLong(positionKey(config.uri), C.TIME_UNSET)
        if (savedPosition != C.TIME_UNSET && savedPosition > 0L) {
            exoPlayer.seekTo(savedPosition)
        }

        exoPlayer.playWhenReady = true
        exoPlayer.prepare()
    }

    fun pause() {
        val exoPlayer = player ?: return
        saveCurrentPosition(exoPlayer)
        exoPlayer.pause()
    }

    fun release() {
        val exoPlayer = player ?: return
        saveCurrentPosition(exoPlayer)
        exoPlayer.removeListener(listener)
        exoPlayer.clearVideoSurface()
        exoPlayer.release()
        player = null
    }

    private fun saveCurrentPosition(exoPlayer: ExoPlayer) {
        val uri = currentUri ?: return
        val duration = exoPlayer.duration
        val position = exoPlayer.currentPosition
        if (position <= 0L) return

        val editor = prefs.edit()
        if (duration > 0L && position >= duration - 2_000L) {
            editor.remove(positionKey(uri))
        } else {
            editor.putLong(positionKey(uri), position)
        }
        editor.apply()
    }

    private fun positionKey(uri: Uri): String = "pos_${uri.toString().hashCode()}"

    companion object {
        private const val PREFS_NAME = "irisvr_playback_positions"
    }
}
