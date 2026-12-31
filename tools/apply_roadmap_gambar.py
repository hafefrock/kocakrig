import pathlib

p = pathlib.Path('ROADMAP.md')
s = p.read_text(encoding='utf-8')
anchor = '## Menggambar\n'
assert s.count(anchor) == 1
new = """## Gambar sebagai fitur sendiri (prioritas)

- [ ] **Pisahkan Gambar dari Studio:** punya layar sendiri, bukan tab di dalam Studio animasi.
  - [ ] Pintu masuk sendiri di aplikasi
  - [ ] Layar kanvas penuh dengan kuas, lapisan, isi, dan dorong
  - [ ] Proyek gambar disimpan terpisah dari proyek animasi
  - [ ] Tab Gambar di Studio dilepas setelah layar baru berfungsi

"""
p.write_text(s.replace(anchor, new + anchor), encoding='utf-8')
pathlib.Path(__file__).unlink()
