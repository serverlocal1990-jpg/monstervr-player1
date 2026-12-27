package com.irisvr.player.playback

import android.net.Uri

/**
 * How the video source frame is interpreted and sampled per eye.
 */
enum class VrFormat {
    /** Detect from the video aspect ratio: wide frames are treated as SBS stereo. */
    AUTO,

    /** Side-by-side stereo frame; each eye renders its own half. */
    VR_180_SBS,

    /** Single full-frame 360 video; both eyes render the same frame with head-look panning. */
    VR_360_MONO,

    /** Regular flat 2D video. */
    FLAT_2D,
}

/**
 * Virtual screen geometry, which drives how much the head pans across the source.
 */
enum class ScreenShape {
    DEG_180,
    DEG_360,
    FLAT,
}

/**
 * Everything needed to start one playback session.
 */
data class PlaybackConfig(
    val uri: Uri,
    val vrEnabled: Boolean = true,
    val format: VrFormat = VrFormat.AUTO,
    val shape: ScreenShape = ScreenShape.DEG_180,
)

/**
 * True when this format should sample per-eye halves of a side-by-side source.
 * AUTO treats frames wider than ~2.9:1 as SBS (VR180 SBS is typically 3.5:1+,
 * equirect 360 mono is 2:1 and flat video is ~16:9).
 */
fun VrFormat.usesSbsSource(videoAspectRatio: Float): Boolean = when (this) {
    VrFormat.AUTO -> videoAspectRatio > 2.9f
    VrFormat.VR_180_SBS -> true
    VrFormat.VR_360_MONO -> false
    VrFormat.FLAT_2D -> false
}
