# Diagnostik navigasi VenOS

## VenOS hilang dari daftar Accessibility saat penyambungan ulang terputus · 21 Desember 2026

**Gejala.** Navigasi VenOS hilang dan tidak pulih sendiri. Di Pengaturan, Accessibility VenOS tampak mati, padahal pengguna tidak mematikannya.

**Penyebab.** Untuk menyambung ulang layanan yang terdaftar tetapi tidak terikat, `reconnectRegisteredService` di `NavigationService.kt` menjalankan tiga langkah:

1. VenOS dihapus dari `enabled_accessibility_services`.
2. VenOS menunggu 500 ms.
3. VenOS ditambahkan kembali di blok `finally` dengan `NonCancellable`.

Blok `finally` tetap berjalan bila coroutine dibatalkan, tetapi tidak bila proses mati. Jika proses VenOS mati dalam jeda 500 ms, langkah 3 tidak pernah berjalan. Pemulihan sengaja hanya menyambung ulang layanan yang masih terdaftar, agar tidak menyalakan kembali layanan yang dimatikan pengguna. Akibatnya VenOS tertinggal di luar daftar.

**Kejadian.** Pada 21 Desember 2026 pengguna mendapati navigasi hilang setelah tes perangkat. `am instrument` melakukan force-stop VenOS di akhir setiap putaran ("finished inst"), dan satu force-stop jatuh di jeda tersebut. Penyebab lain yang dapat memicu hal yang sama: HyperOS menghentikan proses, kehabisan memori, atau crash. Saat itu VenOS ditambahkan kembali secara manual dengan `settings put`, tanpa mengubah layanan lain.

**Perbaikan.**

- `reconnectRegisteredService` menyimpan penanda `navigation_reconnect_pending` di preferensi `navigation` dengan `commit()` sebelum langkah 1, lalu menghapusnya setelah VenOS terdaftar kembali. Penanda juga dihapus bila VenOS sengaja tidak ditambahkan, yaitu saat persetujuan dicabut atau navigasi dijeda untuk bank.
- `recoverIfNeeded` berjalan saat proses VenOS dimulai, saat Home tampil, dan saat layar dibuka. Fungsi ini kini memanggil `finishInterruptedReconnect`. Jika penanda ada dan VenOS tidak terdaftar, VenOS menambahkan dirinya kembali dan mencatat "Layanan navigasi didaftarkan kembali setelah penyambungan ulang terputus".
- Tanpa penanda, layanan yang hilang tetap dianggap dimatikan pengguna dan tidak ditambahkan.
- Mengubah layanan lewat Kontrol Cepat menghapus penanda, karena sejak itu keputusan ada di tangan pengguna.
- Keputusan ini ada di fungsi murni `interruptedReconnect` (`navigation/InterruptedReconnect.kt`), yang diuji oleh `InterruptedReconnectTest` (4 tes).

**Verifikasi di Xiaomi 15T Pro (Android 17).** Pengujian memakai `kill` lewat `run-as`, bukan force-stop.

- Tanpa penanda: VenOS dihapus dari daftar, proses utama dimatikan, lalu Home dibuka. Proses baru berjalan, dan VenOS tetap di luar daftar.
- Dengan penanda: penanda ditulis dan proses dimatikan dalam satu perintah, lalu Home dibuka.
  - 16:23:47.877 VenOS mendaftarkan dirinya kembali.
  - 16:23:48.416 "Layanan navigasi terhubung", lalu `verify installed=2 ready=2`.
  - Penanda terhapus, layanan Accessibility lain tidak berubah, dan tidak ada crash.
  - VenOS kini berada di akhir daftar Accessibility. Urutan ini tidak memengaruhi fungsi.

**Masih terbuka.** Uji ini meniru keadaan sesudah proses mati, bukan force-stop yang benar-benar jatuh di jeda 500 ms. Force-stop juga menghapus job terjadwal, sehingga pemulihan baru berjalan saat proses VenOS dimulai lagi, misalnya saat tombol Home ditekan.

## Video call WhatsApp · 18 Desember 2026

