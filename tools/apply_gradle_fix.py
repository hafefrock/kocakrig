"""Patch sekali jalan: perbaiki referensi MessageDigest di Gradle. Menghapus dirinya sendiri."""
from pathlib import Path

p = Path("app/build.gradle.kts")
s = p.read_text()
assert s.count("java.security.MessageDigest.getInstance") == 1
s = s.replace("java.security.MessageDigest.getInstance", "MessageDigest.getInstance")
p.write_text("import java.security.MessageDigest\n" + s)

Path(__file__).unlink()
