# Roadmap KocakRig (Pemakaian Pribadi)

Dokumen arah pengembangan **KocakRig** — **fitur inti tetap studio animasi video kartun 2D**, sedangkan **fitur menggambar dipisahkan sebagai fitur pendukung** (tab/ikon sendiri).

---

## 1. Sudah Terpasang Saat Ini (Inti Animasi Video)

- **Canvas 2D Murni (Android Canvas / Skia) + Ekspor MP4 (`MediaCodec` & `MediaMuxer`)**
- **Panggung Bersih Otomatis:**
  - Titik sendi (IK), kotak stiker, dan label tokoh otomatis muncul saat objek disentuh/diedit.
  - Mengetuk area kosong otomatis menutup panel bawah, mode Edit tokoh, dan semua tanda bantu.
  - Menekan **Putar** otomatis menutup panel bawah & tanda bantu agar pratinjau lega.
- **Tab Tokoh Berbasis Mini-Preview:** Daftar tokoh di panggung dengan tombol **+** untuk memilih tokoh baru, tanpa batas 3 tokoh, nama default `Tokoh 1`, `Tokoh 2`, dst., dan mode Edit baru terbuka saat tokoh ditekan.
- **Tab Audio Lengkap:** 12 SFX komik bawaan, musik latar (BGM) looping, impor MP3/WAV/M4A, Mixer volume/mute, dan **Auto-Ducking** (musik otomatis mengecil saat dialog, ikut aktif saat ekspor MP4).
- **Undo / Redo & Urutan Layer:** Tombol Undo/Redo di bar atas Studio + **Layer Mundur / Maju** untuk tokoh dan stiker.
- **Timeline Visual:** Gelombang suara (*waveform*) untuk tiap shot + penanda titik kuning posisi SFX.
- **Graph Editor (Kurva Gerak):** Grafik kurva easing interaktif dengan 7 pilihan (*Halus, Cepat, Lambat, Pegas, Mantul, Lurus, Patah*).
- **Karakter Kustom di Dashboard:** Tab **Karakter** terpisah di Dashboard untuk merakit, mengedit, menduplikat, dan menyimpan tokoh buatan sendiri agar siap dipakai di semua proyek.
- **Backup Proyek (`.kocak`) & Stiker Foto:** Ekspor/impor ZIP proyek beserta seluruh media pendukung + impor **+ Foto** dari galeri sebagai stiker.
- **Library Pose & Ekspresi:** Tab Animasi → **Pose**, simpan pose favorit lalu pakai dengan 1 ketuk.
- **Tab Gambar Bebas:** Coret di panggung (ikut ekspor), penghapus per garis, dan simpan sebagai properti.
- **Ekspor GIF:** 360p · 10 FPS · tanpa suara, langsung dari dialog Ekspor.

---

## 2. Roadmap Fitur Inti — Studio Animasi Video

### A. Bisa Langsung Dikerjakan di Sini
- [x] **Transisi Antar Scene & Efek Sinematik:** *Fade*, *Flash Putih*, *Slide/Geser*, *Wipe*, *Iris* (khusus antar scene, durasi bisa diatur + tombol Lihat), *Vignette*, dan partikel ringan (hujan, salju, kilau, konfeti).
- [x] **Subtitle / Balon Kata Animasi:** Gaya *pop-in*, ketik otomatis, ganti font/warna, dan posisi bebas di layar.
- [x] **Library Pose & Ekspresi Kustom:** Simpan pose sendi (IK) favorit agar bisa dipakai dengan 1 ketuk.
- [x] **Opsi Ekspor Tambahan:** Pilihan resolusi (**720p / 1080p**) dan FPS (**24 / 30 / 60**).

### B. Upgrade Lanjutan / Maksimal (Native C++/NDK, GPU & AI Offline)
*(Tidak masalah soal ukuran APK karena untuk pemakaian pribadi.)*

