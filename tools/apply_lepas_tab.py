import pathlib

def sub(path, old, new):
    p = pathlib.Path(path)
    s = p.read_text(encoding='utf-8')
    assert s.count(old) == 1, (path, old, s.count(old))
    p.write_text(s.replace(old, new), encoding='utf-8')

sub('app/src/main/java/com/example/ui/components/StudioDock.kt', '    StudioTab.AUDIO,\n    StudioTab.DRAW,\n)', '    StudioTab.AUDIO,\n)')
sub('ROADMAP.md', '  - [ ] Tab Gambar di Studio dilepas setelah layar baru berfungsi\n', '  - [x] Tab Gambar di Studio dilepas\n')
p = pathlib.Path('PENGUJIAN.md')
p.write_text(p.read_text(encoding='utf-8').rstrip('\n') + "\n- [ ] Studio tidak lagi punya tab Gambar; butir uji gambar di atas dijalankan di layar Gambar (halaman depan).\n", encoding='utf-8')
pathlib.Path(__file__).unlink()
