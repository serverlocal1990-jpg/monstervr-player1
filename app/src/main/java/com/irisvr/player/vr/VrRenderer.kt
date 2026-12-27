package com.irisvr.player.vr

import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.view.Surface
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Minimal original stereo renderer:
 * - draws the video texture to left/right viewports
 * - applies simple barrel distortion (k1, k2)
 * - applies per-eye vertical flip flags
 * - applies head-tracker yaw/pitch as UV offset
 */
class VrRenderer(
    private val profile: HeadsetProfile,
    private val headTracker: HeadTracker,
    private val onSurfaceReady: (Surface) -> Unit,
) : GLSurfaceView.Renderer {

    @Volatile
    var vrMode: Boolean = true

    @Volatile
    var frameAvailable: Boolean = false

    /**
     * Whether the source frame is side-by-side stereo (per-eye halves).
     * When false in VR mode, both eyes render the same full frame (360 mono / flat).
     */
    @Volatile
    var sbsSource: Boolean = true

    /** Whether to apply lens barrel distortion (on for headset VR, off for flat 2D viewing). */
    @Volatile
    var applyDistortion: Boolean = true

    /** Head-pan gains: fraction of the source UV range swept per radian of yaw/pitch. */
    @Volatile
    var panGainYaw: Float = 0.25f

    @Volatile
    var panGainPitch: Float = 0.15f

    private var program = 0
    private var aPosition = 0
    private var aTexCoord = 0
    private var uTexture = 0
    private var uScale = 0
    private var uK1 = 0
    private var uK2 = 0
    private var uOffset = 0
    private var uVFlip = 0
    private var uEyeOffsetX = 0
    private var uSbsHalf = 0

    private var textureId = 0
    private var surfaceTexture: SurfaceTexture? = null

    private lateinit var quadVertices: FloatBuffer
    private lateinit var quadTexCoords: FloatBuffer

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        program = createProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        aPosition = GLES20.glGetAttribLocation(program, "aPosition")
        aTexCoord = GLES20.glGetAttribLocation(program, "aTexCoord")
        uTexture = GLES20.glGetUniformLocation(program, "uTexture")
        uScale = GLES20.glGetUniformLocation(program, "uScale")
        uK1 = GLES20.glGetUniformLocation(program, "uK1")
        uK2 = GLES20.glGetUniformLocation(program, "uK2")
        uOffset = GLES20.glGetUniformLocation(program, "uOffset")
        uVFlip = GLES20.glGetUniformLocation(program, "uVFlip")
        uEyeOffsetX = GLES20.glGetUniformLocation(program, "uEyeOffsetX")
        uSbsHalf = GLES20.glGetUniformLocation(program, "uSbsHalf")

        quadVertices = createFloatBuffer(
            floatArrayOf(
                -1f, -1f,
                1f, -1f,
                -1f, 1f,
                1f, 1f,
            ),
        )
        quadTexCoords = createFloatBuffer(
            floatArrayOf(
                0f, 0f,
                1f, 0f,
                0f, 1f,
                1f, 1f,
            ),
        )

        val textures = IntArray(1)
        GLES20.glGenTextures(1, textures, 0)
        textureId = textures[0]
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

        surfaceTexture = SurfaceTexture(textureId).also { st ->
            st.setOnFrameAvailableListener { frameAvailable = true }
            onSurfaceReady(Surface(st))
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
    }

    override fun onDrawFrame(gl: GL10?) {
        val st = surfaceTexture ?: return
        if (frameAvailable) {
            st.updateTexImage()
            frameAvailable = false
        }

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        GLES20.glUseProgram(program)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)
        GLES20.glUniform1i(uTexture, 0)
        GLES20.glUniform1f(uScale, profile.screenScale)
        if (applyDistortion) {
            GLES20.glUniform1f(uK1, profile.distortionK1)
            GLES20.glUniform1f(uK2, profile.distortionK2)
        } else {
            GLES20.glUniform1f(uK1, 0f)
            GLES20.glUniform1f(uK2, 0f)
        }

        val yaw = (headTracker.yawOffsetRad / 3.14159f) * panGainYaw
        val pitch = (headTracker.pitchOffsetRad / 1.5708f) * panGainPitch
        GLES20.glUniform2f(uOffset, yaw, pitch)

        GLES20.glEnableVertexAttribArray(aPosition)
        GLES20.glVertexAttribPointer(aPosition, 2, GLES20.GL_FLOAT, false, 0, quadVertices)
        GLES20.glEnableVertexAttribArray(aTexCoord)
        GLES20.glVertexAttribPointer(aTexCoord, 2, GLES20.GL_FLOAT, false, 0, quadTexCoords)

        val viewport = IntArray(4)
        GLES20.glGetIntegerv(GLES20.GL_VIEWPORT, viewport, 0)
        val w = viewport[2]
        val h = viewport[3]

        if (vrMode) {
            val halfW = w / 2
            if (sbsSource) {
                val ipdShift = (profile.interLensDistanceMm / 200f) * 0.02f
                // Left eye (left half of SBS source)
                GLES20.glViewport(0, 0, halfW, h)
                GLES20.glUniform1f(uVFlip, if (profile.verticalFlipLeft) 1f else 0f)
                GLES20.glUniform1f(uEyeOffsetX, -ipdShift)
                GLES20.glUniform1f(uSbsHalf, -1f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
                // Right eye (right half of SBS source)
                GLES20.glViewport(halfW, 0, w - halfW, h)
                GLES20.glUniform1f(uVFlip, if (profile.verticalFlipRight) 1f else 0f)
                GLES20.glUniform1f(uEyeOffsetX, ipdShift)
                GLES20.glUniform1f(uSbsHalf, 1f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            } else {
                // Mono source: both eyes render the same full frame.
                GLES20.glViewport(0, 0, halfW, h)
                GLES20.glUniform1f(uVFlip, if (profile.verticalFlipLeft) 1f else 0f)
                GLES20.glUniform1f(uEyeOffsetX, 0f)
                GLES20.glUniform1f(uSbsHalf, 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
                GLES20.glViewport(halfW, 0, w - halfW, h)
                GLES20.glUniform1f(uVFlip, if (profile.verticalFlipRight) 1f else 0f)
                GLES20.glUniform1f(uEyeOffsetX, 0f)
                GLES20.glUniform1f(uSbsHalf, 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            }
            GLES20.glViewport(0, 0, w, h)
        } else {
            GLES20.glViewport(0, 0, w, h)
            GLES20.glUniform1f(uVFlip, 0f)
            GLES20.glUniform1f(uEyeOffsetX, 0f)
            GLES20.glUniform1f(uSbsHalf, 0f)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        }

        GLES20.glDisableVertexAttribArray(aPosition)
        GLES20.glDisableVertexAttribArray(aTexCoord)
    }

    fun release() {
        surfaceTexture?.release()
        surfaceTexture = null
        if (textureId != 0) {
            GLES20.glDeleteTextures(1, intArrayOf(textureId), 0)
            textureId = 0
        }
    }

    private fun createFloatBuffer(data: FloatArray): FloatBuffer {
        return ByteBuffer.allocateDirect(data.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(data)
                position(0)
            }
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            throw RuntimeException("Shader compile error: $log")
        }
        return shader
    }

    private fun createProgram(vertex: String, fragment: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertex)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragment)
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, vs)
        GLES20.glAttachShader(p, fs)
        GLES20.glLinkProgram(p)
        val status = IntArray(1)
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES20.glGetProgramInfoLog(p)
            GLES20.glDeleteProgram(p)
            throw RuntimeException("Program link error: $log")
        }
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        return p
    }

    companion object {
        private const val VERTEX_SHADER = """
            attribute vec2 aPosition;
            attribute vec2 aTexCoord;
            varying vec2 vTexCoord;
            void main() {
                vTexCoord = aTexCoord;
                gl_Position = vec4(aPosition, 0.0, 1.0);
            }
        """

        private const val FRAGMENT_SHADER = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            varying vec2 vTexCoord;
            uniform samplerExternalOES uTexture;
            uniform float uScale;
            uniform float uK1;
            uniform float uK2;
            uniform vec2 uOffset;
            uniform float uVFlip;
            uniform float uEyeOffsetX;
            uniform float uSbsHalf; // -1 = left half, +1 = right half, 0 = full frame

            void main() {
                vec2 uv = vTexCoord;
                // Select SBS half when in VR 2-eye mode.
                if (uSbsHalf < -0.5) {
                    uv.x = uv.x * 0.5;
                } else if (uSbsHalf > 0.5) {
                    uv.x = 0.5 + uv.x * 0.5;
                }
                if (uVFlip > 0.5) {
                    uv.y = 1.0 - uv.y;
                }
                // Map to [-1, 1], apply barrel distortion, then back to [0, 1].
                vec2 p = uv * 2.0 - 1.0;
                p.x += uEyeOffsetX;
                p += uOffset;
                float r2 = dot(p, p);
                float distorted = 1.0 + uK1 * r2 + uK2 * r2 * r2;
                vec2 d = p * distorted * (1.0 / uScale);
                vec2 srcUv = (d + 1.0) * 0.5;
                // Keep sampling inside the selected source half.
                vec2 minUv = vec2(0.0, 0.0);
                vec2 maxUv = vec2(1.0, 1.0);
                if (uSbsHalf < -0.5) { minUv.x = 0.0; maxUv.x = 0.5; }
                else if (uSbsHalf > 0.5) { minUv.x = 0.5; maxUv.x = 1.0; }
                if (srcUv.x < minUv.x || srcUv.x > maxUv.x || srcUv.y < minUv.y || srcUv.y > maxUv.y) {
                    gl_FragColor = vec4(0.0, 0.0, 0.0, 1.0);
                } else {
                    gl_FragColor = texture2D(uTexture, srcUv);
                }
            }
        """
    }
}
