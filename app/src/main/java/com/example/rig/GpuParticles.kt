package com.example.rig

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import android.util.Log
import com.example.model.ComicVfx
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.random.Random

/**
 * Ribuan partikel via OpenGL ES 2.0 offscreen. Posisi dihitung di vertex shader
 * hanya dari waktu, sehingga pratinjau dan ekspor hasilnya sama.
 */
internal object GpuParticles {
    private const val MAX_SIDE = 720f
    private val kinds = listOf(
        Triple(ComicVfx.GPU_SMOKE, 1, 260),
        Triple(ComicVfx.GPU_FIRE, 2, 900),
        Triple(ComicVfx.GPU_DUST, 3, 700),
        Triple(ComicVfx.GPU_RAIN, 0, 2500),
    )
    private val local = ThreadLocal<Engine>()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    @Volatile private var unavailable = false

    fun draw(canvas: Canvas, w: Float, h: Float, vfx: List<ComicVfx>, timeSec: Float) {
        if (unavailable || w < 1f || h < 1f) return
        val active = kinds.filter { it.first in vfx }
        if (active.isEmpty()) return
        val ratio = (MAX_SIDE / max(w, h)).coerceAtMost(1f)
        val bw = (w * ratio).toInt().coerceAtLeast(1)
        val bh = (h * ratio).toInt().coerceAtLeast(1)

        val prevDisplay = EGL14.eglGetCurrentDisplay()
        val prevContext = EGL14.eglGetCurrentContext()
        val prevDraw = EGL14.eglGetCurrentSurface(EGL14.EGL_DRAW)
        val prevRead = EGL14.eglGetCurrentSurface(EGL14.EGL_READ)
        var engine: Engine? = null
        try {
            engine = local.get() ?: Engine().also { local.set(it) }
            val result = engine.run(bw, bh, active.map { it.second to it.third }, timeSec)
            canvas.drawBitmap(result, null, RectF(0f, 0f, w, h), paint)
        } catch (e: RuntimeException) {
            Log.w("GpuParticles", "Partikel GPU dinonaktifkan", e)
            unavailable = true
        } finally {
            if (prevContext != EGL14.EGL_NO_CONTEXT) {
                EGL14.eglMakeCurrent(prevDisplay, prevDraw, prevRead, prevContext)
            } else {
                engine?.release()
            }
        }
    }

