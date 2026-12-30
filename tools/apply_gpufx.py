import os

R = "app/src/main/java/com/example/rig/"

def baca(p):
    return open(p, encoding="utf-8").read()

def tulis(p, s):
    open(p, "w", encoding="utf-8").write(s)

def ganti(p, lama, baru):
    s = baca(p)
    assert s.count(lama) == 1, f"anchor tidak unik/hilang: {p}: {lama!r}"
    tulis(p, s.replace(lama, baru))

tulis(R + "GpuFx.kt", r'''package com.example.rig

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

/**
 * Efek bawaan versi shader GPU (OpenGL ES 2.0 offscreen). Hanya bergantung pada
 * waktu, sehingga pratinjau dan ekspor sama. Jika GPU gagal, [draw] bernilai
 * false dan pemanggil memakai gambar Canvas lama.
 */
internal object GpuFx {
    private const val MAX_SIDE = 720f

    /** Lapisan layar sebelum partikel; urutan ini juga urutan menggambar. */
    val SCREEN = listOf(
        ComicVfx.RAIN, ComicVfx.SNOW, ComicVfx.SPARKLE_FX, ComicVfx.CONFETTI, ComicVfx.VIGNETTE,
        ComicVfx.FIRE, ComicVfx.FOG, ComicVfx.LEAVES, ComicVfx.HEARTS, ComicVfx.BUBBLES,
        ComicVfx.LIGHTNING, ComicVfx.FLASH,
    )

    /** Lapisan paling atas. */
    val TOP = listOf(ComicVfx.SPOTLIGHT, ComicVfx.VHS)

    private val local = ThreadLocal<Engine>()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    @Volatile private var unavailable = false

    /** Menggambar [effects] ke persegi (left, top, w, h). */
    fun draw(
        canvas: Canvas, left: Float, top: Float, w: Float, h: Float,
        effects: List<ComicVfx>, timeSec: Float, zoom: Float = 1f, maxSide: Float = MAX_SIDE,
    ): Boolean {
        if (unavailable || w < 1f || h < 1f) return false
        if (effects.isEmpty()) return true
        val ratio = (maxSide / max(w, h)).coerceAtMost(1f)
        val bw = (w * ratio).toInt().coerceAtLeast(1)
        val bh = (h * ratio).toInt().coerceAtLeast(1)

        val prevDisplay = EGL14.eglGetCurrentDisplay()
        val prevContext = EGL14.eglGetCurrentContext()
        val prevDraw = EGL14.eglGetCurrentSurface(EGL14.EGL_DRAW)
        val prevRead = EGL14.eglGetCurrentSurface(EGL14.EGL_READ)
        var engine: Engine? = null
        return try {
            engine = local.get() ?: Engine().also { local.set(it) }
            val result = engine.run(bw, bh, effects, timeSec, zoom)
            canvas.drawBitmap(result, null, RectF(left, top, left + w, top + h), paint)
            true
        } catch (e: RuntimeException) {
            Log.w("GpuFx", "Efek GPU dinonaktifkan", e)
            unavailable = true
            false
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
        private val texture = IntArray(1)
        val pixels: ByteBuffer = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder())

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

    /** Bitmap bergiliran per ukuran + daftar efek, agar kartu pratinjau tidak saling menimpa. */
    private class Ring {
        val bitmaps = arrayOfNulls<Bitmap>(3)
        var index = 0
    }

    private class Engine {
        private val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        private val context: android.opengl.EGLContext
        private val surface: android.opengl.EGLSurface
        private val programs = HashMap<ComicVfx, Int>()
        private val targets = HashMap<Long, Target>()
        private val rings = object : LinkedHashMap<String, Ring>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Ring>?) = size > 48
        }
        private val quad = ByteBuffer.allocateDirect(8 * 4).order(ByteOrder.nativeOrder())
            .asFloatBuffer().apply {
                put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))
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
        }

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

        private fun program(effect: ComicVfx): Int = programs.getOrPut(effect) {
            val id = GLES20.glCreateProgram()
            GLES20.glAttachShader(id, compile(GLES20.GL_VERTEX_SHADER, VERTEX))
            GLES20.glAttachShader(id, compile(GLES20.GL_FRAGMENT_SHADER, HEADER + body(effect)))
            GLES20.glBindAttribLocation(id, 0, "aPos")
            GLES20.glLinkProgram(id)
            val status = IntArray(1)
            GLES20.glGetProgramiv(id, GLES20.GL_LINK_STATUS, status, 0)
            check(status[0] != 0) { "link: " + GLES20.glGetProgramInfoLog(id) }
            id
        }

        fun run(w: Int, h: Int, effects: List<ComicVfx>, timeSec: Float, zoom: Float): Bitmap {
            check(EGL14.eglMakeCurrent(display, surface, surface, context)) { "eglMakeCurrent" }
            val target = targets.getOrPut(w.toLong() shl 32 or h.toLong()) { Target(w, h) }
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, target.fbo[0])
            GLES20.glViewport(0, 0, w, h)
            GLES20.glClearColor(0f, 0f, 0f, 0f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glEnableVertexAttribArray(0)
            GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 0, quad)
            for (effect in effects) {
                val id = program(effect)
                GLES20.glUseProgram(id)
                GLES20.glUniform2f(GLES20.glGetUniformLocation(id, "uRes"), w.toFloat(), h.toFloat())
                GLES20.glUniform1f(GLES20.glGetUniformLocation(id, "uTime"), timeSec)
                GLES20.glUniform1f(GLES20.glGetUniformLocation(id, "uZoom"), zoom)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            }
            target.pixels.position(0)
            GLES20.glReadPixels(0, 0, w, h, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, target.pixels)
            check(GLES20.glGetError() == GLES20.GL_NO_ERROR) { "glError" }
            target.pixels.position(0)
            val ring = rings.getOrPut("$w x $h $effects") { Ring() }
            ring.index = (ring.index + 1) % ring.bitmaps.size
            val bitmap = ring.bitmaps[ring.index]
                ?: Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { ring.bitmaps[ring.index] = it }
            return bitmap.also { it.copyPixelsFromBuffer(target.pixels) }
        }
    }

    private fun body(effect: ComicVfx): String = when (effect) {
        ComicVfx.RAIN -> RAIN
        ComicVfx.SNOW -> SNOW
        ComicVfx.SPARKLE_FX -> SPARKLE
        ComicVfx.CONFETTI -> CONFETTI
        ComicVfx.VIGNETTE -> VIGNETTE
        ComicVfx.FIRE -> FIRE
        ComicVfx.FOG -> FOG
        ComicVfx.LEAVES -> LEAVES
        ComicVfx.HEARTS -> HEARTS
        ComicVfx.BUBBLES -> BUBBLES
        ComicVfx.LIGHTNING -> LIGHTNING
        ComicVfx.FLASH -> FLASH
        ComicVfx.SPEEDLINES -> SPEEDLINES
        ComicVfx.FOCUS_YELLOW -> FOCUS
        ComicVfx.SPOTLIGHT -> SPOTLIGHT
        ComicVfx.VHS -> VHS
        else -> error("tanpa shader: $effect")
    }

    private const val VERTEX = """
        attribute vec2 aPos;
        void main() { gl_Position = vec4(aPos, 0.0, 1.0); }
    """

    // uv.y = 0 di atas (baris pertama glReadPixels = baris teratas Bitmap).
    // q = koordinat dengan satuan sisi terpendek.
    private const val HEADER = """
        #ifdef GL_FRAGMENT_PRECISION_HIGH
        precision highp float;
        #else
        precision mediump float;
        #endif
        uniform vec2 uRes;
        uniform float uTime;
        uniform float uZoom;
        float hash(vec2 p) {
            p = fract(p * vec2(0.3183099, 0.3678794)) + 0.1;
            p += dot(p, p.yx + 19.19);
            return fract(p.x * p.y * 43.17);
        }
        float noise(vec2 p) {
            vec2 i = floor(p);
            vec2 f = fract(p);
            f = f * f * (3.0 - 2.0 * f);
            return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x),
                       mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
        }
        float fbm(vec2 p) {
            return 0.5 * noise(p) + 0.25 * noise(p * 2.03) + 0.125 * noise(p * 4.01) + 0.0625 * noise(p * 8.05);
        }
        vec4 over(vec4 acc, vec3 color, float a) {
            a = clamp(a, 0.0, 1.0);
            return vec4(color * a, a) + acc * (1.0 - a);
        }
        vec2 rot(vec2 p, float a) {
            return vec2(p.x * cos(a) - p.y * sin(a), p.x * sin(a) + p.y * cos(a));
        }
    """

    private const val RAIN = """
        void main() {
            vec2 q = gl_FragCoord.xy / min(uRes.x, uRes.y);
            vec4 acc = vec4(0.0);
            for (int i = 0; i < 3; i++) {
                float k = float(i);
                float cols = 26.0 + k * 16.0;
                float x = (q.x + q.y * 0.2) * cols;
                float id = floor(x);
                float h = hash(vec2(id, k));
                float y = fract(q.y * (1.6 + k * 0.7) - uTime * (2.4 - k * 0.45) * (0.85 + h * 0.3) + h * 7.0);
                float line = smoothstep(0.11, 0.0, abs(fract(x) - 0.3 - h * 0.4));
                float tail = smoothstep(0.55, 0.98, y) * smoothstep(1.0, 0.98, y);
                acc = over(acc, vec3(0.78, 0.89, 1.0), line * tail * (0.75 - k * 0.17));
            }
            gl_FragColor = acc;
        }
    """

    private const val SNOW = """
        void main() {
            vec2 q = gl_FragCoord.xy / min(uRes.x, uRes.y);
            vec4 acc = vec4(0.0);
            for (int i = 3; i >= 0; i--) {
                float k = float(i);
                float s = 6.0 + k * 4.0;
                vec2 p = q * s;
                p.y -= uTime * (0.9 + k * 0.25);
                p.x += sin(uTime * 0.7 + p.y * 0.8 + k * 2.0) * 0.35;
                vec2 id = floor(p);
                float h = hash(id + k * 13.0);
                vec2 c = fract(p) - 0.5 - (vec2(h, fract(h * 17.0)) - 0.5) * 0.5;
                float r = (0.1 + 0.12 * fract(h * 7.0)) * (1.0 - k * 0.12);
                float flake = smoothstep(r, r * 0.25, length(c)) * step(0.35, fract(h * 31.0));
                acc = over(acc, vec3(1.0), flake * (0.95 - k * 0.16));
            }
            gl_FragColor = acc;
        }
    """

    private const val SPARKLE = """
        void main() {
            vec2 q = gl_FragCoord.xy / min(uRes.x, uRes.y);
            vec2 p = q * 5.0;
            vec2 id = floor(p);
            float h = hash(id);
            vec2 c = fract(p) - 0.5 - (vec2(h, fract(h * 17.0)) - 0.5) * 0.45;
            float pulse = pow(max(0.0, sin(uTime * (2.0 + h * 2.0) + h * 40.0)), 3.0) * step(0.55, fract(h * 11.0));
            float ray = exp(-abs(c.x) * 55.0) * exp(-abs(c.y) * 9.0) + exp(-abs(c.y) * 55.0) * exp(-abs(c.x) * 9.0);
            float glow = exp(-length(c) * 14.0);
            vec4 acc = over(vec4(0.0), vec3(1.0, 0.86, 0.35), (ray + glow * 0.7) * pulse);
            gl_FragColor = over(acc, vec3(1.0), exp(-length(c) * 30.0) * pulse);
        }
    """

    private const val CONFETTI = """
        void main() {
            vec2 q = gl_FragCoord.xy / min(uRes.x, uRes.y);
            vec4 acc = vec4(0.0);
            for (int i = 0; i < 2; i++) {
                float k = float(i);
                vec2 p = q * (8.0 + k * 5.0);
                p.y -= uTime * (2.0 + k * 0.6);
                p.x += sin(uTime * 2.0 + floor(p.y) * 1.7) * 0.25;
                vec2 id = floor(p);
                float h = hash(id + k * 29.0);
                vec2 c = rot(fract(p) - 0.5, uTime * (2.0 + h * 4.0) + h * 6.28);
                c.y /= max(0.2, abs(cos(uTime * 4.5 + h * 20.0)));
                float a = step(abs(c.x), 0.2) * step(abs(c.y), 0.11) * step(0.55, fract(h * 13.0));
                vec3 color = 0.55 + 0.45 * cos(6.283 * (fract(h * 5.0) + vec3(0.0, 0.33, 0.67)));
                acc = over(acc, color, a);
            }
            gl_FragColor = acc;
        }
    """

    private const val VIGNETTE = """
        void main() {
            vec2 c = gl_FragCoord.xy / uRes - 0.5;
            float a = smoothstep(0.28, 0.72, length(c)) * 0.8;
            gl_FragColor = vec4(0.0, 0.0, 0.0, a);
        }
    """

    private const val FIRE = """
        void main() {
            vec2 q = gl_FragCoord.xy / min(uRes.x, uRes.y);
            float v = 1.0 - gl_FragCoord.y / uRes.y;
            float warp = fbm(vec2(q.x * 3.0, q.y * 3.0 + uTime * 1.3));
            float n = fbm(vec2(q.x * 5.0 + warp * 1.4, q.y * 3.2 + uTime * 2.6));
            float f = clamp(n * 2.3 - v * 3.6 - 0.15, 0.0, 1.0);
            vec3 color = mix(vec3(0.75, 0.08, 0.0), vec3(1.0, 0.5, 0.03), smoothstep(0.1, 0.45, f));
            color = mix(color, vec3(1.0, 0.92, 0.55), smoothstep(0.45, 0.85, f));
            vec4 acc = over(vec4(0.0), vec3(1.0, 0.35, 0.05), smoothstep(0.5, 0.0, v) * 0.3);
            acc = over(acc, color, smoothstep(0.0, 0.3, f) * 0.95);
            vec2 p = q * 14.0;
            p.y += uTime * 4.0;
            p.x += sin(p.y * 0.6 + uTime) * 0.4;
            vec2 id = floor(p);
            float h = hash(id);
            float ember = smoothstep(0.16, 0.0, length(fract(p) - 0.5)) * step(0.9, h) * smoothstep(0.6, 0.1, v);
            gl_FragColor = over(acc, vec3(1.0, 0.75, 0.25), ember);
        }
    """

    private const val FOG = """
        void main() {
            vec2 q = gl_FragCoord.xy / min(uRes.x, uRes.y);
            float y = gl_FragCoord.y / uRes.y;
            float a = fbm(vec2(q.x * 2.2 - uTime * 0.22, q.y * 3.5));
            float b = fbm(vec2(q.x * 3.7 + uTime * 0.15, q.y * 5.0 + 7.0));
            float density = smoothstep(0.25, 0.75, a * 0.65 + b * 0.45) * (0.2 + 0.65 * smoothstep(0.25, 0.95, y));
            gl_FragColor = over(vec4(0.0), vec3(0.87, 0.9, 0.93), density);
        }
    """

    private const val LEAVES = """
        void main() {
            vec2 q = gl_FragCoord.xy / min(uRes.x, uRes.y);
            vec4 acc = vec4(0.0);
            for (int i = 0; i < 2; i++) {
                float k = float(i);
                vec2 p = q * (5.0 + k * 3.0);
                p += vec2(-uTime * 0.6, -uTime * (1.0 + k * 0.3));
                p.x += sin(uTime * 1.5 + floor(p.y) * 2.3) * 0.3;
                vec2 id = floor(p);
                float h = hash(id + k * 41.0);
                vec2 c = rot(fract(p) - 0.5, sin(uTime * 2.0 + h * 20.0) * 1.2 + h * 6.28);
                c.y /= max(0.35, abs(cos(uTime * 1.7 + h * 9.0)));
                float shape = step(abs(c.y), 0.14 * (1.0 - pow(abs(c.x) / 0.27, 2.0))) * step(abs(c.x), 0.27);
                float on = step(0.6, fract(h * 13.0));
                vec3 color = mix(vec3(0.82, 0.25, 0.08), vec3(0.95, 0.66, 0.12), fract(h * 5.0));
                color *= 1.0 - 0.45 * step(abs(c.y), 0.012);
                acc = over(acc, color, shape * on);
            }
            gl_FragColor = acc;
        }
    """

    private const val HEARTS = """
        void main() {
            vec2 q = gl_FragCoord.xy / min(uRes.x, uRes.y);
            vec2 p = q * 5.5;
            p.y += uTime * 1.1;
            p.x += sin(uTime * 1.4 + floor(p.y) * 2.1) * 0.25;
            vec2 id = floor(p);
            float h = hash(id);
            vec2 c = (fract(p) - 0.5) / (0.17 + 0.1 * fract(h * 7.0));
            c.y = -c.y + 0.2;
            float d = pow(c.x * c.x + c.y * c.y - 1.0, 3.0) - c.x * c.x * c.y * c.y * c.y;
            float on = step(0.62, fract(h * 13.0));
            float a = smoothstep(0.08, -0.08, d) * on;
            vec3 color = mix(vec3(0.96, 0.2, 0.42), vec3(1.0, 0.55, 0.7), fract(h * 3.0));
            color += 0.5 * smoothstep(0.45, 0.0, length(c - vec2(-0.45, 0.4)));
            gl_FragColor = over(vec4(0.0), color, a * 0.95);
        }
    """

    private const val BUBBLES = """
        void main() {
            vec2 q = gl_FragCoord.xy / min(uRes.x, uRes.y);
            vec4 acc = vec4(0.0);
            for (int i = 0; i < 2; i++) {
                float k = float(i);
                vec2 p = q * (4.5 + k * 3.0);
                p.y += uTime * (0.8 + k * 0.3);
                p.x += sin(uTime + floor(p.y) * 1.9) * 0.25;
                vec2 id = floor(p);
                float h = hash(id + k * 17.0);
                vec2 c = fract(p) - 0.5;
                float r = 0.14 + 0.16 * fract(h * 7.0);
                float d = length(c);
                float on = step(0.55, fract(h * 13.0));
                float inside = smoothstep(r, r - 0.02, d);
                float rim = inside * smoothstep(r * 0.55, r, d);
                vec3 tint = 0.75 + 0.25 * cos(6.283 * (d / r + h + vec3(0.0, 0.33, 0.67)));
                acc = over(acc, tint, (rim * 0.85 + inside * 0.1) * on);
                acc = over(acc, vec3(1.0), smoothstep(r * 0.22, 0.0, length(c + vec2(r * 0.4))) * on);
            }
            gl_FragColor = acc;
        }
    """

    private const val LIGHTNING = """
        void main() {
            vec2 uv = gl_FragCoord.xy / uRes;
            float beat = floor(uTime / 1.5);
            float phase = fract(uTime / 1.5);
            float power = exp(-phase * 7.0) * (0.65 + 0.35 * step(0.5, fract(phase * 14.0)));
            float x = 0.18 + 0.64 * hash(vec2(beat, 3.0));
            float wob = (fbm(vec2(uv.y * 6.0, beat * 7.3)) - 0.47) * 0.45
                      + (noise(vec2(uv.y * 38.0, beat)) - 0.5) * 0.035;
            float len = smoothstep(0.82, 0.7, uv.y);
            float d = abs(uv.x - x - wob) * uRes.x / min(uRes.x, uRes.y);
            float by = max(0.0, uv.y - 0.3);
            float branch = abs(uv.x - x - wob - by * (hash(vec2(beat, 9.0)) - 0.5) * 1.1) * uRes.x / min(uRes.x, uRes.y);
            float fork = step(0.3, uv.y) * smoothstep(0.62, 0.45, uv.y);
            float core = smoothstep(0.009, 0.002, d) * len + smoothstep(0.005, 0.001, branch) * fork;
            float glow = 0.008 / (d + 0.008) * len + 0.004 / (branch + 0.006) * fork;
            vec4 acc = over(vec4(0.0), vec3(0.72, 0.8, 1.0), power * 0.35);
            acc = over(acc, vec3(0.55, 0.7, 1.0), glow * power * 1.3);
            gl_FragColor = over(acc, vec3(1.0), core * min(1.0, power * 2.2));
        }
    """

    private const val FLASH = """
        void main() {
            float phase = fract(uTime / 1.8);
            float power = exp(-phase * 9.0);
            float d = length(gl_FragCoord.xy / uRes - 0.5);
            gl_FragColor = over(vec4(0.0), vec3(1.0), power * (1.0 - d * 0.35));
        }
    """

    private const val SPEEDLINES = """
        void main() {
            vec2 c = (gl_FragCoord.xy - uRes * 0.5) / min(uRes.x, uRes.y) * uZoom;
            float r = length(c);
            float a = atan(c.y, c.x) / 6.28318 + 0.5;
            float frame = floor(uTime * 14.0);
            vec4 acc = vec4(0.0);
            for (int i = 0; i < 2; i++) {
                float k = float(i);
                float n = 70.0 + k * 50.0;
                float id = floor(a * n);
                float h = hash(vec2(id, mod(frame, 8.0) + k * 9.0));
                float start = 0.18 + h * 0.2 + k * 0.05;
                float grow = smoothstep(start, start + 0.45, r);
                float line = smoothstep(0.5 * grow, 0.5 * grow - 0.2, abs(fract(a * n) - 0.5)) * grow;
                vec3 color = k > 0.5 ? vec3(0.08, 0.09, 0.12) : vec3(1.0);
                acc = over(acc, color, line * step(0.45, fract(h * 9.0)) * 0.9);
            }
            gl_FragColor = acc;
        }
    """

    private const val FOCUS = """
        void main() {
            vec2 c = (gl_FragCoord.xy - uRes * 0.5) / min(uRes.x, uRes.y) * uZoom;
            float r = length(c);
            float a = atan(c.y, c.x) + uTime * 0.45;
            float rays = smoothstep(-0.15, 0.15, sin(a * 16.0));
            float thin = pow(0.5 + 0.5 * sin(a * 48.0 - uTime * 2.0), 6.0);
            vec3 color = mix(vec3(1.0, 0.88, 0.24), vec3(1.0, 0.63, 0.07), rays);
            color += thin * 0.18 * smoothstep(0.1, 0.5, r);
            color = mix(color, vec3(1.0, 1.0, 0.86), exp(-r * r * 14.0));
            gl_FragColor = vec4(min(color, vec3(1.0)), 1.0);
        }
    """

    private const val SPOTLIGHT = """
        void main() {
            vec2 uv = gl_FragCoord.xy / uRes;
            float cx = 0.5 + sin(uTime * 0.8) * 0.05;
            float spread = mix(0.06, 0.34, uv.y);
            float cone = smoothstep(spread + 0.1, spread - 0.05, abs(uv.x - cx));
            vec2 floorPos = vec2((uv.x - cx) / 0.42, (uv.y - 0.8) / 0.12);
            float pool = smoothstep(1.3, 0.5, length(floorPos));
            float light = max(cone * smoothstep(1.0, 0.75, uv.y), pool);
            float dust = fbm(gl_FragCoord.xy / min(uRes.x, uRes.y) * 6.0 - vec2(0.0, uTime * 0.25));
            vec4 acc = over(vec4(0.0), vec3(0.0, 0.0, 0.04), (1.0 - light) * 0.76);
            gl_FragColor = over(acc, vec3(1.0, 0.94, 0.72), cone * smoothstep(1.0, 0.3, uv.y) * (0.08 + dust * 0.2));
        }
    """

    private const val VHS = """
        void main() {
            vec2 uv = gl_FragCoord.xy / uRes;
            float frame = mod(floor(uTime * 24.0), 97.0);
            float scan = 0.5 + 0.5 * sin(gl_FragCoord.y * 2.1);
            vec4 acc = over(vec4(0.0), vec3(0.0), scan * 0.16);
            float grain = hash(floor(gl_FragCoord.xy / 2.0) + frame);
            acc = over(acc, vec3(grain), 0.11);
            float band = fract(uTime * 0.23);
            float near = smoothstep(0.06, 0.0, abs(uv.y - band));
            float tear = step(0.55, noise(vec2(uv.x * 30.0 + frame, gl_FragCoord.y * 0.5)));
            acc = over(acc, vec3(1.0), near * (0.12 + tear * 0.4));
            acc = over(acc, vec3(1.0, 0.1, 0.4), smoothstep(0.12, 0.0, uv.x) * 0.3);
            acc = over(acc, vec3(0.1, 0.85, 1.0), smoothstep(0.88, 1.0, uv.x) * 0.3);
            gl_FragColor = over(acc, vec3(0.25, 0.15, 0.45), 0.08);
        }
    """
}
''')