- Selama video call pada Xiaomi 15T Pro, fokus input berada pada `com.whatsapp/.calling.ui.VoipActivityV2` (profil aplikasi ganda u999). Layanan navigasi VenOS pada profil utama u0 terdaftar dan terikat, PID 25789, bilah bernilai 1, dan empat overlay terpasang. Link to Windows juga terikat. Pemeriksaan ADB hanya membaca status jendela dan layanan.
- Pengguna melakukan beberapa perpindahan Home dan kembali ke panggilan. Zona turun sementara selama transisi launcher/SystemUI, lalu empat zona terpasang kembali sekitar 0,5–0,6 detik setelah event aplikasi. Verifikasi internal berikutnya mencatat empat zona siap. Pengguna mengonfirmasi tidak ada gestur yang gagal. Panggilan tetap berfokus dengan empat zona pada pemeriksaan berikutnya.
- Gangguan yang dilaporkan sebelumnya belum muncul selama uji ini. Perlu tangkapan status ketika gestur benar-benar gagal sebelum pengguna memakai pintasan tombol volume.

Hasil investigasi, matriks uji Xiaomi, dan catatan pemulihan. Untuk pekerjaan yang masih terbuka, lihat [status pengembangan](DEVELOPMENT_STATUS.md).

## Pemulihan proses navigasi pada 14 Desember 2026

### Pemulihan gestur ketika proses navigasi berhenti

- Layanan pendamping berjalan terpisah dan terikat hanya saat VenOS mengelola mode gestur sebagai launcher utama dengan persetujuan dan izin setelan. Jika Android melepas koneksi proses navigasi, pendamping mengembalikan tombol HyperOS dan menjadwalkan pemulihan segera melalui JobScheduler. Pemeriksaan berkala dan jalur saat Home dibuka tetap tersedia.
- VenOS menunggu sambungan ke pendamping sebelum menyembunyikan tiga tombol. Bila pemasangan zona gagal atau ada zona yang belum siap setelah satu detik, tombol sistem dipertahankan selama sesi layanan itu. Mengubah pilihan gestur atau menyambungkan ulang layanan memungkinkan VenOS mencoba lagi. Pemulihan otomatis hanya menyambungkan ulang layanan yang masih terdaftar.
- Build debug 0.4.63 (96) dipasang melalui skrip ADB. Ketika proses utama dihentikan dengan SIGKILL, tombol HyperOS kembali dengan Setelan tetap di depan. Pada dua percobaan dengan job pemulihan segera, empat zona kembali dalam 4,3–4,4 detik selama Setelan tetap di depan. Tombol Home sistem juga diuji saat proses utama mati dan berhasil membuka VenOS.
- Saat Pusat kontrol dibuka dengan sapuan lalu proses navigasi dihentikan, layanan tersambung kembali tanpa overlay dan dengan tombol sistem tetap aktif. Sapuan yang menutup panel mengembalikan empat zona. Pembukaan lewat perintah ADB `expand-settings` segera setelah perpindahan aktivitas pernah memberi urutan event berbeda dan memasang zona sebelum panel ditutup.
- Pada Xiaomi, Back dari kedua tepi, sapuan Back yang dibatalkan, Home, Recents, Bersihkan Semua (OneKeyClean), panel notifikasi, scroll Chrome, fullscreen HTML dalam portrait dan landscape, serta Back saat video lokal sedang diputar fullscreen terverifikasi. Menonaktifkan layanan lewat pengaturan memulihkan tombol sistem dan tidak mengaktifkan kembali layanan tanpa perubahan pengaturan.
- Pada build terakhir, layar dikunci dengan Setelan di depan. Zona turun ke nol selama perangkat terkunci, empat zona kembali setelah pengguna membuka kunci, dan sapuan Home berhasil membuka VenOS.
- Tes unit mencatat 63 lulus dan satu dilewati. Lint proyek melaporkan 26 error pada tile dan terjemahan di luar perubahan navigasi. Penghentian kedua proses sekaligus, termasuk force-stop seluruh aplikasi, berada di luar jaminan proses pendamping. Penyebab putus spontan masih perlu bukti saat kejadian.

## Perkembangan navigasi per 6 Desember 2026

