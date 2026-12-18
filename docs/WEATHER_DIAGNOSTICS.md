# Investigasi cuaca VenOS

Catatan performa efek cuaca, akses Xiaomi Weather, dan audit slot BMKG. Untuk pekerjaan yang masih terbuka, lihat [status pengembangan](DEVELOPMENT_STATUS.md).

## Pengukuran performa efek cuaca · 18 Desember 2026

Pengujian ADB pada Xiaomi 15T Pro menggunakan Home normal, kecerahan sistem 47, batas refresh 120 Hz, dan skala animasi 1×. CPU `top` dihitung terhadap satu inti prosesor. Sampel hujan, petir, dan cerah menggunakan enam interval dua detik setelah sampel awal. Kondisi berawan diukur pada tahap optimasi sebelumnya dengan cuaca aktual.

| Kondisi | CPU sebelum | CPU sesudah | Verifikasi visual |
|---|---:|---:|---|
| Cerah | 1,5–3,5% | 2–3% | Matahari dan cahaya pagi tampil. |
| Berawan | 59–65% | 41–52% | Tiga lapisan awan bergerak. |
| Hujan | 99–109% | 76–82% | Rintik dan percikan pada tepi item tampil. |
| Hujan petir | 107–110% | 74,5–77,5% | Rekaman 12 detik menangkap sambaran bercabang bersama hujan. |

Gradasi atmosfer dan tetes menggunakan cache. Fase awan diperbarui sekitar 30 Hz, hujan dan percikan sekitar 60 Hz, serta matahari setiap menit. Jank `gfxinfo` pada sampel hujan berubah dari 0% ke 6,14%, dan pada petir dari 0% ke 1,07%. Pengurangan CPU diukur dalam sesi pendek. Dampak pada baterai dan RAM jangka panjang masih terbuka.