#### Grafis, Animasi & Fisika
- [x] **Renderer GPU (Vulkan / OpenGL ES):** Pencahayaan 2D dramatis, *glow/bloom*, *motion blur* sungguhan, bayangan lembut, dan ribuan partikel (hujan, asap, api, debu) tetap mulus 60 FPS.
  - [x] Tahap 1: **Glow/bloom** (OpenGL ES 2.0, filter **Glow GPU** di tab FX, ikut pratinjau & ekspor).
  - [x] Tahap 2: **Bayangan lembut** di bawah tokoh (filter **Bayangan** di tab FX).
  - [x] Tahap 3: **Motion blur** temporal (filter **Blur Gerak**, khusus ekspor MP4).
  - [x] Tahap 4: **Pencahayaan 2D** (filter **Cahaya 2D** di tab FX, ikut pratinjau & ekspor).
  - [x] Tahap 5: **Partikel GPU** (OpenGL ES 2.0: **Hujan, Asap, Api, Debu GPU** di tab FX, ikut pratinjau & ekspor).
  - [x] Tahap 6: 16 efek bawaan tab FX digambar ulang dengan shader GPU.
- [x] **Mesh Warp Deformation (C++ / gaya Live2D):** Mengubah gambar karakter datar menjadi jaring elastis sehingga bisa menengok, melengkung, dan bernapas mulus tanpa harus digambar ulang tiap frame.
  - [x] Tahap 1: **Lentur Mesh** (jaring dihitung di C++/NDK; filter di tab FX: napas, goyang lentur, tengok kepala; ikut pratinjau & ekspor).
  - [x] Tahap 2: slider **Lentur** per tokoh (tab Tokoh, Lainnya) & tengok mengikuti arah pandang.
- [x] **Physics Engine (Box2D C++):** Rambut, topi, jubah, tali, atau benda jatuh ikut bergoyang dan memantul otomatis mengikuti gerak karakter.
  - [x] Tahap 1: **Jubah Fisika** (Box2D, filter di tab FX).
  - [x] Tahap 2: **Benda Jatuh** memantul (Box2D, tab FX).
  - [x] Tahap 3: **Topi Goyang** (topi & rambut) dan **Tali Fisika** (tab FX).

#### Video & Audio Pro
- [x] **Ekspor GIF (tanpa FFmpeg):** 360p · 10 FPS · tanpa suara.
- [x] **FFmpeg Penuh:** *Chroma key* (green screen), transisi video kompleks (*glitch, warp, wipe*), ekspor **GIF transparan (alpha)**, serta HEVC maksimal **1080p 60 FPS**.
  - [x] Tahap 1: FFmpeg terpasang; **green screen** otomatis pada **+ Foto** stiker.
  - [x] Tahap 2: **GIF transparan** (latar Green Scr) dan ekspor **1080p HEVC**. Glitch & Warp memakai renderer sendiri.
  - [x] Transisi **Glitch** dan **Warp** (tanpa FFmpeg).
- [x] **Audio DSP Native (C++ / Oboe):** Rekam dubbing dengan *latency* sangat rendah, hapus noise mikrofon real-time, EQ/kompresor studio, dan efek suara (*pitch/formant shift*) halus tanpa pecah.
  - [x] Tahap 1: rekaman dubbing otomatis dibersihkan (high-pass, noise gate, kompresor, normalisasi).
  - [x] Tahap 2: efek suara **Tupai, Raksasa, Radio** (tab Audio, Mixer) tanpa mengubah durasi.
  - [x] Tahap 3: rekaman latency rendah (**Oboe**) dan **EQ** preset *Jernih / Hangat*.

#### AI Offline Besar (`.onnx` / `.bin` — 100% Tanpa Internet)
- [ ] **Auto Lip-Sync Fonem Akurat (`Rhubarb` / `Wav2Vec2` C++ / ONNX):** Mulut tokoh otomatis membaca bunyi huruf (*A, I, U, E, O, M, B, P, F, V*) dari rekaman dubbing, bukan sekadar volume suara.
  - [x] Tahap 1: bentuk mulut mengikuti huruf **teks dialog** shot (A/E/O, bibir rapat M/B/P); tanpa teks tetap memakai volume. Pengenalan fonem dari suara belum ada.
