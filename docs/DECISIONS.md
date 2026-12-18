# Keputusan teknis VenOS M0

| Keputusan | Alasan |
| --- | --- |
| Satu modul Android, Kotlin dan Compose Material 3 | Cukup untuk menguji integrasi sistem. Dependensi aplikasi langsung hanya Activity Compose dan Material 3. |
| Minimum Android 10 (API 29), target dan compile API 36, JDK 17 | Android 10 menyediakan peran HOME melalui RoleManager. Target API 36 sesuai fokus pengujian M0. |
| MAIN/HOME/DEFAULT dan MAIN/LAUNCHER | Android dapat menawarkan VenOS sebagai launcher utama. Ikon VenOS tetap dapat dibuka dari launcher aktif untuk pengaturan awal. |
| Daftar berdasarkan aktivitas MAIN/LAUNCHER | Memakai visibilitas paket yang sempit dan membuka aktivitas yang dipilih secara langsung. M0 berfokus pada profil pengguna aktif. |
| Pengaturan HOME untuk memilih dan memulihkan launcher | Android atau HyperOS mengelola pemilihan launcher. Pengaturan utama tersedia sebagai jalur cadangan. |
| Dua langkah untuk uji navigasi | Pengguna menyetujui di VenOS lalu mengaktifkan layanan sendiri di Pengaturan Android. Kontrol hanya bekerja ketika jendela VenOS memiliki fokus. |
| Aksi global Back, Home, dan Recents dari panel lokal | Menguji ketersediaan aksi Android. Panel tidak mengambil alih gestur tepi sistem, membaca isi jendela, atau menyuntikkan sentuhan. Tombol di panel menyediakan cara kedua untuk memicu aksi yang sama. |
| Diagnostik lokal | Model, versi Android, ID build, launcher, jumlah aplikasi, dan koneksi layanan tampil di perangkat. Tidak ada izin internet, telemetri, root, atau Shizuku. |
| JARVIS ditunda | M0 berfokus pada kompatibilitas dasar launcher. |

Referensi platform untuk pemilihan HOME dan aksi navigasi global. [Android RoleManager](https://developer.android.com/reference/android/app/role/RoleManager), [Android AccessibilityService](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService)

## Tampilan Home dan laci aplikasi

VenOS meminta Android menampilkan wallpaper perangkat di balik jendela Home. Jam, tanggal, dan dock tampil di atasnya. Ikon berasal dari aktivitas aplikasi terpasang. Dock menyimpan hingga empat pilihan berdasarkan komponen aplikasi dan dapat diubah dengan tekan lama. [Android WindowManager.LayoutParams](https://developer.android.com/reference/android/view/WindowManager.LayoutParams#FLAG_SHOW_WALLPAPER)

Sapuan ke atas pada Home membuka laci. Sapuan ke bawah dari kepala laci menutupnya dan menyisakan kisi untuk menggulir daftar. Kedua gestur bekerja tanpa layanan aksesibilitas. Pengaturan VenOS menyediakan akses ke Pengaturan Android untuk pilihan navigasi global yang tersedia di HyperOS. [Panduan HyperOS 3](https://www.mi.com/uk/support/user-guide-pdf/generic-user-guide-for-hyperos-3/)

## Layar penuh dan gestur Home

VenOS 0.1.4-m0 menyembunyikan bilah navigasi melalui insets jendela Android pada Home dan laci. Mode ini aktif secara bawaan dan dapat dimatikan di Pengaturan VenOS. Bilah tampil di Pengaturan dan bisa dimunculkan sementara lewat sapuan dari tepi layar. Saat jendela aplikasi lain aktif, mode navigasi HyperOS berlaku seperti biasa. [Mode layar penuh Android](https://developer.android.com/develop/ui/views/layout/immersive)

Sapuan atas, bawah, kiri, dan kanan di Home masing-masing dapat membuka laci, membuka Pengaturan, membuka pintasan pertama di dock, atau tidak menjalankan aksi. Pengaturan disimpan lokal. Tombol laci dan roda gigi tetap tersedia. Gestur Home tidak memerlukan layanan aksesibilitas.

Pada 0.1.5-m0, laci mengenali sapuan mendatar ke arah dalam dari sisi kiri atau kanan. Saat kisi berada di posisi teratas, tarikan ke bawah yang melewati ambang menutup laci. Saat kisi masih bisa digulir ke atas, tarikan tersebut menggulir daftar.
