# Roadmap KocakRig (Belum Dikerjakan)

## Animasi

- [ ] **Auto Lip-Sync Fonem Akurat (`Rhubarb` / `Wav2Vec2` C++ / ONNX):** Mulut tokoh otomatis membaca bunyi huruf (*A, I, U, E, O, M, B, P, F, V*) dari rekaman dubbing, bukan sekadar volume suara.
  - Sisa: F/V dan M/B/P dari bunyi (perlu model fonem; saat ini dari teks dialog). Vokal A/I/U/E/O dari rekaman dan MP3 impor sudah ada.

## Menggambar

- [ ] **Brush Engine Native (`libmypaint` / custom C++):** Kuas bertekstur realistis (pensil arsir, spidol basah, cat air, *smudge/blend* warna halus, dan *stabilizer* garis super presisi) tanpa lag.
  - Sudah ada: stabilizer garis (Bebas/Halus/Super). Pensil dan spidol basah libmypaint sudah ada. Cat air dan smudge juga sudah ada. Sisa: cek kelancaran di HP.
- [ ] **Low-Latency Front-Buffer Drawing (Vulkan / OpenGL ES Native):** Menggambar langsung ke *front buffer* layar supaya ujung garis mengikuti jari/stylus hampir tanpa jeda (*delay*).
- [ ] **Tile Engine Resolusi Tinggi:** Kanvas 2K/4K, puluhan layer, *clipping mask*, *alpha lock*, *blend mode* (*Multiply / Overlay / Screen*), dan alat *warp/liquify* real-time tanpa boros RAM.
- [ ] **OpenCV (Pemrosesan Gambar Cepat):** *Magic wand / flood fill* tajam tanpa bocor, *auto-trace* sketsa tangan kasar jadi garis tinta bersih, dan merapikan tepi stiker/latar.
- [ ] **Auto-Color & Cel-Shading AI (`.onnx`):** Mewarnai dan menambahkan bayangan kartun otomatis pada gambar garis hitam-putih dari beberapa titik warna petunjuk.

---

> **Catatan Arsitektur:** Inti **Canvas 2D + Hardware `MediaCodec`** tetap dipertahankan agar preview dan ekspor harian selalu ringan dan cepat. Proses berat (AI, OpenCV, FFmpeg filter) dijalankan saat diperlukan saja (*on-demand*), bukan di setiap frame.
>
> *(Gunakan **Android NDK + C++** — tidak perlu campur Rust agar lebih mudah terintegrasi dengan `libmypaint`, OpenCV, Box2D, `whisper.cpp`, dan Oboe.)*
