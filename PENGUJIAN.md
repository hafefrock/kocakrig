# Daftar Pengujian per Tahap

Dijalankan setelah seluruh roadmap selesai. Ekspor diuji sampai maksimal 1080p 60 FPS.

Pasang APK dari GitHub Actions (Build APK, artefak KocakRig-debug-apk).
Centang jika lolos; jika gagal, catat tipe HP, versi Android, dan langkahnya.

## Renderer GPU
- [ ] Tahap 1 Glow: nyalakan **Glow GPU**, pendar terlihat di pratinjau dan MP4.
- [ ] Tahap 2 Bayangan: nyalakan **Bayangan**, bayangan lembut ada di bawah kaki dan ikut tokoh.
- [ ] Tahap 3 Motion blur: nyalakan **Blur Gerak**, ekspor MP4, gerak cepat tampak kabur (pratinjau tidak).
- [ ] Tahap 4 Cahaya 2D: nyalakan **Cahaya 2D**, kiri atas hangat, sisi jauh gelap, sama di MP4.
- [ ] Tahap 5 Partikel: nyalakan **Hujan, Asap, Api, Debu GPU** satu per satu lalu bersamaan; lancar dan ikut MP4.

## Mesh Warp
- [ ] Tahap 1: nyalakan **Lentur Mesh**; tokoh bernapas dan bergoyang, kaki diam, tidak terpotong (coba Klasik dan badan diubah).
- [ ] Tahap 1: saat tokoh diedit, titik sendi tetap pas.
- [ ] Tahap 2: tab Tokoh > Lainnya, geser **Lentur** 0% (diam) sampai 200% (kuat); hanya tokoh terpilih yang berubah.
- [ ] Tahap 2: ubah arah pandang mata; kepala ikut menengok ke arah yang sama.
- [ ] Tahap 2: tutup lalu buka proyek; nilai Lentur tersimpan. Proyek lama tetap terbuka.

## Fisika
- [ ] Tahap 1: nyalakan **Jubah Fisika** (tab FX); jubah merah ada di belakang tokoh dan berkibar saat diputar.
- [ ] Tahap 1: pilih animasi yang banyak bergerak; jubah mengikuti dengan jeda, tidak lepas dari bahu.
- [ ] Tahap 1: coba semua arah hadap, 3 tokoh sekaligus, dan ukuran besar/kecil; tetap lancar.
- [ ] Tahap 1: ekspor MP4; gerak jubah sama dengan pratinjau.

## Audio DSP
- [ ] Tahap 1: rekam dubbing di ruangan berkipas; desis saat jeda jauh berkurang, suara tidak pecah.
- [ ] Tahap 1: rekam dengan suara pelan; hasilnya lebih keras. Lip-sync tetap bergerak.
- [ ] Tahap 1: rekam tanpa jeda bicara; awal dan akhir kata tidak terpotong.

## Umum
- [ ] Buka, simpan, backup (.kocak), dan ekspor MP4/GIF tetap normal.
- [ ] Tidak ada force close saat menyalakan semua efek sekaligus.

