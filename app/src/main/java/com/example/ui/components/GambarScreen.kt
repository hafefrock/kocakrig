package com.example.ui.components

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.model.DrawStroke
import com.example.model.SceneState
import com.example.model.Vec2
import com.example.rig.DrawingRenderer
import com.example.rig.StrokeStabilizer
import com.example.ui.eraseStrokes
import com.example.ui.fillArea
import com.example.ui.insertFill
import com.example.ui.theme.SketchYellow
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors
import kotlin.math.hypot

private const val PAPER_W = 1536
private const val PAPER_H = 2048

/** Gambar yang sedang dikerjakan, disimpan otomatis terpisah dari proyek animasi. */
private object GambarStore {
    private val writer = Executors.newSingleThreadExecutor()

    private fun file(context: Context) = File(context.filesDir, "gambar.json")

    fun save(context: Context, strokes: List<DrawStroke>) {
        val app = context.applicationContext
        writer.execute {
            runCatching {
                val array = JSONArray()
                strokes.forEach { s ->
                    array.put(
                        JSONObject()
                            .put("color", s.colorHex)
                            .put("width", s.width.toDouble())
                            .put("brush", s.brush)
                            .put("points", JSONArray(s.points.flatMap { listOf(it.x.toDouble(), it.y.toDouble()) }))
                            .put("rings", JSONArray(s.rings)),
                    )
                }
                val temp = File(app.filesDir, "gambar.tmp")
                temp.writeText(array.toString())
                temp.renameTo(file(app))
            }
        }
    }

    fun load(context: Context): List<DrawStroke> = runCatching {
        val array = JSONArray(file(context).readText())
        List(array.length()) { i ->
            val o = array.getJSONObject(i)
            val p = o.getJSONArray("points")
            val r = o.getJSONArray("rings")
            DrawStroke(
                points = List(p.length() / 2) { Vec2(p.getDouble(2 * it).toFloat(), p.getDouble(2 * it + 1).toFloat()) },
                colorHex = o.getLong("color"),
                width = o.getDouble("width").toFloat(),
                brush = o.getString("brush"),
                rings = List(r.length()) { r.getInt(it) },
            )
        }
    }.getOrDefault(emptyList())
}

private fun renderPaper(strokes: List<DrawStroke>, background: Int): Bitmap {
    val ink = Bitmap.createBitmap(PAPER_W, PAPER_H, Bitmap.Config.ARGB_8888)
    DrawingRenderer.draw(Canvas(ink), strokes, PAPER_W.toFloat(), PAPER_H.toFloat())
    if (background == AndroidColor.TRANSPARENT) return ink
    val out = Bitmap.createBitmap(PAPER_W, PAPER_H, Bitmap.Config.ARGB_8888)
    Canvas(out).apply {
        drawColor(background)
        drawBitmap(ink, 0f, 0f, null)
    }
    ink.recycle()
    return out
}

private fun savePropPng(context: Context, strokes: List<DrawStroke>): String {
    val bitmap = renderPaper(strokes, AndroidColor.TRANSPARENT)
    val dir = File(context.filesDir, "prop_images").apply { mkdirs() }
    val file = File(dir, "gambar_${System.currentTimeMillis()}.png")
    FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    bitmap.recycle()
    return file.absolutePath
}

/** Simpan ke galeri (Pictures/KocakRig) dengan kertas putih. Android 10+. */
private fun saveToGallery(context: Context, strokes: List<DrawStroke>): Boolean {
    if (Build.VERSION.SDK_INT < 29) return false
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "gambar_${System.currentTimeMillis()}.png")
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/KocakRig")
    }
    val resolver = context.contentResolver
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
    val bitmap = renderPaper(strokes, AndroidColor.WHITE)
    val ok = resolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } ?: false
    bitmap.recycle()
    return ok
}

private val Colors = listOf(
    0xFF1A1A1AL, 0xFFFFFFFFL, 0xFFEF4444L, 0xFFFB923CL,
    0xFFFFFE22L, 0xFF4ADE80L, 0xFF38BDF8L, 0xFFC084FCL,
)

