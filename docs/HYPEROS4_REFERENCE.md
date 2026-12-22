# Referensi tampilan HyperOS 4

Dokumen ini adalah acuan desain untuk mengadaptasi gaya launcher HyperOS 4 ke VenOS. Isinya berasal dari analisis frame rekaman layar launcher HyperOS 4 (Android 17) di Xiaomi 15T Pro pada 21 Desember 2026, berdurasi 172 detik.

Ketentuan penggunaan:

- Yang ditiru adalah gaya dan perilakunya. Aset, ikon, dan nama milik Xiaomi tidak disalin.
- Layar kunci tidak termasuk.
- Waktu animasi dihitung dari frame dengan frame rate variabel sekitar 60–90 fps, jadi selisih ±20 ms wajar.
- Isi notifikasi pribadi di rekaman tidak dibaca. Yang dicatat hanya gaya visualnya.

## Pil Search dan titik halaman

- Saat Home diam, di atas Dock ada pil kaca kecil berisi ikon kaca pembesar dan teks "Search". Ini gaya "Compact search".
- Begitu halaman mulai bergeser, teks memudar dan pil menyusut menjadi titik halaman dalam sekitar 80–100 ms. Titik aktif berwarna putih terang, titik lain redup.
- Setelah halaman berhenti, titik bertahan sekitar 0,8 detik, lalu kembali menjadi pil "Search" dalam sekitar 130 ms.
- Mengetuk pil membuka pencarian global, bukan pencarian laci. Lihat bagian berikut. VenOS mengikuti perilaku ini sejak 22 Desember 2026.
- Di pengaturan Home, "Home screen search" punya sakelar dan dua gaya: "Compact search" (pil) dan "Google search" (bilah). Mengganti gaya memunculkan dialog konfirmasi karena tata letak Home ikut berubah.

## Pencarian global dari pil Search

Rekaman kedua berdurasi 35 detik (21 Desember 2026, 22.07). Rekaman ini memuat data pribadi, yaitu kontak, nama file, catatan, dan notifikasi. Isinya tidak dibaca; yang dicatat hanya struktur, perilaku, dan animasi.

**Membuka:**

- Mengetuk pil membuat Home buram dan gelap dalam sekitar 130 ms.
- Kolom "Search for apps and content" muncul di atas.
- Keyboard naik sekitar 400 ms kemudian.

**Kolom pencarian berisi:**

- Ikon kaca pembesar.
- Tombol kamera untuk pencarian visual.
- Menu tiga titik.
- Tombol "AI".
- Tombol hapus teks "×", yang muncul saat ada teks.

**Saat kolom masih kosong:**

- Riwayat pencarian tampil sebagai deretan chip.
- Tombol tempat sampah di sebelah chip menghapus riwayat.

**Saat mengetik:**

- Kolom menampilkan petunjuk "— Open" di sebelah teks. Menekan Enter membuka hasil teratas.
- Hasil diperbarui setiap kali huruf diketik dan dibagi per bagian. Setiap bagian berupa kartu kaca dengan judul dan panah untuk membuka atau melipat bagian itu.

| Bagian | Isi |
|---|---|
| Top results | Baris ikon aplikasi yang paling cocok |
| Installed apps | Daftar aplikasi dengan nama dan tombol aksi |
| Contacts | Nama dan nomor, dengan tombol telepon dan pesan |
| Local files | File dan tangkapan layar, dengan ukuran dan lokasi |
| Settings | Entri pengaturan yang cocok |
| Notes | Catatan dari aplikasi Notes |
| YouTube | Hasil video dengan thumbnail, dari pencarian di dalam aplikasi |
| Suggested | Saran pencarian web, dengan panah ↖ untuk menyalin saran ke kolom |
| Search for "…" in apps | Baris ikon aplikasi (Play Store, YouTube, Spotify, Netflix) untuk mencari kata itu di dalam aplikasi tersebut |
| Grant permissions for more results | Kartu ajakan memberi izin, dengan tombol Settings |

**Perilaku lain:**

- Menggulir hasil menyembunyikan keyboard.
- Menghapus teks mengembalikan tampilan riwayat.
- Back menutup pencarian dan kembali ke Home.

**Yang dapat dibuat di VenOS tanpa akses tambahan:**

- Aplikasi dan hasil teratas, termasuk petunjuk "Open".
- Pintasan pengaturan dari daftar `Settings.ACTION_*` yang dipilih. Indeks pencarian Pengaturan Android tidak terbuka untuk aplikasi biasa.
- Pencarian di dalam aplikasi lewat intent atau tautan pencarian. Contohnya Play Store, YouTube, Spotify, dan web.
- Riwayat pencarian lokal beserta tombol hapus.

