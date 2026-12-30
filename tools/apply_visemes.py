import pathlib

def sub(path, old, new, count=1):
    p = pathlib.Path(path)
    s = p.read_text(encoding='utf-8')
    assert s.count(old) == count, (path, old, s.count(old))
    p.write_text(s.replace(old, new), encoding='utf-8')

J = 'app/src/main/java/com/example/'

sub(J + 'model/StudioModels.kt', '    E("E"),\n    SAD("Sedih"),', '    E("E"),\n    I("I"),\n    U("U"),\n    FV("F/V"),\n    SAD("Sedih"),')

r = J + 'rig/CharacterPartsRenderer.kt'
sub(r, '        MouthShape.SCREAM -> {\n', '''        MouthShape.I -> {
            val p = Path().apply {
                moveTo(278f, 167f); cubicTo(292f, 163f, 309f, 163f, 323f, 167f)
                cubicTo(312f, 176f, 289f, 176f, 278f, 167f); close()
            }
            canvas.drawPath(p, teethPaint)
            canvas.drawPath(p, linePaint)
        }
        MouthShape.U -> {
            val p = Path().apply { addOval(294f, 163f, 308f, 176f, Path.Direction.CW) }
            canvas.drawPath(p, cavityPaint)
            canvas.drawPath(p, linePaint)
        }
        MouthShape.FV -> {
            val teeth = Path().apply {
                moveTo(286f, 164f); lineTo(316f, 164f); lineTo(313f, 172f); lineTo(289f, 172f); close()
            }
            val lip = Path().apply { moveTo(284f, 170f); cubicTo(293f, 178f, 309f, 178f, 318f, 170f) }
            canvas.drawPath(teeth, teethPaint)
            canvas.drawPath(teeth, linePaint)
            canvas.drawPath(lip, linePaint)
        }
        MouthShape.SCREAM -> {
''')

t = J + 'rig/TextLipSync.kt'
sub(t, "'i', 'e', 'é' -> repeat(2) { add(MouthShape.E) }", "'i' -> repeat(2) { add(MouthShape.I) }\n                'e', 'é' -> repeat(2) { add(MouthShape.E) }")
sub(t, "'u', 'o' -> repeat(2) { add(MouthShape.O) }", "'u' -> repeat(2) { add(MouthShape.U) }\n                'o' -> repeat(2) { add(MouthShape.O) }")
sub(t, "'f', 'v' -> add(MouthShape.E)", "'f', 'v' -> add(MouthShape.FV)")

v = J + 'audio/VowelDetector.kt'
sub(v, 'MouthShape.E), // i', 'MouthShape.I),')
sub(v, 'MouthShape.O), // u', 'MouthShape.U),')

a = J + 'audio/AudioEngine.kt'
sub(a, '        var sampleIdx = 0\n\n        val info', '''        var sampleIdx = 0

        // Untuk tebak vokal: rata-ratakan sampel sampai lajunya maksimal 16 kHz
        val dec = max(1, (sampleRate + 15999) / 16000)
        val vowelFrame = FloatArray(hop / dec + 1)
        var vowelLen = 0
        var decSum = 0f
        var decCount = 0
        val vowelList = ArrayList<com.example.model.MouthShape?>(256)

        val info''')
sub(a, '                        sampleIdx++\n', '''                        sampleIdx++
                        decSum += s
                        if (++decCount == dec) {
                            if (vowelLen < vowelFrame.size) vowelFrame[vowelLen++] = decSum / dec
                            decSum = 0f
                            decCount = 0
                        }
''')
sub(a, '                            zcrList.add(zc.toFloat() / count)\n                            sumSq = 0.0\n', '''                            zcrList.add(zc.toFloat() / count)
                            vowelList.add(VowelDetector.shapeOf(vowelFrame.copyOf(vowelLen), sampleRate / dec))
                            vowelLen = 0
                            sumSq = 0.0
''')
sub(a, '            zcrList.add(zc.toFloat() / count)\n        }\n\n        codec.stop()', '''            zcrList.add(zc.toFloat() / count)
            vowelList.add(VowelDetector.shapeOf(vowelFrame.copyOf(vowelLen), sampleRate / dec))
        }

        codec.stop()''')
sub(a, 'downsampleBars(rms, 48))\n    }\n\n    private fun downsampleBars', 'downsampleBars(rms, 48), vowelList.toTypedArray())\n    }\n\n    private fun downsampleBars')

sub('ROADMAP.md', 'Sisa: bentuk mulut I, U, F/V dan M/B/P dari bunyi, serta audio MP3 impor (vokal A/E/O dari rekaman sudah ada).',
    'Sisa: F/V dan M/B/P dari bunyi (perlu model fonem; saat ini dari teks dialog). Vokal A/I/U/E/O dari rekaman dan MP3 impor sudah ada.')
p = pathlib.Path('PENGUJIAN.md')
p.write_text(p.read_text(encoding='utf-8').rstrip('\n').replace("mulut A, E, O, E, O berurutan. Cek MP4.", "mulut A, I, U, E, O berurutan. Cek MP4.")
    + "\n- [ ] Lip-Sync MP3: kosongkan teks dialog, impor MP3 suara 'a i u e o'; bentuk mulut mengikuti vokal. Cek MP4 dan GIF.\n- [ ] Mulut F/V: isi teks dialog 'vivo fafa'; gigi atas menyentuh bibir bawah.\n", encoding='utf-8')
pathlib.Path(__file__).unlink()
