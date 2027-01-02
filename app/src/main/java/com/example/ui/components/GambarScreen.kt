package com.example.ui.components

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import com.example.ai.AiColor
import com.example.ai.ModelStore
import com.example.model.DrawLayer
import com.example.model.DrawStroke
import com.example.model.SceneState
import com.example.model.Vec2
import com.example.rig.DrawingRenderer
import com.example.rig.StrokeStabilizer
import com.example.ui.MAX_DRAW_LAYERS
import com.example.ui.autoColor
import com.example.ui.eraseStrokes
import com.example.ui.inkLines
import com.example.ui.pushStrokes
import com.example.ui.traceStrokes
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

/** Isi satu gambar. */
private data class Doc(
    val strokes: List<DrawStroke> = emptyList(),
    val layers: List<DrawLayer> = listOf(DrawLayer()),
)

/** Semua gambar disimpan otomatis di folder "gambar", terpisah dari proyek animasi. */
private object GambarStore {
    private val writer = Executors.newSingleThreadExecutor()

    private fun dir(context: Context) = File(context.filesDir, "gambar").apply {
        if (!exists()) {
            mkdirs()
            // Pindahkan gambar tunggal dari versi sebelumnya
            val old = File(context.filesDir, "gambar.json")
            if (old.exists()) old.renameTo(File(this, "1.json"))
        }
    }

    private fun file(context: Context, id: Int) = File(dir(context), "$id.json")

    /** Tunggu semua penyimpanan selesai sebelum membaca. */
    private fun flush() {
        writer.submit {}.get()
    }

    fun list(context: Context): List<Int> {
        flush()
        return dir(context).listFiles().orEmpty()
            .filter { it.name.endsWith(".json") }
            .sortedByDescending { it.lastModified() }
            .mapNotNull { it.name.removeSuffix(".json").toIntOrNull() }
    }

    fun current(context: Context): Int {
        val all = list(context)
        val saved = runCatching { File(dir(context), "aktif.txt").readText().toInt() }.getOrNull()
        return if (saved != null && saved in all) saved else all.firstOrNull() ?: 1
    }

    fun setCurrent(context: Context, id: Int) {
        runCatching { File(dir(context), "aktif.txt").writeText(id.toString()) }
    }

    fun delete(context: Context, id: Int) {
        flush()
        file(context, id).delete()
    }

    fun save(context: Context, id: Int, doc: Doc) {
        val app = context.applicationContext
        writer.execute {
            runCatching {
                val array = JSONArray()
                doc.strokes.forEach { s ->
                    array.put(
                        JSONObject()
                            .put("color", s.colorHex)
                            .put("width", s.width.toDouble())
                            .put("brush", s.brush)
                            .put("points", JSONArray(s.points.flatMap { listOf(it.x.toDouble(), it.y.toDouble()) }))
                            .put("rings", JSONArray(s.rings))
                            .put("layer", s.layer)
                            .put("lock", s.lock)
                            .put("image", s.image),
                    )
                }
                val temp = File(dir(app), "$id.tmp")
                val layers = JSONArray()
                doc.layers.forEach {
                    layers.put(JSONObject().put("id", it.id).put("blend", it.blend).put("clip", it.clip).put("hidden", it.hidden))
                }
                temp.writeText(JSONObject().put("strokes", array).put("layers", layers).toString())
                temp.renameTo(file(app, id))
            }
        }
    }

