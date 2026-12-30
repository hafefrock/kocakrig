package com.example.rig

import kotlin.math.hypot

/** Perata garis: titik kuas mengejar jari, sehingga getaran tangan teredam. */
class StrokeStabilizer(startX: Float, startY: Float, strength: Float) {
    var x = startX
        private set
    var y = startY
        private set
    private val follow = 1f - strength.coerceIn(0f, 0.9f)

    fun move(toX: Float, toY: Float) {
        x += (toX - x) * follow
        y += (toY - y) * follow
    }

    /** Saat jari diangkat: titik-titik menyusul sampai ujung jari. */
    fun finish(toX: Float, toY: Float): List<Pair<Float, Float>> {
        val tail = mutableListOf<Pair<Float, Float>>()
        while (hypot(toX - x, toY - y) > 3f) {
            move(toX, toY)
            tail.add(x to y)
        }
        if (x != toX || y != toY) {
            x = toX
            y = toY
            tail.add(x to y)
        }
        return tail
    }
}