## Tambahan
- [ ] Fisika tahap 2: **Benda Jatuh** memantul di lantai, berulang tiap 6 detik, sama di MP4.
- [ ] Transisi: **Glitch** dan **Warp** antar adegan, di pratinjau, MP4, dan GIF.
- [ ] Audio tahap 2: Tupai, Raksasa, Radio, lalu Normal; durasi tetap dan lip-sync pas.
- [ ] FFmpeg tahap 1: impor foto berlatar hijau sebagai stiker, latar hilang; foto biasa tidak berubah.
- [ ] Efek bawaan GPU: nyalakan 16 efek satu per satu dan beberapa sekaligus; cek pratinjau, kartu FX, dan MP4.
- [ ] Kamera: **Goyang, Hentak, Ikuti, Blur** satu per satu dan bersamaan; hasil MP4 sama dengan pratinjau.
- [ ] Fisika tahap 3: **Topi Goyang** dan **Tali Fisika** di semua arah hadap; sama di MP4.
- [ ] FFmpeg tahap 2: latar Green Scr, ekspor GIF transparan; ekspor **1080p HEVC** bisa diputar.
- [ ] Audio tahap 3: rekam dubbing (Oboe) dengan mikrofon HP dan headset; coba EQ Jernih & Hangat.
- [ ] Auto-Cutout: **+ Foto**, pilih stikernya, tekan **Potong Latar** dalam mode pesawat; latar hilang, Undo mengembalikan, hasil ikut MP4.
- [ ] Lip-Sync teks: isi teks dialog 'mama papa ibu', rekam kalimat yang sama; mulut rapat di M/P/B dan membulat di U. Kosongkan teks: mulut tetap bergerak mengikuti volume. Cek MP4 dan GIF.
- [ ] Auto-Subtitle: rekam kalimat pendek, tekan **Teks otomatis dari suara** dalam mode pesawat; teks terisi, catat lama proses dan kata yang salah. Coba juga impor MP3.
- [ ] Peredam bising AI: rekam di dekat kipas, tekan **Bersihkan bising (AI)**; desis hilang, suara tidak terputus, Undo mengembalikan rekaman, efek Tupai masih bisa dipakai setelahnya.
- [ ] Transisi animasi: beri tokoh cue Diam lalu Lari di detik ke-2; badan berpindah halus, sama di MP4 dan GIF.
- [ ] Subtitle berwaktu: rekam 'halo semua', diam 1 detik, 'apa kabar'; tekan **Teks otomatis dari suara**; dua potongan muncul bergantian, jeda kosong, sama di MP4.
- [ ] Efek suara tambahan: tab Audio, Mixer; coba 20 efek satu per satu pada satu rekaman, lalu Normal; durasi tetap, MP4 sama.
- [ ] Lip-Sync suara: kosongkan teks dialog, rekam 'a i u e o' pelan-pelan; mulut A, I, U, E, O berurutan. Cek MP4.
- [ ] Lip-Sync MP3: kosongkan teks dialog, impor MP3 suara 'a i u e o'; bentuk mulut mengikuti vokal. Cek MP4 dan GIF.
- [ ] Mulut F/V: isi teks dialog 'vivo fafa'; gigi atas menyentuh bibir bawah.
- [ ] Stabilizer: di tab gambar pilih 'Super', buat garis bergelombang kecil; garis jadi lebih halus dan ujungnya tetap sampai ke jari.
- [ ] Pensil: pilih 'Pensil', gambar beberapa garis; tekstur berbutir, warna dan ukuran sesuai pilihan. Cek undo, simpan proyek, dan MP4.
- [ ] Spidol: pilih 'Spidol', tumpuk dua garis; bagian bertumpuk lebih pekat. Cek juga APK di HP 32-bit.
- [ ] Cat air dan smudge: gores merah, lalu cat air biru di atasnya (warna bercampur), lalu smudge melewati keduanya (warna terseret). Cek undo, simpan properti, MP4.
- [ ] Tinta cepat (Android 10+, kuas Garis): aktifkan, gambar cepat; ujung garis menempel di jari, posisi tidak bergeser atau terbalik, dan layar panggung tidak hitam. Coba juga saat kamera di-zoom.

## Tokoh bawaan baru
- [ ] Tab Tokoh, ketuk **+**: daftar bisa digeser, berisi Klasik dan karakter kustom (termasuk 28 bawaan).
- [ ] Dashboard > Karakter: 28 tokoh bawaan tidak punya tombol hapus; salinannya bisa dihapus; edit tokoh bawaan, tutup aplikasi, buka lagi, perubahan tetap.
- [ ] Tambah Kucing, Jamur, Hantu, Pocong, Robot, TV: bentuk dan wajahnya pas; Hantu tanpa kaki, Pocong tanpa tangan dan kaki.
- [ ] Pasang Topi dan Kacamata pada Cebol dan Awan: posisinya mengikuti kepala.
- [ ] Coba arah 3/4, animasi Jalan, lalu ekspor video.

## Lapisan gambar
- [ ] Tab Gambar: tambah lapisan dengan **+**, gambar di Lapis 1 dan Lapis 2; urutan tumpukannya benar.
- [ ] Blend Multiply, Overlay, Screen di Lapis 2: warna bercampur, area kosong tidak menghapus yang di bawah.
- [ ] Klip: Lapis 2 hanya terlihat di atas garis Lapis 1.
- [ ] Kunci alfa: kuas hanya mewarnai bagian yang sudah ada coretannya di lapisan itu.
- [ ] Sembunyi, Hapus lapis, Undo, lalu tutup-buka aplikasi; ekspor video sama dengan pratinjau.