    fun load(context: Context, id: Int): Doc = runCatching {
        flush()
        val text = file(context, id).readText()
        val root = if (text.startsWith("[")) null else JSONObject(text)
        val array = root?.getJSONArray("strokes") ?: JSONArray(text)
        val layerArray = root?.getJSONArray("layers") ?: JSONArray()
        val layers = List(layerArray.length()) { i ->
            val o = layerArray.getJSONObject(i)
            DrawLayer(o.getInt("id"), o.getString("blend"), o.getBoolean("clip"), o.getBoolean("hidden"))
        }
        val strokes = List(array.length()) { i ->
            val o = array.getJSONObject(i)
            val p = o.getJSONArray("points")
            val r = o.getJSONArray("rings")
            DrawStroke(
                points = List(p.length() / 2) { Vec2(p.getDouble(2 * it).toFloat(), p.getDouble(2 * it + 1).toFloat()) },
                colorHex = o.getLong("color"),
                width = o.getDouble("width").toFloat(),
                brush = o.getString("brush"),
                rings = List(r.length()) { r.getInt(it) },
                layer = o.optInt("layer"),
                lock = o.optBoolean("lock"),
                image = o.optString("image"),
            )
        }
        Doc(strokes, layers.ifEmpty { listOf(DrawLayer()) })
    }.getOrDefault(Doc())
}

private fun renderPaper(doc: Doc, background: Int, scale: Int = 1): Bitmap {
    val width = PAPER_W * scale
    val height = PAPER_H * scale
    val ink = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    DrawingRenderer.draw(Canvas(ink), doc.strokes, width.toFloat(), height.toFloat(), doc.layers)
    if (background == AndroidColor.TRANSPARENT) return ink
    val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    Canvas(out).apply {
        drawColor(background)
        drawBitmap(ink, 0f, 0f, null)
    }
    ink.recycle()
    return out
}

private fun savePropPng(context: Context, doc: Doc): String {
    val bitmap = renderPaper(doc, AndroidColor.TRANSPARENT)
    val dir = File(context.filesDir, "prop_images").apply { mkdirs() }
    val file = File(dir, "gambar_${System.currentTimeMillis()}.png")
    FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    bitmap.recycle()
    return file.absolutePath
}

/** Simpan ke galeri (Pictures/KocakRig) dengan kertas putih. Android 10+. */
private fun saveToGallery(context: Context, doc: Doc, scale: Int): Boolean {
    if (Build.VERSION.SDK_INT < 29) return false
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "gambar_${System.currentTimeMillis()}.png")
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/KocakRig")
    }
    val bitmap = renderPaper(doc, AndroidColor.WHITE, scale)
    val resolver = context.contentResolver
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
    val ok = resolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } ?: false
    bitmap.recycle()
    return ok
}

private val Colors = listOf(
    0xFF1A1A1AL, 0xFFFFFFFFL, 0xFFEF4444L, 0xFFFB923CL,
    0xFFFFFE22L, 0xFF4ADE80L, 0xFF38BDF8L, 0xFFC084FCL,
)

@Composable
private fun GalleryDialog(
    current: Int,
    onOpen: (Int) -> Unit,
    onNew: () -> Unit,
    onDelete: (Int) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var version by remember { mutableStateOf(0) }
    var confirm by remember { mutableStateOf<Int?>(null) }
    val ids = remember(version) { GambarStore.list(context) }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Gambar saya") },
        confirmButton = { StudioChip("Gambar baru", false, onNew) },
        dismissButton = { StudioChip("Tutup", false, onClose) },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ids, key = { it }) { id ->
                    var thumb by remember { mutableStateOf<Bitmap?>(null) }
                    LaunchedEffect(id) {
                        thumb = withContext(Dispatchers.Default) {
                            runCatching {
                                val saved = GambarStore.load(context, id)
                                Bitmap.createBitmap(192, 256, Bitmap.Config.ARGB_8888).also { bitmap ->
                                    DrawingRenderer.draw(Canvas(bitmap), saved.strokes, 192f, 256f, saved.layers)
                                }
                            }.getOrNull()
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().clickable { onOpen(id) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(Modifier.size(60.dp, 80.dp).background(Color.White)) {
                            thumb?.let { Image(it.asImageBitmap(), contentDescription = null, Modifier.fillMaxSize()) }
                        }
                        Text(if (id == current) "Gambar $id (dibuka)" else "Gambar $id", Modifier.weight(1f))
                        StudioChip(if (confirm == id) "Yakin?" else "Hapus", confirm == id, {
                            if (confirm == id) {
                                onDelete(id)
                                confirm = null
                                version++
                            } else {
                                confirm = id
                            }
                        })
                    }
                }
            }
        },
    )
}

