package com.irisvr.player.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.IntentCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.irisvr.player.R
import com.irisvr.player.config.DefaultHeadsets
import com.irisvr.player.databinding.ActivityPlayerBinding
import com.irisvr.player.playback.PlaybackConfig
import com.irisvr.player.playback.ScreenShape
import com.irisvr.player.playback.VrFormat
import com.irisvr.player.playback.VrPlayerController
import com.irisvr.player.playback.usesSbsSource
import com.irisvr.player.vr.HeadTracker
import com.irisvr.player.vr.VrRenderer

/**
 * Fullscreen VR/2D player.
 *
 * - GLSurfaceView stereo rendering with the hardcoded Irusu MonsterVR profile
 * - One tap anywhere (or the Recenter button) resets the neutral forward direction
 * - VR 2-Eye / 2D toggle plus format (source sampling) and screen shape (head-pan) selectors
 * - Shows visible errors (Toast/banner) instead of silently finishing on bad input.
 */
open class VrPlayerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPlayerBinding
    private lateinit var headTracker: HeadTracker
    private lateinit var renderer: VrRenderer
    private val controller: VrPlayerController by lazy { VrPlayerController(applicationContext) }

    private var config: PlaybackConfig? = null
    private var lastVideoAspect: Float = DEFAULT_ASPECT

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPlayerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val uri = parseUri(intent?.getStringExtra(EXTRA_URI))
        if (uri == null) {
            showPlaybackError(getString(R.string.invalid_stream_uri))
            return
        }
        config = PlaybackConfig(
            uri = uri,
            vrEnabled = intent.getBooleanExtra(EXTRA_VR, true),
            format = IntentCompat.getSerializableExtra(intent, EXTRA_FORMAT, VrFormat::class.java)
                ?: VrFormat.AUTO,
            shape = IntentCompat.getSerializableExtra(intent, EXTRA_SHAPE, ScreenShape::class.java)
                ?: ScreenShape.DEG_180,
        )
        val cfg = config ?: return

        headTracker = HeadTracker(this)
        renderer = VrRenderer(
            profile = DefaultHeadsets.IRUSU_MONSTER_VR,
            headTracker = headTracker,
            onSurfaceReady = { surface ->
                runCatching { controller.start(cfg.uri, surface) }
                    .onFailure { showPlaybackError(it.message ?: getString(R.string.playback_error)) }
            },
        )

        binding.glSurface.apply {
            setEGLContextClientVersion(2)
            setEGLConfigChooser(8, 8, 8, 0, 0, 0)
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
            // One-tap gyro recenter: tapping the video resets the neutral direction.
            setOnClickListener { headTracker.recenter() }
        }

        applyConfig(cfg)

        controller.onVideoSizeChanged = { width, height ->
            if (width > 0 && height > 0) {
                lastVideoAspect = width.toFloat() / height.toFloat()
                applySourceMode()
            }
        }
        controller.onBufferingChanged = { buffering ->
            binding.bufferingText.visibility =
                if (buffering) android.view.View.VISIBLE else android.view.View.GONE
        }
        controller.onPlayerError = { message ->
            showPlaybackError(message)
        }

        binding.backButton.setOnClickListener { finish() }
        binding.recenterButton.setOnClickListener { headTracker.recenter() }
        binding.vrToggleButton.setOnClickListener {
            config = config?.copy(vrEnabled = !(config?.vrEnabled ?: true))
            applyConfig(config ?: return@setOnClickListener)
        }
        binding.formatButton.setOnClickListener { showFormatChooser() }
        binding.shapeButton.setOnClickListener { showShapeChooser() }
    }

    override fun onStart() {
        super.onStart()
        // The player is created when the GL surface becomes ready; resume only if it exists.
        controller.player?.playWhenReady = true
    }

    override fun onResume() {
        super.onResume()
        if (::headTracker.isInitialized) headTracker.start()
        if (::binding.isInitialized) binding.glSurface.onResume()
    }

    override fun onPause() {
        if (::binding.isInitialized) binding.glSurface.onPause()
        if (::headTracker.isInitialized) headTracker.stop()
        super.onPause()
    }

    override fun onStop() {
        controller.pause()
        super.onStop()
    }

    override fun onDestroy() {
        controller.release()
        super.onDestroy()
    }

    private fun parseUri(raw: String?): Uri? {
        if (raw.isNullOrBlank()) return null
        return runCatching { Uri.parse(raw) }.getOrNull()?.takeIf { !it.scheme.isNullOrBlank() }
    }

    private fun showPlaybackError(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        if (::binding.isInitialized) {
            binding.bufferingText.text = message
            binding.bufferingText.visibility = android.view.View.VISIBLE
        }
    }

    private fun applyConfig(cfg: PlaybackConfig) {
        renderer.vrMode = cfg.vrEnabled
        renderer.applyDistortion = cfg.vrEnabled
        when (cfg.shape) {
            ScreenShape.DEG_180 -> {
                renderer.panGainYaw = PAN_GAIN_YAW_180
                renderer.panGainPitch = PAN_GAIN_PITCH_180
            }
            ScreenShape.DEG_360 -> {
                renderer.panGainYaw = PAN_GAIN_YAW_360
                renderer.panGainPitch = PAN_GAIN_PITCH_360
            }
            ScreenShape.FLAT -> {
                renderer.panGainYaw = 0f
                renderer.panGainPitch = 0f
            }
        }
        applySourceMode()
        binding.vrToggleButton.setText(
            if (cfg.vrEnabled) R.string.mode_vr else R.string.mode_2d,
        )
    }

    /** Recomputes SBS vs mono sampling from the current format and (known) video aspect. */
    private fun applySourceMode() {
        val cfg = config ?: return
        renderer.sbsSource = cfg.format.usesSbsSource(lastVideoAspect)
    }

    private fun showFormatChooser() {
        val cfg = config ?: return
        val formats = VrFormat.entries
        val labels = formats.map(::formatLabel).toTypedArray()
        val selected = formats.indexOf(cfg.format)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.choose_format)
            .setSingleChoiceItems(labels, selected) { dialog, which ->
                config = cfg.copy(format = formats[which])
                applySourceMode()
                dialog.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showShapeChooser() {
        val cfg = config ?: return
        val shapes = ScreenShape.entries
        val labels = shapes.map(::shapeLabel).toTypedArray()
        val selected = shapes.indexOf(cfg.shape)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.choose_shape)
            .setSingleChoiceItems(labels, selected) { dialog, which ->
                config = cfg.copy(shape = shapes[which])
                applyConfig(config ?: return@setSingleChoiceItems)
                dialog.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun formatLabel(format: VrFormat): String = when (format) {
        VrFormat.AUTO -> getString(R.string.format_auto)
        VrFormat.VR_180_SBS -> getString(R.string.format_vr180_sbs)
        VrFormat.VR_360_MONO -> getString(R.string.format_360_mono)
        VrFormat.FLAT_2D -> getString(R.string.format_2d)
    }

    private fun shapeLabel(shape: ScreenShape): String = when (shape) {
        ScreenShape.DEG_180 -> getString(R.string.shape_180)
        ScreenShape.DEG_360 -> getString(R.string.shape_360)
        ScreenShape.FLAT -> getString(R.string.shape_flat)
    }

    companion object {
        private const val EXTRA_URI = "uri"
        private const val EXTRA_VR = "vr"
        private const val EXTRA_FORMAT = "format"
        private const val EXTRA_SHAPE = "shape"

        private const val DEFAULT_ASPECT = 16f / 9f
        private const val PAN_GAIN_YAW_180 = 0.25f
        private const val PAN_GAIN_PITCH_180 = 0.15f
        private const val PAN_GAIN_YAW_360 = 0.5f
        private const val PAN_GAIN_PITCH_360 = 0.3f

        fun start(context: Context, config: PlaybackConfig) {
            val intent = Intent(context, VrPlayerActivity::class.java).apply {
                putExtra(EXTRA_URI, config.uri.toString())
                putExtra(EXTRA_VR, config.vrEnabled)
                putExtra(EXTRA_FORMAT, config.format)
                putExtra(EXTRA_SHAPE, config.shape)
            }
            context.startActivity(intent)
        }
    }
}
