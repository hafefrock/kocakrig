import os

J = "app/src/main/java/com/example/"

def baca(p):
    return open(p, encoding="utf-8").read()

def tulis(p, s):
    open(p, "w", encoding="utf-8").write(s)

def ganti(p, lama, baru):
    s = baca(p)
    assert s.count(lama) == 1, f"anchor tidak unik/hilang: {p}: {lama!r}"
    tulis(p, s.replace(lama, baru))

M = J + "model/StudioModels.kt"
R = J + "rig/CharacterCanvasRenderer.kt"

# ---------- HEVC & GIF transparan (FFmpeg) ----------
ganti(M, '    FHD_1080P("1080p FHD", 1080, 6_500_000),\n',
      '    FHD_1080P("1080p FHD", 1080, 6_500_000),\n'
      '    FHD_HEVC("1080p HEVC", 1080, 4_500_000),\n')

tulis(J + "export/FfmpegPost.kt", '''package com.example.export

import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import java.io.File

/** Pengolahan akhir dengan FFmpeg. Jika gagal, berkas asli tetap dipakai. */
internal object FfmpegPost {
    /** MP4 H.264 ke HEVC dengan encoder perangkat keras. */
    fun toHevc(file: File, bitrate: Int) {
        replace(file, "mp4") { out ->
            arrayOf(
                "-y", "-i", file.absolutePath, "-c:v", "hevc_mediacodec", "-b:v", bitrate.toString(),
                "-tag:v", "hvc1", "-c:a", "copy", out,
            )
        }
    }

    /** Warna green screen di GIF menjadi transparan. */
    fun transparentGif(file: File) {
        replace(file, "gif") { out ->
            arrayOf(
                "-y", "-i", file.absolutePath, "-filter_complex",
                "[0:v]colorkey=0x00FF00:0.12:0,split[a][b];[a]palettegen=reserve_transparent=1[p];" +
                    "[b][p]paletteuse=alpha_threshold=128",
                "-gifflags", "-offsetting-transdiff", out,
            )
        }
    }

    private fun replace(file: File, extension: String, args: (String) -> Array<String>) {
        val out = File(file.parentFile, file.nameWithoutExtension + "_ff." + extension)
        // Throwable: di HP 32-bit pustaka FFmpeg tidak tersedia
        val ok = try {
            val session = FFmpegKit.executeWithArguments(args(out.absolutePath))
            ReturnCode.isSuccess(session.returnCode) && out.length() > 0
        } catch (e: Throwable) {
            false
        }
        if (ok) out.renameTo(file)
        out.delete()
    }
}
''')

ganti(J + "export/VideoExporter.kt",
      "            // Copy to MediaStore Movies/KocakRig",
      "            if (resolution == ExportResolution.FHD_HEVC) FfmpegPost.toHevc(outFile, bitrate)\n\n"
      "            // Copy to MediaStore Movies/KocakRig")
ganti(J + "export/GifExporter.kt",
      "            val galleryUri = saveToPictures(context, outFile, fileName)\n",
      "            // Latar \"Green Scr\" di semua shot: hasilkan GIF transparan\n"
      "            if (project.scenes.all { it.background == BackgroundPreset.CHECKER }) FfmpegPost.transparentGif(outFile)\n"
      "            val galleryUri = saveToPictures(context, outFile, fileName)\n")

