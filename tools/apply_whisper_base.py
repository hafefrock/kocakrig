"""Patch sekali jalan: ganti model whisper tiny ke base. Menghapus dirinya sendiri."""
from pathlib import Path


def sub(path, old, new):
    p = Path(path)
    s = p.read_text()
    assert old in s, f"{path}: tidak ada: {old!r}"
    p.write_text(s.replace(old, new))


gradle = "app/build.gradle.kts"
sub(gradle, "bd577a113a864445d4c299885e0cb97d4ba92b5f", "465707469ff3a37a2b9b8d8f89f2f99de7299dac")
sub(gradle, "whisper tiny", "whisper base")
sub(gradle, "ggml-tiny.bin", "ggml-base.bin")

kt = "app/src/main/java/com/example/audio/Whisper.kt"
sub(kt, 'model whisper "tiny"', 'model whisper "base"')
sub(kt, "ggml-tiny.", "ggml-base.")
# Hapus salinan model lama di HP
sub(kt, "        if (!file.exists()) {\n",
    '        File(context.filesDir, "ggml-tiny.bin").delete()\n        if (!file.exists()) {\n')

sub(".gitignore", "ggml-tiny.bin", "ggml-base.bin")
sub("ROADMAP.md", "model tiny, bahasa Indonesia", "model base, bahasa Indonesia")

# Berkas model lama di folder build lokal
Path("app/src/main/assets/ggml-tiny.bin").unlink(missing_ok=True)
Path(__file__).unlink()