| Pemeriksaan | Temuan di Xiaomi 15T Pro | Status |
|---|---|---|
| Mode navigasi | Tiga tombol disembunyikan dengan `force_fsg_nav_bar=1` sesuai preferensi pengguna. | Terverifikasi sebelum dan sesudah penyambungan ulang. |
| Pemantauan | **Studio → Navigasi dan sistem → Lihat log navigasi** menampilkan koneksi, kesiapan zona, sapuan, dan aksi terakhir. [Pemantau ADB](../scripts/watch-navigation.sh) mencatat binding, status crash dari Android, PID, mode bilah, dan jumlah overlay VenOS. | Pemantau lama menghitung setiap overlay dua kali pada keluaran Xiaomi. Hitungan telah dikoreksi dan dicocokkan dengan WindowManager pada keadaan 0, 2, dan 4 zona. |
| Saat gestur macet | Ada dua jalur berbeda. Pada macet dengan binding aktif, PID dan binding tetap ada, tetapi zona nol karena event SystemUI terakhir disalahartikan. Pada macet setelah proses mati, PID hilang, binding putus, dan Android menandai layanan `crash`. | Jalur binding aktif ditutup pada 0.4.62. Jalur proses mati tetap mengandalkan pemulihan saat Home dibuka. |
| Pemulihan manual | ADB menyambungkan ulang hanya layanan VenOS yang sudah terdaftar. Android melaporkan binding dan overlay kembali. | Pemulihan komponen terverifikasi. Sapuan sesudah pemulihan belum diuji. |
| Pemulihan setelah proses dihentikan | Pada 15.00 WIB proses sengaja dihentikan dengan SIGKILL. Pemantau mencatat `terdaftar=1 tersambung=0 crash=1 overlay=0 bilah=1`. Gestur Home pada percobaan pertama tidak memperbarui log. Setelah Android membuka Home, VenOS memulai penyambungan ulang, bilah sempat bernilai 0 lalu kembali 1, dan Back, Home, serta Recents kembali berhasil. | Putus karena proses mati terverifikasi dalam uji terkontrol. Pemicu kejadian spontan masih terbuka. |

### Matriks uji ADB pada Xiaomi 15T Pro

APK terpasang 0.4.61-widget-preview (94). Sapuan disuntikkan lewat ADB. Hasil aksi dibandingkan dengan fokus jendela, log VenOS, dan status layanan.

| Skenario | Hasil aktual |
|---|---|
| Back, Home, Recents, perpindahan aplikasi | Back kembali dari halaman Display ke tugas Setelan sebelumnya. Home membuka VenOS. Recents membuka tampilan aplikasi terbaru HyperOS. Satu snapshot sesudah Back sempat membaca nol zona dengan binding tetap aktif. |
| Notifikasi masuk | Home berhasil setelah notifikasi uji dari ADB. Notifikasi uji tanpa suara dan getaran ini tidak memverifikasi perilaku banner heads-up. |
| Shade dan sapuan saat transisi | Saat shade berfokus, overlay turun ke nol. Sapuan Home yang dikirim langsung setelah perintah tutup shade tidak memperbarui catatan sapuan maupun aksi pada 4 dari 4 percobaan. Sapuan susulan berhasil 4 dari 4. Binding dan PID tetap sama, lalu empat zona kembali di Setelan. Waktu tepat pemasangan zona relatif terhadap sentuhan belum terukur. |
| Chrome saat halaman bergulir | Halaman uji lokal mengirim penanda scroll. Sapuan berikutnya tercatat dan fokus pindah ke Home. Uji ini mencakup sapuan segera setelah scroll yang terdeteksi. |
| Chrome video fullscreen dan rotasi | Halaman uji mengonfirmasi video bermain dan masuk fullscreen. Back tercatat dan halaman mengonfirmasi keluar dari fullscreen. Chrome berputar ke landscape. Sapuan zona bawah landscape menjalankan Home dan fokus kembali ke VenOS. Dalam uji rotasi Chrome di luar fullscreen, fokus Home terkonfirmasi dan setelan rotasi dikembalikan. |
| IME di Chrome | `mInputShown` berubah dari `true` menjadi `false` setelah sapuan Back. Android menerima aksi dan binding bertahan. |
| Layar mati, bangun, kunci, dan buka kunci | Saat terkunci, binding bertahan dan overlay kosong. Setelah autentikasi, empat zona kembali di Setelan dengan PID yang sama. Sapuan Home pertama yang diuji setelah itu berhasil. Latensi gestur yang berimpitan dengan autentikasi belum diukur. |
| Pembatalan input | Urutan `DOWN → MOVE → CANCEL` pada zona Back memperbarui log sapuan tanpa menjalankan aksi. Sapuan Back berikutnya berhasil. |
| Lifecycle proses | Dua SIGKILL terkontrol membuat overlay hilang. Pada percobaan kedua, status crash bertahan selama jeda lima detik sebelum Home dibuka pakai ADB. Android mengklasifikasikan penghentian terkontrol sebagai `SIGNALED` dengan status 9. Riwayat lama juga memuat penghentian dari instrumentation dan pembaruan APK. Log sesi yang berakhir tanpa laporan berhenti tidak cukup untuk mengaitkan macet spontan dengan Chrome, notifikasi, lockscreen, atau OneKeyClean. |

