package com.example.rig

import android.graphics.Bitmap
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.opengl.GLUtils
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Bloom via OpenGL ES 2.0 offscreen: ambil area terang, blur dua arah, baca balik ke Bitmap.
 * Satu konteks EGL per thread (preview, ekspor, thumbnail). Konteks EGL sebelumnya dipulihkan.
 * Mengembalikan null bila GPU gagal, sehingga scene tetap tergambar tanpa glow.
 */
internal object GpuBloom {
    private val local = ThreadLocal<Engine>()
    @Volatile private var unavailable = false

    fun process(source: Bitmap, brightOnly: Boolean = true): Bitmap? {
        if (unavailable) return null
        val prevDisplay = EGL14.eglGetCurrentDisplay()
        val prevContext = EGL14.eglGetCurrentContext()
        val prevDraw = EGL14.eglGetCurrentSurface(EGL14.EGL_DRAW)
        val prevRead = EGL14.eglGetCurrentSurface(EGL14.EGL_READ)
        var engine: Engine? = null
        return try {
            engine = local.get() ?: Engine().also { local.set(it) }
            engine.run(source, brightOnly)
        } catch (e: RuntimeException) {
            Log.w("GpuBloom", "Glow GPU dinonaktifkan", e)
            unavailable = true
            null
        } finally {
            if (prevContext != EGL14.EGL_NO_CONTEXT) {
                EGL14.eglMakeCurrent(prevDisplay, prevDraw, prevRead, prevContext)
            } else {
                engine?.release()
            }
        }
    }

