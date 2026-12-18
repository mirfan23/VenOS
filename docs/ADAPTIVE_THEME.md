# Adaptive Theme VenOS

Studio → Tampilan panel → Adaptive Theme. **Intelligent** adalah opsi awal. **Dominant** menggunakan warna utama Android dengan konversi HSV yang sama seperti versi sebelumnya. **Atmospheric** memakai warna atmosfer untuk dasar, panel, dan kaca, sambil mempertahankan warna utama dan aksen. **Custom** memakai warna RGB yang disimpan pengguna dan membentuk tonal palette dengan aturan kontras yang sama.

## Sumber warna

Kode lama membaca `WallpaperColors.primaryColor` untuk mengisi aksen, panel, kaca, dan scrim dari satu hue. `FLAG_SHOW_WALLPAPER` tetap meminta Android menggambar wallpaper perangkat. Setelah wallpaper Home diubah, termasuk dari Galeri, VenOS membaca `getWallpaperColors(FLAG_SYSTEM)` di luar thread UI. Jika Android belum menyediakan warna, VenOS mencoba lagi selama sekitar satu detik sebelum memakai palet bawaan.

Pada Android yang mengikuti format AOSP, objek warna yang sudah diberikan kepada launcher juga membawa histogram swatch dan bobotnya dalam bentuk parcel. VenOS memeriksa struktur, ukuran, dan kecocokan prefix dengan swatch publik sebelum memakai histogram ini. Jika format berbeda atau bobot tidak tersedia, Intelligent menilai ulang hingga tiga swatch publik menurut chroma, lightness, dan urutan dari Android. Histogram tidak menyertakan posisi piksel atau crop. Karena format parcel bukan kontrak publik lintas versi, fallback tetap diperlukan. [Implementasi WallpaperColors AOSP](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/core/java/android/app/WallpaperColors.java)