S = R + "SceneOverlaysRenderer.kt"
s = baca(S)
i = s.index("internal fun drawCinematicScreenFx(")
kepala, badan = s[:i], s[i:]
for lama, baru in [
    ("    activeVfx: List<ComicVfx>,\n", "    semuaVfx: List<ComicVfx>,\n"),
    ("    if (activeVfx.isEmpty()) return\n",
     "    if (semuaVfx.isEmpty()) return\n"
     "    // Efek versi GPU; jika gagal, gambar Canvas di bawah dipakai\n"
     "    val gpu = GpuFx.SCREEN.filter { it in semuaVfx }\n"
     "    val activeVfx = if (GpuFx.draw(canvas, 0f, 0f, w, h, gpu, timeSec)) semuaVfx - gpu.toSet() else semuaVfx\n"),
]:
    assert lama in badan, lama
    badan = badan.replace(lama, baru, 1)
tulis(S, kepala + badan)

# Speedlines: digambar dua kali ukuran panggung agar tetap menutup saat kamera menjauh
s = baca(S)
i = s.index("internal fun drawSpeedlines(")
j = s.index("    val pc = rendererPaints()\n", i)
tulis(S, s[:j] +
      "    if (GpuFx.draw(canvas, cx - w, cy - h, w * 2f, h * 2f, listOf(ComicVfx.SPEEDLINES), timeSec, 2f, 1280f)) return\n"
      + s[j:])