Uji yang masih terbuka mencakup heads-up dari notifikasi nyata, OneKeyClean dan penghentian latar oleh HyperOS, gestur fisik yang dimulai tepat saat autentikasi atau perpindahan jendela, serta immersive di aplikasi lain. Perubahan investigasi ini memperbaiki pemantau. Penyebab awal putus spontan belum terisolasi.

Build debug dan lint lulus. Seluruh 52 unit test dijalankan ulang dan lulus, termasuk empat tes geometri zona navigasi. Sintaks dan keluaran pemantau diperiksa menggunakan ADB pada perangkat.

### Macet spontan pukul 15.08 WIB

Saat laporan masuk, Astro sedang berfokus dan layar terbuka. Proses VenOS masih berjalan dengan PID 9081, laya nan tetap terikat, dan bilah bernilai 1. WindowManager dan InputDispatcher menunjukkan tidak ada zona VenOS. Sapuan Home via ADB tidak memperbarui catatan sapuan atau aksi. Setelah shade dibuka dan ditutup lewat ADB, empat zona kembali dengan Astro tetap berfokus. Uji susulan mengonfirmasi sapuan Home tercatat dan fokus pindah ke VenOS pada 15.08.59 WIB. Kejadian ini menunjukkan macet spontan juga bisa terjadi saat binding aktif. `NavigationService` memakai event perubahan jendela terakhir untuk menentukan visibilitas zona. Event pemicu kejadian ini belum tertangkap, sehingga penyebab zona tersembunyi masih perlu diperiksa.

Pada 16.27 WIB pola yang sama tertangkap di Chrome. PID 9081 dan binding bertahan, bilah bernilai 1, dan jumlah zona nol. Setelah shade dibuka dan ditutup, pembacaan pertama menunjukkan dua zona dan sapuan Home belum tercatat. Pembacaan berikutnya menunjukkan empat zona. Sapuan susulan diterima Android dan membuka VenOS tanpa menyambungkan ulang layanan.

### Akar masalah macet dengan binding aktif · 0.4.62

Diagnostik baru mencatat sumber event dalam kategori VenOS, SystemUI, atau aplikasi lain tanpa nama paket aplikasi. Untuk SystemUI, log mencatat kelas jendela dan jenis perubahan panel. Saat penelusuran, nama paket hanya ditampilkan sementara di logcat lokal dan sudah dihapus dari build.

- **Jalur A: Back ke tugas sebelumnya.** Setelah Back dari Display, Setelan berjalan sebagai tugas terpisah, lalu Chrome kembali ke depan dan mengirim event lebih dulu. Sekitar 25 ms kemudian, SystemUI mengirim event dari jendela berkelas `View` biasa. Karena event itu menjadi event terakhir, `NavigationService` menganggap SystemUI berada di depan. Chrome tetap berfokus, binding tetap aktif, dan zona tetap nol sampai ada event jendela lain. Macet tertangkap spontan selama 9,3 detik saat regresi, lalu tereproduksi 3 dari 3 kali pada build diagnostik. Tandanya sama dengan kejadian Astro dan Chrome.
- **Jalur B: shade ditutup.** Event aplikasi datang lebih dulu, lalu SystemUI mengirim `CONTENT_CHANGE_TYPE_PANE_DISAPPEARED` sekitar 480 ms kemudian. Event yang menandai panel hilang ini sebelumnya diperlakukan sebagai SystemUI di depan. Zona baru kembali ketika jendela latar HyperOS milik `securitycenter` dan `notes` mengirim event sekitar 0,5 detik kemudian, bukan aplikasi yang sedang dibuka. Jika event itu tidak datang, zona tetap nol. Inilah penyebab sapuan Home tepat setelah shade ditutup gagal.
- **Perbaikan.** Event SystemUI berkelas `View` biasa diabaikan tanpa mengubah aplikasi yang dianggap di depan. Event `PANE_DISAPPEARED` dari SystemUI mengembalikan aplikasi terakhir di luar SystemUI. Event shade dan Pusat kontrol berkelas `FrameLayout` tetap menyembunyikan zona. Lockscreen tetap diperiksa lewat `KeyguardManager`. Fungsi klasifikasi diuji dengan empat unit test.

