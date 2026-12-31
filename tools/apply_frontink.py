import pathlib

def sub(path, old, new):
    p = pathlib.Path(path)
    s = p.read_text(encoding='utf-8')
    assert s.count(old) == 1, (path, old, s.count(old))
    p.write_text(s.replace(old, new), encoding='utf-8')

J = 'app/src/main/java/com/example/'
sub('app/build.gradle.kts', '  implementation(libs.androidx.core.ktx)\n', '  implementation(libs.androidx.core.ktx)\n  implementation("androidx.graphics:graphics-core:1.0.4")\n')
sub(J + 'model/StudioModels.kt', '    val stabilizer: Float = 0f,\n', '    val stabilizer: Float = 0f,\n    val frontBuffer: Boolean = false,\n')

v = J + 'ui/components/StageViewport.kt'
sub(v, '        Box(modifier = stageBoxModifier) {\n', '''        val ink = remember { InkController() }
        val fastInk = isDrawMode && uiState.brush.frontBuffer && uiState.brush.brush == "line" &&
            !uiState.brush.eraser && android.os.Build.VERSION.SDK_INT >= 29

        Box(modifier = stageBoxModifier) {
            // Diletakkan sebelum Canvas supaya sentuhan tetap diterima Canvas; tampilannya tetap di atas
            if (fastInk) FrontInkOverlay(ink, Modifier.matchParentSize())
''')
sub(v, '                        val points = mutableListOf(', '''                        val useInk = latestUiState.brush.let { it.frontBuffer && it.brush == "line" && !it.eraser }
                        val o = CharacterCanvasRenderer.stageToWorldPoint(0f, 0f, w, h, currentScene)
                        val p = CharacterCanvasRenderer.stageToWorldPoint(100f, 0f, w, h, currentScene)
                        val zoom = 100f / hypot(p.x - o.x, p.y - o.y).coerceAtLeast(0.001f)
                        val inkRadius = brush.width * minOf(w, h) * zoom / 2f
                        val argb = brush.colorHex.toInt()
                        var inkX = down.position.x
                        var inkY = down.position.y
                        fun inkTo(x: Float, y: Float) {
                            if (!useInk) return
                            ink.draw(
                                floatArrayOf(
                                    inkX, inkY, x, y, inkRadius,
                                    (argb shr 16 and 255) / 255f, (argb shr 8 and 255) / 255f, (argb and 255) / 255f,
                                ),
                            )
                            inkX = x
                            inkY = y
                        }
                        inkTo(inkX, inkY)
                        val points = mutableListOf(''')
sub(v, '                            points.add(toPoint(stabilizer.x, stabilizer.y))\n', '                            inkTo(stabilizer.x, stabilizer.y)\n                            points.add(toPoint(stabilizer.x, stabilizer.y))\n')
sub(v, '                        latestOnDrawStroke(stroke)\n', '                        latestOnDrawStroke(stroke)\n                        if (useInk) ink.clear()\n')

sub(J + 'ui/components/DrawTab.kt', '''        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            StudioChip("Undo"''', '''        if (android.os.Build.VERSION.SDK_INT >= 29 && brush.brush == "line") {
            StudioChip(
                label = "Tinta cepat (beta)",
                selected = brush.frontBuffer,
                onClick = { viewModel.setBrush(brush.copy(frontBuffer = !brush.frontBuffer)) },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            StudioChip("Undo"''')

p = pathlib.Path('PENGUJIAN.md')
p.write_text(p.read_text(encoding='utf-8').rstrip('\n') + "\n- [ ] Tinta cepat (Android 10+, kuas Garis): aktifkan, gambar cepat; ujung garis menempel di jari, posisi tidak bergeser atau terbalik, dan layar panggung tidak hitam. Coba juga saat kamera di-zoom.\n", encoding='utf-8')
pathlib.Path(__file__).unlink()
