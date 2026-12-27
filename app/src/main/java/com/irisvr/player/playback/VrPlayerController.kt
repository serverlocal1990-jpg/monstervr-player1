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
     * Creates the player against the GL-provided [surface], prepares [uri] and starts
     * playback. Call once, after the GL render surface has been created.
     */
    fun start(uri: Uri, surface: Surface) {
        val exo = player ?: ExoPlayer.Builder(appContext).build().also { created ->
            created.setVideoSurface(surface)
            created.addListener(listener)
            player = created
        }
        currentUri = uri
        exo.setMediaItem(buildMediaItem(uri))
        val resumePosition = prefs.getLong(positionKey(uri), 0L)
        if (resumePosition > 0) {
            exo.seekTo(resumePosition)
        }
        exo.prepare()
        exo.playWhenReady = true
    }

    /** Pauses playback and persists the position (call from Activity.onStop). */
    fun pause() {
        val exo = player ?: return
        savePosition(exo.currentPosition, exo.duration)
        exo.playWhenReady = false
    }

    /** Releases the player and persists the position (call from Activity.onDestroy). */
    fun release() {
        val exo = player ?: return
        savePosition(exo.currentPosition, exo.duration)
        exo.release()
        player = null
    }

    private fun savePosition(positionMs: Long, durationMs: Long) {
        if (positionMs < MIN_SAVED_POSITION_MS) return
        // Do not resume an almost-finished video from its last few seconds.
        if (durationMs != C.TIME_UNSET && durationMs > 0 &&
            positionMs > durationMs - NEAR_END_SKIP_MS
        ) {
            return
        }
        val uri = currentUri ?: return
        prefs.edit().putLong(positionKey(uri), positionMs).apply()
    }

    private fun buildMediaItem(uri: Uri): MediaItem {
        val builder = MediaItem.Builder().setUri(uri)
        val path = (uri.lastPathSegment ?: "").lowercase()
        if (path.endsWith(".m3u8") || path.endsWith(".m3u")) {
            builder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }
        return builder.build()
    }

    private fun positionKey(uri: Uri): String = "pos:$uri"

    companion object {
        private const val PREFS_NAME = "playback_state"
        private const val MIN_SAVED_POSITION_MS = 5_000L
        private const val NEAR_END_SKIP_MS = 5_000L
    }
}
