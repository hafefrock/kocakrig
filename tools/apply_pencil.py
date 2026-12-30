import pathlib

def sub(path, old, new):
    p = pathlib.Path(path)
    s = p.read_text(encoding='utf-8')
    assert s.count(old) == 1, (path, old, s.count(old))
    p.write_text(s.replace(old, new), encoding='utf-8')

J = 'app/src/main/java/com/example/'
m = J + 'model/StudioModels.kt'
sub(m, '    val width: Float = 0.016f,\n)\n\ndata class BrushSettings(', '    val width: Float = 0.016f,\n    val brush: String = "line",\n)\n\ndata class BrushSettings(')
sub(m, '    val stabilizer: Float = 0f,\n)', '    val stabilizer: Float = 0f,\n    val brush: String = "line",\n)')

sub(J + 'rig/DrawingRenderer.kt', '            if (pts.isEmpty()) continue\n', '''            if (pts.isEmpty()) continue
            if (stroke.brush == "pencil" && NativePencil.draw(canvas, stroke, stageW, stageH)) continue
''')

sub(J + 'ui/components/StageViewport.kt', 'colorHex = brush.colorHex, width = brush.width)', 'colorHex = brush.colorHex, width = brush.width, brush = brush.brush)')

sub(J + 'ui/components/DrawTab.kt', '''        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf("Bebas" to 0f''', '''        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf("Garis" to "line", "Pensil" to "pencil").forEach { (label, kind) ->
                StudioChip(
                    label = label,
                    selected = !brush.eraser && brush.brush == kind,
                    onClick = { viewModel.setBrush(brush.copy(brush = kind, eraser = false)) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf("Bebas" to 0f''')

sub('ROADMAP.md', 'Sisa: tekstur pensil, spidol,', 'Pensil libmypaint sudah ada. Sisa: spidol,')
p = pathlib.Path('PENGUJIAN.md')
p.write_text(p.read_text(encoding='utf-8').rstrip('\n') + "\n- [ ] Pensil: pilih 'Pensil', gambar beberapa garis; tekstur berbutir, warna dan ukuran sesuai pilihan. Cek undo, simpan proyek, dan MP4.\n", encoding='utf-8')
pathlib.Path(__file__).unlink()
