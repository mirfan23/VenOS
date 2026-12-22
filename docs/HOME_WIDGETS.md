# Widget Home: keluhan, penyebab, dan rencana

Dokumen ini mencatat keluhan pengguna tentang widget di Home VenOS pada 22 Desember 2026, penyebabnya di kode, perilaku HyperOS 4 yang menjadi acuan, dan rencana perbaikan. Belum ada perbaikan yang dikerjakan. Rencananya dibahas dulu dengan pengguna.

Sumber:

- Rekaman VenOS, 22 Desember 2026, 15.49 (168 detik): alur Studio → Widgets, pemilih widget Android, dan halaman "Tambahkan widget".
- Rekaman HyperOS 4, 22 Desember 2026, 16.13 (44 detik): memindah widget dan ikon, halaman kosong, dan lembar "Add widgets" di Xiaomi 15T Pro (Android 17).
- Isi pribadi di rekaman, seperti notifikasi, isi widget, dan nama aplikasi, tidak dibaca. Yang dicatat hanya struktur dan perilakunya.

## Keluhan dan penyebab

| No. | Keluhan | Penyebab di VenOS |
|---|---|---|
| 1 | Widget tidak bisa ditaruh di mana saja. Hanya ada 3: dua dari VenOS dan satu dari Android. | Home adalah tumpukan blok tetap: `HomeBlock.Summary`, `Controls`, `Android`, lalu `Apps` (kisi ikon). Widget bukan isi kisi, jadi tidak bisa ditaruh di sel mana pun atau di halaman lain. |
| 2 | Kisi ikon tetap n×4 (di sini 5×4). Menambah widget mengecilkan sel ikon. | Kisi ikon memakai sisa tinggi layar setelah blok widget (`HomeScreen.kt`, `cellHeight = maxHeight / rows`). Makin banyak blok, makin pendek sel ikon. Di HyperOS, kisi lebih rapat dan widget memakai sel kisi yang sama. |
| 3 | Pemilih widget sulit dipakai karena berupa daftar dengan pratinjau kecil. | `AndroidWidgetPicker` (`widgets/HomeWidgetHosting.kt`) adalah daftar dengan pratinjau setinggi 72–92 dp, tanpa pengelompokan per aplikasi, tanpa pencarian, dan tanpa ukuran widget. |
| 4 | Widget Android maksimal satu. Memilih widget hanya mengganti yang ada. | `HomeWidgetHosting` hanya menyimpan satu ID widget. `choose` mengganti widget lama. |
| 5 | Widget Android selalu memenuhi satu baris, tidak mengikuti ukurannya sendiri. | `HomeWidgetHosting.Content` memakai `fillMaxWidth()` dan tinggi `minHeight` yang dibatasi 56–148 dp. Lebar dan tinggi yang dinyatakan widget, serta batas ubah ukurannya, tidak dipakai. |
| 6 | Widget Cuaca, Media, dan Perangkat tidak bisa ditambahkan lagi ke Home VenOS. "Tambahkan widget" malah memasangnya ke Home HyperOS. Halaman itu juga tidak bisa ditutup dengan Back atau tombol. | Di Studio → Widgets, "Tambahkan widget" membuka `WidgetSettingsActivity`, yang memanggil `requestPinAppWidget` ke launcher sistem (HyperOS). Tidak ada aksi untuk Home VenOS. Halaman itu tidak punya tombol kembali. Dugaan, belum diverifikasi: gestur Back tidak bekerja karena layanan navigasi VenOS memperlakukan aktivitas milik VenOS sebagai Home. |
| 7 | Widget Cuaca, Media, dan Perangkat hilang dan tidak tahu cara mengembalikannya. | ⊖ di mode Edit hanya menyembunyikan widget (`home_summary = false`), tanpa tombol Urungkan. Sakelar pemulihnya ada di Studio → Home layout ("Weather, media and device widgets on Home"), bukan di halaman Widgets. Pada 22 Desember sakelar itu dinyalakan kembali di Xiaomi, dan widget kembali tampil. |

## Perilaku HyperOS 4 yang menjadi acuan

**Kisi**

- Kisi berukuran tetap, 5 kolom dengan sekitar 7 baris di bawah jam. Mode Edit menampilkan sel kosong sebagai kotak bulat samar di seluruh halaman.
- Ikon, folder, dan widget berbagi sel yang sama. Widget menempati beberapa sel, misalnya 2×2 (pemutar musik bulat, waktu layar), 2×1 (cuaca), atau selebar halaman (jam dan tanggal di atas).
- Ikon boleh berada di sel mana saja, dengan sel kosong di antaranya. Ukuran ikon tidak berubah saat widget ditambah atau dilepas.

**Memindah widget**

- Tekan lama widget di mode Edit: widget terangkat dan agak transparan, sel kisi tampil, tombol ⊖ muncul di atas, dan bilah gambar mini halaman muncul di bawah.
- Melepas widget di atas ikon membuat ikon itu pindah ke sel kosong. Pada rekaman, ikon yang tertimpa pindah ke sel yang baru saja ditinggalkan widget.
- Menyeret ke tepi layar memindah widget ke halaman sebelah. Halaman kosong bisa menerima widget.

**Lembar "Add widgets"**

