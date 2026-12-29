import os

def sisip(path, anchor, baru):
    s = open(path, encoding="utf-8").read()
    assert s.count(anchor) == 1, f"anchor tidak unik/hilang: {path}: {anchor!r}"
    open(path, "w", encoding="utf-8").write(s.replace(anchor, baru))

J = "app/src/main/java/com/example/"

a = '    MOTION_BLUR("Blur Gerak", false, VfxCategory.FILTER),\n'
sisip(J + "model/StudioModels.kt", a, a + '    LIGHT_2D("Cahaya 2D", false, VfxCategory.FILTER),\n')

a = "    if (activeVfx.contains(ComicVfx.SPOTLIGHT)) {\n"
sisip(J + "rig/ExtraScreenFxRenderer.kt", a,
      "    if (activeVfx.contains(ComicVfx.LIGHT_2D)) {\n"
      "        Light2D.draw(canvas, w, h, timeSec)\n"
      "    }\n" + a)

sisip("ROADMAP.md", "  - [ ] Berikutnya: pencahayaan 2D, partikel GPU.\n",
      "  - [x] Tahap 4: **Pencahayaan 2D** (filter **Cahaya 2D** di tab FX, ikut pratinjau & ekspor).\n"
      "  - [ ] Berikutnya: partikel GPU.\n")

os.remove(__file__)
