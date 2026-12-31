# Roadmap KocakRig

Tanda `[x]` berarti sudah masuk kode dan lolos build. **Belum semuanya diuji di HP**; daftar ujinya ada di `PENGUJIAN.md`.

## Animasi

- [ ] **Auto Lip-Sync Fonem Akurat (`Rhubarb` / `Wav2Vec2` C++ / ONNX):** Mulut tokoh otomatis membaca bunyi huruf (*A, I, U, E, O, M, B, P, F, V*) dari rekaman dubbing, bukan sekadar volume suara.
  - [x] Vokal A/I/U/E/O dari rekaman dan MP3 impor (analisis formant di Kotlin, bukan model AI)
  - [ ] F/V dan M/B/P dari bunyi dengan model fonem (saat ini dari teks dialog)

## Menggambar

- [ ] **Brush Engine Native (`libmypaint` / custom C++):** Kuas bertekstur realistis tanpa lag.
  - [x] Stabilizer garis (Bebas/Halus/Super)
  - [x] `libmypaint` + `json-c` lewat NDK
  - [x] Pensil arsir, spidol basah, cat air, smudge
  - [ ] Uji kelancaran di HP (coretan panjang dan banyak lapisan)
- [ ] **Low-Latency Front-Buffer Drawing (Vulkan / OpenGL ES Native):** Ujung garis mengikuti jari/stylus hampir tanpa jeda.
  - [x] Versi beta untuk kuas Garis: OpenGL ES lewat `GLFrontBufferedRenderer` (Android 10+, mati secara default)
  - [ ] Uji di HP, lalu dukung kuas libmypaint
- [ ] **Tile Engine Resolusi Tinggi:** Kanvas 2K/4K, puluhan layer, *clipping mask*, *alpha lock*, *blend mode* (*Multiply / Overlay / Screen*), dan alat *warp/liquify* real-time tanpa boros RAM.
  - [ ] Alat **Dorong** (warp garis dan isian, diterapkan saat jari diangkat; kode sudah masuk, menunggu build)
  - [ ] Lapisan gambar (maksimal 8), *clipping mask*, *alpha lock*, *blend mode* (kode sudah masuk, menunggu build)
  - [ ] Tile engine 2K/4K dan pratinjau dorong secara langsung
- [ ] **OpenCV (Pemrosesan Gambar Cepat):** *Magic wand / flood fill* tajam tanpa bocor, *auto-trace* sketsa tangan kasar jadi garis tinta bersih, dan merapikan tepi stiker/latar.
  - [ ] *Flood fill* (alat Isi, menutup celah kecil, ditulis di Kotlin; kode sudah masuk, menunggu build)
  - [ ] Tombol **Rapikan**: sketsa jadi garis tinta bersih (di Kotlin, dari coretan vektor; kode sudah masuk, menunggu build)
  - [ ] **Jiplak gambar** (*auto-trace* foto/sketsa) dan perapian tepi potong latar (di Kotlin; kode sudah masuk, menunggu build)
- [ ] **Auto-Color & Cel-Shading AI (`.onnx`):** Mewarnai dan menambahkan bayangan kartun otomatis pada gambar garis hitam-putih dari beberapa titik warna petunjuk.

## Catatan

- APK hanya untuk `arm64-v8a` dan `armeabi-v7a`. FFmpeg tidak tersedia untuk `armeabi-v7a` (perlu dibangun dari source), jadi fiturnya dilewati di HP 32-bit.

---

> **Catatan Arsitektur:** Inti **Canvas 2D + Hardware `MediaCodec`** tetap dipertahankan agar preview dan ekspor harian selalu ringan dan cepat. Proses berat (AI, OpenCV, FFmpeg filter) dijalankan saat diperlukan saja (*on-demand*), bukan di setiap frame.
>
> *(Gunakan **Android NDK + C++** — tidak perlu campur Rust agar lebih mudah terintegrasi dengan `libmypaint`, OpenCV, Box2D, `whisper.cpp`, dan Oboe.)*
