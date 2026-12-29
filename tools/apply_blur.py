import os
J='app/src/main/java/com/example/'
def sub(f,a,b):
    s=open(f,encoding='utf-8').read(); assert s.count(a)==1,(f,a); open(f,'w',encoding='utf-8').write(s.replace(a,b))
sub(J+'model/StudioModels.kt','    SOFT_SHADOW("Bayangan", false, VfxCategory.FILTER),\n','    SOFT_SHADOW("Bayangan", false, VfxCategory.FILTER),\n    MOTION_BLUR("Blur Gerak", false, VfxCategory.FILTER),\n')
f=J+'export/VideoExporter.kt'
sub(f,'''                        try {
                            CharacterCanvasRenderer.renderSceneWithTransition(
''','''                        val blurMs = if (effectiveScene.activeVfx.contains(com.example.model.ComicVfx.MOTION_BLUR)) 1000L / fps else 0L
                        try {
                            com.example.rig.MotionBlur.draw(canvas, width.toFloat(), height.toFloat(), localMs, blurMs) { sampleMs ->
                            CharacterCanvasRenderer.renderSceneWithTransition(
''')
sub(f,'''                                scene = effectiveScene,
                                timeSec = timeSec,
''','''                                scene = if (sampleMs == localMs) effectiveScene else applyCuesAtTime(scene, sampleMs),
                                timeSec = sampleMs / 1000f,
''')
sub(f,'''                                isPreviewingCaption = true,
                            )
''','''                                isPreviewingCaption = true,
                            )
                            }
''')
g=J+'rig/GpuBloom.kt'
# Blur memanggil glow beberapa kali per frame, jadi butuh lebih banyak bitmap hasil.
sub(g,'arrayOfNulls<Bitmap>(2)','arrayOfNulls<Bitmap>(8)')
sub(g,'                outputs[i] = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)\n','')
sub(g,'            pixels = ByteBuffer.allocateDirect','            for (i in outputs.indices) outputs[i] = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)\n            pixels = ByteBuffer.allocateDirect')
sub(g,'outputIndex = 1 - outputIndex','outputIndex = (outputIndex + 1) % outputs.size')
sub('ROADMAP.md','  - [ ] Berikutnya: pencahayaan 2D, *motion blur*, partikel GPU.\n','  - [x] Tahap 3: **Motion blur** temporal (filter **Blur Gerak**, khusus ekspor MP4).\n  - [ ] Berikutnya: pencahayaan 2D, partikel GPU.\n')
os.remove(__file__)
