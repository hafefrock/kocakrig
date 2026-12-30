"""Patch sekali jalan: perpindahan halus antar animasi. Menghapus dirinya sendiri."""
from pathlib import Path

J = "app/src/main/java/com/example/"


def sub(path, old, new):
    p = Path(path)
    s = p.read_text()
    assert s.count(old) == 1, f"{path}: jangkar tidak unik/tidak ada: {old!r}"
    p.write_text(s.replace(old, new))


sub(J + "model/StudioModels.kt",
    "    val morph: BodyMorph = BodyMorph(),\n) {\n    val activeAccessories",
    """    val morph: BodyMorph = BodyMorph(),
    /** Hanya saat diputar (tidak disimpan): animasi berikutnya dan bobot perpindahannya. */
    @Transient val blendTo: AnimPreset? = null,
    @Transient val blendT: Float = 0f,
) {
    val activeAccessories""")

ev = J + "rig/KeyframeEvaluator.kt"
sub(ev, "    private fun lerpPose(", "    internal fun lerpPose(")
sub(ev, "        if (charCues.isEmpty()) return base\n\n        var c = base\n",
    """        if (charCues.isEmpty()) return base

        var c = base.copy(blendTo = null, blendT = 0f)
""")
sub(ev, "        // Interpolate posX\n",
    """        // Perpindahan selesai tepat di waktu cue, jadi cue menampilkan animasi barunya
        val next = charCues.firstOrNull { it.anim != null && it.timeMs > timeMs }
        if (next != null && next.anim != c.anim) {
            val left = next.timeMs - timeMs
            if (left < BLEND_MS) {
                val u = 1f - left.toFloat() / BLEND_MS
                c = c.copy(blendTo = next.anim, blendT = u * u * (3f - 2f * u))
            }
        }

        // Interpolate posX
""")
sub(ev, "object KeyframeEvaluator {\n", "object KeyframeEvaluator {\n\n    private const val BLEND_MS = 200L\n")

rig = J + "rig/RigAnimator.kt"
sub(rig, "    fun evaluate(\n        character: CharacterState,", "    private fun evaluateOne(\n        character: CharacterState,")
sub(rig, "    data class EvaluatedFrame(",
    """    /** Pose satu frame; saat berganti animasi, pose lama dan baru dicampur. */
    fun evaluate(
        character: CharacterState,
        timeSec: Float,
        audioMouth: MouthShape? = null,
        audioNodY: Float = 0f,
        isBlinking: Boolean = false,
    ): EvaluatedFrame {
        val from = evaluateOne(character, timeSec, audioMouth, audioNodY, isBlinking)
        val target = character.blendTo ?: return from
        val to = evaluateOne(character.copy(anim = target), timeSec, audioMouth, audioNodY, isBlinking)
        return from.copy(pose = KeyframeEvaluator.lerpPose(from.pose, to.pose, character.blendT))
    }

    data class EvaluatedFrame(""")

with open("PENGUJIAN.md", "a") as f:
    f.write("- [ ] Transisi animasi: beri tokoh cue Diam lalu Lari di detik ke-2; badan berpindah halus, sama di MP4 dan GIF.\n")
sub("ROADMAP.md", "- [ ] **Frame Interpolation AI:** Memperhalus gerakan antar pose/gambar kasar agar terasa jauh lebih mulus.\n",
    "- [x] **Gerak Halus (tanpa AI, pengganti Frame Interpolation):** perpindahan 0,2 detik saat tokoh berganti animasi; gerak antar keyframe memang sudah dihitung tiap frame.\n")

Path(__file__).unlink()