- [x] **Auto-Cutout Background (RMBG / U2Net):** Foto galeri langsung terpotong rapi menjadi stiker/properti transparan.
- [x] **Auto-Subtitle Offline (`whisper.cpp`):** Suara dubbing otomatis diubah menjadi teks subtitle sesuai ketukan bicara.
  - [x] Tahap 1: tombol **Teks otomatis dari suara** (model base, bahasa Indonesia) mengisi teks dialog shot.
  - [x] Tahap 2: teks bergantian mengikuti waktu bicara.
- [x] **Voice Cleanup & Voice Changer AI (DeepFilterNet / RVC):** Membersihkan suara bising dan mengubah suara karakter langsung di HP.
  - [x] Tahap 1: tombol **Bersihkan bising (AI)** untuk rekaman dubbing (RNNoise, pengganti DeepFilterNet yang lebih ringan).
  - [x] Tahap 2: 20 efek suara tambahan (tanpa AI, pengganti RVC yang terlalu berat untuk HP).
- [x] **Gerak Halus (tanpa AI, pengganti Frame Interpolation):** perpindahan 0,2 detik saat tokoh berganti animasi; gerak antar keyframe memang sudah dihitung tiap frame.

---

## 3. Roadmap Fitur Pendukung — Menggambar (Ikon & Tab Tersendiri)

Dipisahkan agar tidak mengganggu alur utama animasi video, fokus untuk mendukung pembuatan coretan efek, stiker, dan properti kustom.

### A. Tahap Dasar (Bisa Langsung Dikerjakan di Sini)
- [x] **Tab / Ikon Gambar Bebas:** Coret langsung di panggung (kuas, warna, ukuran garis, penghapus, Undo coretan) dan ikut terekspor ke MP4, atau gambar stiker/properti sendiri dengan jari lalu dipakai ulang di berbagai proyek.

### B. Tahap Lanjutan / Maksimal (Native C++/NDK & AI Offline)
- [ ] **Brush Engine Native (`libmypaint` / custom C++):** Kuas bertekstur realistis (pensil arsir, spidol basah, cat air, *smudge/blend* warna halus, dan *stabilizer* garis super presisi) tanpa lag.
- [ ] **Low-Latency Front-Buffer Drawing (Vulkan / OpenGL ES Native):** Menggambar langsung ke *front buffer* layar supaya ujung garis mengikuti jari/stylus hampir tanpa jeda (*delay*).
- [ ] **Tile Engine Resolusi Tinggi:** Kanvas 2K/4K, puluhan layer, *clipping mask*, *alpha lock*, *blend mode* (*Multiply / Overlay / Screen*), dan alat *warp/liquify* real-time tanpa boros RAM.
- [ ] **OpenCV (Pemrosesan Gambar Cepat):** *Magic wand / flood fill* tajam tanpa bocor, *auto-trace* sketsa tangan kasar jadi garis tinta bersih, dan merapikan tepi stiker/latar.
- [ ] **Auto-Color & Cel-Shading AI (`.onnx`):** Mewarnai dan menambahkan bayangan kartun otomatis pada gambar garis hitam-putih dari beberapa titik warna petunjuk.

---

> **Catatan Arsitektur:** Inti **Canvas 2D + Hardware `MediaCodec`** tetap dipertahankan agar preview dan ekspor harian selalu ringan dan cepat. Proses berat (AI, OpenCV, FFmpeg filter) dijalankan saat diperlukan saja (*on-demand*), bukan di setiap frame.
>
> *(Gunakan **Android NDK + C++** — tidak perlu campur Rust agar lebih mudah terintegrasi dengan `libmypaint`, OpenCV, Box2D, `whisper.cpp`, dan Oboe.)*
