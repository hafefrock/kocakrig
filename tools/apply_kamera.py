import os

J = "app/src/main/java/com/example/"

def baca(p):
    return open(p, encoding="utf-8").read()

def tulis(p, s):
    open(p, "w", encoding="utf-8").write(s)

def ganti(p, lama, baru, jumlah=1):
    s = baca(p)
    assert s.count(lama) == jumlah, f"anchor {s.count(lama)}x, seharusnya {jumlah}: {p}: {lama!r}"
    tulis(p, s.replace(lama, baru))

a = "    val camTilt: Float = 0.0f,\n    val activeVfx:"
ganti(J + "model/StudioModels.kt", a,
      "    val camTilt: Float = 0.0f,\n"
      "    val camShake: Boolean = false,\n"
      "    val camPunch: Boolean = false,\n"
      "    val camBlur: Boolean = false,\n"
      "    val camFollowId: String? = null,\n"
      "    val activeVfx:")

# ---------- Renderer ----------
R = J + "rig/CharacterCanvasRenderer.kt"
ganti(R, "        val shakeX = if (hasShake) sin(timeSec * 62f) * stageW * 0.014f else 0f\n"
         "        val shakeY = if (hasShake) cos(timeSec * 77f) * stageH * 0.012f else 0f\n",
      "        // Efek kamera dimatikan saat titik edit tampil agar posisi sentuh tetap pas\n"
      "        val cameraFx = isExport || !showHandles\n"
      "        val handheld = cameraFx && scene.camShake\n"
      "        val shakeX = (if (hasShake) sin(timeSec * 62f) * stageW * 0.014f else 0f) +\n"
      "            (if (handheld) (sin(timeSec * 1.7f) * 0.6f + sin(timeSec * 3.1f + 1f) * 0.4f) * stageW * 0.010f else 0f)\n"
      "        val shakeY = (if (hasShake) cos(timeSec * 77f) * stageH * 0.012f else 0f) +\n"
      "            (if (handheld) (sin(timeSec * 2.3f + 2f) * 0.6f + sin(timeSec * 3.7f) * 0.4f) * stageH * 0.006f else 0f)\n")

ganti(R, "        val focusX = stageW * (0.5f + scene.camX)\n"
         "        val focusY = stageH * (0.5f + scene.camY)\n"
         "        val safeZoom = scene.camZoom.coerceIn(0.4f, 4.0f)\n",
      "        var focusX = stageW * (0.5f + scene.camX)\n"
      "        var focusY = stageH * (0.5f + scene.camY)\n"
      "        var safeZoom = scene.camZoom.coerceIn(0.4f, 4.0f)\n"
      "        val followed = if (cameraFx) scene.characters.firstOrNull { it.id == scene.camFollowId } else null\n"
      "        if (followed != null) {\n"
      "            safeZoom = max(safeZoom, 1.35f)\n"
      "            val pose = RigAnimator.evaluate(followed, timeSec * scene.animSpeed * followed.animSpeed).pose\n"
      "            val scale = min(stageW * 0.92f, stageH * 0.72f) / RIG_VIEW_H * followed.scale\n"
      "            val bodyX = if (followed.view.isFlipped) -pose.bodyX else pose.bodyX\n"
      "            val halfW = stageW * 0.5f / safeZoom\n"
      "            val halfH = stageH * 0.5f / safeZoom\n"
      "            focusX = (followed.posX * stageW + bodyX * scale).coerceIn(halfW, max(halfW, stageW - halfW))\n"
      "            focusY = (followed.posY * stageH - 300f * scale).coerceIn(halfH, max(halfH, stageH - halfH))\n"
      "        }\n"
      "        // Zoom hentak di awal shot: membesar cepat lalu memantul\n"
      "        if (cameraFx && scene.camPunch && timeSec >= 0f) {\n"
      "            safeZoom *= 1f + 0.3f * exp(-4f * timeSec) * sin(11f * timeSec)\n"
      "        }\n")
ganti(R, "        canvas.rotate(scene.camTilt)\n",
      "        canvas.rotate(scene.camTilt + if (handheld) sin(timeSec * 1.3f) * 0.6f else 0f)\n")

