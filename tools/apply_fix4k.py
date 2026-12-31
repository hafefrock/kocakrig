import pathlib

p = pathlib.Path('app/src/main/java/com/example/export/ExportSupport.kt')
s = p.read_text(encoding='utf-8')
old = '.videoCapabilities.areSizeAndRateSupported(width, height, fps.fps.toDouble())'
assert s.count(old) == 1
p.write_text(s.replace(old, '.videoCapabilities?.areSizeAndRateSupported(width, height, fps.fps.toDouble()) == true'), encoding='utf-8')
pathlib.Path(__file__).unlink()