| Uji di Xiaomi, 6 Desember 2026 | Sebelum | Sesudah 0.4.62 |
|---|---|---|
| Back dari Display ke tugas Chrome | Nol zona 3 dari 3. Sapuan Home dan Recents tidak tercatat. | Empat zona 4 dari 4. Home berhasil. |
| Sapuan Home 0,3–1,2 detik setelah shade ditutup, delapan percobaan | Berhasil 2 dari 8 dengan APK pembanding yang menonaktifkan perbaikan. Semua percobaan dengan jeda 0,5–0,9 detik gagal. | Berhasil 8 dari 8. |
| Sapuan 35 ms setelah perintah tutup shade | Gagal | Gagal 3 dari 4. Sentuhan terjadi sebelum shade selesai tertutup dan event aplikasi tiba. Jeda ini terlalu cepat untuk gestur manusia. |
| Shade dan Pusat kontrol terbuka | Nol zona | Tetap nol zona, sehingga input panel tidak direbut. Setelah panel ditutup, empat zona kembali. |
| Back kiri dan kanan, Home, Recents, sapuan tahan, perpindahan Setelan dan Chrome | — | Lulus |
| Notifikasi uji tanpa heads-up, scroll Chrome lalu Home, dan urutan `DOWN → MOVE → CANCEL` | — | Lulus. Pembatalan mencatat sapuan tanpa menjalankan aksi, dan sapuan susulan berhasil. |
| IME di Chrome | — | `mInputShown` berubah dari `true` menjadi `false` setelah Back. |
| Fullscreen web Chrome | — | Empat zona tetap tersedia. Back keluar dari fullscreen dan status bar kembali. |
| Landscape Chrome | — | Empat zona sesuai geometri landscape. Home dan Back berhasil, lalu rotasi dikembalikan. |
| Pembaruan APK | — | Binding bertahan setelah pemasangan ulang APK. |

Belum diverifikasi pada 0.4.62:

- Heads-up dari notifikasi nyata. Notifikasi shell dan timer tidak menampilkan banner.
- Kunci dan buka layar. Layar mati dan menyala tanpa memunculkan keyguard, sehingga kondisi terkunci tidak teruji ulang.
- Video fullscreen dan aplikasi immersive selain halaman uji.
- Menu daya dan jendela SystemUI lain. Jika jendela itu melapor sebagai `View` biasa, zona tetap aktif di atasnya.
- Event SystemUI berkelas `FrameLayout` tanpa event susulan masih dapat menahan zona.
- Gestur fisik yang dimulai tepat saat animasi shade tertutup.
- Jalur SIGKILL tidak berubah. Pemulihan masih menunggu proses VenOS hidup kembali saat Home dibuka.

Untuk kejadian berikutnya, buka **Lihat log navigasi** dan periksa entri `Zona · …` terakhir. Entri itu mencatat alasan keputusan, jumlah zona, pemicu, dan sumber event. Jika zona belum siap dalam satu detik setelah dipasang, log mencatat kegagalan. Jika macet masih terjadi tanpa pola yang dapat dibedakan dari event, membaca daftar jendela lewat `canRetrieveWindowContent` dapat dipertimbangkan. Izin ini memperluas akses layanan, sehingga belum ditambahkan.

### Gangguan berulang di Chrome · 7 Desember 2026

Pengguna melaporkan tiga kejadian dalam satu jam. Dua kali navigasi kembali setelah mengetuk tombol aksesibilitas mengambang. Kejadian terakhir pulih di sekitar penyambungan USB ke Mac. Waktu tepat ketiga kejadian dari sisi pengguna belum diketahui.

