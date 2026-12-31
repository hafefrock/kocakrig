package com.example.rig

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot

/** Merapikan sketsa vektor: buang getaran, haluskan lengkung, sambung ujung yang hampir bertemu. */
object StrokeTidy {
    data class Pt(val x: Float, val y: Float)

    private const val TOLERANCE = 0.004f
    private const val SNAP = 0.02f
    private val CORNER_COS = cos(Math.toRadians(55.0)).toFloat()

    /** Koordinat dalam satuan sisi terpendek panggung. */
    fun tidy(lines: List<List<Pt>>): List<List<Pt>> = snapEnds(clean(lines))

    /** Tanpa menyambung ujung; dipakai untuk hasil jiplakan yang garisnya banyak. */
    fun clean(lines: List<List<Pt>>): List<List<Pt>> = lines.map { smooth(simplify(it)) }

    private fun dist(a: Pt, b: Pt) = hypot(a.x - b.x, a.y - b.y)

    /** Douglas-Peucker. */
    private fun simplify(p: List<Pt>): List<Pt> {
        if (p.size < 3) return p
        val keep = BooleanArray(p.size)
        keep[0] = true
        keep[p.lastIndex] = true
        val stack = ArrayDeque<Pair<Int, Int>>()
        stack.add(0 to p.lastIndex)
        while (stack.isNotEmpty()) {
            val (a, b) = stack.removeLast()
            val dx = p[b].x - p[a].x
            val dy = p[b].y - p[a].y
            val len = hypot(dx, dy)
            var worst = TOLERANCE
            var at = -1
            for (i in a + 1 until b) {
                val d = if (len < 0.0001f) dist(p[i], p[a]) else abs(dx * (p[i].y - p[a].y) - dy * (p[i].x - p[a].x)) / len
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
        return p.filterIndexed { i, _ -> keep[i] }
    }

    /** Chaikin tiga kali; sudut tajam (kotak, ujung telinga) dipertahankan. */
    private fun smooth(input: List<Pt>): List<Pt> {
        if (input.size < 3) return input
        var p = input
        var corners = BooleanArray(p.size) { i ->
            if (i == 0 || i == p.lastIndex) {
                true
            } else {
                val ax = p[i].x - p[i - 1].x
                val ay = p[i].y - p[i - 1].y
                val bx = p[i + 1].x - p[i].x
                val by = p[i + 1].y - p[i].y
                val n = hypot(ax, ay) * hypot(bx, by)
                n > 0f && (ax * bx + ay * by) / n < CORNER_COS
            }
        }
        repeat(3) {
            val out = ArrayList<Pt>(p.size * 2)
            val flags = ArrayList<Boolean>(p.size * 2)
            fun add(q: Pt, corner: Boolean) {
                out.add(q)
                flags.add(corner)
            }
            fun mix(a: Pt, b: Pt, t: Float) = Pt(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
            for (i in p.indices) {
                if (corners[i]) {
                    add(p[i], true)
                } else {
                    add(mix(p[i], p[i - 1], 0.25f), false)
                    add(mix(p[i], p[i + 1], 0.25f), false)
                }
            }
            p = out
            corners = flags.toBooleanArray()
        }
        return p
    }

    /** Ujung yang berdekatan (juga awal dan akhir satu garis) ditemukan di titik tengah. */
    private fun snapEnds(lines: List<List<Pt>>): List<List<Pt>> {
        val out = lines.map { it.toMutableList() }
        val ends = out.indices.filter { out[it].size > 1 }.flatMap { listOf(it to false, it to true) }
        fun index(e: Pair<Int, Boolean>) = if (e.second) out[e.first].lastIndex else 0
        val used = HashSet<Pair<Int, Boolean>>()
        for (a in ends) {
            if (a in used) continue
            val pa = out[a.first][index(a)]
            val b = ends
                .filter { it != a && it !in used && (it.first != a.first || length(out[a.first]) > SNAP * 4) }
                .minByOrNull { dist(pa, out[it.first][index(it)]) } ?: continue
            val pb = out[b.first][index(b)]
            if (dist(pa, pb) > SNAP) continue
            val mid = Pt((pa.x + pb.x) / 2f, (pa.y + pb.y) / 2f)
            out[a.first][index(a)] = mid
            out[b.first][index(b)] = mid
            used.add(a)
            used.add(b)
        }
        return out
    }

    private fun length(p: List<Pt>): Float {
        var total = 0f
        for (i in 1 until p.size) total += dist(p[i - 1], p[i])
        return total
    }
}
