import pathlib

def sub(path, old, new, count=1):
    p = pathlib.Path(path)
    s = p.read_text(encoding='utf-8')
    assert s.count(old) == count, (path, old, s.count(old))
    p.write_text(s.replace(old, new), encoding='utf-8')

J = 'app/src/main/java/com/example/'
G = J + 'ui/components/GambarScreen.kt'
def g(old, new, count=1):
    sub(G, old, new, count)

g('import android.graphics.Color as AndroidColor\n', 'import android.graphics.Color as AndroidColor\nimport android.net.Uri\n')
g('import androidx.activity.compose.BackHandler\n', '''import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
''')
g('import com.example.model.DrawStroke\n', 'import com.example.model.DrawLayer\nimport com.example.model.DrawStroke\n')
g('import com.example.ui.eraseStrokes\n', '''import com.example.ui.MAX_DRAW_LAYERS
import com.example.ui.eraseStrokes
import com.example.ui.inkLines
import com.example.ui.pushStrokes
import com.example.ui.traceStrokes
''')

# dokumen = coretan + lapisan (berkas lama berupa array tetap terbaca)
g('/** Gambar yang sedang dikerjakan', '''/** Isi satu gambar. */
private data class Doc(
    val strokes: List<DrawStroke> = emptyList(),
    val layers: List<DrawLayer> = listOf(DrawLayer()),
)

/** Gambar yang sedang dikerjakan''')
g('fun save(context: Context, strokes: List<DrawStroke>) {', 'fun save(context: Context, doc: Doc) {')
g('strokes.forEach { s ->', 'doc.strokes.forEach { s ->')
g('.put("rings", JSONArray(s.rings)),', '''.put("rings", JSONArray(s.rings))
                            .put("layer", s.layer)
                            .put("lock", s.lock),''')
g('temp.writeText(array.toString())', '''val layers = JSONArray()
                doc.layers.forEach {
                    layers.put(JSONObject().put("id", it.id).put("blend", it.blend).put("clip", it.clip).put("hidden", it.hidden))
                }
                temp.writeText(JSONObject().put("strokes", array).put("layers", layers).toString())''')
g('''    fun load(context: Context): List<DrawStroke> = runCatching {
        val array = JSONArray(file(context).readText())
        List(array.length()) { i ->''', '''    fun load(context: Context): Doc = runCatching {
        val text = file(context).readText()
        val root = if (text.startsWith("[")) null else JSONObject(text)
        val array = root?.getJSONArray("strokes") ?: JSONArray(text)
        val layerArray = root?.getJSONArray("layers") ?: JSONArray()
        val layers = List(layerArray.length()) { i ->
            val o = layerArray.getJSONObject(i)
            DrawLayer(o.getInt("id"), o.getString("blend"), o.getBoolean("clip"), o.getBoolean("hidden"))
        }
        val strokes = List(array.length()) { i ->''')
g('''                rings = List(r.length()) { r.getInt(it) },
            )
        }
    }.getOrDefault(emptyList())''', '''                rings = List(r.length()) { r.getInt(it) },
                layer = o.optInt("layer"),
                lock = o.optBoolean("lock"),
            )
        }
        Doc(strokes, layers.ifEmpty { listOf(DrawLayer()) })
    }.getOrDefault(Doc())''')

g('private fun renderPaper(strokes: List<DrawStroke>, background: Int)', 'private fun renderPaper(doc: Doc, background: Int)')
g('DrawingRenderer.draw(Canvas(ink), strokes, PAPER_W.toFloat(), PAPER_H.toFloat())', 'DrawingRenderer.draw(Canvas(ink), doc.strokes, PAPER_W.toFloat(), PAPER_H.toFloat(), doc.layers)')
g('private fun savePropPng(context: Context, strokes: List<DrawStroke>)', 'private fun savePropPng(context: Context, doc: Doc)')
g('renderPaper(strokes, AndroidColor.TRANSPARENT)', 'renderPaper(doc, AndroidColor.TRANSPARENT)')
g('private fun saveToGallery(context: Context, strokes: List<DrawStroke>)', 'private fun saveToGallery(context: Context, doc: Doc)')
g('renderPaper(strokes, AndroidColor.WHITE)', 'renderPaper(doc, AndroidColor.WHITE)')

g('var strokes by remember { mutableStateOf(GambarStore.load(context)) }', 'var doc by remember { mutableStateOf(GambarStore.load(context)) }')
g('var undo by remember { mutableStateOf(listOf<List<DrawStroke>>()) }\n    var redo by remember { mutableStateOf(listOf<List<DrawStroke>>()) }', '''var undo by remember { mutableStateOf(listOf<Doc>()) }
    var redo by remember { mutableStateOf(listOf<Doc>()) }
    var layerId by remember { mutableStateOf(0) }
    var alphaLock by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var pushPreview by remember { mutableStateOf<List<DrawStroke>?>(null) }''')
g('// 0 kuas, 1 penghapus, 2 isi', '// 0 kuas, 1 penghapus, 2 isi, 3 dorong')

