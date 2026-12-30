# VenOS

VenOS adalah launcher Android, yaitu aplikasi yang menggantikan layar Home bawaan ponsel. Tampilannya mengikuti HyperOS 4 supaya terasa akrab bagi pengguna Xiaomi, dengan tambahan fitur yang tidak ada di launcher bawaan: Entertainment Mode untuk musik dan game, pencarian yang bisa berhitung dan menjalankan perintah, efek cuaca di Home, serta widget dan folder yang ukurannya bebas.

VenOS ditulis dengan Kotlin dan Jetpack Compose (Material 3), lalu dikembangkan dan diuji setiap hari di Xiaomi 15T Pro dengan HyperOS 4 (Android 17). Versi saat ini `1.0.0-rc4`, kandidat rilis keempat untuk VenOS 1.0. Status terbaru ada di [docs/DEVELOPMENT_STATUS.md](docs/DEVELOPMENT_STATUS.md).

## Kenapa VenOS

Dibanding launcher bawaan HyperOS, VenOS menawarkan:

- **Entertainment Mode.** Satu layar khusus untuk hiburan, berisi kontrol YouTube Music lengkap dengan antrean yang bisa diketuk untuk memutar lagu, perpustakaan game dengan banner, dan statistik waktu layar untuk video, musik, dan game. Mode ini bisa dibuka dari tile Quick Settings.
- **Pencarian yang lebih dari sekadar mencari aplikasi.** Pil Search bisa menghitung (`50rb x 4`, `15% dari 80000`), menyetel alarm dan timer (`alarm 5.30`, `timer 10 menit`), menyalakan senter, membuka pintasan aplikasi, dan menyarankan aplikasi yang biasa kamu buka pada jam itu.
- **Widget dan folder berukuran bebas.** Folder bisa dibuat selebar dan setinggi apa pun. Widget Android bisa diperbesar sampai selebar kisi. Saat folder atau widget diubah ukurannya atau dipindah, ikon di jalurnya bergeser sebagai pratinjau.
- **Home yang mengikuti cuaca.** Efek cerah, berawan, hujan, petir, dan salju dari data BMKG tampil langsung di Home.
- **Warna dari wallpaper.** Adaptive Theme mengambil palet dari wallpaper atau foto pilihan, dengan tiga gaya kaca: Bawaan, Soft glass, dan Frosted glass.
- **Data tetap di ponsel.** Riwayat pencarian, saran aplikasi, dan pengaturan disimpan di perangkat. Tidak ada akun, iklan, atau pelacakan. Seluruh konfigurasi bisa dicadangkan ke satu file JSON dan dipulihkan kembali.
- **Kode terbuka.** Semua perilaku bisa dibaca, diubah, dan disesuaikan.

## Fitur

**Home**
- Beberapa halaman dengan halaman utama yang bisa dipilih, kisi 3–5 kolom dan 4–8 baris, serta Dock yang bisa disembunyikan otomatis.
- Widget sebagai bagian dari kisi, bersama ikon dan folder. Widget bawaan: Ringkasan (bagian Cuaca, Media, dan Perangkat bisa dipilih) dan Kontrol Cepat. Widget Android bisa dipasang tanpa batas jumlah dan diubah ukurannya lewat pegangan.
- Widget dan folder terangkat lalu mengikuti jari saat dipindah, termasuk ke halaman lain lewat tepi layar.
- Folder dengan ukuran lebar × tinggi bebas.
- Mode Edit seperti HyperOS: tekan lama atau cubit Home untuk menata item, mengelola halaman, mengganti wallpaper, memilih efek, dan menambah widget. Widget yang terhapus bisa diurungkan.

**Pencarian**
- Pil Search di Home dan di Entertainment Mode.
- Sebelum mengetik: kartu Hari ini (tanggal, alarm berikutnya, baterai), saran aplikasi menurut jam, dan riwayat pencarian.
- Saat mengetik: kalkulator, perintah alarm, timer, dan senter, aplikasi, pintasan aplikasi, halaman pengaturan, file media (dengan izin), serta pencarian di aplikasi lain dan di web.

