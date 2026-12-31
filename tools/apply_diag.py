import pathlib

p = pathlib.Path('app/build.gradle.kts')
p.write_text(p.read_text(encoding='utf-8') + '''
// Tampilkan error kompilasi sebagai anotasi di halaman GitHub Actions
gradle.taskGraph.whenReady {
  allTasks.forEach { task ->
    task.logging.addStandardErrorListener { text ->
      if (text.startsWith("e: ")) println("::error::" + text.toString().trim())
    }
  }
}
''', encoding='utf-8')
pathlib.Path(__file__).unlink()
