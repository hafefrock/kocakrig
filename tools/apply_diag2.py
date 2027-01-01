import pathlib

p = pathlib.Path('app/build.gradle.kts')
p.write_text(p.read_text(encoding='utf-8') + '''
// Tampilkan penyebab build gagal (termasuk CMake/NDK) sebagai anotasi GitHub Actions
@Suppress("DEPRECATION")
gradle.buildFinished {
  val error = failure ?: return@buildFinished
  val text = generateSequence<Throwable>(error) { it.cause }.mapNotNull { it.message }.joinToString("\\n")
  val lines = text.lines()
  val important = lines.filter { Regex("error[: ]|CMake Error|FAILED|undefined", RegexOption.IGNORE_CASE).containsMatchIn(it) }
  val message = (important.take(15).ifEmpty { lines.takeLast(15) }).joinToString("%0A") { it.take(220) }
  println("::error::" + message)
}
''', encoding='utf-8')
pathlib.Path(__file__).unlink()
