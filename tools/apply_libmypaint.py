import pathlib

p = pathlib.Path('app/src/main/cpp/CMakeLists.txt')
s = p.read_text(encoding='utf-8')
assert 'mypaint.cmake' not in s
p.write_text(s.rstrip('\n') + '\n\ninclude(mypaint.cmake)\n', encoding='utf-8')
pathlib.Path(__file__).unlink()
