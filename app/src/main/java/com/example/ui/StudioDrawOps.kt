package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.lifecycle.viewModelScope
import com.example.data.PropLibraryStore
import com.example.model.BrushSettings
import com.example.model.DrawLayer
import com.example.model.DrawStroke
import com.example.model.SavedPropItem
import com.example.model.SceneState
import com.example.model.Vec2
import com.example.rig.AutoTrace
import com.example.rig.Cv
import com.example.rig.DrawingRenderer
import com.example.rig.FloodFill
import com.example.rig.Liquify
import com.example.rig.StrokeTidy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.opencv.imgproc.Imgproc
import java.io.File
import java.io.FileOutputStream
import kotlin.math.ceil
import kotlin.math.hypot

fun StudioViewModel.setBrush(brush: BrushSettings) {
    _uiState.update { it.copy(brush = brush) }
}

/** Selesai satu gerakan jari: tambah coretan, atau hapus coretan yang tersentuh penghapus. */
fun StudioViewModel.commitStroke(stroke: DrawStroke) {
    if (stroke.points.isEmpty()) return
    val state = _uiState.value
    val aspect = state.project.aspectMode
    val layer = state.activeScene.activeLayer(state.brush.layer)
    if (layer.hidden) {
        _uiState.update { it.copy(statusToast = "Lapisan ini disembunyikan.") }
        return
    }
    val next = if (stroke.brush == "push") {
        pushStrokes(state.activeScene.strokes, layer.id, stroke, aspect.widthRatio / aspect.heightRatio, state.brush.width)
    } else if (stroke.brush == "fill") {
        val filled = fillArea(state.activeScene, stroke, aspect.widthRatio / aspect.heightRatio)
        if (filled == null) {
            _uiState.update { it.copy(statusToast = "Ketuk di area kosong, bukan di garis.") }
            return
        }
        insertFill(state.activeScene.strokes, filled)
    } else if (state.brush.eraser) {
        // Penghapus hanya mengenai lapisan aktif
        val mine = state.activeScene.strokes.filter { it.layer == layer.id }
        val (fills, lines) = mine.partition { it.brush == "fill" }
        val keptLines = eraseStrokes(lines, stroke, aspect.widthRatio / aspect.heightRatio)
        // Isian baru ikut terhapus kalau penghapus tidak mengenai garis apa pun
        val keptFills = if (keptLines.size < lines.size) fills else fills.filterNot { f -> stroke.points.any { insideFill(f, it) } }
        val kept = (keptLines + keptFills).toSet()
        state.activeScene.strokes.filter { it.layer != layer.id || it in kept }
    } else {
        state.activeScene.strokes + stroke
    }
    if (next == state.activeScene.strokes) return
    recordUndoSnapshot(force = true)
    updateActiveScene { it.copy(strokes = next) }
}

fun StudioViewModel.clearStrokes() {
    if (_uiState.value.activeScene.strokes.isEmpty()) return
    recordUndoSnapshot(force = true)
    updateActiveScene { it.copy(strokes = emptyList()) }
}

private const val FILL_RASTER = 720

/** Garis dari semua lapisan yang terlihat menjadi batas; hasilnya coretan "fill" vektor. */
internal fun fillArea(scene: SceneState, tap: DrawStroke, ratio: Float): DrawStroke? {
    val w = if (ratio >= 1f) FILL_RASTER else (FILL_RASTER * ratio).toInt()
    val h = if (ratio >= 1f) (FILL_RASTER / ratio).toInt() else FILL_RASTER
    val hidden = scene.drawLayers.filter { it.hidden }.map { it.id }.toSet()
    val lines = scene.strokes.filter {
        it.brush != "fill" && it.brush != "smudge" && it.brush != "image" && !it.lock && it.layer !in hidden
    }
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    DrawingRenderer.drawStrokes(Canvas(bitmap), lines, w.toFloat(), h.toFloat())
    val pixels = IntArray(w * h)
    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
    bitmap.recycle()
    val wall = BooleanArray(w * h) { (pixels[it] ushr 24) > 60 }
    val seed = tap.points.first()
    val rings = FloodFill.rings(
        wall, w, h,
        (seed.x * w).toInt().coerceIn(0, w - 1),
        (seed.y * h).toInt().coerceIn(0, h - 1),
    )
    if (rings.isEmpty()) return null
    return tap.copy(
        points = rings.flatMap { ring -> ring.map { Vec2(it.x / w.toFloat(), it.y / h.toFloat()) } },
        rings = rings.map { it.size },
        width = 0f,
        lock = false,
    )
}

/** Isian ditaruh di bawah garis lapisannya, di atas isian yang lebih lama. */
internal fun insertFill(strokes: List<DrawStroke>, fill: DrawStroke): List<DrawStroke> {
    val lastFill = strokes.indexOfLast { it.layer == fill.layer && it.brush == "fill" }
    val firstLine = strokes.indexOfFirst { it.layer == fill.layer && it.brush != "image" }
    val at = when {
        lastFill >= 0 -> lastFill + 1
        firstLine >= 0 -> firstLine
        else -> strokes.size
    }
    return strokes.subList(0, at) + fill + strokes.subList(at, strokes.size)
}

