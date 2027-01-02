package com.example.rig

/** Pewarnaan otomatis tanpa model AI: tiap titik warna tumbuh sampai bertemu garis atau warna lain. */
object AutoColor {
    /**
     * Label per piksel: indeks titik warna, seeds.size untuk latar, -1 untuk garis atau area tanpa titik.
     * Tahap pertama menjauhi garis sejauh [gap] piksel, jadi celah kecil pada garis tidak bocor.
     */
    fun label(wall: BooleanArray, w: Int, h: Int, seeds: List<Pair<Int, Int>>, gap: Int = 3): IntArray {
        val wide = BooleanArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                if (!wall[y * w + x]) continue
                for (yy in maxOf(0, y - gap)..minOf(h - 1, y + gap)) {
                    wide.fill(true, yy * w + maxOf(0, x - gap), yy * w + minOf(w - 1, x + gap) + 1)
                }
            }
        }
        val labels = IntArray(w * h) { -1 }
        val queue = IntArray(w * h)
        var tail = 0
        fun push(i: Int, label: Int, blocked: BooleanArray) {
            if (labels[i] == -1 && !blocked[i]) {
                labels[i] = label
                queue[tail++] = i
            }
        }
        // Titik warna tetap berlaku walau berada di area sempit
        seeds.forEachIndexed { k, (x, y) -> push(y * w + x, k, wall) }
        for (x in 0 until w) {
            push(x, seeds.size, wide)
            push((h - 1) * w + x, seeds.size, wide)
        }
        for (y in 0 until h) {
            push(y * w, seeds.size, wide)
            push(y * w + w - 1, seeds.size, wide)
        }
        fun grow(start: Int, blocked: BooleanArray) {
            var head = start
            while (head < tail) {
                val i = queue[head++]
                val x = i % w
                if (x > 0) push(i - 1, labels[i], blocked)
                if (x < w - 1) push(i + 1, labels[i], blocked)
                if (i >= w) push(i - w, labels[i], blocked)
                if (i < w * (h - 1)) push(i + w, labels[i], blocked)
            }
        }
        grow(0, wide)
        grow(0, wall) // isi sisa tepi di dekat garis
        return labels
    }

    /** Bayangan kartun: tepi area [k] di sisi yang membelakangi cahaya. [lightX] -1 = cahaya dari kiri. */
    fun shade(labels: IntArray, w: Int, h: Int, k: Int, lightX: Int): BooleanArray {
        var minX = w
        var maxX = -1
        var minY = h
        var maxY = -1
        for (i in labels.indices) {
            if (labels[i] != k) continue
            minX = minOf(minX, i % w)
            maxX = maxOf(maxX, i % w)
            minY = minOf(minY, i / w)
            maxY = maxOf(maxY, i / w)
        }
        if (maxX < 0) return BooleanArray(w * h)
        val offset = maxOf(4, (minOf(maxX - minX, maxY - minY) * 0.16f).toInt())
        val dx = -lightX * offset
        return BooleanArray(w * h) { i ->
            if (labels[i] != k) {
                false
            } else {
                val x = i % w + dx
                val y = i / w + offset
                x !in 0 until w || y >= h || labels[y * w + x] != k
            }
        }
    }
}
