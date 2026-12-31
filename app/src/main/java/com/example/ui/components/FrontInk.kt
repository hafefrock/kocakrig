package com.example.ui.components

import android.graphics.PixelFormat
import android.opengl.GLES20
import android.opengl.Matrix
import android.os.Build
import android.view.SurfaceView
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.graphics.lowlatency.BufferInfo
import androidx.graphics.lowlatency.GLFrontBufferedRenderer
import androidx.graphics.opengl.egl.EGLManager
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Tinta sementara di front buffer (OpenGL ES). Coretan final tetap digambar oleh panggung. */
class InkController {
    private var ink: Any? = null

    fun attach(view: SurfaceView) {
        if (Build.VERSION.SDK_INT >= 29) ink = FrontInk(view)
    }

    /** segment = x0, y0, x1, y1, radius (piksel layar), r, g, b, mode (0 garis, 1 pensil, 2 spidol). */
    fun draw(segment: FloatArray) {
        if (Build.VERSION.SDK_INT >= 29) (ink as? FrontInk)?.renderer?.renderFrontBufferedLayer(segment)
    }

    fun clear() {
        if (Build.VERSION.SDK_INT >= 29) (ink as? FrontInk)?.renderer?.clear()
    }

    fun release() {
        if (Build.VERSION.SDK_INT >= 29) (ink as? FrontInk)?.renderer?.release(true)
        ink = null
    }
}

@Composable
fun FrontInkOverlay(controller: InkController, modifier: Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            SurfaceView(context).apply {
                setZOrderOnTop(true)
                holder.setFormat(PixelFormat.TRANSLUCENT)
                controller.attach(this)
            }
        },
        onRelease = { controller.release() },
    )
}

@RequiresApi(29)
private class FrontInk(view: SurfaceView) : GLFrontBufferedRenderer.Callback<FloatArray> {
    private var program = 0
    private val quad = ByteBuffer.allocateDirect(8 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
    private val ortho = FloatArray(16)
    private val mvp = FloatArray(16)

    val renderer = GLFrontBufferedRenderer(view, this)

    override fun onDrawFrontBufferedLayer(
        eglManager: EGLManager, width: Int, height: Int,
        bufferInfo: BufferInfo, transform: FloatArray, param: FloatArray,
    ) {
        prepare(bufferInfo, transform)
        segment(param)
    }

    override fun onDrawMultiBufferedLayer(
        eglManager: EGLManager, width: Int, height: Int,
        bufferInfo: BufferInfo, transform: FloatArray, params: Collection<FloatArray>,
    ) {
        prepare(bufferInfo, transform)
        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        params.forEach { segment(it) }
    }

    private fun prepare(info: BufferInfo, transform: FloatArray) {
        if (program == 0 || !GLES20.glIsProgram(program)) program = buildProgram()
        GLES20.glViewport(0, 0, info.width, info.height)
        Matrix.orthoM(ortho, 0, 0f, info.width.toFloat(), 0f, info.height.toFloat(), -1f, 1f)
        Matrix.multiplyMM(mvp, 0, ortho, 0, transform, 0)
        GLES20.glUseProgram(program)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(program, "uMvp"), 1, false, mvp, 0)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
    }

    private fun segment(s: FloatArray) {
        val r = s[4] + 1f
        // Pensil & spidol menimpa piksel (bukan menumpuk), supaya sambungan ruas tidak makin pekat
        GLES20.glBlendFunc(GLES20.GL_ONE, if (s[8] == 0f) GLES20.GL_ONE_MINUS_SRC_ALPHA else GLES20.GL_ZERO)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uMode"), s[8])
        val l = minOf(s[0], s[2]) - r
        val t = minOf(s[1], s[3]) - r
        val rr = maxOf(s[0], s[2]) + r
        val b = maxOf(s[1], s[3]) + r
        quad.clear()
        quad.put(floatArrayOf(l, t, rr, t, l, b, rr, b))
        quad.position(0)
        GLES20.glUniform4f(GLES20.glGetUniformLocation(program, "uLine"), s[0], s[1], s[2], s[3])
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uRadius"), s[4])
        GLES20.glUniform3f(GLES20.glGetUniformLocation(program, "uColor"), s[5], s[6], s[7])
        val pos = GLES20.glGetAttribLocation(program, "aPos")
        GLES20.glEnableVertexAttribArray(pos)
        GLES20.glVertexAttribPointer(pos, 2, GLES20.GL_FLOAT, false, 0, quad)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(pos)
    }

    private fun buildProgram(): Int {
        fun shader(type: Int, source: String) = GLES20.glCreateShader(type).also {
            GLES20.glShaderSource(it, source)
            GLES20.glCompileShader(it)
        }
        val vertex = shader(
            GLES20.GL_VERTEX_SHADER,
            "uniform mat4 uMvp; attribute vec2 aPos; varying vec2 vPos;" +
                "void main() { vPos = aPos; gl_Position = uMvp * vec4(aPos, 0.0, 1.0); }",
        )
        // Jarak ke ruas garis: ujungnya otomatis bulat dan tepinya halus
        val fragment = shader(
            GLES20.GL_FRAGMENT_SHADER,
            "#ifdef GL_FRAGMENT_PRECISION_HIGH\nprecision highp float;\n#else\nprecision mediump float;\n#endif\n" +
                "uniform vec4 uLine; uniform float uRadius; uniform vec3 uColor; uniform float uMode; varying vec2 vPos;" +
                "void main() { vec2 p = vPos - uLine.xy; vec2 d = uLine.zw - uLine.xy;" +
                "float h = clamp(dot(p, d) / max(dot(d, d), 0.0001), 0.0, 1.0);" +
                "float a = clamp(uRadius - length(p - d * h) + 0.5, 0.0, 1.0);" +
                "if (uMode > 0.5) { if (a < 0.5) discard;" +
                "a = uMode < 1.5 ? 0.45 + 0.5 * fract(sin(dot(floor(vPos), vec2(12.9898, 78.233))) * 43758.5453) : 0.6; }" +
                "gl_FragColor = vec4(uColor * a, a); }",
        )
        return GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, vertex)
            GLES20.glAttachShader(it, fragment)
            GLES20.glLinkProgram(it)
        }
    }
}
