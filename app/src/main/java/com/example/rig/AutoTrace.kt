package com.example.rig

/** Menjiplak garis gelap dari gambar: ambang lokal, penipisan Zhang-Suen, lalu ditelusuri. */
object AutoTrace {
    private const val WINDOW = 15
    private const val DARKER = 14
    private const val MIN_POINTS = 6

    /** [gray] 0..255 per piksel. Hasil: garis-garis (pasangan x, y piksel), terpanjang dulu. */
    fun trace(gray: IntArray, w: Int, h: Int, maxLines: Int = 600): List<List<Pair<Int, Int>>> {
        val ink = threshold(gray, w, h)
        thin(ink, w, h)
        return walk(ink, w, h).filter { it.size >= MIN_POINTS }.sortedByDescending { it.size }.take(maxLines)
    }

    /** Gelap dibanding sekitarnya, supaya bayangan di kertas tidak ikut terjiplak. */
    private fun threshold(gray: IntArray, w: Int, h: Int): BooleanArray {
        val sum = LongArray((w + 1) * (h + 1))
        for (y in 0 until h) {
            var row = 0L
            for (x in 0 until w) {
                row += gray[y * w + x]
                sum[(y + 1) * (w + 1) + x + 1] = sum[y * (w + 1) + x + 1] + row
            }
        }
        return BooleanArray(w * h) { i ->
            val x = i % w
            val y = i / w
            // Tepi 1 px dikosongkan agar tetangga selalu ada
            if (x == 0 || y == 0 || x == w - 1 || y == h - 1) return@BooleanArray false
            val l = maxOf(0, x - WINDOW)
            val t = maxOf(0, y - WINDOW)
            val r = minOf(w, x + WINDOW + 1)
            val b = minOf(h, y + WINDOW + 1)
            val total = sum[b * (w + 1) + r] - sum[t * (w + 1) + r] - sum[b * (w + 1) + l] + sum[t * (w + 1) + l]
            gray[i] < total / ((r - l) * (b - t)) - DARKER
        }
    }

    /** Urutan tetangga: atas, lalu searah jarum jam. */
    private fun around(w: Int) = intArrayOf(-w, -w + 1, 1, w + 1, w, w - 1, -1, -w - 1)

    private fun thin(ink: BooleanArray, w: Int, h: Int) {
        val d = around(w)
        val n = BooleanArray(8)
        val remove = ArrayList<Int>()
        var changed = true
        while (changed) {
            changed = false
            for (pass in 0..1) {
                remove.clear()
                for (i in ink.indices) {
                    if (!ink[i]) continue
                    var count = 0
                    for (k in 0..7) {
                        n[k] = ink[i + d[k]]
                        if (n[k]) count++
                    }
                    if (count < 2 || count > 6) continue
                    var turns = 0
                    for (k in 0..7) if (!n[k] && n[(k + 1) % 8]) turns++
                    if (turns != 1) continue
                    val keep = if (pass == 0) {
                        (n[0] && n[2] && n[4]) || (n[2] && n[4] && n[6])
                    } else {
                        (n[0] && n[2] && n[6]) || (n[0] && n[4] && n[6])
                    }
                    if (!keep) remove.add(i)
                }
                for (i in remove) ink[i] = false
                if (remove.isNotEmpty()) changed = true
            }
        }
    }

    private fun walk(ink: BooleanArray, w: Int, h: Int): List<List<Pair<Int, Int>>> {
        val d = around(w)
        // Tetangga lurus dicoba dulu supaya garis tidak melompati piksel sudut
        val order = intArrayOf(0, 2, 4, 6, 1, 3, 5, 7)
        val seen = BooleanArray(ink.size)
        val lines = ArrayList<List<Pair<Int, Int>>>()
        fun degree(i: Int) = d.count { ink[i + it] }
        fun follow(start: Int) {
            val line = ArrayList<Int>()
            var at = start
            while (true) {
                seen[at] = true
                line.add(at)
                val next = order.firstOrNull { ink[at + d[it]] && !seen[at + d[it]] } ?: break
                at += d[next]
            }
            // Sambungkan ujung ke simpang atau tutup lingkaran
            val tail = line.takeLast(3).toSet()
            val link = order.firstOrNull { ink[at + d[it]] && at + d[it] !in tail }
            if (link != null) line.add(at + d[link])
            lines.add(line.map { it % w to it / w })
        }
        for (i in ink.indices) if (ink[i] && !seen[i] && degree(i) == 1) follow(i)
        for (i in ink.indices) if (ink[i] && !seen[i]) follow(i)
        return lines
    }
}
