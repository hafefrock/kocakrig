import pathlib

def sub(path, old, new):
    p = pathlib.Path(path)
    s = p.read_text(encoding='utf-8')
    assert s.count(old) == 1, (path, old, s.count(old))
    p.write_text(s.replace(old, new), encoding='utf-8')

J = 'app/src/main/java/com/example/'
sub(J + 'model/StudioModels.kt', '    val eraser: Boolean = false,\n)', '    val eraser: Boolean = false,\n    val stabilizer: Float = 0f,\n)')

v = J + 'ui/components/StageViewport.kt'
sub(v, 'var last = down.position\n', '''var last = down.position
                        var finger = down.position
                        val stabilizer = com.example.rig.StrokeStabilizer(
                            down.position.x, down.position.y, if (brush.eraser) 0f else brush.stabilizer,
                        )
''')
sub(v, '''                            if (hypot(change.position.x - last.x, change.position.y - last.y) < 3f) continue
                            last = change.position
                            points.add(toPoint(last.x, last.y))
''', '''                            finger = change.position
                            if (hypot(finger.x - last.x, finger.y - last.y) < 3f) continue
                            last = finger
                            stabilizer.move(finger.x, finger.y)
                            points.add(toPoint(stabilizer.x, stabilizer.y))
''')
sub(v, '                        latestOnDrawStroke(stroke)\n', '''                        val tail = stabilizer.finish(finger.x, finger.y)
                        if (tail.isNotEmpty()) {
                            points.addAll(tail.map { toPoint(it.first, it.second) })
                            stroke = stroke.copy(points = points.toList())
                        }
                        latestOnDrawStroke(stroke)
''')

d = J + 'ui/components/DrawTab.kt'
sub(d, '''        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            StudioChip("Undo"''', '''        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf("Bebas" to 0f, "Halus" to 0.55f, "Super" to 0.82f).forEach { (label, strength) ->
                StudioChip(
                    label = label,
                    selected = brush.stabilizer == strength,
                    onClick = { viewModel.setBrush(brush.copy(stabilizer = strength)) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            StudioChip("Undo"''')

sub('ROADMAP.md', 'tanpa lag.\n', 'tanpa lag.\n  - Sudah ada: stabilizer garis (Bebas/Halus/Super). Sisa: tekstur pensil, spidol, cat air, smudge/blend.\n')
p = pathlib.Path('PENGUJIAN.md')
p.write_text(p.read_text(encoding='utf-8').rstrip('\n') + "\n- [ ] Stabilizer: di tab gambar pilih 'Super', buat garis bergelombang kecil; garis jadi lebih halus dan ujungnya tetap sampai ke jari.\n", encoding='utf-8')
pathlib.Path(__file__).unlink()
