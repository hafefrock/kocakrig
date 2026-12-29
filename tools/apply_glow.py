J='app/src/main/java/com/example/'
def sub(f,a,b):
    s=open(f,encoding='utf-8').read(); assert s.count(a)==1,(f,a); open(f,'w',encoding='utf-8').write(s.replace(a,b))
sub(J+'model/StudioModels.kt','    SPOTLIGHT("Lampu Sorot", false, VfxCategory.FILTER),\n','    SPOTLIGHT("Lampu Sorot", false, VfxCategory.FILTER),\n    GLOW("Glow GPU", false, VfxCategory.FILTER),\n')
f=J+'rig/CharacterCanvasRenderer.kt'
sub(f,'import android.graphics.Path\n','import android.graphics.Path\nimport android.graphics.PorterDuff\nimport android.graphics.PorterDuffXfermode\n')
sub(f,'    const val RIG_OFFSET_Y = -50f\n','''    const val RIG_OFFSET_Y = -50f

    private const val BLOOM_LONG_SIDE = 384f
    private val bloomPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
    }
''')
sub(f,'        // 6. Screen-space Awkward','''        // 5b. Bloom GPU: scene dirender ulang berukuran kecil, lalu ditumpuk dengan mode Screen
        if (scene.activeVfx.contains(ComicVfx.GLOW)) {
            val ratio = BLOOM_LONG_SIDE / max(stageW, stageH).coerceAtLeast(1f)
            val bw = (stageW * ratio).toInt().coerceAtLeast(1)
            val bh = (stageH * ratio).toInt().coerceAtLeast(1)
            val source = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
            renderScene(
                canvas = Canvas(source),
                stageW = bw.toFloat(),
                stageH = bh.toFloat(),
                scene = scene.copy(activeVfx = scene.activeVfx - ComicVfx.GLOW, caption = ""),
                timeSec = timeSec,
                bgBitmap = bgBitmap,
                audioMouth = audioMouth,
                audioNodY = audioNodY,
                selectedCharId = null,
                showHandles = false,
                boilSeed = boilSeed,
                isExport = true,
                titleTypeface = titleTypeface,
            )
            GpuBloom.process(source)?.let { bloom ->
                canvas.drawBitmap(bloom, null, RectF(0f, 0f, stageW, stageH), bloomPaint)
            }
            source.recycle()
        }

        // 6. Screen-space Awkward''')
sub(J+'rig/ExtraScreenFxRenderer.kt','    // Foreground screen FX\n    drawCinematicScreenFx','''    if (vfx == ComicVfx.GLOW) {
        val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.RadialGradient(
                w * 0.5f, h * 0.5f, min(w, h) * 0.5f,
                Color.argb(150, 255, 244, 190), Color.TRANSPARENT, Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w, h, halo)
    }

    // Foreground screen FX
    drawCinematicScreenFx''')
sub('ROADMAP.md','mulus 60 FPS.\n','mulus 60 FPS.\n  - [x] Tahap 1: **Glow/bloom** (OpenGL ES 2.0, filter **Glow GPU** di tab FX, ikut pratinjau & ekspor).\n  - [ ] Berikutnya: pencahayaan 2D, *motion blur*, bayangan lembut, partikel GPU.\n')
