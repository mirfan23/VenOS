# Pemecahan MainActivity

Rencana dan progres pemecahan `app/src/main/java/com/vendsar/venos/MainActivity.kt`. **Dokumen ini wajib diperbarui pada setiap perubahan yang memindahkan, memecah, atau menambah kode di `MainActivity`**: perbarui tabel progres, ukuran file, dan log di bawah. Lihat juga [status pengembangan](DEVELOPMENT_STATUS.md).

## Masalah

Semua composable (`VenOS()`, `LauncherSettings()`, komponen kecil) adalah fungsi anggota Activity sehingga membaca lebih dari 70 state `mutableStateOf` dan `this` tanpa batas. Akibatnya file tidak bisa diuji per bagian dan setiap perubahan berisiko menyentuh layar lain.

## Peta awal · 18 Desember 2026 (2.890 baris)

| Blok | Baris | Isi |
|---|---|---|
| Import | 1–265 | 265 import |
| State Activity | 266–523 | >70 `mutableStateOf`, 9 `registerForActivityResult` |
| Lifecycle dan aksi | 524–950 | `onCreate`, launch, persistensi Home, refresh, navigasi |
| `VenOS()` | 951–2249 | ~1.300 baris: state dan efek 969–1440, lapisan layar 1441–2240 (Home pager 322, Drawer 65, Smart 76, Hiburan 150, Studio 78, overlay) |
| Aksi media | 2249–2335 | Kalender, musik, media key, refresh rate, preset tata letak |
| `LauncherSettings()` | 2336–2790 | ~450 baris, 7 halaman `StudioSection` dalam satu `LazyColumn` |
| Komponen kecil | 2790–2890 | `NavigationLogButton`, `OpacityControl`, `NavigationPad` |

## Bentuk tujuan

```
MainActivity (~400 baris): lifecycle, intent, ActivityResult launcher, setContent
  ├─ state holder: HomeLayoutStore · WeatherController · ThemeController
  │                BackupController · AppLauncher (+banking) · MediaController
  └─ LauncherShell() (pengganti VenOS(), orkestrasi saja)
       ├─ HomeLayer ├─ DrawerLayer ├─ SmartLayer
       ├─ EntertainmentLayer └─ StudioLayer → StudioSettings per halaman
```

## Progres

| # | Unit | Sumber awal | Tujuan | Risiko | Status |
|---|---|---|---|---|---|
| 1 | Komponen kecil | 2790–2890 | `navigation/NavigationSettings.kt`, `OpacityControl` di `studio/StudioSettingsPages.kt` | Rendah | Selesai 18 Des |
| 2 | `LauncherSettings` | 2336–2790 | `studio/StudioSettings.kt` (antarmuka dan kerangka), `studio/StudioSettingsPages.kt` (halaman) | Sedang | Selesai 18 Des |
| 3 | Persistensi Home | 698–763 + state Home | `home/HomeLayoutStore` + tes unit | Rendah | Belum |
| 4 | Cuaca | state, 501–519, efek 1099–1162 | `weather/WeatherController` | Sedang | Belum |
| 5 | Tema | 337–388 | `appearance/ThemeController` | Rendah | Belum |
| 6 | Backup | 391–430 | `studio/BackupController` | Rendah | Belum |
| 7 | Launch dan banking | 649–685, `BankingLaunchState`, efek 1237 | `launcher/AppLauncher` | Tinggi | Belum |
| 8 | Hiburan dan media | efek 980–1090, layer 1923–2072, 2249–2335 | `entertainment/EntertainmentHost` | Sedang | Belum |
| 9 | Lapisan layar | 1441–2240 | `ShellState` + `*Layer` per paket | Tinggi | Belum |

Urutan: 1–2 → 3, 5, 6 → 4, 8 → 9 (Smart dan Drawer dulu) → 7. Satu unit per commit dengan build hijau.

## Aturan pemindahan

