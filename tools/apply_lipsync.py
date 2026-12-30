"""Patch sekali jalan: lip-sync dari teks dialog (Tahap 1). Menghapus dirinya sendiri."""
from pathlib import Path

J = "app/src/main/java/com/example/"


def sub(path, old, new):
    p = Path(path)
    s = p.read_text()
    assert s.count(old) == 1, f"{path}: jangkar tidak unik/tidak ada: {old!r}"
    p.write_text(s.replace(old, new))


Path(J + "rig/TextLipSync.kt").write_text('''package com.example.rig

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
    ): MouthShape {
        if (base != MouthShape.A && base != MouthShape.O && base != MouthShape.E) return base
        val shapes = shapesOf(text)
        if (shapes.isEmpty()) return base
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
                'i', 'e', 'é' -> repeat(2) { add(MouthShape.E) }
                'u', 'o' -> repeat(2) { add(MouthShape.O) }
                'm', 'b', 'p' -> add(MouthShape.IDLE)
                'f', 'v' -> add(MouthShape.E)
            }
        }
    }
}
''')

sub(J + "ui/StudioViewModel.kt",
    "val nextM = RigAnimator.solveLipSyncMouth(vol, zcr, state.selectedCharacter?.anim ?: AnimPreset.NONE)",
    """val nextM = com.example.rig.TextLipSync.refine(
                                RigAnimator.solveLipSyncMouth(vol, zcr, state.selectedCharacter?.anim ?: AnimPreset.NONE),
                                scene.caption, env.rms, idx, scene.lipSensitivity,
                            )""")

sub(J + "export/GifExporter.kt",
    "mouth = RigAnimator.solveLipSyncMouth(vol, envelope.zcr[idx], anim)",
    """mouth = com.example.rig.TextLipSync.refine(
                                RigAnimator.solveLipSyncMouth(vol, envelope.zcr[idx], anim),
                                scene.caption, envelope.rms, idx, scene.lipSensitivity,
                            )""")

sub(J + "export/VideoExporter.kt",
    "lipMouth = RigAnimator.solveLipSyncMouth(vol, zcr, primaryAnim)",
    """lipMouth = com.example.rig.TextLipSync.refine(
                                RigAnimator.solveLipSyncMouth(vol, zcr, primaryAnim),
                                scene.caption, env.rms, idx, scene.lipSensitivity,
                            )""")

sub("ROADMAP.md", "bukan sekadar volume suara.\n",
    "bukan sekadar volume suara.\n  - [x] Tahap 1: bentuk mulut mengikuti huruf **teks dialog** shot (A/E/O, bibir rapat M/B/P); tanpa teks tetap memakai volume. Pengenalan fonem dari suara belum ada.\n")
with open("PENGUJIAN.md", "a") as f:
    f.write("- [ ] Lip-Sync teks: isi teks dialog 'mama papa ibu', rekam kalimat yang sama; mulut rapat di M/P/B dan membulat di U. Kosongkan teks: mulut tetap bergerak mengikuti volume. Cek MP4 dan GIF.\n")

Path(__file__).unlink()
