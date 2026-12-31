package com.example.rig

import com.example.rig.StrokeTidy.Pt
import kotlin.math.ceil
import kotlin.math.hypot

/** Warp "dorong": titik di sekitar jari ikut terseret, makin jauh makin lemah. */
object Liquify {
    private const val STEP = 0.008f

    /**
     * [shape] satu garis atau satu cincin isian, [path] lintasan jari (satuan sisi terpendek).
     * null kalau tidak tersentuh, supaya coretan lain tidak berubah.
     */
    fun push(shape: List<Pt>, path: List<Pt>, radius: Float, closed: Boolean = false): List<Pt>? {
        if (shape.isEmpty() || path.size < 2) return null
        var points = densify(shape, closed)
        var touched = false
        var from = path.first()
        for (to in densify(path, false).drop(1)) {
            val dx = to.x - from.x
            val dy = to.y - from.y
            points = points.map { p ->
                val d = hypot(p.x - from.x, p.y - from.y)
                if (d >= radius) {
                    p
                } else {
                    touched = true
                    val t = 1f - (d / radius) * (d / radius)
                    Pt(p.x + dx * t * t, p.y + dy * t * t)
                }
            }
            from = to
        }
        return if (touched) points else null
    }

    /** Garis lurus hanya punya dua titik, jadi ditambah titik antara dulu. */
    private fun densify(p: List<Pt>, closed: Boolean): List<Pt> {
        if (p.size < 2) return p
        val out = ArrayList<Pt>()
        val count = if (closed) p.size else p.size - 1
        for (i in 0 until count) {
            val a = p[i]
            val b = p[(i + 1) % p.size]
            val steps = ceil(hypot(b.x - a.x, b.y - a.y) / STEP).toInt().coerceAtLeast(1)
            for (s in 0 until steps) {
                val t = s.toFloat() / steps
                out.add(Pt(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t))
            }
        }
        if (!closed) out.add(p.last())
        return out
    }
}