E = R + "ExtraScreenFxRenderer.kt"
a = "    val maxR = hypot(w, h) * 0.95f\n"
ganti(E, a,
      "    // Dasar kuning untuk area di luar lapisan GPU saat kamera menjauh\n"
      "    canvas.drawRect(cx - w * 2f, cy - h * 2f, cx + w * 2f, cy + h * 2f, rendererPaints().resetFill(Color.rgb(255, 190, 30)))\n"
      "    if (GpuFx.draw(canvas, cx - w, cy - h, w * 2f, h * 2f, listOf(ComicVfx.FOCUS_YELLOW), timeSec, 2f, 1280f)) return\n" + a)
ganti(E,
      "    if (activeVfx.contains(ComicVfx.SPOTLIGHT)) {\n"
      "        drawStageSpotlight(canvas, w, h, timeSec)\n"
      "    }\n"
      "    if (activeVfx.contains(ComicVfx.VHS)) {\n"
      "        drawVhsOverlay(canvas, w, h, timeSec)\n"
      "    }\n",
      "    if (!GpuFx.draw(canvas, 0f, 0f, w, h, GpuFx.TOP.filter { it in activeVfx }, timeSec)) {\n"
      "        if (activeVfx.contains(ComicVfx.SPOTLIGHT)) drawStageSpotlight(canvas, w, h, timeSec)\n"
      "        if (activeVfx.contains(ComicVfx.VHS)) drawVhsOverlay(canvas, w, h, timeSec)\n"
      "    }\n")

P = "ROADMAP.md"
baris = next(l for l in baca(P).splitlines(True) if l.startswith("  - [x] Tahap 5: **Partikel GPU**"))
ganti(P, baris, baris + "  - [x] Tahap 6: 16 efek bawaan tab FX digambar ulang dengan shader GPU.\n")
tulis("PENGUJIAN.md", baca("PENGUJIAN.md") +
      "- [ ] Efek bawaan GPU: nyalakan 16 efek satu per satu dan beberapa sekaligus; cek pratinjau, kartu FX, dan MP4.\n")

os.remove(__file__)