private fun insideFill(fill: DrawStroke, p: Vec2): Boolean {
    var inside = false
    var start = 0
    for (size in fill.rings) {
        val ring = fill.points.subList(start, (start + size).coerceAtMost(fill.points.size))
        for (i in ring.indices) {
            val a = ring[i]
            val b = ring[(i + 1) % ring.size]
            if ((a.y > p.y) != (b.y > p.y) && p.x < (b.x - a.x) * (p.y - a.y) / (b.y - a.y) + a.x) inside = !inside
        }
        start += size
    }
    return inside
}

const val MAX_DRAW_LAYERS = 40

fun StudioViewModel.addDrawLayer() {
    val layers = _uiState.value.activeScene.drawLayers
    if (layers.size >= MAX_DRAW_LAYERS) return
    val id = layers.maxOf { it.id } + 1
    recordUndoSnapshot(force = true)
    updateActiveScene { it.copy(layers = layers + DrawLayer(id = id)) }
    _uiState.update { it.copy(brush = it.brush.copy(layer = id, eraser = false)) }
}

fun StudioViewModel.updateDrawLayer(layer: DrawLayer) {
    val layers = _uiState.value.activeScene.drawLayers
    recordUndoSnapshot(force = true)
    updateActiveScene { scene -> scene.copy(layers = layers.map { if (it.id == layer.id) layer else it }) }
}

fun StudioViewModel.deleteDrawLayer(id: Int) {
    val layers = _uiState.value.activeScene.drawLayers
    if (layers.size <= 1) return
    // Lapisan paling bawah tidak boleh berstatus klip
    val left = layers.filterNot { it.id == id }.mapIndexed { i, l -> if (i == 0) l.copy(clip = false) else l }
    recordUndoSnapshot(force = true)
    updateActiveScene { scene -> scene.copy(layers = left, strokes = scene.strokes.filterNot { it.layer == id }) }
}

/** Sketsa di lapisan aktif menjadi garis tinta bersih; garis dobel disatukan. Bisa di-Undo. */
fun StudioViewModel.tidyStrokes() {
    val state = _uiState.value
    val aspect = state.project.aspectMode
    val ratio = aspect.widthRatio / aspect.heightRatio
    val layer = state.activeScene.activeLayer(state.brush.layer)
    val targets = state.activeScene.strokes.filter {
        it.layer == layer.id && !it.lock && it.points.size > 1 &&
            (it.brush == "line" || it.brush == "pencil" || it.brush == "marker")
    }
    if (layer.hidden || targets.isEmpty() || !Cv.ready) {
        _uiState.update { it.copy(statusToast = "Tidak ada garis untuk dirapikan.") }
        return
    }
    // Warna diproses terpisah supaya tidak tercampur
    val cleaned = targets.groupBy { it.colorHex }.mapValues { (_, group) -> inkLines(group, ratio) }
    val ids = targets.map { it.id }.toSet()
    val done = HashSet<Long>()
    recordUndoSnapshot(force = true)
    updateActiveScene { scene ->
        scene.copy(
            strokes = scene.strokes.flatMap { s ->
                when {
                    s.id !in ids -> listOf(s)
                    done.add(s.colorHex) -> cleaned.getValue(s.colorHex)
                    else -> emptyList()
                }
            },
        )
    }
}

private const val INK_RASTER = 960

/** Raster -> closing OpenCV (menyatukan coretan berulang) -> garis tengah -> dihaluskan. */
internal fun inkLines(group: List<DrawStroke>, ratio: Float): List<DrawStroke> {
    val w = if (ratio >= 1f) INK_RASTER else (INK_RASTER * ratio).toInt()
    val h = if (ratio >= 1f) (INK_RASTER / ratio).toInt() else INK_RASTER
    val side = minOf(w, h).toFloat()
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    DrawingRenderer.drawStrokes(Canvas(bitmap), group.map { it.copy(brush = "line") }, w.toFloat(), h.toFloat())
    val pixels = IntArray(w * h)
    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
    bitmap.recycle()
    val ink = Cv.mat(BooleanArray(w * h) { (pixels[it] ushr 24) > 60 }, w, h)
    Imgproc.morphologyEx(ink, ink, Imgproc.MORPH_CLOSE, Cv.ellipse((side * 0.007f).toInt().coerceAtLeast(2)))
    val lines = AutoTrace.trace(Cv.mask(ink), w, h).map { line -> line.map { StrokeTidy.Pt(it.first / side, it.second / side) } }
    val width = group.map { it.width }.sorted()[group.size / 2]
    val first = group.first()
    return StrokeTidy.tidy(lines).map { line ->
        DrawStroke(
            points = line.map { Vec2(it.x * side / w, it.y * side / h) },
            colorHex = first.colorHex,
            width = width,
            layer = first.layer,
        )
    }
}

