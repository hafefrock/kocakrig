import os

def sisip(path, anchor, baru):
    s = open(path, encoding="utf-8").read()
    assert s.count(anchor) == 1, f"anchor tidak unik/hilang: {path}: {anchor!r}"
    open(path, "w", encoding="utf-8").write(s.replace(anchor, baru))

J = "app/src/main/java/com/example/"

a = '    LIGHT_2D("Cahaya 2D", false, VfxCategory.FILTER),\n'
sisip(J + "model/StudioModels.kt", a, a + '    MESH_WARP("Lentur Mesh", false, VfxCategory.FILTER),\n')

R = J + "rig/CharacterCanvasRenderer.kt"
awal = "            drawCharacter(\n                canvas = canvas,\n                char = char,\n"
akhir = "                activeVfx = resolvedHeadVfx,\n            )\n"
s = open(R, encoding="utf-8").read()
assert s.count(awal) == 1 and s.count(akhir) == 1, "blok drawCharacter tidak ditemukan"
i = s.index(awal)
j = s.index(akhir) + len(akhir)
blok = s[i:j].replace("canvas = canvas,", "canvas = target,")
baru = (
    "            val paintCharacter: (Canvas) -> Unit = { target ->\n"
    + "".join("    " + l + "\n" for l in blok.splitlines())
    + "            }\n"
    # Tokoh yang sedang diedit tidak dilenturkan agar titik sendi tetap pas
    + "            val editing = !isExport && showHandles && char.id == selectedCharId\n"
    + "            if (scene.activeVfx.contains(ComicVfx.MESH_WARP) && !editing) {\n"
    + "                MeshWarp.draw(canvas, char.id, drawScale, timeSec, paintCharacter)\n"
    + "            } else {\n"
    + "                paintCharacter(canvas)\n"
    + "            }\n"
)
open(R, "w", encoding="utf-8").write(s[:i] + baru + s[j:])

a = "- [ ] **Mesh Warp Deformation (C++ / gaya Live2D):**"
s = open("ROADMAP.md", encoding="utf-8").read()
baris = next(l for l in s.splitlines(True) if l.startswith(a))
sisip("ROADMAP.md", baris, baris +
      "  - [x] Tahap 1: **Lentur Mesh** (filter di tab FX: napas, goyang lentur, tengok kepala; ikut pratinjau & ekspor).\n"
      "  - [ ] Berikutnya: pengaturan kekuatan per tokoh & tengok mengikuti arah pandang.\n")
sisip("ROADMAP.md", "- [ ] **Renderer GPU", "- [x] **Renderer GPU")

os.remove(__file__)
