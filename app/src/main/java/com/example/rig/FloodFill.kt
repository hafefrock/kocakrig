package com.example.rig

import kotlin.math.hypot

/** Flood fill pada raster garis; hasilnya kontur vektor supaya tajam di resolusi berapa pun. */
object FloodFill {
    class Point(val x: Int, val y: Int)

    /**
     * wall[y * w + x] = true untuk piksel garis. Celah garis sampai 2 * gap piksel ditutup.
     * Hasil: daftar cincin kontur (luar dan lubang), diisi dengan aturan even-odd.
     * Kosong kalau titik ketuk berada di atas garis.
     */
    fun rings(wall: BooleanArray, w: Int, h: Int, seedX: Int, seedY: Int, gap: Int = 2): List<List<Point>> {
        if (seedX !in 0 until w || seedY !in 0 until h) return emptyList()
        val seed = seedY * w + seedX
        if (wall[seed]) return emptyList()
        var closed = grow(wall, w, h, gap)
        // Area yang sangat sempit tertutup oleh penebalan: isi tanpa menutup celah
        if (closed[seed]) closed = wall
        var region = flood(closed, w, h, seed)
        // Kembalikan tebal yang hilang, ditambah 1 px masuk ke bawah garis
        region = grow(region, w, h, (if (closed === wall) 0 else gap) + 1)
        return trace(region, w, h)
    }

    private fun grow(mask: BooleanArray, w: Int, h: Int, steps: Int): BooleanArray {
        var current = mask
        repeat(steps) {
            val next = current.copyOf()
            for (i in current.indices) {
                if (!current[i]) continue
                val x = i % w
                if (x > 0) next[i - 1] = true
                if (x < w - 1) next[i + 1] = true
                if (i >= w) next[i - w] = true
                if (i < w * (h - 1)) next[i + w] = true
            }
            current = next
        }
        return current
    }

    private fun flood(wall: BooleanArray, w: Int, h: Int, seed: Int): BooleanArray {
        val seen = BooleanArray(w * h)
        val queue = IntArray(w * h)
        var head = 0
        var tail = 0
        fun visit(i: Int) {
            if (seen[i] || wall[i]) return
            seen[i] = true
            queue[tail++] = i
        }
        visit(seed)
        while (head < tail) {
            val i = queue[head++]
            val x = i % w
            if (x > 0) visit(i - 1)
            if (x < w - 1) visit(i + 1)
            if (i >= w) visit(i - w)
            if (i < w * (h - 1)) visit(i + w)
        }
        return seen
    }

    /** Sisi piksel di tepi area dirangkai menjadi cincin tertutup. */
    private fun trace(region: BooleanArray, w: Int, h: Int): List<List<Point>> {
        val stride = w + 1
        val next = HashMap<Int, MutableList<Int>>()
        fun inside(x: Int, y: Int) = x in 0 until w && y in 0 until h && region[y * w + x]
        fun edge(ax: Int, ay: Int, bx: Int, by: Int) {
            next.getOrPut(ay * stride + ax) { ArrayList(1) }.add(by * stride + bx)
        }
        for (y in 0 until h) {
            for (x in 0 until w) {
                if (!inside(x, y)) continue
                if (!inside(x, y - 1)) edge(x, y, x + 1, y)
                if (!inside(x + 1, y)) edge(x + 1, y, x + 1, y + 1)
                if (!inside(x, y + 1)) edge(x + 1, y + 1, x, y + 1)
                if (!inside(x - 1, y)) edge(x, y + 1, x, y)
            }
        }
        val rings = ArrayList<List<Point>>()
        while (next.isNotEmpty()) {
            val start = next.keys.first()
            var at = start
            val ring = ArrayList<Point>()
            do {
                val out = next.getValue(at)
                val to = out.removeAt(out.lastIndex)
                if (out.isEmpty()) next.remove(at)
                ring.add(Point(at % stride, at / stride))
                at = to
            } while (at != start)
            val simple = simplify(ring)
            if (simple.size >= 3) rings.add(simple)
        }
        return rings
    }

    /** Douglas-Peucker: buang titik yang menyimpang kurang dari 1 px (tangga piksel jadi garis). */
    private fun simplify(ring: List<Point>): List<Point> {
        if (ring.size <= 4) return ring
        val closed = ring + ring.first()
        val keep = BooleanArray(closed.size)
        val far = ring.indices.maxByOrNull { hypot((ring[it].x - ring[0].x).toFloat(), (ring[it].y - ring[0].y).toFloat()) }!!
        keep[0] = true
        keep[far] = true
        val stack = ArrayDeque<Pair<Int, Int>>()
        stack.add(0 to far)
        stack.add(far to closed.lastIndex)
        while (stack.isNotEmpty()) {
            val (a, b) = stack.removeLast()
            val dx = (closed[b].x - closed[a].x).toFloat()
            val dy = (closed[b].y - closed[a].y).toFloat()
            val len = hypot(dx, dy).coerceAtLeast(0.0001f)
            var worst = 1f
            var at = -1
            for (i in a + 1 until b) {
                val d = kotlin.math.abs(dx * (closed[i].y - closed[a].y) - dy * (closed[i].x - closed[a].x)) / len
                if (d > worst) {
                    worst = d
                    at = i
                }
            }
            if (at >= 0) {
                keep[at] = true
                stack.add(a to at)
                stack.add(at to b)
            }
        }
        return ring.filterIndexed { i, _ -> keep[i] }
    }
}