Android mendokumentasikan bahwa pembacaan langsung file wallpaper sampai Android 12 membutuhkan izin baca penyimpanan. Android 13 bisa mengembalikan wallpaper bawaan atau melempar `SecurityException`, dan Android 14 menolak akses langsung melalui API tersebut bagi aplikasi biasa. VenOS tidak meminta izin penyimpanan luas. [Android WallpaperManager](https://developer.android.com/reference/android/app/WallpaperManager)

**Pilih foto referensi** adalah opsi tambahan yang membuka pemilih gambar Android. Pilih foto asli wallpaper Home yang sedang aktif. VenOS membaca gambar terpilih, membatasi sisi terpanjang menjadi 192 piksel, mengonversi ke sRGB, dan memakai center crop dengan rasio jendela saat dipilih. Tampilan sebenarnya dapat berbeda karena offset, zoom, crop dari pemilih wallpaper, dan perubahan orientasi. Foto yang dipilih tidak mengubah wallpaper. VenOS menyimpan dua set warna hasil analisis untuk ID wallpaper aktif. Hanya warna yang disimpan, sehingga perubahan crop sistem memerlukan pemilihan ulang gambar. **Lepas referensi** mengembalikan sumber warna ke Android.

Cache dalam memori menampung 24 palet berdasarkan ID wallpaper Home, objek warna Android, dan mode. Perubahan warna dari Android dan masuk kembali ke launcher memicu pembacaan. ID yang tidak valid melewati cache dan tidak dapat dipakai untuk menyimpan referensi. Perubahan ID otomatis menghentikan pemakaian referensi lama.

## Pembentukan palet

Piksel dikelompokkan ke jendela hue OKLab yang saling tumpang tindih. Warna dengan chroma rendah, piksel transparan, dan piksel yang terlalu terang atau gelap tidak mendominasi pemilihan. Ranking utama mempertimbangkan proporsi, posisi tengah dan bawah, persebaran di kisi 3×3, lightness, dan chroma. Untuk histogram Android, ranking juga mempertimbangkan dukungan dari swatch berdekatan dalam hue dan lightness. Sorotan dari keluarga warna yang sama mengurangi bobot kandidat gelap ketika warna dasarnya sudah terwakili oleh atmosfer. Aksen dipilih dari hue berbeda yang cukup terwakili. Ranking atmosfer memberi bobot lebih pada area luas dan bagian atas. Hue mengikuti seed sumber. Jika warna berada di luar gamut sRGB, mesin menurunkan chroma dengan lightness dan hue tetap. [OKLab](https://bottosson.github.io/posts/oklab/)

Dasar dipakai pada scrim dan permukaan kartu gelap, surface pada panel, kaca pada container, primary pada peran utama Material, dan accent pada elemen yang sudah memakai aksen launcher. Warna atmosphere ikut mewarnai gradien efek cuaca yang sudah aktif. Perubahan palet memakai animasi warna Compose. Primary dan accent divalidasi terhadap dasar, panel, dan kaca opak pada rasio kontras minimum 4,5:1. Opasitas yang dipilih pengguna dan wallpaper di belakang panel transparan dapat mengubah rasio akhir.

## Referensi regresi

Semua arah warna di bawah berasal dari pembahasan desain. Kolom hasil mencatat pengukuran mesin pada sampel foto asli yang tersedia.

| Wallpaper | Arah desain | Hasil |
| --- | --- | --- |
| Rayquaza | Emerald dan emas | Jalur Galeri di HyperOS, 128 swatch, surface `#1C2A22` dan accent `#FFB160` |
| Groudon | Merah gelap dan oranye | File asli belum tersedia di lampiran yang dapat dibaca |
| Kyogre | Biru tua dan cyan | File asli belum tersedia di lampiran yang dapat dibaca |
| Sakura Twilight | Ungu dan pink | Acuan visual |
| Mountain Sunset | Biru dan peach | Acuan visual |
| Fantasy Village | Indigo dan pastel pink | Acuan visual |
| Midnight Sakura | Biru malam dan lavender | Acuan visual |
| Pegunungan dan persawahan | Hijau hutan redup dan sage atau krem | Surface `#262720`, primary `#AEB68E`, accent `#CDC3B0` |
| Gedung perkotaan | Slate kebiruan dan warm ivory | Surface `#232728`, primary `#9EB6BC`, accent `#CAC4B3` |

Lampiran yang dapat dibaca berisi foto asli pegunungan `83898.jpg` dan gedung `91873.jpg`, serta delapan tangkapan layar. Tidak ada tangkapan layar yang menjadi input ekstraksi. Foto diuji pada center crop 89×192 dengan rasio 709:1536 dan sampling nearest-neighbor di macOS. Android memakai decoder platform sehingga hasil dapat sedikit berbeda. Foto dan sampel piksel tidak disimpan di repositori.

Untuk mengulang regresi kedua foto di macOS, jalankan dari root proyek dengan kedua foto asli di direktori sumber.

```sh
mkdir -p /tmp/venos-wallpaper-fixtures
python3 scripts/sample-wallpaper-fixture.py /path/to/83898.jpg /tmp/venos-wallpaper-fixtures/83898.argb
python3 scripts/sample-wallpaper-fixture.py /path/to/91873.jpg /tmp/venos-wallpaper-fixtures/91873.argb
VENOS_WALLPAPER_FIXTURES=/tmp/venos-wallpaper-fixtures ./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug --offline
```

APK debug berhasil dibangun. Ke-52 unit test lulus, lint selesai dengan 0 error, dan dua tes perangkat lulus. Tes perangkat memverifikasi pembacaan histogram dari bitmap sintetis serta hasil jalur otomatis tanpa foto referensi pada Rayquaza yang sudah dipasang lewat Galeri. Suite mencakup ranking wilayah dengan latar terang dan seed tengah, pemilihan aksen, deteksi netral, fallback swatch, dan kontras untuk 216 seed Custom. Tes foto bersifat opsional saat direktori fixture tidak disetel. Pemilih foto, tampilan panel transparan, dan regresi jalur Galeri pada wallpaper selain Rayquaza belum diverifikasi pada perangkat Android.