p = pathlib.Path(G)
s = p.read_text(encoding='utf-8')
start = s.index('    fun setStrokes(next: List<DrawStroke>) {')
end = s.index('    Column(\n        modifier = Modifier.fillMaxSize().statusBarsPadding()')
logic = '''    val ratio = PAPER_W.toFloat() / PAPER_H
    fun activeLayer() = doc.layers.firstOrNull { it.id == layerId } ?: doc.layers.last()

    fun change(next: Doc) {
        if (next == doc) return
        undo = (undo + doc).takeLast(50)
        redo = emptyList()
        doc = next
        GambarStore.save(context, next)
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
                val mine = doc.strokes.filter { it.layer == layer.id }
                val kept = eraseStrokes(mine, stroke, ratio).toSet()
                setStrokes(doc.strokes.filter { it.layer != layer.id || it in kept })
            }
            2 -> {
                val hidden = doc.layers.filter { it.hidden }.map { it.id }.toSet()
                val scene = SceneState(strokes = doc.strokes.filter { it.layer !in hidden })
                val fill = fillArea(scene, stroke, ratio)
                if (fill == null) onMessage("Ketuk di area kosong, bukan di garis.") else setStrokes(insertFill(doc.strokes, fill))
            }
            3 -> pushPreview?.let { setStrokes(it) }
            else -> setStrokes(doc.strokes + stroke)
        }
    }
    val latestCommit by rememberUpdatedState(::commit)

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

'''
p.write_text(s[:start] + logic + s[end:], encoding='utf-8')

g('if (strokes.isNotEmpty()) scope.launch', 'if (doc.strokes.isNotEmpty()) scope.launch', 2)
g('saveToGallery(context, strokes)', 'saveToGallery(context, doc)')
g('savePropPng(context, strokes)', 'savePropPng(context, doc)')

g('down.position.x, down.position.y, if (tool == 0) smooth else 0f,', 'down.position.x, down.position.y, if (tool == 0 && !busy) smooth else 0f,')
g('brush = if (tool == 2) "fill" else if (tool == 1) "line" else brush,', '''brush = if (tool == 2) "fill" else if (tool == 0) brush else "line",
                                layer = activeLayer().id,
                                lock = tool == 0 && alphaLock && brush != "water" && brush != "smudge",''')
g('''                                if (tool == 0) live = stroke
                            }''', '''                                if (tool == 0) live = stroke
                                if (tool == 3 && !activeLayer().hidden) {
                                    pushPreview = pushStrokes(
                                        pushPreview ?: doc.strokes, activeLayer().id,
                                        stroke.copy(points = points.takeLast(2)), w / h, width,
                                    )
                                }
                            }''')
g('''                            live = null\n                        }''', '''                            live = null\n                            pushPreview = null\n                        }''')
g('live?.let { strokes + it } ?: strokes,\n                        size.width,\n                        size.height,', 'pushPreview ?: live?.let { doc.strokes + it } ?: doc.strokes,\n                        size.width,\n                        size.height,\n                        doc.layers,')

g('''        SubToggleBar(\n            options = listOf("Kuas", "Penghapus", "Isi"),''', '''        Column(
            modifier = Modifier.fillMaxWidth().heightIn(max = 270.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
        SubToggleBar(
            options = listOf("Kuas", "Penghapus", "Isi", "Dorong"),''')

s = p.read_text(encoding='utf-8')
start = s.index('        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {\n            StudioChip("Undo"')
end = s.rindex('    }\n}\n')
bottom = '''        val active = activeLayer()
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
                    GambarStore.save(context, it)
                }
            }, Modifier.weight(1f))
            StudioChip("Redo", false, {
                redo.lastOrNull()?.let {
                    undo = undo + doc
                    doc = it
                    redo = redo.dropLast(1)
                    GambarStore.save(context, it)
                }
            }, Modifier.weight(1f))
            StudioChip("Hapus semua", false, { setStrokes(emptyList()) }, Modifier.weight(1f))
        }
        Text(
            if (busy) "Sedang memproses..." else "Gambar tersimpan otomatis.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )
'''
p.write_text(s[:start] + bottom + s[end:], encoding='utf-8')

sub(J + 'ui/StudioDrawOps.kt', 'private fun inkLines(', 'internal fun inkLines(')
sub(J + 'ui/StudioTraceOps.kt', 'private fun traceStrokes(app: Application,', 'internal fun traceStrokes(app: android.content.Context,')
sub(J + 'ui/StudioTraceOps.kt', 'private fun loadForTrace(app: Application,', 'private fun loadForTrace(app: android.content.Context,')
sub('ROADMAP.md', '  - [ ] Lapisan, dorong, rapikan, jiplak, tinta cepat, dan zoom kanvas\n', '  - [x] Lapisan (blend, clipping mask, alpha lock), dorong, rapikan, dan jiplak gambar\n  - [ ] Tinta cepat dan zoom kanvas\n')
p = pathlib.Path('PENGUJIAN.md')
p.write_text(p.read_text(encoding='utf-8').rstrip('\n') + "\n- [ ] Layar Gambar: tambah lapisan, blend, klip, kunci alfa, Dorong, Rapikan, Jiplak; semuanya bisa di-Undo dan tetap ada setelah dibuka ulang.\n", encoding='utf-8')
pathlib.Path(__file__).unlink()
