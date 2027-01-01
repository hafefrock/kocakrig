package com.example.rig

import com.example.model.MouthShape

/**
 * Bentuk mulut dari teks dialog. Ejaan Indonesia hampir sama dengan bunyinya,
 * jadi huruf dibagi rata ke bagian audio yang bersuara.
 */
object TextLipSync {
    private const val VOICED = 0.14f

    /** [base] adalah hasil dari volume suara; diam dan teriak tidak diubah. */
    fun refine(
        base: MouthShape,
        text: String,
        rms: FloatArray,
        index: Int,
        sensitivity: Float,
        vowels: Array<MouthShape?>? = null,
    ): MouthShape {
        if (base == MouthShape.IDLE && vowels?.getOrNull(index) == MouthShape.FV &&
            (rms.getOrNull(index) ?: 0f) > 0.04f && shapesOf(text).isEmpty()
        ) {
            return MouthShape.FV
        }
        if (base != MouthShape.A && base != MouthShape.O && base != MouthShape.E) return base
        val shapes = shapesOf(text)
        // Tanpa teks: pakai vokal yang terdengar di rekaman
        if (shapes.isEmpty()) return vowels?.getOrNull(index) ?: base
        var before = 0
        var total = 0
        for (i in rms.indices) {
            if (rms[i] * sensitivity >= VOICED) {
                if (i < index) before++
                total++
            }
        }
        if (total == 0) return base
        val pos = (before.toLong() * shapes.size / total).toInt()
        return shapes[pos.coerceIn(0, shapes.lastIndex)]
    }

    /** Vokal mendapat dua bagian waktu, M/B/P (bibir rapat) dan F/V satu bagian. */
    fun shapesOf(text: String): List<MouthShape> = buildList {
        for (c in text.lowercase()) {
            when (c) {
                'a' -> repeat(2) { add(MouthShape.A) }
                'i' -> repeat(2) { add(MouthShape.I) }
                'e', 'é' -> repeat(2) { add(MouthShape.E) }
                'u' -> repeat(2) { add(MouthShape.U) }
                'o' -> repeat(2) { add(MouthShape.O) }
                'm', 'b', 'p' -> add(MouthShape.IDLE)
                'f', 'v' -> add(MouthShape.FV)
            }
        }
    }
}