s = baca(R)
i = s.index("        // 1. Base background fill outside camera")
j = s.index("        // 3. Speedlines & comic starburst behind characters")
blok = s[i:j]
lama = "drawBackground(canvas, stageW, stageH, scene.background, bgBitmap, isExport)"
assert blok.count(lama) == 2, "panggilan drawBackground"
blok = blok.replace(lama, "drawSceneBackground(canvas, stageW, stageH, scene, bgBitmap, isExport)")
s = s[:i] + blok + s[j:]
a = "    fun drawVfxMiniPreview("
assert s.count(a) == 1
s = s.replace(a,
      "    /** Latar biasa, atau diburamkan dengan GPU bila Blur Latar aktif. */\n"
      "    private fun drawSceneBackground(\n"
      "        canvas: Canvas, w: Float, h: Float, scene: SceneState, bgBitmap: Bitmap?, isExport: Boolean,\n"
      "    ) {\n"
      "        if (scene.camBlur && w >= 1f && h >= 1f) {\n"
      "            val ratio = BLOOM_LONG_SIDE / max(w, h)\n"
      "            val bw = (w * ratio).toInt().coerceAtLeast(1)\n"
      "            val bh = (h * ratio).toInt().coerceAtLeast(1)\n"
      "            val source = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)\n"
      "            drawBackground(Canvas(source), bw.toFloat(), bh.toFloat(), scene.background, bgBitmap, isExport)\n"
      "            val blurred = GpuBloom.process(source, brightOnly = false)\n"
      "            source.recycle()\n"
      "            if (blurred != null) {\n"
      "                canvas.drawBitmap(blurred, null, RectF(0f, 0f, w, h), Paint(Paint.FILTER_BITMAP_FLAG))\n"
      "                return\n"
      "            }\n"
      "        }\n"
      "        drawBackground(canvas, w, h, scene.background, bgBitmap, isExport)\n"
      "    }\n\n" + a)
s = s.replace("import kotlin.math.cos\n", "import kotlin.math.cos\nimport kotlin.math.exp\n", 1)
tulis(R, s)

G = J + "rig/GpuBloom.kt"
ganti(G, "    fun process(source: Bitmap): Bitmap? {", "    fun process(source: Bitmap, brightOnly: Boolean = true): Bitmap? {")
ganti(G, "engine.run(source)\n", "engine.run(source, brightOnly)\n")
ganti(G, "        fun run(source: Bitmap): Bitmap {", "        fun run(source: Bitmap, brightOnly: Boolean): Bitmap {")
ganti(G, "GLES20.glUniform1f(threshold, if (pass == 0) 1f else 0f)", "GLES20.glUniform1f(threshold, if (pass == 0 && brightOnly) 1f else 0f)")

# ---------- ViewModel + tab Kamera ----------
V = J + "ui/StudioViewModel.kt"
a = "    fun resetCamera("
ganti(V, a,
      "    fun toggleCamShake() = updateActiveScene { it.copy(camShake = !it.camShake) }\n"
      "    fun toggleCamPunch() = updateActiveScene { it.copy(camPunch = !it.camPunch) }\n"
      "    fun toggleCamBlur() = updateActiveScene { it.copy(camBlur = !it.camBlur) }\n"
      "    fun toggleCamFollow() {\n"
      "        val selected = _uiState.value.selectedCharId\n"
      "        updateActiveScene {\n"
      "            it.copy(camFollowId = if (it.camFollowId == null) selected ?: it.characters.firstOrNull()?.id else null)\n"
      "        }\n"
      "    }\n\n" + a)

T = J + "ui/components/CameraTab.kt"
a = "        // Persistent bottom actions: Reset + Save Camera Keyframe\n"
ganti(T, a,
      '        Row(\n'
      '            horizontalArrangement = Arrangement.spacedBy(4.dp),\n'
      '            modifier = Modifier.fillMaxWidth(),\n'
      '        ) {\n'
      '            val active = uiState.activeScene\n'
      '            listOf(\n'
      '                Triple("Goyang", active.camShake, viewModel::toggleCamShake),\n'
      '                Triple("Hentak", active.camPunch, viewModel::toggleCamPunch),\n'
      '                Triple("Ikuti", active.camFollowId != null, viewModel::toggleCamFollow),\n'
      '                Triple("Blur", active.camBlur, viewModel::toggleCamBlur),\n'
      '            ).forEach { (nama, aktif, aksi) ->\n'
      '                StudioChip(\n'
      '                    label = nama,\n'
      '                    selected = aktif,\n'
      '                    onClick = { aksi() },\n'
      '                    accent = HandleSky,\n'
      '                    onAccent = StudioBg,\n'
      '                    modifier = Modifier.weight(1f),\n'
      '                    tag = "cam_fx_$nama",\n'
      '                )\n'
      '            }\n'
      '        }\n\n' + a)

tulis("PENGUJIAN.md", baca("PENGUJIAN.md") +
      "- [ ] Kamera: **Goyang, Hentak, Ikuti, Blur** satu per satu dan bersamaan; hasil MP4 sama dengan pratinjau.\n")

os.remove(__file__)
