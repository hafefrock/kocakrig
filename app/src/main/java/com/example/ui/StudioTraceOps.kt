package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.lifecycle.viewModelScope
import com.example.model.DrawStroke
import com.example.model.Vec2
import com.example.rig.AutoTrace
import com.example.rig.Cv
import com.example.rig.StrokeTidy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.opencv.core.Mat
import org.opencv.imgproc.Imgproc

private const val TRACE_SIDE = 720

/** Garis pada foto/sketsa menjadi coretan vektor di lapisan aktif; bisa di-Undo. */
fun StudioViewModel.traceImage(uri: Uri) {
    val state = _uiState.value
    val sceneId = state.activeScene.id
    val layer = state.activeScene.activeLayer(state.brush.layer)
    val color = state.brush.colorHex
    val ratio = state.project.aspectMode.widthRatio / state.project.aspectMode.heightRatio
    _uiState.update { it.copy(statusToast = "Menjiplak gambar...") }
    viewModelScope.launch {
        val strokes = withContext(Dispatchers.Default) {
            runCatching { traceStrokes(getApplication<Application>(), uri, ratio, color, layer.id) }.getOrNull()
        }
        // Shot bisa saja sudah diganti selama proses berjalan
        if (strokes.isNullOrEmpty() || _uiState.value.activeScene.id != sceneId) {
            _uiState.update { it.copy(statusToast = "Tidak ada garis yang bisa dijiplak.") }
            return@launch
        }
        recordUndoSnapshot(force = true)
        updateActiveScene { it.copy(strokes = it.strokes + strokes) }
        _uiState.update { it.copy(statusToast = "${strokes.size} garis dijiplak") }
    }
}

private fun loadForTrace(app: android.content.Context, uri: Uri): Bitmap? {
    // ImageDecoder mengikuti orientasi EXIF foto kamera
    if (Build.VERSION.SDK_INT >= 28) {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(app.contentResolver, uri)) { decoder, info, _ ->
            val side = maxOf(info.size.width, info.size.height)
            if (side > TRACE_SIDE) {
                decoder.setTargetSize(
                    (info.size.width * TRACE_SIDE / side).coerceAtLeast(1),
                    (info.size.height * TRACE_SIDE / side).coerceAtLeast(1),
                )
            }
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    }
    val full = app.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 2 })
    } ?: return null
    val side = maxOf(full.width, full.height)
    if (side <= TRACE_SIDE) return full
    return Bitmap.createScaledBitmap(
        full,
        (full.width * TRACE_SIDE / side).coerceAtLeast(1),
        (full.height * TRACE_SIDE / side).coerceAtLeast(1),
        true,
    )
}

internal fun traceStrokes(app: android.content.Context, uri: Uri, ratio: Float, color: Long, layerId: Int): List<DrawStroke> {
    val bitmap = loadForTrace(app, uri) ?: return emptyList()
    val w = bitmap.width
    val h = bitmap.height
    val pixels = IntArray(w * h)
    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
    val gray = IntArray(w * h) {
        val c = pixels[it]
        val alpha = c ushr 24
        val value = (((c shr 16) and 255) * 299 + ((c shr 8) and 255) * 587 + (c and 255) * 114) / 1000
        // Bagian transparan dianggap kertas putih
        (value * alpha + 255 * (255 - alpha)) / 255
    }
    val side = minOf(w, h).toFloat()
    if (!Cv.ready) return emptyList()
    // OpenCV: ambang adaptif agar bayangan kertas hilang, lalu closing menyatukan garis dobel
    val ink = Mat()
    Imgproc.adaptiveThreshold(
        Cv.gray(ByteArray(w * h) { gray[it].toByte() }, w, h), ink, 255.0,
        Imgproc.ADAPTIVE_THRESH_GAUSSIAN_C, Imgproc.THRESH_BINARY_INV, 31, 14.0,
    )
    Imgproc.morphologyEx(ink, ink, Imgproc.MORPH_CLOSE, Cv.ellipse(2))
    val lines = AutoTrace.trace(Cv.mask(ink), w, h).map { line -> line.map { StrokeTidy.Pt(it.first / side, it.second / side) } }

    // Gambar dipaskan di tengah panggung tanpa mengubah perbandingannya
    val imageRatio = w.toFloat() / h
    val fitW = 0.9f * if (imageRatio > ratio) 1f else imageRatio / ratio
    val fitH = 0.9f * if (imageRatio > ratio) ratio / imageRatio else 1f
    return StrokeTidy.clean(lines).map { line ->
        DrawStroke(
            points = line.map {
                Vec2((1f - fitW) / 2f + it.x * side / w * fitW, (1f - fitH) / 2f + it.y * side / h * fitH)
            },
            colorHex = color,
            width = 0.006f,
            layer = layerId,
        )
    }
}
