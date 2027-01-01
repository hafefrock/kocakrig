import pathlib

p = pathlib.Path('app/src/main/cpp/phones.cmake')
s = p.read_text(encoding='utf-8')
old = 'if(NOT TARGET check)\n    add_custom_target(check)  # dirujuk folder programs milik PocketSphinx\nendif()\n'
new = '''# Gradle membangun semua target, jadi program dan contoh bawaan PocketSphinx dikeluarkan
file(READ ${pocketsphinx_SOURCE_DIR}/CMakeLists.txt PS_CMAKE)
string(REPLACE "add_subdirectory(programs)" "" PS_CMAKE "${PS_CMAKE}")
string(REPLACE "add_subdirectory(examples)" "" PS_CMAKE "${PS_CMAKE}")
file(WRITE ${pocketsphinx_SOURCE_DIR}/CMakeLists.txt "${PS_CMAKE}")
'''
assert s.count(old) == 1
p.write_text(s.replace(old, new), encoding='utf-8')
pathlib.Path(__file__).unlink()