- Lembar penuh dari bawah, dengan judul dan ikon cari. Saat memuat, ada indikator putar singkat.
- Isinya kisi dua kolom berisi pratinjau besar. Widget lebar mengisi satu baris penuh. Di bawah tiap pratinjau ada nama "Aplikasi·Widget" dan tombol "Add".
- "Add" menaruh widget di sel kosong pertama halaman yang sedang dibuka.
- Tekan lama pada pratinjau mengangkat widget. Lembar turun separuh, lalu widget diseret ke Home dan dilepas di sel pilihan.

**Bilah mode Edit:** Wallpaper, Effects, Widgets, Settings. Saat menyeret, bilah ini diganti gambar mini halaman.

## Rencana perbaikan

Keputusan pengguna (22 Desember 2026): Tahap 1 dulu, lalu Tahap 2.

**Tahap 1: perbaikan cepat untuk keluhan 3, 6, dan 7** (selesai di 0.6.0, [detail](CHANGELOG.md#versi-060-widget-home-tahap-1))

- Tombol yang memasang widget ke Home HyperOS dihapus dari Studio: "Tambahkan widget" (membuka `WidgetSettingsActivity`) dan "Tambahkan Kontrol Cepat" (`QuickControlsWidget.requestPin`). Penyedia widget `VenOSWidget` dan `QuickControlsWidget` tetap ada, jadi widget yang sudah terpasang di HyperOS tidak rusak.
- Semua sakelar widget berkumpul di Studio → Widgets. Sakelar "Cuaca, media, dan perangkat di Home" pindah dari Studio → Tata letak Home ke Studio → Widgets, di samping "Kontrol Cepat di Home VenOS".
- `WidgetSettingsActivity` tetap terbuka dari ketukan widget VenOS di Home HyperOS. Aktivitas ini diberi tombol kembali, dan gestur Back-nya diperiksa.
- Setelah ⊖ muncul tombol "Urungkan". Widget VenOS yang tersembunyi tetap ada di pemilih, jadi bisa ditambahkan lagi.
- Pemilih widget mengikuti lembar "Add widgets" HyperOS: pratinjau besar dua kolom dengan ukuran sel, dikelompokkan per aplikasi, dengan pencarian. Widget VenOS ditaruh di urutan teratas, dan memilih widget menaruhnya di Home VenOS.

**Tahap 2: widget bebas di kisi untuk keluhan 1, 2, 4, dan 5**

Keputusan tambahan (22 Desember 2026): sakelar widget di Studio diganti tombol "Tambahkan widget"; migrasi menaruh widget di baris atas dan ikon di bawahnya; lebar widget VenOS bisa diubah, dengan batas terkecil dan paling lebar selebar kisi.

Dikerjakan bertahap: 2a (selesai di 0.7.0, [detail](CHANGELOG.md#versi-070-widget-di-kisi-home-tahap-2a)) memindahkan widget ke kisi dengan jumlah baris, migrasi, widget Android tanpa batas, pindah, ⊖, dan Urungkan. 2b (selesai di 0.8.0, [detail](CHANGELOG.md#versi-080-ubah-ukuran-widget-home-tahap-2b)) menambah ubah ukuran widget dengan pegangan. Widget Android bisa diubah ukurannya apa pun `resizeMode`-nya, dari ukuran minimum hingga seluruh kisi (keputusan pengguna: "pingin bisa ubah ukuran widget android … bisa jadi full kisi"). 2c diubah atas keputusan pengguna: Ringkasan tidak dipecah, tetapi bagian Cuaca, Media, dan Perangkat bisa ditampilkan atau disembunyikan dari menu tekan lama, dan tingginya menyesuaikan (selesai di 0.9.0, [detail](CHANGELOG.md#versi-090-bagian-ringkasan-bisa-dipilih-tahap-2c)).

- Kisi Home menjadi rapat dengan ukuran sel tetap. Ikon, folder, dan widget berbagi sel. Widget menempati lebar × tinggi sel, dan ukuran ikon tidak bergantung pada jumlah widget.
- Jumlah baris kisi bisa dipilih di Studio. Bawaannya 5 × 7 (4 × 6 untuk 4 kolom).
- Widget Android tidak lagi dibatasi satu dan bisa ditaruh di halaman mana pun. Ukuran awalnya diambil dari ukuran yang dinyatakan widget (`targetCellWidth`/`targetCellHeight` di Android 12 ke atas, atau `minWidth`/`minHeight`). Ukurannya bisa diubah lewat tekan lama dan pegangan, dari batas `minResizeWidth`/`minResizeHeight` sampai seluruh kisi, tanpa memperhatikan `resizeMode`. Mekanismenya memakai ulang ubah ukuran folder, termasuk ikon yang tergeser pindah ke sel kosong terdekat.
- Widget Ringkasan VenOS tersedia dua-duanya: widget gabungan seperti sekarang, dan tiga widget terpisah (Cuaca, Media, Perangkat).
- Menyeret widget mengikuti HyperOS: sel tampil, tepi layar memindah halaman, dan ikon yang tertimpa berpindah.
- Susunan lama dipindah otomatis: blok widget yang tampil menjadi widget di bagian atas halaman 1, dan posisi ikon dipertahankan.
