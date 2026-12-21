# Kompatibilitas VenOS M0

Uji fisik awal pada 2 Desember 2026 menggunakan Xiaomi 15T Pro (2506BPN68G), Android 16 (API 36), HyperOS `OS3.0.303.0.WOSIDXM`. Sejak 21 Desember 2026 perangkat yang sama memakai Android 17 (API 37), HyperOS `OS4.0.2.0.XOSIDXM`; hasil uji sebelum tanggal itu berasal dari Android 16. Catat kembali build dan mode navigasi saat menjalankan pengujian lanjutan.

## Langkah pengujian Xiaomi

| Skenario | Langkah dan hasil yang perlu dicatat | Status Xiaomi 15T Pro |
| --- | --- | --- |
| Daftar dan buka aplikasi | Buka VenOS dari ikon. Buka dua aplikasi biasa, kembali ke VenOS, lalu perbarui daftar. | Daftar tampil dan Kalkulator Xiaomi terbuka. Aplikasi kedua dan penyegaran daftar belum diuji. |
| Launcher utama | Pilih **Jadikan launcher** dan konfirmasi pilihan Android. Tekan Home dari aplikasi lain, lalu ulangi setelah perangkat dimulai ulang. | VenOS terverifikasi sebagai HOME. Tombol Home dari Kalkulator membuka VenOS. Uji reboot tertunda. |
| Navigasi sistem | Coba Home, Back, dan Recents dengan tiga tombol. Jika HyperOS menawarkan navigasi gestur dengan VenOS aktif, uji mode itu secara terpisah dan catat opsi atau pesan sistem yang muncul. | Home melalui ADB terverifikasi. Pengguna melaporkan HyperOS kembali ke tiga tombol setelah VenOS dipilih sesudah mengaktifkan gestur. ADB mengonfirmasi VenOS aktif sebagai HOME dan mode tiga tombol pada build ini. |
| Persetujuan | Buka **Diagnostik dan uji navigasi**. Batalkan dialog lalu pastikan panel tidak muncul. Setujui, tetapi kembali dari Pengaturan tanpa mengaktifkan layanan. Pastikan status menunggu dan launcher tetap berfungsi. | Belum diuji |
| Aksi navigasi | Aktifkan layanan dari Pengaturan Android. Uji tombol dan sapuan pada panel. Catat tampilan yang benar-benar muncul untuk Back, Home, dan Recents. Android dapat menerima aksi tanpa perubahan yang terlihat, misalnya Home saat sudah berada di layar utama. | Belum diuji |
| Pencabutan | Cabut persetujuan di VenOS dan periksa layanan mati di Pengaturan. Aktifkan kembali lewat persetujuan baru, lalu matikan dari Pengaturan Android dan cek status di VenOS. | Belum diuji |
| Pemulihan | Pilih **Ganti launcher**, pilih launcher sistem Xiaomi, lalu tekan Home untuk memverifikasi. Jika pemilih tidak terbuka, gunakan **Pengaturan** dan cari pengaturan launcher atau aplikasi default. Nama menu bergantung pada build perangkat. | Pemilih terbuka dan opsi **System launcher** terlihat. Pemulihan penuh belum diuji. |
| Perbankan, baseline | Buka aplikasi bank secara manual dari launcher Xiaomi dengan layanan VenOS mati. Catat versi aplikasi dan apakah layar awal tampil. | Belum diuji |
| Perbankan, VenOS | Ulangi secara manual dengan VenOS sebagai HOME dan layanan mati. Bandingkan dengan baseline. Jika ingin menguji layanan aktif, lakukan sebagai percobaan terpisah tanpa memasukkan kredensial atau melakukan transaksi. Catat pesan kebijakan aplikasi jika muncul. | Belum diuji |

Jika layar VenOS tidak bisa dibuka, masuk ke Pengaturan dari panel notifikasi lalu pulihkan launcher sistem dari daftar aplikasi default.

Jika Android meminta izin tambahan untuk aplikasi sideloaded, jalankan skenario dasar dengan layanan mati dan catat pesan tersebut. Jika aplikasi bank menolak dibuka, matikan layanan dan ulangi baseline dengan launcher Xiaomi. Hindari mencatat informasi akun atau tangkapan layar sensitif.

Hasil emulator hanya berlaku untuk image Android yang digunakan. Kompatibilitas navigasi HyperOS dan aplikasi bank tetap perlu diverifikasi langsung pada perangkat target.

