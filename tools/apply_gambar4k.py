import pathlib

def sub(path, old, new, count=1):
    p = pathlib.Path(path)
    s = p.read_text(encoding='utf-8')
    assert s.count(old) == count, (path, old, s.count(old))
    p.write_text(s.replace(old, new), encoding='utf-8')

J = 'app/src/main/java/com/example/'

# Studio kembali maksimal 1080p
sub(J + 'model/StudioModels.kt', '    QHD_2K("2K", 1440, 12_000_000),\n    UHD_4K("4K", 2160, 28_000_000),\n', '')
pathlib.Path(J + 'export/ExportSupport.kt').unlink()
u = J + 'ui/components/ProjectsAndExportSheets.kt'
s = pathlib.Path(u).read_text(encoding='utf-8')
a = s.index('    val supported = androidx.compose.runtime.remember(aspectMode, fpsOption) {')
b = s.index('    val speedHint = when {')
s = s[:a] + s[b:]
a = s.index('        resolution.shortEdge > 1080 ->')
b = s.index('        resolution == ExportResolution.FHD_1080P && fpsOption', a)
s = s[:a] + s[b:]
pathlib.Path(u).write_text(s, encoding='utf-8')
sub(u, '                    supported.chunked(3).forEach { line ->\n', '')
sub(u, '                        line.forEach { res ->', '                        ExportResolution.entries.forEach { res ->')
sub(u, '                    }\n                    }\n                }\n\n                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {\n                    Text("Frame Rate (FPS)"',
       '                    }\n                }\n\n                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {\n                    Text("Frame Rate (FPS)"')

# Layar Gambar: Simpan PNG bisa 2K atau 4K (rasio 3:4)
G = J + 'ui/components/GambarScreen.kt'
sub(G, 'private fun renderPaper(doc: Doc, background: Int): Bitmap {', 'private fun renderPaper(doc: Doc, background: Int, scale: Int = 1): Bitmap {\n    val width = PAPER_W * scale\n    val height = PAPER_H * scale')
sub(G, '''    val ink = Bitmap.createBitmap(PAPER_W, PAPER_H, Bitmap.Config.ARGB_8888)
    DrawingRenderer.draw(Canvas(ink), doc.strokes, PAPER_W.toFloat(), PAPER_H.toFloat(), doc.layers)''', '''    val ink = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    DrawingRenderer.draw(Canvas(ink), doc.strokes, width.toFloat(), height.toFloat(), doc.layers)''')
sub(G, '    val out = Bitmap.createBitmap(PAPER_W, PAPER_H, Bitmap.Config.ARGB_8888)\n', '    val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)\n')
sub(G, 'private fun saveToGallery(context: Context, doc: Doc): Boolean {', 'private fun saveToGallery(context: Context, doc: Doc, scale: Int): Boolean {')
# render dulu, supaya tidak ada berkas kosong di galeri kalau memori tidak cukup
sub(G, '    val resolver = context.contentResolver\n', '    val bitmap = renderPaper(doc, AndroidColor.WHITE, scale)\n    val resolver = context.contentResolver\n')
sub(G, '    val bitmap = renderPaper(doc, AndroidColor.WHITE)\n', '')
sub(G, 'saveToGallery(context, doc)', 'saveToGallery(context, doc, pngScale)')
sub(G, '    var busy by remember { mutableStateOf(false) }\n', '    var busy by remember { mutableStateOf(false) }\n    var pngScale by remember { mutableStateOf(1) } // 1 = 2K, 2 = 4K\n')
sub(G, '"Gagal menyimpan. Perlu Android 10 ke atas."', '"Gagal menyimpan. Perlu Android 10 ke atas; kalau memori kurang, pilih 2K."')
sub(G, '        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {\n            StudioChip("Rapikan"', '''        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            StudioChip("PNG 2K", pngScale == 1, { pngScale = 1 }, Modifier.weight(1f))
            StudioChip("PNG 4K", pngScale == 2, { pngScale = 2 }, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            StudioChip("Rapikan"''')

sub('ROADMAP.md', 'Ekspor MP4 2K/4K (hanya tampil kalau encoder HP mendukung)', 'Simpan PNG 2K/4K di layar Gambar (video Studio tetap maksimal 1080p)')
p = pathlib.Path('PENGUJIAN.md')
lines = [l for l in p.read_text(encoding='utf-8').rstrip('\n').split('\n') if not l.startswith('- [ ] Ekspor 2K/4K')]
p.write_text('\n'.join(lines) + "\n- [ ] Layar Gambar, PNG 4K: pilih 4K lalu Simpan PNG dengan beberapa lapisan dan cat air; ukuran 3072x4096 dan aplikasi tidak macet.\n", encoding='utf-8')
pathlib.Path(__file__).unlink()
