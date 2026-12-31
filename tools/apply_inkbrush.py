import pathlib

def sub(path, old, new):
    p = pathlib.Path(path)
    s = p.read_text(encoding='utf-8')
    assert s.count(old) == 1, (path, old, s.count(old))
    p.write_text(s.replace(old, new), encoding='utf-8')

# Pratinjau tinta cepat untuk pensil (mode 1) dan spidol (mode 2). Cat air & smudge butuh membaca kanvas.
C = 'app/src/main/java/com/example/ui/components/'
f = C + 'FrontInk.kt'
sub(f, 'radius (piksel layar), r, g, b. */', 'radius (piksel layar), r, g, b, mode (0 garis, 1 pensil, 2 spidol). */')
sub(f, '        val r = s[4] + 1f\n', '''        val r = s[4] + 1f
        // Pensil & spidol menimpa piksel (bukan menumpuk), supaya sambungan ruas tidak makin pekat
        GLES20.glBlendFunc(GLES20.GL_ONE, if (s[8] == 0f) GLES20.GL_ONE_MINUS_SRC_ALPHA else GLES20.GL_ZERO)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uMode"), s[8])
''')
sub(f, 'uniform vec3 uColor; varying vec2 vPos;', 'uniform vec3 uColor; uniform float uMode; varying vec2 vPos;')
sub(f, '"gl_FragColor = vec4(uColor * a, a); }",', '''"if (uMode > 0.5) { if (a < 0.5) discard;" +
                "a = uMode < 1.5 ? 0.45 + 0.5 * fract(sin(dot(floor(vPos), vec2(12.9898, 78.233))) * 43758.5453) : 0.6; }" +
                "gl_FragColor = vec4(uColor * a, a); }",''')

v = C + 'StageViewport.kt'
sub(v, 'it.frontBuffer && it.brush == "line" &&', 'it.frontBuffer && it.brush in listOf("line", "pencil", "marker") &&')
sub(v, 'uiState.brush.frontBuffer && uiState.brush.brush == "line" &&', 'uiState.brush.frontBuffer && uiState.brush.brush in listOf("line", "pencil", "marker") &&')
sub(v, '(argb and 255) / 255f,\n', '''(argb and 255) / 255f,
                                    when (brush.brush) { "pencil" -> 1f; "marker" -> 2f; else -> 0f },
''')

sub(C + 'DrawTab.kt', 'Build.VERSION.SDK_INT >= 29 && brush.brush == "line") {', 'Build.VERSION.SDK_INT >= 29 && brush.brush in listOf("line", "pencil", "marker")) {')

sub('ROADMAP.md', '  - [ ] Dukung kuas libmypaint\n', '  - [x] Pratinjau tinta cepat untuk pensil dan spidol\n  - [ ] Cat air dan smudge (perlu membaca kanvas)\n')
p = pathlib.Path('PENGUJIAN.md')
p.write_text(p.read_text(encoding='utf-8').rstrip('\n') + "\n- [ ] Tinta cepat pensil/spidol: aktifkan, gambar cepat; pratinjau menempel di jari dan tidak berubah mencolok saat jari diangkat.\n", encoding='utf-8')
pathlib.Path(__file__).unlink()
