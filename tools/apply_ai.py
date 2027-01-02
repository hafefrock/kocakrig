import pathlib

def sub(path, old, new):
    p = pathlib.Path(path)
    s = p.read_text(encoding='utf-8')
    assert s.count(old) == 1, (path, old, s.count(old))
    p.write_text(s.replace(old, new), encoding='utf-8')

J = 'app/src/main/java/com/example/'

# Model tidak lagi diunduh saat build maupun ikut di APK
p = pathlib.Path('app/build.gradle.kts')
s = p.read_text(encoding='utf-8')
a = s.index('// Model Auto-Cutout')
b = s.index('android {\n', a)
p.write_text(s[:a] + s[b:], encoding='utf-8')

sub('app/src/main/AndroidManifest.xml', '<uses-permission android:name="android.permission.RECORD_AUDIO" />', '<uses-permission android:name="android.permission.RECORD_AUDIO" />\n    <uses-permission android:name="android.permission.INTERNET" />')
sub(J + 'MainActivity.kt', '        AnimatedContent(\n', '        com.example.ai.ModelDownloadDialog()\n        AnimatedContent(\n')

w = J + 'audio/Whisper.kt'
s = pathlib.Path(w).read_text(encoding='utf-8')
a = s.index('    /** whisper.cpp butuh berkas biasa')
b = s.index('    /** Berkas audio apa pun', a)
pathlib.Path(w).write_text(s[:a] + '''    private fun model(context: Context): File {
        File(context.filesDir, "ggml-tiny.bin").delete()
        check(ModelStore.ensure(context, ModelStore.whisper)) { "Model subtitle belum diunduh" }
        return ModelStore.file(context, ModelStore.whisper)
    }

''' + s[b:], encoding='utf-8')
sub(w, 'import android.content.Context\n', 'import android.content.Context\nimport com.example.ai.ModelStore\n')

c = J + 'export/AutoCutout.kt'
sub(c, 'val model = context.assets.open("u2netp.onnx").use { it.readBytes() }', 'check(ModelStore.ensure(context, ModelStore.cutout)) { "Model cutout belum diunduh" }\n        val model = ModelStore.file(context, ModelStore.cutout).absolutePath')
sub(c, 'import ai.onnxruntime.OrtEnvironment\n', 'import ai.onnxruntime.OrtEnvironment\nimport com.example.ai.ModelStore\n')

n = J + 'audio/NativePhones.kt'
s = pathlib.Path(n).read_text(encoding='utf-8')
a = s.index('    /** PocketSphinx butuh berkas biasa')
pathlib.Path(n).write_text(s[:a] + '''    private fun modelDir(context: Context): String {
        check(ModelStore.ensure(context, ModelStore.phones, askOnce = true)) { "Model lip-sync belum diunduh" }
        return File(context.filesDir, "phones-5.0.3").absolutePath
    }
}
''', encoding='utf-8')
s = pathlib.Path(n).read_text(encoding='utf-8')
a = s.index('    private val files = listOf(')
b = s.index('    private external fun find', a)
pathlib.Path(n).write_text(s[:a] + s[b:], encoding='utf-8')
sub(n, 'import android.util.LruCache\n', 'import android.util.LruCache\nimport com.example.ai.ModelStore\n')

# Coretan "image": hasil AI disimpan sebagai gambar di bawah garis
sub(J + 'model/StudioModels.kt', '    val lock: Boolean = false,\n    /** Khusus brush "fill"', '    val lock: Boolean = false,\n    /** Khusus brush "image": berkas gambar selebar kertas. */\n    val image: String = "",\n    /** Khusus brush "fill"')
r = J + 'rig/DrawingRenderer.kt'
sub(r, '            if (stroke.brush == "fill") {\n', '''            if (stroke.brush == "image") {
                val picture = images.get(stroke.image)
                    ?: android.graphics.BitmapFactory.decodeFile(stroke.image)?.also { images.put(stroke.image, it) }
                picture?.let {
                    canvas.drawBitmap(it, null, android.graphics.RectF(0f, 0f, stageW, stageH), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
                }
            } else if (stroke.brush == "fill") {
''')
sub(r, '    internal fun drawStrokes(', '    private val images = android.util.LruCache<String, android.graphics.Bitmap>(6)\n\n    internal fun drawStrokes(')

d = J + 'ui/StudioDrawOps.kt'
sub(d, 'it.brush != "fill" && it.brush != "smudge" && !it.lock', 'it.brush != "fill" && it.brush != "smudge" && it.brush != "image" && !it.lock')
sub(d, 'val firstLine = strokes.indexOfFirst { it.layer == fill.layer }', 'val firstLine = strokes.indexOfFirst { it.layer == fill.layer && it.brush != "image" }')

G = J + 'ui/components/GambarScreen.kt'
def g(old, new):
    sub(G, old, new)

g('import com.example.model.DrawLayer\n', 'import com.example.ai.AiColor\nimport com.example.ai.ModelStore\nimport com.example.model.DrawLayer\n')
g('.put("lock", s.lock),', '.put("lock", s.lock)\n                            .put("image", s.image),')
g('lock = o.optBoolean("lock"),', 'lock = o.optBoolean("lock"),\n                image = o.optString("image"),')
g('val mine = doc.strokes.filter { it.layer == layer.id }', 'val mine = doc.strokes.filter { it.layer == layer.id && it.brush != "image" }')
g('setStrokes(doc.strokes.filter { it.layer != layer.id || it in kept })', 'setStrokes(doc.strokes.filter { it.layer != layer.id || it.brush == "image" || it in kept })')
g('it.brush != "fill" && it.brush != "smudge" && !it.lock && it.layer !in hidden', 'it.brush != "fill" && it.brush != "smudge" && it.brush != "image" && !it.lock && it.layer !in hidden')
g('    fun open(id: Int) {\n', '''    fun colorizeAi() {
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
''')
g('                StudioChip("Hapus titik", false, { hints = emptyList() }, Modifier.weight(1f))\n            }\n', '''                StudioChip("Hapus titik", false, { hints = emptyList() }, Modifier.weight(1f))
            }
            StudioChip("Warnai AI", false, { if (!busy) colorizeAi() }, Modifier.fillMaxWidth())
''')

sub('ROADMAP.md', '  - [ ] Model `.onnx` (hanya kalau versi tanpa AI kurang)', '  - [x] Model `.onnx` (SketchColorization): tombol Warnai AI di layar Gambar\n- [x] Semua model AI diunduh dari dalam aplikasi, tidak ikut di APK')
p = pathlib.Path('PENGUJIAN.md')
p.write_text(p.read_text(encoding='utf-8').rstrip('\n') + "\n- [ ] Unduh model: pertama kali pakai Warnai AI, Auto-Subtitle, Auto-Cutout, dan lip-sync muncul permintaan unduh; progres jalan; setelah selesai jalan tanpa internet.\n- [ ] Warnai AI: garis + titik warna, hasil muncul di bawah garis, bisa Undo, tetap ada setelah dibuka ulang, aplikasi tidak keluar karena memori.\n", encoding='utf-8')
pathlib.Path(__file__).unlink()