- `registerForActivityResult` tetap di Activity. Holder dan composable hanya menerima aksi atau hasil.
- Posisi animasi diteruskan sebagai lambda (`() -> Float`), bukan nilai, agar tidak memicu recomposition per frame.
- Kondisi lintas lapisan (misalnya `homeEditPinch`) dipusatkan di `ShellState`. State drag gestur punya satu pemilik agar transisi tetap menempel di jari.
- Urutan `BackHandler` tidak berubah. Yang dipanggil terakhir menang.
- `rememberSaveable` yang berpindah posisi kehilangan nilai tersimpan sekali saat restore setelah process death. Catat bila terjadi.
- State UI navigasi (`confirm`, `reconnecting`, gestur, pintasan) dibuat di `rememberNavigationSettingsState()` pada level kerangka Studio, bukan di dalam item halaman, agar umurnya sama seperti sebelumnya dan bertahan saat berpindah halaman Studio. Penyambungan ulang tetap berjalan di `lifecycleScope` Activity.
- Studio memakai antarmuka per halaman (`StudioWidgetSettings`, `StudioPanelSettings`, dan seterusnya). Sementara itu MainActivity mengimplementasikannya lewat adaptor `studioHost`. Saat holder unit 3–6 dibuat, holder mengambil alih irisannya dan adaptor menyusut.

## Verifikasi per langkah

`./gradlew testDebugUnitTest lintDebug`, pasang dengan `scripts/install-debug.sh`, lalu uji manual masuk dan keluar lapisan yang tersentuh, Back, gestur yang dibatalkan di tengah, rotasi, dan pindah halaman Home.

Catatan uji perangkat:
- `StudioPreviewTest` mencari label bahasa Indonesia. Bila perangkat memakai English, jalankan dengan `adb shell cmd locale set-app-locales com.vendsar.venos --locales in-ID`, lalu kembalikan dengan `--locales ""`.
- Jalankan hanya tes yang tidak mengubah tata letak, atau cadangkan `shared_prefs/launcher.xml` lewat `run-as` dulu. Beberapa tes di `StudioPreviewTest` menukar widget atau menambah halaman tanpa memulihkannya.
- Jangan pakai `uiautomator dump`: Android melepas layanan navigasi VenOS selama dump berjalan. Pakai screenshot.
- Jangan pulihkan preferensi dengan `am force-stop`, karena force-stop bisa mencabut layanan aksesibilitas.
- Sapuan tepi yang dibatalkan tidak bisa disimulasikan dengan `input motionevent` terpisah; uji dengan jari.

## Log

| Tanggal | Langkah | MainActivity | Verifikasi |
|---|---|---|---|
| 18 Des 2026 | Peta awal | 2.890 baris | — |
| 18 Des 2026 | Unit 1–2: `LauncherSettings` menjadi `StudioSettings` dengan 7 halaman `LazyListScope`; `NavigationLogButton`, `NavigationPad`, kartu diagnostik dan dialog persetujuan ke `navigation/NavigationSettings.kt`; `VenosLanguageSettings` tidak lagi bergantung pada `MainActivity`. Adaptor `studioHost` (~130 baris) sementara di Activity. | 2.430 baris (−460) | Build debug, 89 tes unit lulus (1 dilewati), kompilasi tes perangkat, lint 0 error dengan 86 warning yang sama seperti HEAD. Xiaomi 15T Pro: 6 tes `StudioPreviewTest` yang tidak mengubah tata letak lulus 6/6 dalam bahasa Indonesia. Uji manual: Studio dari mode Edit dan dari Smart Space, ketujuh halaman dengan nilai pengguna, Back dari halaman ke overview, sapuan tepi penuh kembali ke Smart Space, kartu diagnostik, pad uji (sapuan bawah membuka Recents), dan dialog log navigasi. Belum diuji: sapuan tepi yang dibatalkan, dialog persetujuan (perlu mencabut persetujuan pengguna), mengubah slider dan kolom kisi. |