**Yang memerlukan izin pengguna:**

- Kontak memerlukan `READ_CONTACTS`.
- File media memerlukan `READ_MEDIA_IMAGES` dan izin media lainnya.

**Yang tidak dapat dibuat:**

- Catatan Xiaomi Notes, karena tidak ada akses publik.
- Hasil video YouTube di dalam halaman pencarian, karena memerlukan API dan jaringan. Sebagai gantinya, dapat dibuka sebagai pencarian di aplikasi YouTube.
- Saran web secara langsung, karena memerlukan pengiriman ketikan ke layanan luar.

**Di VenOS (22 Desember 2026):** sudah dibuat untuk aplikasi, hasil teratas dengan "— Buka", pintasan pengaturan, file media dengan izin, cari di aplikasi dan web, serta riwayat. Kontak, kamera, AI, dan saran web sengaja tidak dibuat. [Detail](CHANGELOG.md#pencarian-global-dari-pil-search)

## Ubah ukuran folder

**Tekan lama pada folder:**

- Seluruh Home menjadi buram dalam sekitar 300 ms.
- Menu kaca gelap "Open" dan "Edit" muncul tepat di atas folder.
- Pegangan berbentuk busur putih muncul di sudut kanan bawah folder.

**Saat pegangan diseret:**

- Menu dan blur hilang.
- Latar folder melebar atau menyempit mulus mengikuti jari.
- Setiap kali batas sel terlewati, ikon di dalam folder bergerak ke posisi barunya dalam sekitar 200–300 ms.
- Saat dilepas, ukuran folder menempel ke ukuran kisi terdekat.

**Ukuran yang terlihat:** 1×1, 2×1, 1×2, 2×2, 3×3, 4×1, dan 4×2.

**Isi folder per ukuran:**

- Folder 1×1 seukuran satu ikon dan berisi kisi mini 3×3.
- Jika jumlah aplikasi melebihi slot, slot terakhir berisi kisi mini 2×2.
- Folder besar menampilkan semua ikon penuh dengan kisi yang lebih rapat daripada kisi Home. Contohnya, folder 4×2 sel memuat 6×2 ikon.

**Di mode Edit**, ikon di sekitar folder bergeser untuk memberi ruang saat folder diperbesar, lalu kembali ke tempatnya saat folder dikecilkan.

**Di VenOS (22 Desember 2026):** sudah dibuat lewat tekan lama, dengan ukuran lebar × tinggi berapa pun, ikon lain yang bergeser, serta pil Search dan Dock yang ikut buram. [Detail](CHANGELOG.md#ubah-ukuran-folder)

## Menyeret item

- Setelah tekan lama lalu seret, blur hilang dan Home mengecil sekitar 5%.
- Pil target "⊖" untuk menghapus muncul di atas layar.
- Item yang diseret melayang di atas Home. Menyeret ke tepi layar membalik ke halaman sebelah.
- Setelah dilepas, Home kembali ke ukuran penuh dalam sekitar 400 ms.

## Mode Edit Home

**Masuk mode Edit (sekitar 350 ms):**

- Dock turun dan memudar.
- Isi Home mengecil sekitar 8% dan bergeser sedikit ke bawah.
- Tombol pil biru "Done" memudar masuk di kanan atas.

**Keluar mode Edit:** sekitar 150 ms.

**Tampilan selama mode Edit:**

- Sel kosong ditandai kotak membulat yang samar.
- Widget dan folder mendapat tombol hapus "⊖" merah dan busur ubah ukuran di sudut kanan bawah.
- Ikon aplikasi mendapat lingkaran abu di kanan atas. Kemungkinan ini untuk memilih banyak ikon, tetapi tidak terlihat dipakai di rekaman.
- Di bawah ada bilah berisi empat tombol bulat kaca berlabel: Wallpaper, Effects, Widgets, dan Settings. Titik halaman ada di atas bilah itu.

**Lembar Settings ("Home screen settings")** berupa bottom sheet kaca berisi:

- Transition effects: pemilih horizontal Slide, Crossfade, Tumble, Page, dan Cascade.
- Set default screen: kartu pratinjau tiap halaman dengan ikon rumah.
- Home screen search: lihat bagian pil Search.
- Don't show text (pilihan "Anywhere").
- Fill cells of uninstalled apps.
- Lock Home screen layout.
- Tautan "More".

**Lembar Effects** berisi sakelar "Blur wallpaper".

**Di VenOS (22 Desember 2026):** sudah dibuat dengan bilah Wallpaper, Efek, Widget, Halaman, dan Studio, pil Done, ⊖ pada widget dan folder, busur ubah ukuran, dan penanda sel kosong. Dock diurutkan dengan tekan lama lalu seret karena tersembunyi di mode Edit. Lembar Efek berisi pilihan gaya kaca, bukan Blur wallpaper. [Detail](CHANGELOG.md#mode-edit-dan-gaya-kaca-hyperos)

**Tombol Wallpaper** membuka aplikasi Themes, di luar launcher.

## Tambah widget

**Lembar utama:**

- Lembar gelap setinggi layar naik dari bawah, dengan pegangan di atasnya.
- Teks "Just a sec…" tampil sebentar selama konten dimuat.
- Isinya kartu-kartu Xiaomi, masing-masing dengan tombol "Add".

**Daftar "Android widgets":**

- Widget dikelompokkan per aplikasi. Setiap kelompok punya header berisi ikon dan nama aplikasi, lalu baris horizontal kartu pratinjau.
- Setiap kartu berlabel nama widget dan ukurannya, misalnya "2x2 >".
- Latarnya hijau keabuan redup, kemungkinan diambil dari warna wallpaper.

## Laci aplikasi

**Animasi membuka (sekitar 200 ms):** Home menjadi buram hampir seketika, lalu isi laci naik dari bawah di atas wallpaper yang buram dan agak terang.

**Tata letak:**

- Judul "All apps" di tengah dan tombol gir di kanan atas.
- Kisi 5 kolom.
- Indeks A–Z tipis di tepi kanan.
- Pil kaca "Search for apps" di bagian bawah.

**Pencarian:**

- Mengetuk pil menyembunyikan kisi dan menaikkan keyboard. Kolom pencarian menempel tepat di atas keyboard, dan tombol "✕" muncul di kanan atas.
- Hasil tampil di bawah judul "Local apps" dan diperbarui di setiap ketikan.
- Jika hasilnya sedikit, hasil diletakkan di bawah dekat kolom pencarian, sehingga mudah dijangkau jempol.

## Soft glass dan Frosted glass

| | Soft glass | Frosted glass |
|---|---|---|
| Latar | Wallpaper buram dan terang seperti susu; warnanya tetap terlihat | Hampir hitam; warna wallpaper tersisa sebagai pendaran di tepi |
| Tile dan kartu | Kaca abu tembus pandang dengan tepi lembut | Abu gelap dengan tepi atas berkilau; kartu notifikasi berpendar biru |
| Tile aktif | Putih pekat | Abu kebiruan yang menyala |

**Animasi membuka Pusat Kontrol (sekitar 250 ms):** Home menjadi buram, lalu panel memudar masuk sambil mengecil dari sekitar 105% ke 100%.

**Di VenOS (22 Desember 2026):** Bawaan, Soft glass, dan Frosted glass bisa dipilih di Efek atau Studio. Efeknya dibuat dengan warna tembus pandang dan tepi, tanpa blur per kartu. [Detail](CHANGELOG.md#mode-edit-dan-gaya-kaca-hyperos)

## Belum terlihat di rekaman

- Cara menambah halaman Home.
- Isi pengaturan laci aplikasi (tombol gir).
- Recents.

## Pemetaan ke VenOS

| Fitur HyperOS 4 | Sudah ada di VenOS | Perlu ditambah |
|---|---|---|
| Pil Search dan titik halaman | Titik halaman | Pil, perubahan bentuk pil ↔ titik, jeda 0,8 detik |
| Ubah ukuran folder | Ukuran 2×2, Besar, XXL lewat Edit Folder | Pegangan busur yang mengikuti jari, ukuran 1×1–4×2, ikon yang bergerak, item tetangga yang bergeser |
| Mode Edit | Sudah dibuat 22 Desember 2026 | — |
| Laci dan pencarian | Laci dengan pencarian | Indeks A–Z, hasil pencarian di dekat kolom pencarian |
| Soft glass dan Frosted glass | Sudah dibuat 22 Desember 2026 tanpa blur per kartu, termasuk ubin aktif. Sejak 0.5.1 juga di Smart Space, Laci, widget VenOS, dan Studio, dengan wallpaper buram di belakang Studio | Blur di belakang Pusat Kontrol |

## Widget dan ikon di kisi Home

Perilaku widget dan ikon di kisi Home HyperOS 4 (rekaman 22 Desember 2026, 16.13) dicatat bersama keluhan dan rencana VenOS di [catatan widget Home](HOME_WIDGETS.md#perilaku-hyperos-4-yang-menjadi-acuan).