Mode Back, Home, dan Recents layar penuh dikelola oleh HyperOS. Sapuan untuk membuka dan menutup laci VenOS tersedia dalam mode tiga tombol. [Panduan HyperOS 3](https://www.mi.com/uk/support/user-guide-pdf/generic-user-guide-for-hyperos-3/)

## Aplikasi keuangan · laporan pengguna 4 Desember 2026

Percobaan dilakukan dengan layanan aksesibilitas navigasi VenOS aktif. Versi aplikasi keuangan tidak dicatat. Hasil berlaku pada percobaan tersebut.

| Aplikasi | Hasil yang dilaporkan |
|---|---|
| Jago | Bisa dibuka. |
| GoPay | Bisa dibuka. |
| ShopeePay | Bisa dibuka. |
| myBCA | Menolak dibuka saat layanan aksesibilitas navigasi VenOS aktif. Pengguna berhasil masuk setelah layanan dimatikan. |

## Aplikasi perbankan · uji 18 Desember 2026

VenOS 0.4.63 (kode 96) sebagai launcher utama di Xiaomi 15T Pro. Layanan navigasi aktif selama percobaan. Pengujian fokus jendela sebelumnya hanya membuktikan aplikasi dapat dibuka dan gestur Home berfungsi. Laporan pengguna dan tangkapan layar mengoreksi hasil kompatibilitas.

| Aplikasi | Hasil akses dengan layanan aktif |
|---|---|
| Jago | Pengguna mengonfirmasi aman saat diakses. |
| BCA mobile | Layar awal tampil, tetapi dialog memblokir akses dan meminta fitur Accessibility dinonaktifkan. |
| myBCA | Layar awal tampil, tetapi dialog menolak akses perangkat dengan referensi AA-15916C00. Pengguna mengonfirmasi myBCA kembali dapat digunakan setelah Accessibility dimatikan. |

BCA secara resmi menyarankan Accessibility Service dinonaktifkan pada perangkat yang mengalami kendala akses myBCA atau BCA mobile. [Panduan BCA](https://www.bca.co.id/id/informasi/Edukatips/2024/10/22/05/02/tips-menggunakan-aplikasi-mybca-dan-bca-mobile-versi-terbaru). Laporan pengguna mengonfirmasi hubungan antara status Accessibility dan akses myBCA pada perangkat ini. VenOS menyediakan kontrol untuk mematikan navigasi sehingga tombol sistem dapat dipakai. Konfirmasi akses BCA mobile setelah layanan mati masih terbuka. Jangan masukkan kredensial atau lakukan transaksi dalam uji otomatis.

## WhatsApp Dual Apps di HyperOS

Uji ulang dengan VenOS 0.4.54 aktif sebagai launcher utama pada Xiaomi 15T Pro. Entri WhatsApp utama dan salinan terpisah di katalog. Permintaan `LauncherApps.startMainActivity` untuk entri utama dan salinan membuka `XSpaceResolveActivity` masing-masing di profil utama dan XSpace. Buka langsung tanpa pemilih belum terverifikasi melalui API launcher Android yang tersedia.

Uji shortcut publik pada VenOS 0.4.55 menemukan 10 shortcut dinamis di profil utama dan empat di XSpace. Kedua profil tidak menyediakan shortcut manifest atau pinned. Pemeriksaan label tanpa mencatat identitas kontak tidak menemukan penanda beranda. Tidak ada shortcut yang dijalankan karena tujuan berandanya belum dapat diverifikasi.

VenOS menyediakan jeda Accessibility otomatis untuk pembukaan myBCA dan BCA mobile melalui ikon launcher. Layanan navigasi VenOS dinonaktifkan secara nyata sebelum aplikasi dibuka dan hanya dipulihkan setelah Home VenOS kembali di depan jika semula aktif. Pembukaan dari Recents atau sumber eksternal tidak melalui alur ini.

Uji alur otomatis pada Xiaomi 15T Pro: kedua aplikasi BCA berada di depan dengan layanan VenOS tidak terdaftar, tidak terikat, nol overlay aksesibilitas, dan tombol sistem. Kembali dengan tombol Home memulihkan layanan dan dua zona gestur. Jago tetap memakai layanan aktif dengan empat zona. Dialog kebijakan di dalam aplikasi BCA perlu dikonfirmasi pengguna; login dan transaksi tidak diuji.