# ---------- Fisika tahap 3: topi/rambut goyang & tali ----------
C = J + "rig/CapePhysics.kt"
s = baca(C)
i = s.index("    fun draw(canvas: Canvas, char: CharacterState, timeSec: Float, speed: Float) {")
j = s.index("        val path = Path()", i)
s = s[:i] + '''    fun draw(canvas: Canvas, char: CharacterState, timeSec: Float, speed: Float) {
        val p = chain(char, timeSec, speed) { pose ->
            (300f + pose.bodyX + pose.lean * 0.45f) to (232f + pose.bodyY + pose.squash * 0.5f)
        }

''' + s[j:]
a = "    private fun half(i: Int)"
s = s.replace(a, '''    /** Posisi rantai Box2D yang digantung pada titik [anchor] dari pose tokoh. */
    private fun chain(
        char: CharacterState, timeSec: Float, speed: Float, anchor: (RigPose) -> Pair<Float, Float>,
    ): FloatArray {
        val anchors = FloatArray(STEPS * 2)
        for (i in 0 until STEPS) {
            val t = timeSec - (STEPS - 1 - i) * STEP
            val (x, y) = anchor(RigAnimator.evaluate(character = char, timeSec = t * speed).pose)
            anchors[i * 2] = if (char.view.isFlipped) 600f - x else x
            anchors[i * 2 + 1] = y
        }
        val out = FloatArray(POINTS * 2)
        simulate(anchors, timeSec, out)
        return out
    }

    /** Sudut (derajat, ruang rig sebelum dicerminkan) untuk topi dan rambut. */
    fun headSwing(char: CharacterState, timeSec: Float, speed: Float): Float {
        val p = chain(char, timeSec, speed) { pose ->
            (300f + pose.bodyX + pose.lean * 0.9f) to (140f + pose.bodyY + pose.squash * 0.85f)
        }
        val degrees = Math.toDegrees(atan2((p[4] - p[0]).toDouble(), (p[5] - p[1]).toDouble())).toFloat()
        return (if (char.view.isFlipped) -degrees else degrees).coerceIn(-18f, 18f)
    }

    /** Tali berbandul yang tergantung dari tangan kiri. */
    fun drawRope(canvas: Canvas, char: CharacterState, timeSec: Float, speed: Float) {
        val p = chain(char, timeSec, speed) { pose -> (pose.armL.x + pose.bodyX) to (pose.armL.y + pose.bodyY) }
        val path = Path()
        path.moveTo(p[0], p[1])
        for (i in 1 until POINTS) path.lineTo(p[i * 2], p[i * 2 + 1])
        stroke.color = Color.rgb(120, 82, 45)
        stroke.strokeWidth = 9f
        canvas.drawPath(path, stroke)
        val x = p[(POINTS - 1) * 2]
        val y = p[(POINTS - 1) * 2 + 1]
        canvas.drawCircle(x, y, 24f, fill)
        stroke.color = char.lineColorHex.toInt()
        stroke.strokeWidth = char.outlineWidth
        canvas.drawCircle(x, y, 24f, stroke)
    }

''' + a)
s = s.replace("import com.example.model.CharacterState\n",
              "import com.example.model.CharacterState\nimport com.example.model.RigPose\nimport kotlin.math.atan2\n")
tulis(C, s)

a = '    CAPE("Jubah Fisika", false, VfxCategory.FILTER),\n'
ganti(M, a, a + '    HEAD_PHYSICS("Topi Goyang", false, VfxCategory.FILTER),\n'
                '    ROPE("Tali Fisika", false, VfxCategory.FILTER),\n')

ganti(R, "                    activeVfx = resolvedHeadVfx,\n                )\n",
      "                    activeVfx = resolvedHeadVfx,\n"
      "                    headSwing = if (scene.activeVfx.contains(ComicVfx.HEAD_PHYSICS)) {\n"
      "                        CapePhysics.headSwing(char, timeSec, scene.animSpeed * char.animSpeed)\n"
      "                    } else 0f,\n"
      "                )\n"
      "                if (scene.activeVfx.contains(ComicVfx.ROPE)) {\n"
      "                    CapePhysics.drawRope(target, char, timeSec, scene.animSpeed * char.animSpeed)\n"
      "                }\n")
ganti(R, "        activeVfx: List<ComicVfx>,\n    ) {\n        val mode34",
      "        activeVfx: List<ComicVfx>,\n        headSwing: Float = 0f,\n    ) {\n        val mode34")
ganti(R, "            drawAccessory(canvas, acc, mode34, lineColor, boilEffect)\n",
      "            canvas.save()\n"
      "            // Topi dan rambut tertinggal mengikuti gerak kepala\n"
      "            if (acc.isHeadSlot) canvas.rotate(headSwing, fPivotX, fPivotY - 40f)\n"
      "            drawAccessory(canvas, acc, mode34, lineColor, boilEffect)\n"
      "            canvas.restore()\n")

# ---------- ROADMAP + pengujian ----------
P = "ROADMAP.md"
ganti(P, "  - [ ] Berikutnya: rambut, topi, dan tali.\n",
      "  - [x] Tahap 3: **Topi Goyang** (topi & rambut) dan **Tali Fisika** (tab FX).\n")
ganti(P, "- [ ] **Physics Engine", "- [x] **Physics Engine")
ganti(P, "- [ ] **FFmpeg Penuh:**", "- [x] **FFmpeg Penuh:**")
ganti(P, "  - [x] Tahap 1: FFmpeg terpasang; **green screen** otomatis pada **+ Foto** stiker.\n",
      "  - [x] Tahap 1: FFmpeg terpasang; **green screen** otomatis pada **+ Foto** stiker.\n"
      "  - [x] Tahap 2: **GIF transparan** (latar Green Scr) dan ekspor **1080p HEVC**. Glitch & Warp memakai renderer sendiri.\n")
tulis("PENGUJIAN.md", baca("PENGUJIAN.md") +
      "- [ ] Fisika tahap 3: **Topi Goyang** dan **Tali Fisika** di semua arah hadap; sama di MP4.\n"
      "- [ ] FFmpeg tahap 2: latar Green Scr, ekspor GIF transparan; ekspor **1080p HEVC** bisa diputar.\n")

os.remove(__file__)
