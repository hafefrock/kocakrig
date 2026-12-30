import pathlib

p = pathlib.Path('app/src/main/java/com/example/audio/VowelDetector.kt')
s = p.read_text(encoding='utf-8')
for old, new in [
    ('Triple(500f, 950f, MouthShape.O),', 'Triple(450f, 750f, MouthShape.O),\n        Triple(500f, 950f, MouthShape.O),'),
    ('Triple(500f, 1900f, MouthShape.E),', 'Triple(500f, 1900f, MouthShape.E),\n        Triple(700f, 2050f, MouthShape.E),'),
]:
    assert s.count(old) == 1, old
    s = s.replace(old, new)
p.write_text(s, encoding='utf-8')
pathlib.Path(__file__).unlink()
