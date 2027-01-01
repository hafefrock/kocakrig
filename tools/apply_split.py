import pathlib

def sub(path, old, new):
    p = pathlib.Path(path)
    s = p.read_text(encoding='utf-8')
    assert s.count(old) == 1, (path, old, s.count(old))
    p.write_text(s.replace(old, new), encoding='utf-8')

g = 'app/build.gradle.kts'
sub(g, '    ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }\n\n', '')
sub(g, '  externalNativeBuild {', '''  // Satu APK per ABI ARM; x86 dan x86_64 tidak dibangun
  splits {
    abi {
      isEnable = true
      reset()
      include("arm64-v8a", "armeabi-v7a")
      isUniversalApk = false
    }
  }
  externalNativeBuild {''')
sub('ROADMAP.md', '- APK hanya untuk `arm64-v8a` dan `armeabi-v7a`.', '- APK dipisah per ABI: `arm64-v8a` dan `armeabi-v7a`.')
pathlib.Path(__file__).unlink()
