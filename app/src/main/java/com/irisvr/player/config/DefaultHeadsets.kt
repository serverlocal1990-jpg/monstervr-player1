package com.irisvr.player.config

import com.irisvr.player.vr.HeadsetProfile

/**
 * Hardcoded headset fallbacks. The app opens directly with a working profile
 * (no setup wizard / no QR scan).
 */
object DefaultHeadsets {
    /**
     * Default profile for a Redmi Note 9 Pro Max mounted in an Irusu MonsterVR headset.
     * Tune these values to match your exact unit and comfort.
     */
    val IRUSU_MONSTER_VR = HeadsetProfile(
        name = "Irusu Monster VR",
        fovDegrees = 95f,
        interLensDistanceMm = 62f,
        distortionK1 = 0.22f,
        distortionK2 = 0.24f,
        screenScale = 1.02f,
        verticalFlipLeft = false,
        verticalFlipRight = false,
    )
}