- Pada 09.35.06 WIB Android mencatat Chrome sebagai aktivitas teratas. Pada 09.35.12, event SystemUI `FrameLayout` dengan perubahan `0` membuat VenOS melepas semua zona. Empat zona kembali pada 09.35.37 setelah event aplikasi lain. Jeda tanpa zona berlangsung sekitar 25 detik. Log tidak menyimpan nama aplikasi pemicu pemulihan.
- Setelah event USB pada 09.35.57, SystemUI mengirim `FrameLayout` dengan perubahan `0` dan `16` pada 09.35.58. Zona saat itu kembali nol. Pada 09.36.04, event panel hilang (`32`) memulihkan empat zona. Pemeriksaan kesiapan berikutnya mengonfirmasi keempat zona siap. Rangkaian ini menunjukkan bahwa event penutupan panel memulihkan zona pada siklus tersebut. USB belum terbukti memulihkan kejadian sebelumnya karena zona sudah sempat kembali sebelum event USB.
- Saat diperiksa pada 09.38, versi terpasang 0.4.62, Chrome berfokus, binding aktif, dan empat zona tersedia. PID 17448 sama dengan PID dalam log kejadian. Beberapa upaya setelah 09.37 tercatat menerima sapuan tetapi gagal memenuhi ambang saat dilepas. Hasil itu berbeda dari periode saat zona berjumlah nol.

Cabang `FrameLayout` masih dapat menyembunyikan zona sampai event berikutnya. Kelas tersebut juga digunakan panel yang memang perlu bebas dari overlay VenOS. Identitas jendela SystemUI yang memicu periode 25 detik dan hubungan dua pemulihan dengan tombol mengambang belum terkonfirmasi. Perubahan ini hanya mencatat bukti. P0 tetap terbuka untuk jalur tersebut.

### Notifikasi WhatsApp saat Chrome terbuka · 7 Desember 2026

Pengguna melihat notifikasi WhatsApp generik tanpa pengirim atau isi. Android mencatat notifikasi pada 09.41.52 WIB. Sekitar 0,8 detik kemudian, event SystemUI `FrameLayout` dengan perubahan `0` dan `16` membuat zona gestur menjadi nol. Event panel tertutup (`32`) pada 09.41.59 mengembalikan empat zona. Urutan ini mendukung dugaan keterkaitan notifikasi dengan hilangnya zona sementara. Log belum mengidentifikasi jendela tersebut sebagai banner WhatsApp. Pada pemeriksaan 09.42, Chrome berfokus, keyguard tidak tampil, dan empat zona tersedia. Pengaturan Android saat itu menampilkan notifikasi di layar kunci dan menyembunyikan konten privat di layar kunci. Penyebab notifikasi generik saat Chrome terbuka belum terverifikasi. Isi pesan tidak diperiksa.

### Heads-up dan tombol rotasi menahan zona · 0.4.63

Bukti diambil sebelum pemulihan dari log VenOS, buffer `events` Android untuk fokus input, dan baris WindowManager. Teks notifikasi dan isi layar tidak dibaca.

- **Heads-up memakai jendela panel.** Pada 09.40.42 dan 09.41.53, HyperOS menandai notifikasi WhatsApp sebagai `isPinned: true` lalu menampilkan surface `NotificationShade`. Sekitar 90 ms kemudian VenOS menerima `FrameLayout` dengan perubahan `0` dan `16`. Fokus input tetap di Chrome sampai event `32` sekitar 6 detik kemudian. Saat panel benar-benar ditarik pada 09.42.34–09.42.59, fokus pindah ke `NotificationShade` sekitar 30 ms sebelum event VenOS. Kelas event, jenis perubahan, dan jendela untuk heads-up dan panel ternyata sama. Pembedanya adalah fokus input.
- **Tombol saran rotasi.** Pada 09.35.12, WindowManager menampilkan `FloatingRotationButton` 120 ms sebelum `FrameLayout` bernilai `0`. Tombol itu menghilang tanpa event `32`, sehingga zona tetap nol sampai event aplikasi pada 09.35.37. Pola yang sama direproduksi pengguna pada 10.11.24 dan 10.12.26. Tombol muncul di `[0,2553][219,2772]` dan tidak mengambil fokus.
- **Pemulihan lewat tombol aksesibilitas.** Pada 10.11.46, ketukan tercatat sebagai `Pintasan · Aplikasi terbaru`. Recents memindahkan fokus dan memicu event aplikasi, lalu zona kembali. Log 09.30–09.47 tidak memuat entri `Pintasan`, sehingga dua pemulihan yang dilaporkan pagi itu belum terkait dengan tombol ini.
- **Penyambungan ulang.** Uji pertama 0.4.63 tetap gagal karena layanan tersambung ulang setelah pemasangan APK saat Chrome sudah di depan. Aplikasi sebelum SystemUI belum dikenal, sehingga zona tidak dikembalikan. Kondisi ini juga dapat terjadi setelah pemulihan layanan atau reboot.
- **Perbaikan.** Layanan menerima `TYPE_WINDOWS_CHANGED` tanpa kemampuan baru. `canRetrieveWindowContent` tetap `false`. Event `FrameLayout` dari SystemUI tetap menyembunyikan zona seperti sebelumnya. Setelah 300 ms, VenOS memeriksa `WINDOWS_CHANGE_FOCUSED` dalam rentang 500 ms sebelum hingga 300 ms sesudah event.
  - Jika fokus berubah, panel dianggap aktif dan zona tetap disembunyikan sampai event `32` atau event aplikasi.
  - Jika fokus tidak berubah tetapi event jendela lain sampai, zona dikembalikan, termasuk ketika aplikasi di depan belum dikenal.
  - Jika tidak ada event jendela, hasilnya tidak dapat dipastikan dan zona tetap disembunyikan.
  - Jika fokus berubah saat jendela SystemUI tanpa fokus masih tampil, zona disembunyikan lagi.
