import pathlib

p = pathlib.Path('app/src/main/cpp/phones.cmake')
s = p.read_text(encoding='utf-8')
old = 'target_link_libraries(phones PRIVATE pocketsphinx m)'
assert s.count(old) == 1
p.write_text(s.replace(old, 'target_link_libraries(phones PRIVATE pocketsphinx m log)'), encoding='utf-8')
pathlib.Path(__file__).unlink()
