import pathlib

def sub(path, old, new, count=1):
    p = pathlib.Path(path)
    s = p.read_text(encoding='utf-8')
    assert s.count(old) == count, (path, old, s.count(old))
    p.write_text(s.replace(old, new), encoding='utf-8')

G = 'app/src/main/java/com/example/ui/components/GambarScreen.kt'
def g(old, new, count=1):
    sub(G, old, new, count)

g('/** Gambar yang sedang dikerjakan, disimpan otomatis terpisah dari proyek animasi. */', '/** Semua gambar disimpan otomatis di folder "gambar", terpisah dari proyek animasi. */')
g('private fun file(context: Context) = File(context.filesDir, "gambar.json")', '''private fun dir(context: Context) = File(context.filesDir, "gambar").apply {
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
    }''')
g('fun save(context: Context, doc: Doc) {', 'fun save(context: Context, id: Int, doc: Doc) {')
g('val temp = File(app.filesDir, "gambar.tmp")', 'val temp = File(dir(app), "$id.tmp")')
g('temp.renameTo(file(app))', 'temp.renameTo(file(app, id))')
g('''    fun load(context: Context): Doc = runCatching {
        val text = file(context).readText()''', '''    fun load(context: Context, id: Int): Doc = runCatching {
        flush()
        val text = file(context, id).readText()''')

g('var doc by remember { mutableStateOf(GambarStore.load(context)) }', '''var drawingId by remember { mutableStateOf(GambarStore.current(context)) }
    var doc by remember { mutableStateOf(GambarStore.load(context, drawingId)) }
    var showGallery by remember { mutableStateOf(false) }''')
g('GambarStore.save(context, next)', 'GambarStore.save(context, drawingId, next)')
g('GambarStore.save(context, it)', 'GambarStore.save(context, drawingId, it)', 2)

g('    fun tidy() {', '''    fun open(id: Int) {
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

    fun tidy() {''')

g('StudioChip("Kembali", false, onBack, Modifier.weight(1f))', '''StudioChip("Kembali", false, onBack, Modifier.weight(1f))
            StudioChip("Galeri", false, {
                if (!busy) {
                    GambarStore.save(context, drawingId, doc)
                    showGallery = true
                }
            }, Modifier.weight(1f))''')

g('@Composable\nfun GambarScreen(', '''@Composable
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
fun GambarScreen(''')

g('import androidx.compose.foundation.background\n', '''import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.asImageBitmap
''')

sub('ROADMAP.md', '  - [ ] Banyak proyek gambar (sekarang satu, tersimpan otomatis dan terpisah)\n', '  - [x] Banyak proyek gambar dengan galeri (baru, buka, hapus)\n')
p = pathlib.Path('PENGUJIAN.md')
p.write_text(p.read_text(encoding='utf-8').rstrip('\n') + "\n- [ ] Galeri gambar: gambar lama muncul sebagai Gambar 1; buat baru, pindah-pindah, hapus; isi tiap gambar tidak tercampur.\n", encoding='utf-8')
pathlib.Path(__file__).unlink()
