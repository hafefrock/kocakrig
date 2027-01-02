# Roadmap KocakRig

Tanda `[x]` berarti sudah masuk kode dan lolos build. **Belum semuanya diuji di HP**; daftar ujinya ada di `PENGUJIAN.md`.

## Animasi

- [ ] **Auto Lip-Sync Fonem Akurat (`Rhubarb` / `Wav2Vec2` C++ / ONNX):** Mulut tokoh otomatis membaca bunyi huruf (*A, I, U, E, O, M, B, P, F, V*) dari rekaman dubbing, bukan sekadar volume suara.
  - [x] Vokal A/I/U/E/O dari rekaman dan MP3 impor (analisis formant di Kotlin, bukan model AI)
  - [x] F/V dan M dari bunyi dengan PocketSphinx (beta, model bahasa Inggris)
  - [ ] P/B dari bunyi (sering keliru, masih dari teks dialog)

## Gambar sebagai fitur sendiri (prioritas)

- [ ] **Pisahkan Gambar dari Studio:** punya layar sendiri, bukan tab di dalam Studio animasi.
  - [x] Pintu masuk sendiri (tombol Gambar di halaman depan)
  - [x] Layar kanvas dengan 5 kuas, penghapus, isi, undo/redo, simpan PNG, dan Kirim ke Studio
  - [x] Lapisan (blend, clipping mask, alpha lock), dorong, rapikan, dan jiplak gambar
  - [x] Zoom dan geser kanvas dengan dua jari
  - [x] Tinta cepat (beta) untuk garis, pensil, dan spidol
  - [x] Banyak proyek gambar dengan galeri (baru, buka, hapus)
  - [x] Tab Gambar di Studio dilepas

## Menggambar

- [x] **Brush Engine Native (`libmypaint` / custom C++):** Kuas bertekstur realistis tanpa lag.
  - [x] Stabilizer garis (Bebas/Halus/Super)
  - [x] `libmypaint` + `json-c` lewat NDK
  - [x] Pensil arsir, spidol basah, cat air, smudge
- [ ] **Low-Latency Front-Buffer Drawing (Vulkan / OpenGL ES Native):** Ujung garis mengikuti jari/stylus hampir tanpa jeda.
  - [x] Versi beta untuk kuas Garis: OpenGL ES lewat `GLFrontBufferedRenderer` (Android 10+, mati secara default)
  - [x] Pratinjau tinta cepat untuk pensil dan spidol
  - [ ] Cat air dan smudge (perlu membaca kanvas)
- [ ] **Tile Engine Resolusi Tinggi:** Kanvas 2K/4K, puluhan layer, *clipping mask*, *alpha lock*, *blend mode* (*Multiply / Overlay / Screen*), dan alat *warp/liquify* real-time tanpa boros RAM.
  - [x] Alat **Dorong** (warp garis dan isian, pratinjau langsung)
  - [x] Lapisan gambar (sampai 40), *clipping mask*, *alpha lock*, *blend mode*
  - [x] Cache petak 256 px untuk pensil dan spidol (petak kosong dibuang)
  - [x] Simpan PNG 2K/4K di layar Gambar (video Studio tetap maksimal 1080p)
  - [ ] Petak untuk lapisan cat air/smudge
- [x] **OpenCV (Pemrosesan Gambar Cepat):** *Magic wand / flood fill* tajam tanpa bocor, *auto-trace* sketsa tangan kasar jadi garis tinta bersih, dan merapikan tepi stiker/latar.
  - [x] *Flood fill* (alat Isi dengan OpenCV, menutup celah kecil)
  - [x] Tombol **Rapikan**: sketsa jadi garis tinta bersih (OpenCV, garis dobel disatukan)
  - [x] **Jiplak gambar** (*auto-trace* foto/sketsa) dan perapian tepi potong latar (OpenCV)
- [ ] **Auto-Color & Cel-Shading AI (`.onnx`):** Mewarnai dan menambahkan bayangan kartun otomatis pada gambar garis hitam-putih dari beberapa titik warna petunjuk.
  - [x] Versi tanpa AI di layar Gambar: titik warna, isi otomatis, dan bayangan kartun
  - [x] Model `.onnx` (SketchColorization): tombol Warnai AI di layar Gambar
- [x] Semua model AI diunduh dari dalam aplikasi, tidak ikut di APK

## Catatan

- APK dipisah per ABI: `arm64-v8a` dan `armeabi-v7a`. FFmpeg tidak tersedia untuk `armeabi-v7a` (perlu dibangun dari source), jadi fiturnya dilewati di HP 32-bit.

---

> **Catatan Arsitektur:** Inti **Canvas 2D + Hardware `MediaCodec`** tetap dipertahankan agar preview dan ekspor harian selalu ringan dan cepat. Proses berat (AI, OpenCV, FFmpeg filter) dijalankan saat diperlukan saja (*on-demand*), bukan di setiap frame.
>
> *(Gunakan **Android NDK + C++** — tidak perlu campur Rust agar lebih mudah terintegrasi dengan `libmypaint`, OpenCV, Box2D, `whisper.cpp`, dan Oboe.)*
