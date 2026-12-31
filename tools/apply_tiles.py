import pathlib

def sub(path, old, new):
    p = pathlib.Path(path)
    s = p.read_text(encoding='utf-8')
    assert s.count(old) == 1, (path, old, s.count(old))
    p.write_text(s.replace(old, new), encoding='utf-8')

k = 'app/src/main/java/com/example/rig/NativePencil.kt'
sub(k, '''    private external fun render''', '''    private const val TILE = 256

    /** Coretan disimpan per petak; petak kosong dibuang supaya hemat RAM di kanvas besar. */
    private val tileCache = object : LruCache<String, List<Stamp>>(
        (Runtime.getRuntime().maxMemory() / 8).coerceIn(24L * 1024 * 1024, 96L * 1024 * 1024).toInt(),
    ) {
        override fun sizeOf(key: String, value: List<Stamp>) = value.sumOf { it.bitmap.byteCount }
    }

    private fun split(stamp: Stamp): List<Stamp> {
        val source = stamp.bitmap
        val pixels = IntArray(TILE * TILE)
        val tiles = ArrayList<Stamp>()
        var kept = false
        for (y in 0 until source.height step TILE) {
            for (x in 0 until source.width step TILE) {
                val w = minOf(TILE, source.width - x)
                val h = minOf(TILE, source.height - y)
                source.getPixels(pixels, 0, w, x, y, w, h)
                if ((0 until w * h).all { pixels[it] == 0 }) continue
                val tile = Bitmap.createBitmap(source, x, y, w, h)
                if (tile === source) kept = true
                tiles.add(Stamp(tile, stamp.left + x, stamp.top + y))
            }
        }
        if (!kept) source.recycle()
        return tiles
    }

    private external fun render''')
sub(k, '''        val stamp = cache.get(key) ?: build(stroke, stageW, stageH).also { cache.put(key, it) }
        canvas.drawBitmap(stamp.bitmap, stamp.left, stamp.top, null)
''', '''        val tiles = tileCache.get(key) ?: split(build(stroke, stageW, stageH)).also { tileCache.put(key, it) }
        tiles.forEach { canvas.drawBitmap(it.bitmap, it.left, it.top, null) }
''')

sub('ROADMAP.md', '  - [ ] Tile engine 2K/4K\n', '  - [x] Cache petak 256 px untuk pensil dan spidol (petak kosong dibuang)\n  - [ ] Ekspor 2K/4K, dan petak untuk lapisan cat air/smudge\n')
p = pathlib.Path('PENGUJIAN.md')
p.write_text(p.read_text(encoding='utf-8').rstrip('\n') + "\n- [ ] Petak: gambar garis pensil diagonal panjang dan besar; tidak ada garis sambungan antar petak, juga saat kamera di-zoom.\n", encoding='utf-8')
pathlib.Path(__file__).unlink()