internal fun pushStrokes(
    strokes: List<DrawStroke>,
    layerId: Int,
    drag: DrawStroke,
    ratio: Float,
    width: Float,
): List<DrawStroke> {
    val sx = if (ratio >= 1f) ratio else 1f
    val sy = if (ratio >= 1f) 1f else 1f / ratio
    fun scaled(p: Vec2) = StrokeTidy.Pt(p.x * sx, p.y * sy)
    fun back(p: StrokeTidy.Pt) = Vec2(p.x / sx, p.y / sy)
    val path = drag.points.map(::scaled)
    val radius = (width * 4f).coerceAtLeast(0.05f)
    return strokes.map { s ->
        if (s.layer != layerId) {
            s
        } else if (s.brush == "fill") {
            var start = 0
            var touched = false
            val rings = s.rings.map { size ->
                val ring = s.points.subList(start, (start + size).coerceAtMost(s.points.size))
                start += size
                val moved = Liquify.push(ring.map(::scaled), path, radius, closed = true)
                if (moved != null) touched = true
                moved?.map(::back) ?: ring
            }
            if (touched) s.copy(points = rings.flatten(), rings = rings.map { it.size }) else s
        } else {
            val moved = Liquify.push(s.points.map(::scaled), path, radius)
            if (moved != null) s.copy(points = moved.map(::back)) else s
        }
    }
}

/** Simpan coretan shot aktif sebagai PNG transparan di library Properti. */
fun StudioViewModel.saveStrokesAsProp() {
    val state = _uiState.value
    val strokes = state.activeScene.strokes
    if (strokes.isEmpty()) return
    val layers = state.activeScene.layers
    val aspect = state.project.aspectMode
    viewModelScope.launch {
        val app = getApplication<Application>()
        val file = withContext(Dispatchers.IO) {
            runCatching { renderStrokesPng(app, strokes, layers, aspect.exportW, aspect.exportH) }.getOrNull()
        }
        if (file == null) {
            _uiState.update { it.copy(statusToast = "Gagal menyimpan gambar.") }
            return@launch
        }
        var n = 1
        val used = _uiState.value.propLibrary.map { it.name }.toSet()
        while ("Gambar $n" in used) n++
        val item = SavedPropItem(name = "Gambar $n", path = file.absolutePath)
        _uiState.update { it.copy(propLibrary = listOf(item) + it.propLibrary, statusToast = "${item.name} masuk ke Properti") }
        PropLibraryStore.saveAll(app, _uiState.value.propLibrary)
    }
}

private fun renderStrokesPng(
    app: Application,
    strokes: List<DrawStroke>,
    layers: List<DrawLayer>,
    w: Int,
    h: Int,
): File {
    val side = minOf(w, h)
    val pad = strokes.maxOf { it.width } * side / 2f + 4f
    val points = strokes.flatMap { it.points }
    val left = (points.minOf { it.x } * w - pad).toInt().coerceIn(0, w - 1)
    val top = (points.minOf { it.y } * h - pad).toInt().coerceIn(0, h - 1)
    val right = ceil(points.maxOf { it.x } * w + pad).toInt().coerceIn(left + 1, w)
    val bottom = ceil(points.maxOf { it.y } * h + pad).toInt().coerceIn(top + 1, h)
    val bitmap = Bitmap.createBitmap(right - left, bottom - top, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.translate(-left.toFloat(), -top.toFloat())
    DrawingRenderer.draw(canvas, strokes, w.toFloat(), h.toFloat(), layers)
    val dir = File(app.filesDir, "prop_images").apply { mkdirs() }
    val file = File(dir, "draw_${System.currentTimeMillis()}.png")
    FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    bitmap.recycle()
    return file
}

/** Penghapus vektor: coretan yang tersentuh dihapus utuh. */
internal fun eraseStrokes(strokes: List<DrawStroke>, eraser: DrawStroke, ratio: Float): List<DrawStroke> {
    val sx = if (ratio >= 1f) ratio else 1f
    val sy = if (ratio >= 1f) 1f else 1f / ratio
    fun scaled(p: Vec2) = Vec2(p.x * sx, p.y * sy)

    val path = eraser.points.map(::scaled)
    // Rapatkan lintasan agar geseran cepat tidak melompati garis
    val samples = buildList {
        add(path.first())
        for (i in 1 until path.size) {
            val a = path[i - 1]
            val b = path[i]
            val steps = ceil(hypot(b.x - a.x, b.y - a.y) / (eraser.width / 2f)).toInt().coerceAtLeast(1)
            for (s in 1..steps) {
                val t = s.toFloat() / steps
                add(Vec2(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t))
            }
        }
    }

    fun distance(p: Vec2, a: Vec2, b: Vec2): Float {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val len = dx * dx + dy * dy
        val t = if (len == 0f) 0f else (((p.x - a.x) * dx + (p.y - a.y) * dy) / len).coerceIn(0f, 1f)
        return hypot(p.x - a.x - dx * t, p.y - a.y - dy * t)
    }

    return strokes.filterNot { stroke ->
        val pts = stroke.points.map(::scaled)
        val reach = (stroke.width + eraser.width) / 2f
        samples.any { p ->
            if (pts.size == 1) {
                distance(p, pts[0], pts[0]) <= reach
            } else {
                (1 until pts.size).any { distance(p, pts[it - 1], pts[it]) <= reach }
            }
        }
    }
}
