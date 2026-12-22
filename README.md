# VenOS

VenOS adalah launcher Android buatan sendiri yang ditulis dengan Kotlin dan Jetpack Compose (Material 3). Tampilannya mengadaptasi HyperOS 4. VenOS dikembangkan dan diuji di Xiaomi 15T Pro dengan HyperOS 4 (Android 17).

Proyek ini masih dalam pengembangan (versi `0.4.x`). Status terbaru ada di [docs/DEVELOPMENT_STATUS.md](docs/DEVELOPMENT_STATUS.md).

## Fitur

**Home**
- Beberapa halaman dengan halaman utama yang bisa dipilih, kisi 3–5 kolom, dan Dock berisi hingga empat aplikasi yang bisa disembunyikan otomatis.
- Folder dengan ukuran lebar × tinggi bebas, diatur lewat pegangan di sudut folder. Ikon yang tertimpa pindah ke sel kosong terdekat.
- Widget bawaan (Ringkasan, Kontrol Cepat), widget Android, jam, dan cuaca.
- Pil Search di atas Dock yang membuka pencarian global: aplikasi, pintasan pengaturan, file media, pencarian di aplikasi lain dan web, serta riwayat.
- Mode Edit seperti HyperOS: tekan lama atau cubit Home untuk menata item, menghapus widget, membubarkan folder, dan mengelola halaman.

**Tampilan**
- Adaptive Theme: warna diambil dari wallpaper (Intelligent, Dominant, Atmospheric), dari warna pilihan, atau dari foto referensi.
- Gaya kaca: Bawaan, Soft glass, atau Frosted glass.
- Efek atmosfer cuaca di Home (cerah, berawan, hujan, petir, salju) dari data BMKG.

**Layar lain**
- Laci aplikasi dengan tab, folder, indeks A–Z, dan pencarian.
- Smart Space dengan cuaca, penggunaan aplikasi hari ini, kontrol media, info perangkat, dan agenda.
- Entertainment Mode untuk musik dan game, dengan statistik waktu layar, kontrol YouTube Music, dan banner game. Bisa dibuka dari tile Quick Settings.
- Pusat Kontrol, mode jam, timer, stopwatch, dan Focus.
- VenOS Studio untuk semua pengaturan, termasuk Backup & Restore ke file JSON.

**Integrasi sistem**
- Layanan navigasi berbasis Accessibility untuk Back, Home, dan Recents, dengan pemulihan otomatis bila layanan terputus.
- Layanan navigasi dijeda saat aplikasi bank dibuka, dan opsi developer dimatikan sementara saat aplikasi absensi dibuka. Aturannya ada di [docs/APP_LAUNCH_RULES.md](docs/APP_LAUNCH_RULES.md).
- Bahasa Inggris dan Indonesia.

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

Aktifkan USB atau wireless debugging, lalu pastikan `adb devices` menampilkan perangkatnya. Jalankan dari folder proyek. Bila ada beberapa perangkat, tambahkan serialnya sebagai argumen.

**Untuk dipakai sehari-hari**, gunakan build rilis. Build ini jauh lebih mulus daripada debug: p90 waktu frame sekitar 12 ms dibanding 32 ms pada gerakan yang sama.

```sh
bash scripts/install-release.sh
```

**Untuk pengembangan dan pengujian**, gunakan build debug:

```sh
bash scripts/install-debug.sh
```

Kedua skrip memasang dengan `adb install -r`, jadi data aplikasi tetap ada. Setelah itu skrip memberikan izin `WRITE_SECURE_SETTINGS`. Build rilis ditandatangani dengan kunci debug lokal (`~/.android/debug.keystore`), sehingga bisa menggantikan pemasangan debug dan sebaliknya. Build rilis tidak bisa dibaca dengan `adb shell run-as`, jadi pasang build debug bila perlu memeriksa atau mencadangkan preferensi VenOS.

Setelah terpasang:
1. Jadikan VenOS launcher utama dari Pengaturan Android (aplikasi default, lalu aplikasi Home).
2. Aktifkan layanan navigasi VenOS di Pengaturan Android, bagian Accessibility, bila ingin memakai gestur navigasi VenOS.
3. Izin lain (lokasi, kalender, media, akses penggunaan, akses notifikasi) diminta saat fitur terkait dipakai.

Bila VenOS tidak bisa dibuka, buka Pengaturan dari panel notifikasi dan kembalikan launcher bawaan di daftar aplikasi default.

## Struktur kode

Satu modul `app` dengan paket `com.vendsar.venos`, dikelompokkan per fitur:

| Paket | Isi |
|---|---|
| `launcher` | Kerangka layar (`LauncherShell`), state lintas lapisan, pembuka aplikasi dan aturan perbankan |
| `home` | Home, kisi, folder, Dock, mode Edit |
| `drawer` | Laci aplikasi |
| `smartspace` | Smart Space |
| `search` | Pencarian global |
| `studio` | VenOS Studio dan Backup & Restore |
| `appearance` | Palet, Adaptive Theme, gaya kaca, blur wallpaper |
| `weather` | Cuaca BMKG dan atmosfer |
| `entertainment`, `media` | Entertainment Mode, musik, dan media |
| `controls`, `clock`, `widgets`, `usage` | Pusat Kontrol, jam dan Focus, widget, statistik penggunaan |
| `navigation` | Layanan navigasi dan diagnostiknya |

`MainActivity` sedang dipecah menjadi holder dan lapisan. Rencana dan progresnya ada di [docs/MAINACTIVITY_SPLIT.md](docs/MAINACTIVITY_SPLIT.md).

## Pengujian

- Tes unit JVM: `./gradlew testDebugUnitTest`
- Tes perangkat: `./gradlew connectedDebugAndroidTest`. Beberapa tes Studio mencari label berbahasa Indonesia dan sebagian mengubah tata letak Home, jadi baca catatan di [docs/DEVELOPMENT_STATUS.md](docs/DEVELOPMENT_STATUS.md) sebelum menjalankannya di HP yang dipakai sehari-hari.
- Lint: `./gradlew lintDebug`

## Dokumentasi

| Dokumen | Isi |
|---|---|
| [DEVELOPMENT_STATUS.md](docs/DEVELOPMENT_STATUS.md) | Prioritas, status fitur, dan cek berikutnya |
| [CHANGELOG.md](docs/CHANGELOG.md) | Perubahan per tanggal dengan detail verifikasi |
| [HYPEROS4_REFERENCE.md](docs/HYPEROS4_REFERENCE.md) | Analisis tampilan HyperOS 4 dan pemetaannya ke VenOS |
| [DECISIONS.md](docs/DECISIONS.md) | Keputusan teknis dan alasannya |
| [COMPATIBILITY.md](docs/COMPATIBILITY.md) | Hasil uji kompatibilitas di perangkat |
| [APP_LAUNCH_RULES.md](docs/APP_LAUNCH_RULES.md) | Aturan saat membuka aplikasi tertentu |
| [NAVIGATION_DIAGNOSTICS.md](docs/NAVIGATION_DIAGNOSTICS.md) | Diagnostik layanan navigasi |
| [ADAPTIVE_THEME.md](docs/ADAPTIVE_THEME.md) | Cara kerja Adaptive Theme |
| [WEATHER_DIAGNOSTICS.md](docs/WEATHER_DIAGNOSTICS.md) | Diagnostik cuaca |

Aturan kerja untuk agen AI di repo ini ada di [AGENTS.md](AGENTS.md).