**Entertainment Mode**
- Tab Hiburan, Musik, dan Game dengan gaya kaca.
- Kontrol YouTube Music: putar, jeda, seek, acak, ulangi, pencarian lagu, dan Library. Mengetuk lagu di Antrean memutarnya.
- Statistik waktu layar dan waktu mendengarkan, perpustakaan game dengan banner otomatis, dan "Lanjutkan" untuk game terakhir.

**Layar lain**
- Laci aplikasi dengan tab, folder, indeks A–Z, dan pencarian.
- Smart Space dengan cuaca, penggunaan aplikasi hari ini, kontrol media, info perangkat, dan agenda.
- Pusat Kontrol, Clock Mode, timer, stopwatch, dan Focus.
- VenOS Studio untuk semua pengaturan, termasuk Backup & Restore.

**Integrasi sistem**
- Navigasi Back, Home, dan Recents lewat layanan Accessibility, dengan pemulihan otomatis bila layanan terputus.
- Aplikasi yang menolak berjalan saat Accessibility aktif (beberapa aplikasi bank) dibuka setelah layanan navigasi dijeda. Aplikasi absensi yang menolak opsi developer dibuka setelah opsi itu dimatikan sementara. Aturannya ada di [docs/APP_LAUNCH_RULES.md](docs/APP_LAUNCH_RULES.md).
- Bahasa Indonesia dan Inggris.

## Keterbatasan

- VenOS adalah aplikasi biasa, bukan bagian dari sistem. Gestur navigasinya memakai layanan Accessibility, dan beberapa fitur membutuhkan izin `WRITE_SECURE_SETTINGS` yang diberikan lewat ADB.
- Baru diuji di satu perangkat, Xiaomi 15T Pro dengan HyperOS 4. Di ponsel lain, tampilan dan perilakunya bisa berbeda.
- Kontrol musik di Entertainment Mode dibuat untuk YouTube Music. Memutar lagu dari Antrean memakai lompat maju, karena YouTube Music tidak mengizinkan aplikasi lain memilih lagu antrean secara langsung. Lagu yang sudah lewat tidak bisa dipilih dari VenOS.
- Tidak ada di Play Store. APK tersedia di GitHub Releases, atau dibangun dari kode sumber.

## Kebutuhan

- JDK 17
- Android SDK Platform 36
- Perangkat Android 10 (API 29) atau lebih baru

## Build

```sh
./gradlew assembleDebug lintDebug testDebugUnitTest
```

APK debug dihasilkan di `app/build/outputs/apk/debug/app-debug.apk`. Detail lain ada di [docs/BUILD.md](docs/BUILD.md).

## Pasang ke HP

Aktifkan USB atau wireless debugging, lalu pastikan `adb devices` menampilkan perangkatnya. Jalankan dari folder proyek. Bila ada beberapa perangkat, tambahkan serialnya sebagai argumen. Di HyperOS, aktifkan juga **USB debugging (Security settings)** di Opsi developer agar skrip bisa memberikan izin.

**Untuk dipakai sehari-hari**, gunakan build rilis. Build ini jauh lebih mulus daripada debug: p90 waktu frame sekitar 12 ms dibanding 32 ms pada gerakan yang sama.

```sh
bash scripts/install-release.sh
```

**Untuk pengembangan dan pengujian**, gunakan build debug:

```sh
bash scripts/install-debug.sh
```

Kedua skrip memasang dengan `adb install -r`, jadi data aplikasi tetap ada. Setelah itu skrip memberikan izin `WRITE_SECURE_SETTINGS`. Build rilis ditandatangani dengan kunci debug lokal (`~/Documents/key_store/venos_keystore_debug.keystore`, atau `VENOS_KEYSTORE`), sehingga bisa menggantikan pemasangan debug dan sebaliknya. Build rilis tidak bisa dibaca dengan `adb shell run-as`, jadi pasang build debug bila perlu memeriksa atau mencadangkan preferensi VenOS.

