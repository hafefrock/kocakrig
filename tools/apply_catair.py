import pathlib

def sub(path, old, new):
    p = pathlib.Path(path)
    s = p.read_text(encoding='utf-8')
    assert s.count(old) == 1, (path, old, s.count(old))
    p.write_text(s.replace(old, new), encoding='utf-8')

# mode: 0 pensil, 1 spidol, 2 cat air, 3 smudge
h = 'app/src/main/cpp/pencil.h'
sub(h, 'bool marker = false) {', 'int mode = 0) {\n    const bool marker = mode == 1, wet = mode >= 2;  // wet: membaca warna yang sudah ada di buffer')
sub(h, '    MyPaintFixedTiledSurface* fixed', '''    if (wet) {
        const bool water = mode == 2;
        set(MYPAINT_BRUSH_SETTING_RADIUS_LOGARITHMIC, logf(fmaxf(radius * (water ? 1.3f : 1.1f), 0.8f)));
        set(MYPAINT_BRUSH_SETTING_OPAQUE, water ? 0.65f : 1.0f);
        set(MYPAINT_BRUSH_SETTING_HARDNESS, water ? 0.25f : 0.45f);
        set(MYPAINT_BRUSH_SETTING_SMUDGE, water ? 0.35f : 1.0f);
        set(MYPAINT_BRUSH_SETTING_SMUDGE_LENGTH, water ? 0.5f : 0.7f);
        set(MYPAINT_BRUSH_SETTING_OFFSET_BY_RANDOM, 0.0f);
        set(MYPAINT_BRUSH_SETTING_RADIUS_BY_RANDOM, 0.0f);
    }

    MyPaintFixedTiledSurface* fixed''')
sub(h, '            memset(req.buffer, 0, T * T * 4 * sizeof(uint16_t));\n', '''            memset(req.buffer, 0, T * T * 4 * sizeof(uint16_t));
            if (wet) {
                for (int y = 0; y < T && ty * T + y < h; y++)
                    for (int x = 0; x < T && tx * T + x < w; x++) {
                        const uint8_t* src = out + (size_t)(ty * T + y) * stride + (tx * T + x) * 4;
                        for (int c = 0; c < 4; c++)
                            req.buffer[(y * T + x) * 4 + c] = (uint16_t)((src[c] * 32768u + 127u) / 255u);
                    }
            }
''')
sub(h, '                    if (marker) {\n', '                    if (marker || wet) {\n')

j = 'app/src/main/cpp/pencil_jni.cpp'
sub(j, 'jboolean marker) {', 'jint mode) {')
sub(j, 'marker == JNI_TRUE);', 'mode);')

J = 'app/src/main/java/com/example/'
k = J + 'rig/NativePencil.kt'
sub(k, 'marker: Boolean)', 'mode: Int)')
sub(k, 'stroke.brush == "marker")', 'if (stroke.brush == "marker") 1 else 0)')
sub(k, 'import android.graphics.Canvas\n', 'import android.graphics.Canvas\nimport android.graphics.Paint\nimport android.graphics.PorterDuff\nimport android.graphics.PorterDuffXfermode\n')
sub(k, 'private class Stamp', 'internal class Stamp')
sub(k, '    private fun build(stroke', '''    /** Cat air dan smudge perlu membaca coretan di bawahnya, jadi semua dilukis ke satu layer. */
    fun needsLayer(strokes: List<DrawStroke>) = loaded && strokes.any { it.brush == "water" || it.brush == "smudge" }

    private val replace = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC) }

    fun drawLayer(canvas: Canvas, strokes: List<DrawStroke>, stageW: Float, stageH: Float) {
        fun key(n: Int) = "layer:$stageW:$stageH:${strokes.subList(0, n).hashCode()}"
        var done = strokes.size
        var layer: Stamp? = null
        while (done > 0) {
            layer = cache.get(key(done))
            if (layer != null) break
            done--
        }
        for (i in done until strokes.size) {
            layer = addToLayer(layer, strokes[i], stageW, stageH)
            // Simpan juga layer sebelum coretan terakhir, supaya coretan yang sedang digambar ringan
            if (i >= strokes.size - 2) cache.put(key(i + 1), layer)
        }
        layer?.let { canvas.drawBitmap(it.bitmap, it.left, it.top, null) }
    }

    private fun addToLayer(base: Stamp?, stroke: DrawStroke, stageW: Float, stageH: Float): Stamp {
        if (stroke.points.isEmpty()) return base ?: Stamp(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888), 0f, 0f)
        val radius = stroke.width * minOf(stageW, stageH) / 2f
        val pad = radius * 2f + 4f
        val pts = stroke.points
        val sl = floor(pts.minOf { it.x } * stageW - pad)
        val st = floor(pts.minOf { it.y } * stageH - pad)
        val sr = ceil(pts.maxOf { it.x } * stageW + pad)
        val sb = ceil(pts.maxOf { it.y } * stageH + pad)
        val left = if (base == null) sl else minOf(sl, base.left)
        val top = if (base == null) st else minOf(st, base.top)
        val right = if (base == null) sr else maxOf(sr, base.left + base.bitmap.width)
        val bottom = if (base == null) sb else maxOf(sb, base.top + base.bitmap.height)
        val bitmap = Bitmap.createBitmap(
            (right - left).toInt().coerceIn(1, 4096), (bottom - top).toInt().coerceIn(1, 4096), Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(bitmap)
        base?.let { canvas.drawBitmap(it.bitmap, it.left - left, it.top - top, null) }
        if (stroke.brush == "water" || stroke.brush == "smudge") {
            val part = Bitmap.createBitmap(
                (sr - sl).toInt().coerceIn(1, 4096), (sb - st).toInt().coerceIn(1, 4096), Bitmap.Config.ARGB_8888,
            )
            Canvas(part).drawBitmap(bitmap, left - sl, top - st, null)
            val xy = FloatArray(pts.size * 2)
            pts.forEachIndexed { i, p ->
                xy[2 * i] = p.x * stageW - sl
                xy[2 * i + 1] = p.y * stageH - st
            }
            render(xy, radius, stroke.colorHex.toInt(), part, if (stroke.brush == "water") 2 else 3)
            canvas.drawBitmap(part, sl - left, st - top, replace)
            part.recycle()
        } else {
            canvas.translate(-left, -top)
            DrawingRenderer.draw(canvas, listOf(stroke), stageW, stageH)
        }
        return Stamp(bitmap, left, top)
    }

    private fun build(stroke''')

r = J + 'rig/DrawingRenderer.kt'
sub(r, '        if (strokes.isEmpty()) return\n', '''        if (strokes.isEmpty()) return
        if (NativePencil.needsLayer(strokes)) {
            NativePencil.drawLayer(canvas, strokes, stageW, stageH)
            return
        }
''')

sub(J + 'ui/components/DrawTab.kt', '"Spidol" to "marker")', '"Spidol" to "marker", "Cat air" to "water", "Smudge" to "smudge")')

sub('ROADMAP.md', 'Sisa: cat air, smudge/blend.', 'Cat air dan smudge juga sudah ada. Sisa: cek kelancaran di HP.')
p = pathlib.Path('PENGUJIAN.md')
p.write_text(p.read_text(encoding='utf-8').rstrip('\n') + "\n- [ ] Cat air dan smudge: gores merah, lalu cat air biru di atasnya (warna bercampur), lalu smudge melewati keduanya (warna terseret). Cek undo, simpan properti, MP4.\n", encoding='utf-8')
pathlib.Path(__file__).unlink()
