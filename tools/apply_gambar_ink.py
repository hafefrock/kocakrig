import pathlib

def sub(path, old, new):
    p = pathlib.Path(path)
    s = p.read_text(encoding='utf-8')
    assert s.count(old) == 1, (path, old, s.count(old))
    p.write_text(s.replace(old, new), encoding='utf-8')

G = 'app/src/main/java/com/example/ui/components/GambarScreen.kt'
def g(old, new):
    sub(G, old, new)

g('    var pan by remember { mutableStateOf(Offset.Zero) }\n', '''    var pan by remember { mutableStateOf(Offset.Zero) }
    var fastInk by remember { mutableStateOf(false) }
    val ink = remember { InkController() }
    val inkKind = Build.VERSION.SDK_INT >= 29 && (brush == "line" || brush == "pencil" || brush == "marker")
''')
g('        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {\n', '''        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
            // Sebelum Canvas supaya sentuhan tetap diterima Canvas; tampilannya tetap di atas
            if (fastInk && inkKind && tool == 0) FrontInkOverlay(ink, Modifier.matchParentSize())
''')
g('                            var moving = false // mode dua jari\n', '''                            var moving = false // mode dua jari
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
''')
g('                                    pushPreview = null\n                                }\n                                if (moving) {', '''                                    pushPreview = null
                                    if (useInk) ink.clear()
                                }
                                if (moving) {''')
g('                                points.add(toPaper(stabilizer.x, stabilizer.y))\n                                stroke', '''                                inkTo(stabilizer.x, stabilizer.y)
                                points.add(toPaper(stabilizer.x, stabilizer.y))
                                stroke''')
g('''                            live = null
                            pushPreview = null
                        }''', '''                            live = null
                            pushPreview = null
                            if (useInk) ink.clear()
                        }''')
g('        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {\n            StudioChip("Rapikan"', '''        if (inkKind) {
            StudioChip("Tinta cepat (beta)", fastInk, { fastInk = !fastInk }, Modifier.fillMaxWidth())
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            StudioChip("Rapikan"''')

sub('ROADMAP.md', '  - [ ] Tinta cepat\n  - [x] Banyak', '  - [x] Tinta cepat (beta) untuk garis, pensil, dan spidol\n  - [x] Banyak')
p = pathlib.Path('PENGUJIAN.md')
p.write_text(p.read_text(encoding='utf-8').rstrip('\n') + "\n- [ ] Layar Gambar, Tinta cepat: aktifkan, gambar pada zoom 1x dan diperbesar; pratinjau pas di jari, tidak tertinggal setelah jari diangkat atau saat mencubit.\n", encoding='utf-8')
pathlib.Path(__file__).unlink()