Setelah terpasang:
1. Jadikan VenOS launcher utama dari Pengaturan Android (aplikasi default, lalu aplikasi Home).
2. Aktifkan layanan navigasi VenOS di Pengaturan Android, bagian Accessibility, bila ingin memakai gestur navigasi VenOS.
3. Izin lain (lokasi, kalender, media, akses penggunaan, akses notifikasi) diminta saat fitur terkait dipakai.

Bila VenOS tidak bisa dibuka, buka Pengaturan dari panel notifikasi dan kembalikan launcher bawaan di daftar aplikasi default.

## Rilis

APK rilis disiapkan dengan `bash scripts/package-release.sh`, lalu diunggah ke GitHub Releases. Langkahnya ada di [docs/BUILD.md](docs/BUILD.md#rilis-di-github).

## Struktur kode

Satu modul `app` dengan paket `com.vendsar.venos`, dikelompokkan per fitur:

| Paket | Isi |
|---|---|
| `launcher` | Kerangka layar (`LauncherShell`), state lintas lapisan, pembuka aplikasi dan aturan perbankan |
| `home` | Home, kisi, folder, widget di kisi, Dock, mode Edit |
| `drawer` | Laci aplikasi |
| `smartspace` | Smart Space |
| `search` | Pencarian global, kalkulator, perintah, pintasan, dan saran aplikasi |
| `studio` | VenOS Studio dan Backup & Restore |
| `appearance` | Palet, Adaptive Theme, gaya kaca, blur wallpaper |
| `weather` | Cuaca BMKG dan atmosfer |
| `entertainment`, `media` | Entertainment Mode, musik, dan media |
| `controls`, `clock`, `widgets`, `usage` | Pusat Kontrol, jam dan Focus, widget, statistik penggunaan |
| `navigation` | Layanan navigasi dan diagnostiknya |

`MainActivity` sedang dipecah menjadi holder dan lapisan. Rencana dan progresnya ada di [docs/MAINACTIVITY_SPLIT.md](docs/MAINACTIVITY_SPLIT.md).

## Pengujian

- Tes unit JVM: `./gradlew testDebugUnitTest`
- Tes perangkat: `./gradlew connectedDebugAndroidTest`. Beberapa tes Studio mencari label berbahasa Indonesia dan sebagian mengubah tata letak Home, jadi baca catatan di [docs/MAINACTIVITY_SPLIT.md](docs/MAINACTIVITY_SPLIT.md#verifikasi-per-langkah) sebelum menjalankannya di HP yang dipakai sehari-hari.
- Lint: `./gradlew lintDebug`

## Dokumentasi

| Dokumen | Isi |
|---|---|
| [DEVELOPMENT_STATUS.md](docs/DEVELOPMENT_STATUS.md) | Prioritas, status fitur, dan cek berikutnya |
| [CHANGELOG.md](docs/CHANGELOG.md) | Perubahan per tanggal dengan detail verifikasi |
| [HYPEROS4_REFERENCE.md](docs/HYPEROS4_REFERENCE.md) | Analisis tampilan HyperOS 4 dan pemetaannya ke VenOS |
| [HOME_WIDGETS.md](docs/HOME_WIDGETS.md) | Rencana dan perilaku widget Home |
| [DECISIONS.md](docs/DECISIONS.md) | Keputusan teknis dan alasannya |
| [COMPATIBILITY.md](docs/COMPATIBILITY.md) | Hasil uji kompatibilitas di perangkat |
| [APP_LAUNCH_RULES.md](docs/APP_LAUNCH_RULES.md) | Aturan saat membuka aplikasi tertentu |
| [NAVIGATION_DIAGNOSTICS.md](docs/NAVIGATION_DIAGNOSTICS.md) | Diagnostik layanan navigasi |
| [ADAPTIVE_THEME.md](docs/ADAPTIVE_THEME.md) | Cara kerja Adaptive Theme |
| [WEATHER_DIAGNOSTICS.md](docs/WEATHER_DIAGNOSTICS.md) | Diagnostik cuaca |
| [MAINACTIVITY_SPLIT.md](docs/MAINACTIVITY_SPLIT.md) | Rencana pemecahan `MainActivity` |

Aturan kerja untuk agen AI di repo ini ada di [AGENTS.md](AGENTS.md).
