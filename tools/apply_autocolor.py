import pathlib

def sub(path, old, new):
    p = pathlib.Path(path)
    s = p.read_text(encoding='utf-8')
    assert s.count(old) == 1, (path, old, s.count(old))
    p.write_text(s.replace(old, new), encoding='utf-8')

G = 'app/src/main/java/com/example/ui/components/GambarScreen.kt'
def g(old, new):
    sub(G, old, new)

g('import com.example.ui.MAX_DRAW_LAYERS\n', 'import com.example.ui.MAX_DRAW_LAYERS\nimport com.example.ui.autoColor\n')
g('// 0 kuas, 1 penghapus, 2 isi, 3 dorong', '// 0 kuas, 1 penghapus, 2 isi, 3 dorong, 4 warnai otomatis')
g('    var fastInk by remember { mutableStateOf(false) }\n', '''    var fastInk by remember { mutableStateOf(false) }
    var hints by remember { mutableStateOf(listOf<DrawStroke>()) }
    var light by remember { mutableStateOf(-1) } // -1 kiri atas, 1 kanan atas, 0 tanpa bayangan
''')
g('            3 -> pushPreview?.let { setStrokes(it) }\n', '            3 -> pushPreview?.let { setStrokes(it) }\n            4 -> hints = hints + stroke.copy(points = stroke.points.take(1), colorHex = color)\n')
g('    fun open(id: Int) {\n', '''    fun colorize() {
        val source = doc
        val targets = hints.filter { it.layer == activeLayer().id }
        if (targets.isEmpty()) {
            onMessage("Ketuk dulu area yang mau diwarnai.")
            return
        }
        val hidden = source.layers.filter { it.hidden }.map { it.id }.toSet()
        val lines = source.strokes.filter { it.brush != "fill" && it.brush != "smudge" && !it.lock && it.layer !in hidden }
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

    fun open(id: Int) {
        hints = emptyList()
''')
g('                    native.restore()\n', '''                    if (tool == 4) {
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
''')
g('options = listOf("Kuas", "Penghapus", "Isi", "Dorong"),', 'options = listOf("Kuas", "Penghapus", "Isi", "Dorong", "Warnai"),')
g('        Row(Modifier.fillMaxWidth()) {\n            Colors.forEach { hex ->', '''        if (tool == 4) {
            Text("Pilih warna, ketuk tiap area, lalu tekan Warnai.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                StudioChip("Warnai (${hints.count { it.layer == activeLayer().id }})", false, { if (!busy) colorize() }, Modifier.weight(1f))
                val lightName = when (light) { -1 -> "Cahaya kiri"; 1 -> "Cahaya kanan"; else -> "Tanpa bayangan" }
                StudioChip(lightName, light != 0, { light = when (light) { -1 -> 1; 1 -> 0; else -> -1 } }, Modifier.weight(1f))
                StudioChip("Hapus titik", false, { hints = emptyList() }, Modifier.weight(1f))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Colors.forEach { hex ->''')

sub('ROADMAP.md', '- [ ] **Auto-Color & Cel-Shading AI (`.onnx`):** Mewarnai dan menambahkan bayangan kartun otomatis pada gambar garis hitam-putih dari beberapa titik warna petunjuk.', '''- [ ] **Auto-Color & Cel-Shading AI (`.onnx`):** Mewarnai dan menambahkan bayangan kartun otomatis pada gambar garis hitam-putih dari beberapa titik warna petunjuk.
  - [x] Versi tanpa AI di layar Gambar: titik warna, isi otomatis, dan bayangan kartun
  - [ ] Model `.onnx` (hanya kalau versi tanpa AI kurang)''')
p = pathlib.Path('PENGUJIAN.md')
p.write_text(p.read_text(encoding='utf-8').rstrip('\n') + "\n- [ ] Warnai otomatis: gambar dua bentuk tertutup (satu bercelah kecil), beri titik warna, tekan Warnai; warna tidak bocor, bayangan di sisi berlawanan cahaya, Undo mengembalikan.\n", encoding='utf-8')
pathlib.Path(__file__).unlink()