@Composable
fun GambarScreen(
    onBack: () -> Unit,
    onSendToStudio: (String) -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var drawingId by remember { mutableStateOf(GambarStore.current(context)) }
    var doc by remember { mutableStateOf(GambarStore.load(context, drawingId)) }
    var showGallery by remember { mutableStateOf(false) }
    var undo by remember { mutableStateOf(listOf<Doc>()) }
    var redo by remember { mutableStateOf(listOf<Doc>()) }
    var layerId by remember { mutableStateOf(0) }
    var alphaLock by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var pngScale by remember { mutableStateOf(1) } // 1 = 2K, 2 = 4K
    var pushPreview by remember { mutableStateOf<List<DrawStroke>?>(null) }
    var live by remember { mutableStateOf<DrawStroke?>(null) }
    var tool by remember { mutableStateOf(0) } // 0 kuas, 1 penghapus, 2 isi, 3 dorong, 4 warnai otomatis
    var brush by remember { mutableStateOf("pencil") }
    var color by remember { mutableStateOf(0xFF1A1A1AL) }
    var width by remember { mutableStateOf(0.016f) }
    var smooth by remember { mutableStateOf(0.55f) }
    var zoom by remember { mutableStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var fastInk by remember { mutableStateOf(false) }
    var hints by remember { mutableStateOf(listOf<DrawStroke>()) }
    var light by remember { mutableStateOf(-1) } // -1 kiri atas, 1 kanan atas, 0 tanpa bayangan
    val ink = remember { InkController() }
    val inkKind = Build.VERSION.SDK_INT >= 29 && (brush == "line" || brush == "pencil" || brush == "marker")

    BackHandler(onBack = onBack)

    val ratio = PAPER_W.toFloat() / PAPER_H
    fun activeLayer() = doc.layers.firstOrNull { it.id == layerId } ?: doc.layers.last()

    fun change(next: Doc) {
        if (next == doc) return
        undo = (undo + doc).takeLast(50)
        redo = emptyList()
        doc = next
        GambarStore.save(context, drawingId, next)
    }

    fun setStrokes(next: List<DrawStroke>) = change(doc.copy(strokes = next))

    fun commit(stroke: DrawStroke) {
        val layer = activeLayer()
        if (layer.hidden) {
            onMessage("Lapisan ini disembunyikan.")
            return
        }
        when (tool) {
            1 -> {
                // Penghapus hanya mengenai lapisan aktif
                val mine = doc.strokes.filter { it.layer == layer.id && it.brush != "image" }
                val kept = eraseStrokes(mine, stroke, ratio).toSet()
                setStrokes(doc.strokes.filter { it.layer != layer.id || it.brush == "image" || it in kept })
            }
            2 -> {
                val hidden = doc.layers.filter { it.hidden }.map { it.id }.toSet()
                val scene = SceneState(strokes = doc.strokes.filter { it.layer !in hidden })
                val fill = fillArea(scene, stroke, ratio)
                if (fill == null) onMessage("Ketuk di area kosong, bukan di garis.") else setStrokes(insertFill(doc.strokes, fill))
            }
            3 -> pushPreview?.let { setStrokes(it) }
            4 -> hints = hints + stroke.copy(points = stroke.points.take(1), colorHex = color)
            else -> setStrokes(doc.strokes + stroke)
        }
    }
    val latestCommit by rememberUpdatedState(::commit)

    fun colorize() {
        val source = doc
        val targets = hints.filter { it.layer == activeLayer().id }
        if (targets.isEmpty()) {
            onMessage("Ketuk dulu area yang mau diwarnai.")
            return
        }
        val hidden = source.layers.filter { it.hidden }.map { it.id }.toSet()
        val lines = source.strokes.filter { it.brush != "fill" && it.brush != "smudge" && it.brush != "image" && !it.lock && it.layer !in hidden }
        val direction = light
        busy = true
        scope.launch {
            val fills = withContext(Dispatchers.Default) {
                runCatching { autoColor(lines, targets, ratio, direction) }.getOrNull()
            }
            busy = false
            if (fills.isNullOrEmpty() || doc != source) {
                onMessage("Tidak ada area yang bisa diwarnai. Letakkan titik di dalam garis.")
            } else {
                setStrokes(fills.fold(source.strokes) { all, fill -> insertFill(all, fill) })
                hints = emptyList()
            }
        }
    }

    fun colorizeAi() {
        val source = doc
        val layer = activeLayer().id
        val targets = hints.filter { it.layer == layer }
        if (targets.isEmpty()) {
            onMessage("Ketuk dulu beberapa titik warna.")
            return
        }
        val hidden = source.layers.filter { it.hidden }.map { it.id }.toSet()
        val lines = source.strokes.filter {
            it.brush != "fill" && it.brush != "smudge" && it.brush != "image" && !it.lock && it.layer !in hidden
        }
        busy = true
        scope.launch {
            val path = withContext(Dispatchers.IO) {
                runCatching {
                    val app = context.applicationContext
                    if (!ModelStore.ensure(app, ModelStore.color)) return@runCatching null
                    val paper = renderPaper(Doc(lines), AndroidColor.WHITE)
                    val result = AiColor.colorize(
                        app, paper,
                        targets.map { AiColor.Hint(it.points.first().x, it.points.first().y, it.colorHex.toInt()) },
                    )
                    paper.recycle()
                    val file = File(File(app.filesDir, "gambar/ai").apply { mkdirs() }, "${System.currentTimeMillis()}.png")
                    FileOutputStream(file).use { result.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    result.recycle()
                    file.absolutePath
                }.onFailure { error ->
                    withContext(Dispatchers.Main) { onMessage("AI gagal: ${error.message ?: "memori tidak cukup"}") }
                }.getOrNull()
            }
            busy = false
            if (path == null || doc != source) return@launch
            val picture = DrawStroke(
                points = listOf(Vec2(0f, 0f), Vec2(1f, 1f)), width = 0f, brush = "image", layer = layer, image = path,
            )
            val at = source.strokes.indexOfFirst { it.layer == layer }.let { if (it < 0) source.strokes.size else it }
            setStrokes(source.strokes.subList(0, at) + picture + source.strokes.subList(at, source.strokes.size))
            hints = emptyList()
        }
    }

    fun open(id: Int) {
        hints = emptyList()
        drawingId = id
        doc = GambarStore.load(context, id)
        GambarStore.setCurrent(context, id)
        undo = emptyList()
        redo = emptyList()
        layerId = 0
        alphaLock = false
        zoom = 1f
        pan = Offset.Zero
        showGallery = false
    }

    fun newDrawing() {
        val id = (GambarStore.list(context).maxOrNull() ?: 0) + 1
        GambarStore.save(context, id, Doc())
        open(id)
    }

    if (showGallery) {
        GalleryDialog(
            current = drawingId,
            onOpen = { open(it) },
            onNew = { newDrawing() },
            onDelete = { id ->
                GambarStore.delete(context, id)
                if (id == drawingId) {
                    val next = GambarStore.list(context).firstOrNull()
                    if (next != null) open(next) else newDrawing()
                }
            },
            onClose = { showGallery = false },
        )
    }

    fun tidy() {
        val layer = activeLayer()
        val source = doc
        val targets = source.strokes.filter {
            it.layer == layer.id && !it.lock && it.points.size > 1 &&
                (it.brush == "line" || it.brush == "pencil" || it.brush == "marker")
        }
        if (layer.hidden || targets.isEmpty()) {
            onMessage("Tidak ada garis untuk dirapikan.")
            return
        }
        busy = true
        scope.launch {
            val cleaned = withContext(Dispatchers.Default) {
                runCatching { targets.groupBy { it.colorHex }.mapValues { (_, group) -> inkLines(group, ratio) } }.getOrNull()
            }
            busy = false
            if (cleaned == null || cleaned.values.all { it.isEmpty() } || doc != source) {
                onMessage("Garis tidak jadi dirapikan.")
                return@launch
            }
            val ids = targets.map { it.id }.toSet()
            val done = HashSet<Long>()
            setStrokes(
                source.strokes.flatMap { s ->
                    when {
                        s.id !in ids -> listOf(s)
                        done.add(s.colorHex) -> cleaned.getValue(s.colorHex)
                        else -> emptyList()
                    }
                },
            )
        }
    }

    val tracePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            val target = activeLayer().id
            val ink = color
            busy = true
            scope.launch {
                val traced = withContext(Dispatchers.Default) {
                    runCatching { traceStrokes(context.applicationContext, uri, ratio, ink, target) }.getOrNull()
                }
                busy = false
                if (traced.isNullOrEmpty()) {
                    onMessage("Tidak ada garis yang bisa dijiplak.")
                } else {
                    setStrokes(doc.strokes + traced)
                }
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            StudioChip("Kembali", false, onBack, Modifier.weight(1f))
            StudioChip("Galeri", false, {
                if (!busy) {
                    GambarStore.save(context, drawingId, doc)
                    showGallery = true
                }
            }, Modifier.weight(1f))
            StudioChip("Simpan PNG", false, {
                if (doc.strokes.isNotEmpty()) scope.launch {
                    val ok = withContext(Dispatchers.IO) { runCatching { saveToGallery(context, doc, pngScale) }.getOrDefault(false) }
                    onMessage(if (ok) "Tersimpan di Galeri (Pictures/KocakRig)." else "Gagal menyimpan. Perlu Android 10 ke atas; kalau memori kurang, pilih 2K.")
                }
            }, Modifier.weight(1f))
            StudioChip("Kirim ke Studio", false, {
                if (doc.strokes.isNotEmpty()) scope.launch {
                    val path = withContext(Dispatchers.IO) { runCatching { savePropPng(context, doc) }.getOrNull() }
                    if (path != null) onSendToStudio(path) else onMessage("Gagal mengirim gambar.")
                }
            }, Modifier.weight(1f))
        }

        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
            // Sebelum Canvas supaya sentuhan tetap diterima Canvas; tampilannya tetap di atas
            if (fastInk && inkKind && tool == 0) FrontInkOverlay(ink, Modifier.matchParentSize())
            androidx.compose.foundation.Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            down.consume()
                            val boxW = size.width.toFloat().coerceAtLeast(1f)
                            val boxH = size.height.toFloat().coerceAtLeast(1f)
                            val w = minOf(boxW, boxH * ratio)
                            val h = w / ratio
                            val center = Offset(boxW / 2f, boxH / 2f)
                            // Titik layar -> titik pada kertas (0..1)
                            fun toPaper(x: Float, y: Float) = Vec2(
                                (x - center.x - pan.x) / (w * zoom) + 0.5f,
                                (y - center.y - pan.y) / (h * zoom) + 0.5f,
                            )
                            val stabilizer = StrokeStabilizer(
                                down.position.x, down.position.y, if (tool == 0 && !busy) smooth else 0f,
                            )
                            val points = mutableListOf(toPaper(down.position.x, down.position.y))
                            var stroke = DrawStroke(
                                points = points.toList(),
                                colorHex = color,
                                width = width,
                                brush = if (tool == 2) "fill" else if (tool == 0) brush else "line",
                                layer = activeLayer().id,
                                lock = tool == 0 && alphaLock && brush != "water" && brush != "smudge",
                            )
                            var finger = down.position
                            var last = down.position
                            var moving = false // mode dua jari
                            val useInk = fastInk && tool == 0 && !activeLayer().hidden &&
                                (brush == "line" || brush == "pencil" || brush == "marker")
                            val inkRadius = width * minOf(w, h) * zoom / 2f
                            val argb = color.toInt()
                            val inkMode = when (brush) { "pencil" -> 1f; "marker" -> 2f; else -> 0f }
                            var inkX = down.position.x
                            var inkY = down.position.y
                            fun inkTo(x: Float, y: Float) {
                                if (!useInk) return
                                ink.draw(
                                    floatArrayOf(
                                        inkX, inkY, x, y, inkRadius,
                                        (argb shr 16 and 255) / 255f, (argb shr 8 and 255) / 255f, (argb and 255) / 255f,
                                        inkMode,
                                    ),
                                )
                                inkX = x
                                inkY = y
                            }
                            inkTo(inkX, inkY)
                            if (tool == 0) live = stroke
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) break
                                // Jari kedua di awal coretan: batalkan coretan, pindah ke zoom/geser
                                if (!moving && pressed.size > 1 && points.size < 12) {
                                    moving = true
                                    live = null
                                    pushPreview = null
                                    if (useInk) ink.clear()
                                }
                                if (moving) {
                                    if (pressed.size > 1) {
                                        val next = (zoom * event.calculateZoom()).coerceIn(1f, 8f)
                                        val focus = event.calculateCentroid() - center
                                        val moved = focus - (focus - pan) * (next / zoom) + event.calculatePan()
                                        val limitX = w * next / 2f
                                        val limitY = h * next / 2f
                                        pan = Offset(moved.x.coerceIn(-limitX, limitX), moved.y.coerceIn(-limitY, limitY))
                                        zoom = next
                                    }
                                    event.changes.forEach { it.consume() }
                                    continue
                                }
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                change.consume()
                                finger = change.position
                                if (hypot(finger.x - last.x, finger.y - last.y) < 3f) continue
                                last = finger
                                stabilizer.move(finger.x, finger.y)
                                inkTo(stabilizer.x, stabilizer.y)
                                points.add(toPaper(stabilizer.x, stabilizer.y))
                                stroke = stroke.copy(points = points.toList())
                                if (tool == 0) live = stroke
                                if (tool == 3 && !activeLayer().hidden) {
                                    pushPreview = pushStrokes(
                                        pushPreview ?: doc.strokes, activeLayer().id,
                                        stroke.copy(points = points.takeLast(2)), ratio, width,
                                    )
                                }
                            }
                            if (!moving) {
                                stabilizer.finish(finger.x, finger.y).forEach { points.add(toPaper(it.first, it.second)) }
                                latestCommit(stroke.copy(points = if (tool == 2) points.take(1) else points.toList()))
                            }
                            live = null
                            pushPreview = null
                            if (useInk) ink.clear()
                        }
                    },
            ) {
                val w = minOf(size.width, size.height * ratio)
                val h = w / ratio
                drawIntoCanvas { canvas ->
                    val native = canvas.nativeCanvas
                    native.save()
                    native.translate(size.width / 2f + pan.x, size.height / 2f + pan.y)
                    native.scale(zoom, zoom)
                    native.translate(-w / 2f, -h / 2f)
                    native.clipRect(0f, 0f, w, h)
                    native.drawColor(AndroidColor.WHITE)
                    DrawingRenderer.draw(
                        native,
                        pushPreview ?: live?.let { doc.strokes + it } ?: doc.strokes,
                        w,
                        h,
                        doc.layers,
                    )
                    if (tool == 4) {
                        val dot = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                        hints.filter { it.layer == activeLayer().id }.forEach {
                            val p = it.points.first()
                            dot.color = AndroidColor.BLACK
                            native.drawCircle(p.x * w, p.y * h, w * 0.022f / zoom, dot)
                            dot.color = it.colorHex.toInt()
                            native.drawCircle(p.x * w, p.y * h, w * 0.016f / zoom, dot)
                        }
                    }
                    native.restore()
                }
            }
            if (zoom != 1f || pan != Offset.Zero) {
                StudioChip("Pas layar", false, { zoom = 1f; pan = Offset.Zero }, Modifier.align(Alignment.TopEnd))
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().heightIn(max = 270.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
        SubToggleBar(
            options = listOf("Kuas", "Penghapus", "Isi", "Dorong", "Warnai"),
            selectedIndex = tool,
            onSelect = { tool = it },
        )
        if (tool == 4) {
            Text("Pilih warna, ketuk tiap area, lalu tekan Warnai.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                StudioChip("Warnai (${hints.count { it.layer == activeLayer().id }})", false, { if (!busy) colorize() }, Modifier.weight(1f))
                val lightName = when (light) { -1 -> "Cahaya kiri"; 1 -> "Cahaya kanan"; else -> "Tanpa bayangan" }
                StudioChip(lightName, light != 0, { light = when (light) { -1 -> 1; 1 -> 0; else -> -1 } }, Modifier.weight(1f))
                StudioChip("Hapus titik", false, { hints = emptyList() }, Modifier.weight(1f))
            }
            StudioChip("Warnai AI", false, { if (!busy) colorizeAi() }, Modifier.fillMaxWidth())
        }
        Row(Modifier.fillMaxWidth()) {
            Colors.forEach { hex ->
                val selected = color == hex
                Box(
                    Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable { color = hex },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(26.dp)
                            .then(
                                if (selected) Modifier.border(1.5.dp, SketchYellow.copy(alpha = 0.9f), CircleShape) else Modifier,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .size(20.dp)
                                .background(Color(hex), CircleShape)
                                .border(0.6.dp, Color.White.copy(alpha = 0.16f), CircleShape),
                        )
                    }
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
        val active = activeLayer()
        val activeIndex = doc.layers.indexOfFirst { it.id == active.id }
        fun updateLayer(next: DrawLayer) = change(doc.copy(layers = doc.layers.map { if (it.id == next.id) next else it }))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            doc.layers.forEachIndexed { i, layer ->
                StudioChip("Lapis ${i + 1}" + if (layer.clip) " ↓" else "", layer.id == active.id, { layerId = layer.id })
            }
            if (doc.layers.size < MAX_DRAW_LAYERS) {
                StudioChip("+", false, {
                    val id = doc.layers.maxOf { it.id } + 1
                    change(doc.copy(layers = doc.layers + DrawLayer(id = id)))
                    layerId = id
                })
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val blends = listOf("normal", "multiply", "overlay", "screen")
            StudioChip("Blend: ${active.blend}", active.blend != "normal", {
                updateLayer(active.copy(blend = blends[(blends.indexOf(active.blend) + 1) % blends.size]))
            })
            if (activeIndex > 0) StudioChip("Klip", active.clip, { updateLayer(active.copy(clip = !active.clip)) })
            StudioChip("Kunci alfa", alphaLock, { alphaLock = !alphaLock })
            StudioChip("Sembunyi", active.hidden, { updateLayer(active.copy(hidden = !active.hidden)) })
            if (doc.layers.size > 1) {
                StudioChip("Hapus lapis", false, {
                    val left = doc.layers.filterNot { it.id == active.id }
                        .mapIndexed { i, l -> if (i == 0) l.copy(clip = false) else l }
                    change(Doc(doc.strokes.filterNot { it.layer == active.id }, left))
                })
            }
        }
        if (inkKind) {
            StudioChip("Tinta cepat (beta)", fastInk, { fastInk = !fastInk }, Modifier.fillMaxWidth())
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            StudioChip("PNG 2K", pngScale == 1, { pngScale = 1 }, Modifier.weight(1f))
            StudioChip("PNG 4K", pngScale == 2, { pngScale = 2 }, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            StudioChip("Rapikan", false, { if (!busy) tidy() }, Modifier.weight(1f))
            StudioChip("Jiplak gambar", false, {
                if (!busy) tracePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }, Modifier.weight(1f))
        }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            StudioChip("Undo", false, {
                undo.lastOrNull()?.let {
                    redo = redo + doc
                    doc = it
                    undo = undo.dropLast(1)
                    GambarStore.save(context, drawingId, it)
                }
            }, Modifier.weight(1f))
            StudioChip("Redo", false, {
                redo.lastOrNull()?.let {
                    undo = undo + doc
                    doc = it
                    redo = redo.dropLast(1)
                    GambarStore.save(context, drawingId, it)
                }
            }, Modifier.weight(1f))
            StudioChip("Hapus semua", false, { setStrokes(emptyList()) }, Modifier.weight(1f))
        }
        Text(
            if (busy) "Sedang memproses..." else "Gambar tersimpan otomatis.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )
    }
}