    private class Engine {
        private val display: EGLDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        private val context: EGLContext
        private val surface: EGLSurface
        private val program: Int
        private val textures = IntArray(3) // 0 = sumber, 1 & 2 = target ping-pong
        private val fbos = IntArray(2)
        private var width = 0
        private var height = 0
        private val outputs = arrayOfNulls<Bitmap>(8)
        private var outputIndex = 0
        private var pixels: ByteBuffer? = null
        private val quad = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer()
            .apply { put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)); position(0) }

        init {
            check(EGL14.eglInitialize(display, IntArray(1), 0, IntArray(1), 0)) { "eglInitialize" }
            val configs = arrayOfNulls<EGLConfig>(1)
            val attribs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_NONE,
            )
            val count = IntArray(1)
            check(EGL14.eglChooseConfig(display, attribs, 0, configs, 0, 1, count, 0) && count[0] > 0) { "eglChooseConfig" }
            context = EGL14.eglCreateContext(
                display, configs[0], EGL14.EGL_NO_CONTEXT,
                intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0,
            )
            check(context != EGL14.EGL_NO_CONTEXT) { "eglCreateContext" }
            surface = EGL14.eglCreatePbufferSurface(
                display, configs[0], intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0,
            )
            check(surface != EGL14.EGL_NO_SURFACE) { "eglCreatePbufferSurface" }
            makeCurrent()

            program = GLES20.glCreateProgram()
            GLES20.glAttachShader(program, compile(GLES20.GL_VERTEX_SHADER, VERTEX))
            GLES20.glAttachShader(program, compile(GLES20.GL_FRAGMENT_SHADER, FRAGMENT))
            GLES20.glLinkProgram(program)
            val status = IntArray(1)
            GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, status, 0)
            check(status[0] != 0) { "link: " + GLES20.glGetProgramInfoLog(program) }
            GLES20.glGenTextures(3, textures, 0)
            GLES20.glGenFramebuffers(2, fbos, 0)
        }

        private fun makeCurrent() =
            check(EGL14.eglMakeCurrent(display, surface, surface, context)) { "eglMakeCurrent" }

        /** Lepas konteks dari thread ini tanpa menghancurkannya. */
        fun release() {
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        }

        private fun compile(type: Int, code: String): Int {
            val shader = GLES20.glCreateShader(type)
            GLES20.glShaderSource(shader, code)
            GLES20.glCompileShader(shader)
            val status = IntArray(1)
            GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
            check(status[0] != 0) { "shader: " + GLES20.glGetShaderInfoLog(shader) }
            return shader
        }

        private fun setupTexture(id: Int) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        }

        private fun resize(w: Int, h: Int) {
            if (w == width && h == height) return
            for (i in 0..1) {
                setupTexture(textures[i + 1])
                GLES20.glTexImage2D(
                    GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0,
                    GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null,
                )
                GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbos[i])
                GLES20.glFramebufferTexture2D(
                    GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0,
                    GLES20.GL_TEXTURE_2D, textures[i + 1], 0,
                )
                check(
                    GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) == GLES20.GL_FRAMEBUFFER_COMPLETE,
                ) { "framebuffer" }
            }
            for (i in outputs.indices) outputs[i] = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            pixels = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder())
            width = w
            height = h
        }

        fun run(source: Bitmap, brightOnly: Boolean): Bitmap {
            makeCurrent()
            resize(source.width, source.height)
            setupTexture(textures[0])
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, source, 0)

            GLES20.glViewport(0, 0, width, height)
            GLES20.glUseProgram(program)
            val pos = GLES20.glGetAttribLocation(program, "aPos")
            val step = GLES20.glGetUniformLocation(program, "uStep")
            val threshold = GLES20.glGetUniformLocation(program, "uThreshold")
            GLES20.glEnableVertexAttribArray(pos)
            GLES20.glVertexAttribPointer(pos, 2, GLES20.GL_FLOAT, false, 0, quad)

            // Pass: H (ambil terang), V, H, V. Hasil akhir berada di fbos[1].
            var input = textures[0]
            for (pass in 0 until 4) {
                val target = pass % 2
                GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbos[target])
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, input)
                val spread = if (pass < 2) 1.5f else 3f
                if (target == 0) {
                    GLES20.glUniform2f(step, spread / width, 0f)
                } else {
                    GLES20.glUniform2f(step, 0f, spread / height)
                }
                GLES20.glUniform1f(threshold, if (pass == 0 && brightOnly) 1f else 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
                input = textures[target + 1]
            }

            val buffer = checkNotNull(pixels)
            buffer.position(0)
            GLES20.glReadPixels(0, 0, width, height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buffer)
            check(GLES20.glGetError() == GLES20.GL_NO_ERROR) { "glError" }
            buffer.position(0)
            // Dua bitmap bergantian agar dua scene dalam satu frame transisi tidak saling menimpa.
            outputIndex = (outputIndex + 1) % outputs.size
            return checkNotNull(outputs[outputIndex]).also { it.copyPixelsFromBuffer(buffer) }
        }
    }

    private const val VERTEX = """
        attribute vec2 aPos;
        varying vec2 vUv;
        void main() {
            vUv = aPos * 0.5 + 0.5;
            gl_Position = vec4(aPos, 0.0, 1.0);
        }
    """

    private const val FRAGMENT = """
        precision mediump float;
        uniform sampler2D uTex;
        uniform vec2 uStep;
        uniform float uThreshold;
        varying vec2 vUv;
        vec3 tap(float i) {
            vec3 c = texture2D(uTex, vUv + uStep * i).rgb;
            float lum = dot(c, vec3(0.299, 0.587, 0.114));
            return mix(c, c * smoothstep(0.68, 0.95, lum), uThreshold);
        }
        void main() {
            vec3 sum = tap(0.0) * 0.227;
            sum += (tap(-1.0) + tap(1.0)) * 0.1945;
            sum += (tap(-2.0) + tap(2.0)) * 0.1216;
            sum += (tap(-3.0) + tap(3.0)) * 0.054;
            sum += (tap(-4.0) + tap(4.0)) * 0.0162;
            gl_FragColor = vec4(sum, 1.0);
        }
    """
}