## Alat Isi (ember)
- [ ] Gambar lingkaran, pilih **Isi**, ketuk di dalam: terisi rapi sampai bawah garis; garis tetap di atas warna.
- [ ] Lingkaran dengan celah kecil tidak bocor; ketuk di atas garis memunculkan pesan.
- [ ] Isi di Lapis 1 dengan garis di Lapis 2; ganti warna; Undo.
- [ ] Penghapus: di garis hanya menghapus garis; di tengah area kosong menghapus isiannya.
- [ ] Rasio 9:16 dan 16:9, pensil/spidol sebagai batas, lalu ekspor video.

## Rapikan garis
- [ ] Gambar garis bergetar, lingkaran hampir tertutup, dan kotak, lalu **Rapikan**: garis halus, ujung tersambung, sudut kotak tetap tajam.
- [ ] **Undo** mengembalikan sketsa asli. Rapikan dulu, baru pakai **Isi**.

## Dorong, Jiplak gambar, tepi stiker
- [ ] **Dorong**: seret garis lurus dan area berwarna; bentuknya ikut terdorong halus, Undo mengembalikan.
- [ ] **Jiplak gambar**: foto sketsa di kertas (potret dan lanskap) menjadi garis dengan arah yang benar; aplikasi tetap lancar.
- [ ] Potong latar stiker foto: tepinya bersih, rambut atau detail tipis tidak hilang berlebihan.

## OpenCV, lapisan banyak, dorong langsung
- [ ] APK terpasang dan **Isi**, **Rapikan**, **Jiplak gambar** bekerja (tidak ada pesan gagal).
- [ ] **Rapikan**: coret satu garis berulang-ulang, hasilnya menjadi satu garis.
- [ ] Buat 30 lapisan berisi coretan: menggambar tetap lancar.
- [ ] **Dorong**: bentuk berubah mengikuti jari selagi diseret.

## Kuas dan tinta cepat
- [ ] Kuas libmypaint tetap lancar dengan coretan panjang dan banyak lapisan.
- [ ] Tinta cepat pensil/spidol: aktifkan, gambar cepat; pratinjau menempel di jari dan tidak berubah mencolok saat jari diangkat.
- [ ] Petak: gambar garis pensil diagonal panjang dan besar; tidak ada garis sambungan antar petak, juga saat kamera di-zoom.
- [ ] Layar Gambar: buka dari halaman depan, gambar, keluar, buka lagi (gambar masih ada). Simpan PNG muncul di Galeri. Kirim ke Studio muncul di tab Properti.
- [ ] Studio tidak lagi punya tab Gambar; butir uji gambar di atas dijalankan di layar Gambar (halaman depan).
- [ ] Layar Gambar: tambah lapisan, blend, klip, kunci alfa, Dorong, Rapikan, Jiplak; semuanya bisa di-Undo dan tetap ada setelah dibuka ulang.
- [ ] Layar Gambar: cubit untuk zoom, geser dua jari, gambar saat di-zoom (garis tepat di bawah jari), tombol Pas layar. Zoom tidak meninggalkan coretan.
- [ ] Galeri gambar: gambar lama muncul sebagai Gambar 1; buat baru, pindah-pindah, hapus; isi tiap gambar tidak tercampur.
- [ ] Layar Gambar, Tinta cepat: aktifkan, gambar pada zoom 1x dan diperbesar; pratinjau pas di jari, tidak tertinggal setelah jari diangkat atau saat mencubit.
- [ ] Layar Gambar, PNG 4K: pilih 4K lalu Simpan PNG dengan beberapa lapisan dan cat air; ukuran 3072x4096 dan aplikasi tidak macet.
- [ ] Lip-sync F/V dan M: kosongkan teks dialog, rekam 'Vivi foto mobil baru'; gigi menyentuh bibir pada f/v, mulut menutup pada m. Catat waktu tunggunya untuk audio 1 menit.
- [ ] Warnai otomatis: gambar dua bentuk tertutup (satu bercelah kecil), beri titik warna, tekan Warnai; warna tidak bocor, bayangan di sisi berlawanan cahaya, Undo mengembalikan.
- [ ] Unduh model: pertama kali pakai Warnai AI, Auto-Subtitle, Auto-Cutout, dan lip-sync muncul permintaan unduh; progres jalan; setelah selesai jalan tanpa internet.
- [ ] Warnai AI: garis + titik warna, hasil muncul di bawah garis, bisa Undo, tetap ada setelah dibuka ulang, aplikasi tidak keluar karena memori.
