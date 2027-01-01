import pathlib

def sub(path, old, new, count=1):
    p = pathlib.Path(path)
    s = p.read_text(encoding='utf-8')
    assert s.count(old) == count, (path, old, s.count(old))
    p.write_text(s.replace(old, new), encoding='utf-8')

J = 'app/src/main/java/com/example/'
sub('app/build.gradle.kts', '\nandroid {\n', '\n// Model fonem untuk lip-sync F/V dan M (PocketSphinx en-us, BSD), diunduh sekali saat build.\nmapOf(\n  "en-us/feat.params" to "c982c5f75e2a30c34d2c9ef1f6b129a5a00e67e3e927565076b58664cc2404c9",\n  "en-us/mdef" to "2360f9a86889c1cfee8bd618a0269387911e5fb2920a594f506b18b8c79683b0",\n  "en-us/means" to "832019e32cac12eb318964f96f469034acb12d0348eeddc3831831a100cb4dd4",\n  "en-us/noisedict" to "7295b07df2c204c4f87c6782b6be1a3859d7006d4e3864181c955d6dab105a33",\n  "en-us/sendump" to "8c9564c0d5bef69ca9d9bf1014abe162f071644cf02cf1fa8a483c3dc165a7a8",\n  "en-us/transition_matrices" to "c1f7f28ea43177be734be1f88bd7f1b9a853d0e660f8599c67c6eaeca8bb539a",\n  "en-us/variances" to "b00d696f85e96834fc10f8e5f06428d8c4db6bffdbe5845b6f69bf6efbc48fa5",\n  "en-us-phone.lm.bin" to "c57e0fa4191b096b1279cfe3a77927f52568fdecfc6624ddb5cec9527c763a54",\n).forEach { (path, sha256) ->\n  val target = file("src/main/assets/phones/${path.substringAfter(\'/\')}")\n  if (!target.exists()) {\n    target.parentFile.mkdirs()\n    val bytes = uri("https://raw.githubusercontent.com/cmusphinx/pocketsphinx/v5.0.3/model/en-us/$path")\n      .toURL().readBytes()\n    val hash = MessageDigest.getInstance("SHA-256").digest(bytes)\n      .joinToString("") { "%02x".format(it) }\n    check(hash == sha256) { "Checksum $path tidak cocok" }\n    target.writeBytes(bytes)\n  }\n}\n\nandroid {\n')
p = pathlib.Path('app/src/main/cpp/CMakeLists.txt')
p.write_text(p.read_text(encoding='utf-8').rstrip('\n') + '\ninclude(phones.cmake)\n', encoding='utf-8')
p = pathlib.Path('.gitignore')
p.write_text(p.read_text(encoding='utf-8').rstrip('\n') + '\napp/src/main/assets/phones/\n', encoding='utf-8')

a = J + 'audio/AudioEngine.kt'
# berkas WAV (rekaman dubbing)
sub(a, '        var maxRms = 0.03f\n        for (f in 0 until frames) {\n', '        val speech = ArrayList<FloatArray>()\n        var maxRms = 0.03f\n        for (f in 0 until frames) {\n')
sub(a, '                vowels[f] = VowelDetector.shapeOf(frame, sampleRate)\n', '                vowels[f] = VowelDetector.shapeOf(frame, sampleRate)\n                speech.add(frame)\n')
sub(a, '        val durationMs = (totalSamples.toLong() * 1000L) / sampleRate\n        return', '        val durationMs = (totalSamples.toLong() * 1000L) / sampleRate\n        if (vowels != null) NativePhones.mark(context, speech, sampleRate, vowels)\n        return')
# MP3/M4A/OGG
sub(a, '        val vowelList = ArrayList<com.example.model.MouthShape?>(256)\n', '        val vowelList = ArrayList<com.example.model.MouthShape?>(256)\n        val speech = ArrayList<FloatArray>()\n')
sub(a, '                            vowelList.add(VowelDetector.shapeOf(vowelFrame.copyOf(vowelLen), sampleRate / dec))\n', '''                            val part = vowelFrame.copyOf(vowelLen)\n                            speech.add(part)\n                            vowelList.add(VowelDetector.shapeOf(part, sampleRate / dec))\n''')
sub(a, '''            vowelList.add(VowelDetector.shapeOf(vowelFrame.copyOf(vowelLen), sampleRate / dec))\n        }\n\n        codec.stop()''', '''            val part = vowelFrame.copyOf(vowelLen)\n            speech.add(part)\n            vowelList.add(VowelDetector.shapeOf(part, sampleRate / dec))\n        }\n\n        codec.stop()''')
sub(a, '''        return AudioEnvelope(rms, zcr, durationMs.coerceAtLeast(500L), downsampleBars(rms, 48), vowelList.toTypedArray())''', '''        val shapes = vowelList.toTypedArray()\n        NativePhones.mark(context, speech, sampleRate / dec, shapes)\n        return AudioEnvelope(rms, zcr, durationMs.coerceAtLeast(500L), downsampleBars(rms, 48), shapes)''')

# F/V sering pelan, jadi boleh tampil walau volumenya di bawah batas buka mulut
sub(J + 'rig/TextLipSync.kt', '        if (base != MouthShape.A && base != MouthShape.O && base != MouthShape.E) return base\n', '''        if (base == MouthShape.IDLE && vowels?.getOrNull(index) == MouthShape.FV &&\n            (rms.getOrNull(index) ?: 0f) > 0.04f && shapesOf(text).isEmpty()\n        ) {\n            return MouthShape.FV\n        }\n        if (base != MouthShape.A && base != MouthShape.O && base != MouthShape.E) return base\n''')

sub('ROADMAP.md', '  - [ ] F/V dan M/B/P dari bunyi dengan model fonem (saat ini dari teks dialog)\n', '  - [x] F/V dan M dari bunyi dengan PocketSphinx (beta, model bahasa Inggris)\n  - [ ] P/B dari bunyi (sering keliru, masih dari teks dialog)\n')
p = pathlib.Path('PENGUJIAN.md')
p.write_text(p.read_text(encoding='utf-8').rstrip('\n') + "\n- [ ] Lip-sync F/V dan M: kosongkan teks dialog, rekam 'Vivi foto mobil baru'; gigi menyentuh bibir pada f/v, mulut menutup pada m. Catat waktu tunggunya untuk audio 1 menit.\n", encoding='utf-8')
pathlib.Path(__file__).unlink()
