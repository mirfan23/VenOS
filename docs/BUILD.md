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