@Composable
fun GambarScreen(
    onBack: () -> Unit,
    onSendToStudio: (String) -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var strokes by remember { mutableStateOf(GambarStore.load(context)) }
    var undo by remember { mutableStateOf(listOf<List<DrawStroke>>()) }
    var redo by remember { mutableStateOf(listOf<List<DrawStroke>>()) }
    var live by remember { mutableStateOf<DrawStroke?>(null) }
    var tool by remember { mutableStateOf(0) } // 0 kuas, 1 penghapus, 2 isi
    var brush by remember { mutableStateOf("pencil") }
    var color by remember { mutableStateOf(0xFF1A1A1AL) }
    var width by remember { mutableStateOf(0.016f) }
    var smooth by remember { mutableStateOf(0.55f) }

    BackHandler(onBack = onBack)

    fun setStrokes(next: List<DrawStroke>) {
        if (next == strokes) return
        undo = (undo + listOf(strokes)).takeLast(50)
        redo = emptyList()
        strokes = next
        GambarStore.save(context, next)
    }

    fun commit(stroke: DrawStroke) {
        val ratio = PAPER_W.toFloat() / PAPER_H
        when (tool) {
            1 -> setStrokes(eraseStrokes(strokes, stroke, ratio))
            2 -> {
                val fill = fillArea(SceneState(strokes = strokes), stroke, ratio)
                if (fill == null) onMessage("Ketuk di area kosong, bukan di garis.") else setStrokes(insertFill(strokes, fill))
            }
            else -> setStrokes(strokes + stroke)
        }
    }
    val latestCommit by rememberUpdatedState(::commit)

    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            StudioChip("Kembali", false, onBack, Modifier.weight(1f))
            StudioChip("Simpan PNG", false, {
                if (strokes.isNotEmpty()) scope.launch {
                    val ok = withContext(Dispatchers.IO) { runCatching { saveToGallery(context, strokes) }.getOrDefault(false) }
                    onMessage(if (ok) "Tersimpan di Galeri (Pictures/KocakRig)." else "Gagal menyimpan. Perlu Android 10 ke atas.")
                }
            }, Modifier.weight(1f))
            StudioChip("Kirim ke Studio", false, {
                if (strokes.isNotEmpty()) scope.launch {
                    val path = withContext(Dispatchers.IO) { runCatching { savePropPng(context, strokes) }.getOrNull() }
                    if (path != null) onSendToStudio(path) else onMessage("Gagal mengirim gambar.")
                }
            }, Modifier.weight(1f))
        }

        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            androidx.compose.foundation.Canvas(
                modifier = Modifier
                    .aspectRatio(PAPER_W.toFloat() / PAPER_H)
                    .background(Color.White)
                    .clipToBounds()
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            down.consume()
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            val stabilizer = StrokeStabilizer(
                                down.position.x, down.position.y, if (tool == 0) smooth else 0f,
                            )
                            val points = mutableListOf(Vec2(down.position.x / w, down.position.y / h))
                            var stroke = DrawStroke(
                                points = points.toList(),
                                colorHex = color,
                                width = width,
                                brush = if (tool == 2) "fill" else if (tool == 1) "line" else brush,
                            )
                            var finger = down.position
                            var last = down.position
                            if (tool == 0) live = stroke
                            while (true) {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                change.consume()
                                finger = change.position
                                if (hypot(finger.x - last.x, finger.y - last.y) < 3f) continue
                                last = finger
                                stabilizer.move(finger.x, finger.y)
                                points.add(Vec2(stabilizer.x / w, stabilizer.y / h))
                                stroke = stroke.copy(points = points.toList())
                                if (tool == 0) live = stroke
                            }
                            stabilizer.finish(finger.x, finger.y).forEach { points.add(Vec2(it.first / w, it.second / h)) }
                            latestCommit(stroke.copy(points = if (tool == 2) points.take(1) else points.toList()))
                            live = null
                        }
                    },
            ) {
                drawIntoCanvas { canvas ->
                    DrawingRenderer.draw(
                        canvas.nativeCanvas,
                        live?.let { strokes + it } ?: strokes,
                        size.width,
                        size.height,
                    )
                }
            }
        }

        SubToggleBar(
            options = listOf("Kuas", "Penghapus", "Isi"),
            selectedIndex = tool,
            onSelect = { tool = it },
        )
        Row(Modifier.fillMaxWidth()) {
            Colors.forEach { hex ->
                val selected = color == hex
                Box(Modifier.weight(1f).size(40.dp).clickable { color = hex }, contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .size(if (selected) 30.dp else 24.dp)
                            .background(Color(hex), CircleShape)
                            .border(if (selected) 3.dp else 1.dp, if (selected) SketchYellow else StudioOutline, CircleShape),
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("Garis" to "line", "Pensil" to "pencil", "Spidol" to "marker", "Cat air" to "water", "Smudge" to "smudge")
                .forEach { (label, kind) ->
                    StudioChip(label, brush == kind && tool == 0, { brush = kind; tool = 0 }, Modifier.weight(1f))
                }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("Tipis" to 0.008f, "Sedang" to 0.016f, "Tebal" to 0.032f, "Jumbo" to 0.06f).forEach { (label, size) ->
                StudioChip(label, width == size, { width = size }, Modifier.weight(1f))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("Bebas" to 0f, "Halus" to 0.55f, "Super" to 0.82f).forEach { (label, value) ->
                StudioChip(label, smooth == value, { smooth = value }, Modifier.weight(1f))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            StudioChip("Undo", false, {
                undo.lastOrNull()?.let {
                    redo = redo + listOf(strokes)
                    strokes = it
                    undo = undo.dropLast(1)
                    GambarStore.save(context, it)
                }
            }, Modifier.weight(1f))
            StudioChip("Redo", false, {
                redo.lastOrNull()?.let {
                    undo = undo + listOf(strokes)
                    strokes = it
                    redo = redo.dropLast(1)
                    GambarStore.save(context, it)
                }
            }, Modifier.weight(1f))
            StudioChip("Hapus semua", false, { setStrokes(emptyList()) }, Modifier.weight(1f))
        }
        Text("Gambar tersimpan otomatis.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    }
}
