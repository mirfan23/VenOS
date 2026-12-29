# Build dan instalasi VenOS

Gunakan JDK 17 serta Android SDK Platform 36. Buka folder `ven_os` di Android Studio atau jalankan dari folder proyek:

```sh
./gradlew assembleDebug lintDebug testDebugUnitTest
```

APK debug dihasilkan di `app/build/outputs/apk/debug/app-debug.apk`. Fungsi launcher dasar bisa dipakai secara lokal. Prakiraan cuaca daring dan streaming YouTube Music bergantung pada koneksi internet.

## Instalasi debug ke HP lewat ADB

Sambungkan HP dengan USB debugging aktif dan pastikan `adb devices -l` menampilkan status `device`. Jalankan dari folder proyek.

```sh
bash scripts/install-debug.sh
```

Jika beberapa perangkat terhubung, jalankan `bash scripts/install-debug.sh <serial-perangkat>` memakai serial dari daftar ADB. Skrip membangun APK debug dari kode terbaru, memasangnya dengan `adb install -r` agar data aplikasi dipertahankan, lalu memberikan `WRITE_SECURE_SETTINGS` ke `com.vendsar.venos` setelah pemasangan berhasil.

Lihat [status pengembangan](DEVELOPMENT_STATUS.md) untuk build dan verifikasi perangkat terbaru.

## Rilis di GitHub

VenOS dirilis sebagai APK di GitHub Releases untuk pemakaian pribadi. Siapkan rilis dari tree yang sudah di-commit:

```sh
bash scripts/package-release.sh
```

Skrip menjalankan tes unit dan lint, membangun APK rilis, lalu menandatanganinya dengan kunci yang sama seperti `scripts/install-release.sh` (`~/Documents/key_store/venos_keystore_debug.keystore`, atau `VENOS_KEYSTORE`). Dengan begitu APK rilis bisa dipasang di atas VenOS yang ada tanpa kehilangan data. Hasilnya ada di `dist/` (tidak di-commit):

- `VenOS-<versi>.apk`
- `VenOS-<versi>.apk.sha256`
- `VenOS-<versi>-notes.md`: bagian `### Versi …` dari `docs/CHANGELOG.md` sejak tag rilis terakhir, ditambah kode versi, commit, dan SHA-256 sertifikat. Rilis pertama hanya memuat versinya sendiri beserta rc-nya.

Skrip tidak membuat tag dan tidak mengunggah apa pun. Baris terakhir keluarannya berisi perintah `git tag` serta langkah rilis lewat web GitHub atau `gh release create`. Versi dengan tanda hubung, misalnya `1.0.0-rc1`, ditandai sebagai prarilis.

Skrip menolak berjalan bila ada perubahan yang belum di-commit, atau bila tag versi itu sudah ada. `--allow-dirty` hanya untuk uji coba; hasilnya jangan dirilis.

Kunci VenOS ada di `~/Documents/key_store/venos_keystore_debug.keystore` sejak 29 Desember 2026. Build debug (`app/build.gradle.kts`) dan kedua skrip memakainya langsung, atau berkas di `VENOS_KEYSTORE` bila variabel itu diisi. Bila berkas tidak ada, build gagal alih-alih membuat kunci baru. `~/.android/debug.keystore` kini symlink ke berkas itu, agar proyek Android lain di Mac tetap memakai kunci debug yang sama. Cadangkan berkas itu di luar Mac. Tanpanya, rilis berikutnya tidak bisa dipasang di atas VenOS yang ada tanpa uninstall.
