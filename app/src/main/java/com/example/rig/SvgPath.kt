package com.example.rig

/** Pembaca path SVG sederhana: hanya perintah absolut M, L, Q, C, dan Z. */
internal object SvgPath {
    interface Sink {
        fun move(x: Float, y: Float)
        fun line(x: Float, y: Float)
        fun quad(x1: Float, y1: Float, x: Float, y: Float)
        fun cubic(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float)
        fun close()
    }

    private val token = Regex("[MLQCZ]|-?\\d+(?:\\.\\d+)?")

    fun parse(data: String, sink: Sink) {
        val t = token.findAll(data).map { it.value }.toList()
        var i = 0
        var cmd = ' '
        fun num() = t[i++].toFloat()
        while (i < t.size) {
            if (t[i][0].isLetter()) cmd = t[i++][0]
            when (cmd) {
                'M' -> { sink.move(num(), num()); cmd = 'L' }
                'L' -> sink.line(num(), num())
                'Q' -> sink.quad(num(), num(), num(), num())
                'C' -> sink.cubic(num(), num(), num(), num(), num(), num())
                'Z' -> { sink.close(); cmd = ' ' }
                else -> error("Path tidak dikenal: $data")
            }
        }
    }
}