Build, lint 0 error, dan 88 unit test lulus dengan satu dilewati. APK terpasang di perangkat, cuaca aktual dipulihkan, dan dua zona gestur Home terverifikasi. [Changelog optimasi](CHANGELOG.md#optimasi-cerah-hujan-dan-hujan-petir)

## Investigasi Xiaomi Weather pada 8 Desember 2026

Perangkat uji Xiaomi 15T Pro (`2506BPN68G`), HyperOS 3 (`OS3.0`), Android 16. Xiaomi Weather terpasang sebagai `com.miui.weather2` versi `G-17.0.3.25` (17000325). Metadata diperiksa lewat ADB dan manifest APK yang terpasang. Pemeriksaan bytecode lokal mengonfirmasi pembatasan baca.

| Komponen | Hasil pemeriksaan |
|---|---|
| `.providers.WeatherProvider` | Exported dengan authority `weather` dan `weatherinfo`. Manifest tidak menetapkan read permission. Tulis memerlukan `com.miui.weather2.permission.WRITE_DB` (signature). Sebelum mencocokkan URI, `query()` memeriksa paket pemanggil dan mengembalikan null jika pemeriksaan gagal. Pemeriksaan internal menerima paket sendiri, daftar internal Xiaomi, atau aplikasi sistem. |
| Provider lain | `DumpLogProvider` exported dengan `com.miui.bugreport.permission.DUMP_CACHED_LOG`. FileProvider dan InitializationProvider tidak exported. |
| Service | `.aitool.WeatherToolService` exported untuk `com.aios.osbot.action.APP_TOOL_PROVIDER` tanpa permission di manifest. Kontrak publik untuk VenOS belum terverifikasi. Service backup memerlukan `com.xiaomi.permission.CLOUD_MANAGER`. Job service yang exported memerlukan `android.permission.BIND_JOB_SERVICE`. Service pembaruan, lokasi, dan terjemahan tidak exported. |
| Broadcast | `UpdateWeatherReceiver` exported tanpa permission di manifest dan menangani boot, perubahan zona waktu, serta dua aksi internal pembaruan. `TranslateReceiver` dan `SampleReceiver` juga exported tanpa permission di manifest. Receiver reset data memerlukan `com.xiaomi.mihomemanager.permission.receiveNormalBroadcast`. WorkManager Diagnostics memerlukan `android.permission.DUMP`. Filter tersebut tidak menetapkan kontrak broadcast untuk membaca data cuaca. |

Uji instrumentasi `XiaomiWeatherProbeTest` berjalan dalam proses VenOS dengan UID 10304. Kedua authority teresolusi ke `com.miui.weather2`. Pembacaan `weather/selected_city`, `weather/weather`, `weather/daily_weather`, `weather/all_weather`, `weather/background`, `weatherinfo/alert`, dan `weatherinfo/aqi` menghasilkan cursor null. Hasil sama saat Xiaomi Weather berada di depan. Dua pembacaan pembanding dari ADB shell juga tidak menghasilkan data. Uji lulus sebagai diagnostik UID dan hasil baca. Suhu, kondisi, lokasi, timestamp, dan prakiraan tidak diperoleh.

Integrasi Cuaca Sistem dihentikan pada pemeriksaan akses. Uji refresh data, reboot, validasi lokasi dan umur data, serta fallback Xiaomi tidak dijalankan karena pembacaan awal ditolak. Service AI dan receiver hanya diperiksa statis. Kode produksi tetap memakai jalur BMKG untuk lokasi Indonesia dengan Open-Meteo sebagai cadangan. VenOS sudah dapat membuka Xiaomi Weather untuk melihat prakiraan secara langsung. Opsi lain untuk data di dalam VenOS adalah antarmuka resmi yang didukung Xiaomi atau API AccuWeather berlisensi. Peringatan dini BMKG tetap merupakan fitur tersendiri yang belum diimplementasikan dalam investigasi ini.

### Audit ulang akses Xiaomi Weather · 8 Desember 2026

- **Gerbang paket pemanggil.** Bytecode APK `G-17.0.3.25` dengan SHA-256 `e1a938b0e1baf5653eadbe04577b7275a95d3cba7f8042c515a9fb79f6d797f6` menunjukkan bahwa `WeatherProvider.query()` membaca `getCallingPackage()` melalui `z0.v()`, lalu memanggil `z0.e0()`. Jika `e0()` gagal, query mengembalikan `null` sebelum `UriMatcher` dijalankan. `e0()` menolak paket kosong dan menolak `com.android.shell` secara eksplisit. Akses diterima untuk 19 paket yang ditanam di kode atau aplikasi dengan `FLAG_SYSTEM`. Daftar tersebut berisi paket Xiaomi dan sistem, seperti `com.miui.home`, `com.android.systemui`, `com.miui.personalassistant`, dan `com.mi.android.globallauncher`. VenOS tidak termasuk. Kode tidak menyediakan izin atau persetujuan pengguna untuk membuka akses.
- **Kontrol runtime.** `XiaomiWeatherProbeTest` sekarang mencoba `content://weather/venos_unmatched_control`. Jika pemanggil lolos gerbang, URI yang tidak cocok akan memicu `UnsupportedOperationException`. Pada 10.15 WIB dari UID 10304, semua URI termasuk kontrol menghasilkan cursor null. Penolakan terjadi di gerbang paket, bukan karena path salah. Path `actualWeatherData`, `weatherData`, `realtimeLocalWeatherData`, dan `getWeatherByLocation` ada di build ini, tetapi berada di belakang gerbang yang sama. Pembanding dari ADB shell tidak bermakna karena shell ditolak secara eksplisit. Log keputusan provider hanya muncul jika flag debug internal aktif, sehingga alasan penolakan tidak terlihat di logcat. Instrumentation memulai ulang proses VenOS. Layanan navigasi tersambung kembali sendiri dan bilah tetap bernilai 1.
- **Dokumentasi resmi.** Dokumen desainer tema Xiaomi menjelaskan `content://weather/actualWeatherData/{dataType}/{wantOnlyCityName}` beserta kolom `publish_time`, `city_name`, `temperature`, `weather_type`, dan prakiraan untuk widget tema MAML. Dokumen tersebut tidak membahas aplikasi pihak ketiga, izin, atau sumber data. Pada build ini, binder tema berjalan di paket Xiaomi yang termasuk daftar izin. Tidak ditemukan SDK, API, atau mekanisme persetujuan resmi untuk aplikasi biasa. Integrasi komunitas memakai endpoint Xiaomi yang tidak terdokumentasi dan tidak dipakai untuk VenOS.
- **Atribusi.** Resource APK memuat `logo_accu_or_weatherchina_or_twc`, `logo_accu_content`, dan string “Open AccuWeather website”. Data diambil melalui `weatherapi.intl.xiaomi.com`. Bukti ini menunjukkan bahwa build dapat menampilkan atribusi AccuWeather, Weather China, atau The Weather Channel. Sumber untuk Indonesia pada perangkat ini belum terbukti. Logo tidak muncul di pohon aksesibilitas, dan tangkapan layar tidak diambil karena layar menampilkan lokasi pengguna.

## Audit prakiraan BMKG pada 7 Desember 2026

Cache Xiaomi pada 13.22 WIB berisi 28°C dan Hujan Petir untuk Cilandak Barat (`31.74.06.1001`). Respons API yang ditangkap mulai dari prakiraan 14.00 WIB, sehingga cabang slot mendatang menjelaskan nilai di Smart Space pada 13.29 WIB. Halaman prakiraan BMKG untuk Cilandak Barat cocok pada slot 14.00 WIB.

Smart Space kini memberi label slot mendatang dan kedaluwarsa serta menampilkan kelurahan dari respons BMKG. Launcher dapat meminta slot baru saat waktu berlaku berakhir. Cache versi lama tetap terbaca. Provider dan urutan fallback tetap mengikuti implementasi sebelumnya.
