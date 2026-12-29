import os

def sisip(path, anchor, baru):
    s = open(path, encoding="utf-8").read()
    assert s.count(anchor) == 1, f"anchor tidak unik/hilang: {path}: {anchor!r}"
    open(path, "w", encoding="utf-8").write(s.replace(anchor, baru))

J = "app/src/main/java/com/example/"

a = '    LIGHT_2D("Cahaya 2D", false, VfxCategory.FILTER),\n'
sisip(J + "model/StudioModels.kt", a, a +
      '    GPU_RAIN("Hujan GPU", false, VfxCategory.WEATHER),\n'
      '    GPU_SMOKE("Asap GPU", false, VfxCategory.WEATHER),\n'
      '    GPU_FIRE("Api GPU", false, VfxCategory.WEATHER),\n'
      '    GPU_DUST("Debu GPU", false, VfxCategory.WEATHER),\n')

a = "    if (activeVfx.contains(ComicVfx.LIGHT_2D)) {\n"
sisip(J + "rig/ExtraScreenFxRenderer.kt", a,
      "    GpuParticles.draw(canvas, w, h, activeVfx, timeSec)\n" + a)

sisip("ROADMAP.md", "  - [ ] Berikutnya: partikel GPU.\n",
      "  - [x] Tahap 5: **Partikel GPU** (OpenGL ES 2.0: **Hujan, Asap, Api, Debu GPU** di tab FX, ikut pratinjau & ekspor).\n")

os.remove(__file__)
