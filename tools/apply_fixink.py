import pathlib

p = pathlib.Path('app/src/main/java/com/example/ui/components/StageViewport.kt')
s = p.read_text(encoding='utf-8')
decl = '        val ink = remember { InkController() }\n'
anchor = '        val canvasGestureModifier = if (isCameraInteractive) {\n'
assert s.count(decl) == 1 and s.count(anchor) == 1
p.write_text(s.replace(decl, '').replace(anchor, decl + anchor), encoding='utf-8')
pathlib.Path(__file__).unlink()