    private class Target(val w: Int, val h: Int) {
        val fbo = IntArray(1)
        val texture = IntArray(1)
        val pixels: ByteBuffer = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder())
        val outputs = Array(4) { Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888) }
        var index = 0

        init {
            GLES20.glGenTextures(1, texture, 0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture[0])
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexImage2D(
                GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0,
                GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null,
            )
            GLES20.glGenFramebuffers(1, fbo, 0)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo[0])
            GLES20.glFramebufferTexture2D(
                GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, texture[0], 0,
            )
            check(GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) == GLES20.GL_FRAMEBUFFER_COMPLETE) { "framebuffer" }
        }
    }

    private class Engine {
        private val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        private val context: android.opengl.EGLContext
        private val surface: android.opengl.EGLSurface
        private val program: Int
        // Satu target per ukuran (panggung, kartu pratinjau, ekspor)
        private val targets = HashMap<Long, Target>()
        private val seeds = ByteBuffer.allocateDirect(2500 * 16).order(ByteOrder.nativeOrder())
            .asFloatBuffer().apply {
                val rnd = Random(7)
                repeat(2500 * 4) { put(rnd.nextFloat()) }
                position(0)
            }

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
        }

        private fun makeCurrent() =
            check(EGL14.eglMakeCurrent(display, surface, surface, context)) { "eglMakeCurrent" }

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

        fun run(w: Int, h: Int, passes: List<Pair<Int, Int>>, timeSec: Float): Bitmap {
            makeCurrent()
            val target = targets.getOrPut(w.toLong() shl 32 or h.toLong()) { Target(w, h) }
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, target.fbo[0])
            GLES20.glViewport(0, 0, w, h)
            GLES20.glClearColor(0f, 0f, 0f, 0f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glUseProgram(program)
            val seed = GLES20.glGetAttribLocation(program, "aSeed")
            GLES20.glEnableVertexAttribArray(seed)
            GLES20.glVertexAttribPointer(seed, 4, GLES20.GL_FLOAT, false, 0, seeds)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uTime"), timeSec)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uScale"), max(w, h) / 720f)
            val type = GLES20.glGetUniformLocation(program, "uType")
            for ((kind, count) in passes) {
                GLES20.glUniform1i(type, kind)
                GLES20.glDrawArrays(GLES20.GL_POINTS, 0, count)
            }
            target.pixels.position(0)
            GLES20.glReadPixels(0, 0, w, h, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, target.pixels)
            check(GLES20.glGetError() == GLES20.GL_NO_ERROR) { "glError" }
            target.pixels.position(0)
            target.index = (target.index + 1) % target.outputs.size
            return target.outputs[target.index].also { it.copyPixelsFromBuffer(target.pixels) }
        }
    }

    // p.y = 0 di atas; baris pertama glReadPixels menjadi baris teratas Bitmap.
    private const val VERTEX = """
        attribute vec4 aSeed;
        uniform float uTime;
        uniform float uScale;
        uniform mediump int uType;
        varying float vAlpha;
        varying float vLife;
        void main() {
            vec2 p;
            float size;
            float life = 0.0;
            if (uType == 0) {
                float y = fract(aSeed.y + uTime * (0.9 + aSeed.z * 0.6));
                p = vec2(fract(aSeed.x - y * 0.12), y * 1.1 - 0.05);
                size = 14.0 + aSeed.w * 16.0;
                vAlpha = 0.25 + aSeed.z * 0.35;
            } else if (uType == 1) {
                life = fract(aSeed.y + uTime * (0.08 + aSeed.z * 0.06));
                p = vec2(aSeed.x + sin(uTime * 0.6 + aSeed.w * 6.28) * 0.08 * life, 1.05 - life * 0.9);
                size = 24.0 + life * 40.0;
                vAlpha = 0.22 * sin(life * 3.14159);
            } else if (uType == 2) {
                life = fract(aSeed.y + uTime * (0.6 + aSeed.z * 0.6));
                p = vec2(aSeed.x + sin(uTime * 4.0 + aSeed.w * 6.28) * 0.025 * life,
                         1.02 - life * (0.12 + aSeed.w * 0.22));
                size = (1.0 - life) * 38.0 + 4.0;
                vAlpha = (1.0 - life) * 0.7;
            } else {
                p = vec2(fract(aSeed.x + uTime * 0.01 * (aSeed.z - 0.3)),
                         fract(aSeed.y + sin(uTime * 0.3 + aSeed.w * 6.28) * 0.03 + uTime * 0.008));
                size = 2.0 + aSeed.z * 5.0;
                vAlpha = 0.25 + 0.35 * abs(sin(uTime + aSeed.w * 6.28));
            }
            vLife = life;
            gl_PointSize = max(1.0, min(size * uScale, 64.0));
            gl_Position = vec4(p * 2.0 - 1.0, 0.0, 1.0);
        }
    """

    private const val FRAGMENT = """
        precision mediump float;
        uniform mediump int uType;
        varying float vAlpha;
        varying float vLife;
        void main() {
            vec2 c = gl_PointCoord - 0.5;
            vec3 color;
            float shape;
            if (uType == 0) {
                shape = 1.0 - smoothstep(0.02, 0.07, abs(c.x - c.y * 0.12));
                shape *= 1.0 - smoothstep(0.25, 0.5, abs(c.y));
                color = vec3(0.75, 0.85, 1.0);
            } else {
                shape = 1.0 - smoothstep(0.15, 0.5, length(c));
                if (uType == 1) color = vec3(0.72, 0.72, 0.76);
                else if (uType == 2) color = mix(vec3(1.0, 0.85, 0.3), vec3(0.9, 0.2, 0.05), vLife);
                else color = vec3(1.0, 0.92, 0.72);
            }
            float a = shape * vAlpha;
            gl_FragColor = vec4(color * a, a);
        }
    """
}
