import os
J='app/src/main/java/com/example/'
def sub(f,a,b):
    s=open(f,encoding='utf-8').read(); assert s.count(a)==1,(f,a); open(f,'w',encoding='utf-8').write(s.replace(a,b))
sub(J+'model/StudioModels.kt','    GLOW("Glow GPU", false, VfxCategory.FILTER),\n','    GLOW("Glow GPU", false, VfxCategory.FILTER),\n    SOFT_SHADOW("Bayangan", false, VfxCategory.FILTER),\n')
sub(J+'rig/CharacterCanvasRenderer.kt','''            // Map rig local (300, 560) to (anchorX, anchorY)
''','''            if (scene.activeVfx.contains(ComicVfx.SOFT_SHADOW)) {
                SoftShadow.draw(canvas, anchorX, anchorY, 170f * drawScale)
            }

            // Map rig local (300, 560) to (anchorX, anchorY)
''')
sub(J+'rig/ExtraScreenFxRenderer.kt','    // Cute miniature character silhouette','''    if (vfx == ComicVfx.SOFT_SHADOW) {
        val ground = min(w, h)
        SoftShadow.draw(canvas, w * 0.5f, h * 0.56f + ground * 0.35f, ground * 0.32f)
    }

    // Cute miniature character silhouette''')
sub('ROADMAP.md','  - [ ] Berikutnya: pencahayaan 2D, *motion blur*, bayangan lembut, partikel GPU.\n','  - [x] Tahap 2: **Bayangan lembut** di bawah tokoh (filter **Bayangan** di tab FX).\n  - [ ] Berikutnya: pencahayaan 2D, *motion blur*, partikel GPU.\n')
os.remove(__file__)
