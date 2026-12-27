package com.irisvr.player.vr

/**
 * Tunable headset lens/display profile.
 *
 * Values are intentionally easy to adjust for different phone/headset combinations.
 */
data class HeadsetProfile(
    val name: String,
    val fovDegrees: Float,
    val interLensDistanceMm: Float,
    val distortionK1: Float,
    val distortionK2: Float,
    val screenScale: Float,
    val verticalFlipLeft: Boolean,
    val verticalFlipRight: Boolean,
)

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
