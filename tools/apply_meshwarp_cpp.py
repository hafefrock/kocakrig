import os

p = "app/build.gradle.kts"
a = "  testOptions { unitTests"
s = open(p, encoding="utf-8").read()
assert s.count(a) == 1, "anchor tidak unik/hilang"
baris = '  externalNativeBuild { cmake { path = file("src/main/cpp/CMakeLists.txt") } }\n'
open(p, "w", encoding="utf-8").write(s.replace(a, baris + a))

os.remove(__file__)
