import pathlib

def sub(path, old, new):
    p = pathlib.Path(path)
    s = p.read_text(encoding='utf-8')
    assert s.count(old) == 1, (path, old, s.count(old))
    p.write_text(s.replace(old, new), encoding='utf-8')

G = 'app/src/main/java/com/example/ui/components/GambarScreen.kt'
sub(G, 'import androidx.compose.foundation.gestures.awaitFirstDown\n', '''import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.geometry.Offset
''')
sub(G, '    var smooth by remember { mutableStateOf(0.55f) }\n', '''    var smooth by remember { mutableStateOf(0.55f) }
    var zoom by remember { mutableStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
''')

p = pathlib.Path(G)
s = p.read_text(encoding='utf-8')
start = s.index('        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {')
end = s.index('        Column(\n            modifier = Modifier.fillMaxWidth().heightIn(')
canvas = '''        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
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
                    native.restore()
                }
            }
            if (zoom != 1f || pan != Offset.Zero) {
                StudioChip("Pas layar", false, { zoom = 1f; pan = Offset.Zero }, Modifier.align(Alignment.TopEnd))
            }
        }

'''
p.write_text(s[:start] + canvas + s[end:], encoding='utf-8')

sub('ROADMAP.md', '  - [ ] Tinta cepat dan zoom kanvas\n', '  - [x] Zoom dan geser kanvas dengan dua jari\n  - [ ] Tinta cepat\n')
p = pathlib.Path('PENGUJIAN.md')
p.write_text(p.read_text(encoding='utf-8').rstrip('\n') + "\n- [ ] Layar Gambar: cubit untuk zoom, geser dua jari, gambar saat di-zoom (garis tepat di bawah jari), tombol Pas layar. Zoom tidak meninggalkan coretan.\n", encoding='utf-8')
pathlib.Path(__file__).unlink()