- **Ketergantungan.** Android mengirim `TYPE_WINDOWS_CHANGED` ketika ada layanan terikat yang melacak jendela. Selama uji, Link to Windows juga terikat. Pengiriman tanpa layanan itu belum diuji karena memerlukan perubahan pengaturan pengguna.

| Uji di Xiaomi pada 7 Desember 2026, APK 0.4.63 (96) | Hasil |
|---|---|
| Panel notifikasi dibiarkan terbuka | Zona tetap nol selama `NotificationShade` berfokus dengan keputusan `focus=Taken`. Zona kembali setelah HyperOS menutup panel. |
| Pusat kontrol dibiarkan terbuka 12 detik | Zona tetap nol dengan keputusan `Taken`, lalu empat zona kembali setelah Back. |
| Heads-up WhatsApp nyata di Chrome | Dua kejadian dengan `NotTaken` mengembalikan empat zona sekitar 350 ms setelah event. Sapuan Home 0,4–1,4 detik kemudian diterima Android. Sebelum perbaikan, zona tetap nol sekitar 6 detik. |
| Tombol saran rotasi di Chrome | `NotTaken` mengembalikan zona dalam sekitar 350 ms dan sapuan Home diterima. Sebelum perbaikan, zona tetap nol sampai event lain, termasuk 25 detik pada 09.35. |
| Heads-up dan tombol rotasi tepat setelah layanan tersambung ulang | Sebelum perbaikan terakhir, zona tidak kembali dan indikator tidak muncul. Sesudahnya, zona kembali dan indikator tampil saat disapu. Empat sapuan pengujian belum memenuhi ambang, jadi aksi penuh pada skenario ini belum tercatat. |
| Back ke tugas Chrome dan Home 0,5 detik setelah panel ditutup | Lulus 2 dari 2 dan 3 dari 3. Perbaikan 0.4.62 tetap berlaku. |
| Back kiri dan kanan, Recents, sapuan tahan, pembatalan, dan sapuan susulan | Lulus. Pembatalan tercatat tanpa aksi. |
| IME, fullscreen web, landscape, dan panel saat landscape | Lulus. Panel di landscape membuat zona nol, lalu empat zona kembali saat ditutup. Rotasi dikembalikan. |
| Layar dikunci | Zona nol dengan keterangan `terkunci`. Sapuan saat terkunci tidak menjalankan aksi VenOS. Kunci terbuka tanpa PIN pada uji ini, sehingga autentikasi PIN tidak diuji. |

Build debug, lint dengan 0 error, dan 62 unit test lulus. Lima tes baru mencakup keputusan fokus.

Belum diverifikasi:

- Pengiriman `TYPE_WINDOWS_CHANGED` ketika Link to Windows dinonaktifkan. Uji ditunda karena Xiaomi sedang dipakai. Lanjutkan saat perangkat tersedia dan pulihkan pengaturan Link to Windows setelah uji.
- Heads-up dari aplikasi selain WhatsApp
- Panel yang ditarik dari heads-up dalam 300 ms pertama
- Video fullscreen dan aplikasi immersive selain halaman uji
- OneKeyClean dan jalur SIGKILL, yang tidak berubah

Pratinjau WhatsApp generik tanpa pengirim atau isi muncul pada waktu yang berdekatan dengan hilangnya zona. Belum ada bukti bahwa kedua gejala berasal dari jalur yang sama.
