# Aturan saat membuka aplikasi

Beberapa aplikasi menolak berjalan dalam kondisi tertentu. Untuk aplikasi seperti itu, VenOS mengubah setelan sistem sesaat sebelum membukanya, lalu mengembalikan setelan itu saat pengguna kembali ke Home VenOS. Semua aturan ada di `AppLauncher` (`app/src/main/java/com/vendsar/venos/launcher/AppLauncher.kt`).

| Aturan | Daftar paket | Yang diubah | Kapan dikembalikan |
|---|---|---|---|
| Bank | `BankingPackages` | Layanan Accessibility VenOS dijeda | Saat kembali ke Home |
| Absensi | `AttendancePackages` | Opsi developer dimatikan; USB dan wireless debugging tetap hidup | Saat kembali ke Home |

Aturan hanya berlaku jika aplikasi dibuka dari VenOS (Home, laci, atau Entertainment Mode). Jika aplikasi dibuka dari Recents, notifikasi, atau tautan, setelan tidak diubah.

## Menambah aplikasi ke aturan yang sudah ada

Cukup tambahkan nama paketnya ke daftar. Tidak perlu tes baru.

1. Cari nama paketnya. Buka aplikasi itu di HP, lalu jalankan:

   ```bash
   adb shell dumpsys activity activities | grep topResumedActivity
   ```

   Bagian sebelum `/` adalah nama paketnya. Cara lain: jalankan `adb shell pm list packages | grep <kata>`, atau ambil nilai `id=` dari URL Play Store.

2. Tambahkan nama paket itu ke daftar di `AppLauncher.kt`:

   ```kotlin
   internal val AttendancePackages = setOf("com.kiselindonesia.marissa", "com.contoh.absensi")
   ```

3. Pasang dengan `bash scripts/install-debug.sh`. Buka aplikasinya dari VenOS dengan jari, lalu tekan Home. Pada aturan Absensi, `adb shell settings get global development_settings_enabled` harus bernilai `0` selama aplikasi terbuka dan `1` setelah kembali ke Home.

4. Catat perubahannya di `DEVELOPMENT_STATUS.md` dan `CHANGELOG.md`.

## Membuat aturan baru

Sebelum menulis kode, ubah setelannya dulu secara manual lewat `adb shell settings put global|secure <kunci> <nilai>`. Buka aplikasinya, lalu pastikan dua hal: aplikasi tidak lagi menolak, dan perubahan itu tidak menimbulkan efek samping, misalnya memutus ADB. Jika setelan itu mungkin memutus ADB, jalankan perubahannya di HP lewat `nohup` dengan pemulihan otomatis setelah beberapa detik.

Setelah itu, kode baru ditambahkan di enam tempat. Contoh di bawah memakai aturan Absensi.

### 1. Daftar paket dan pengecek

Tambahkan keduanya di `AppLauncher.kt`:

```kotlin
internal val AttendancePackages = setOf("com.kiselindonesia.marissa")

internal fun LauncherApp.needsAttendancePause() = component.packageName in AttendancePackages
```

### 2. Antarmuka aksi (file baru)

`AppLauncher` tidak memanggil `Settings` secara langsung, karena tes JVM tidak bisa menjalankan kelas Android. Bungkus aksinya dalam antarmuka, seperti di `launcher/DeveloperMode.kt`:

```kotlin
internal interface DeveloperMode {
    fun hide(): Boolean      // ubah setelan; false jika gagal
    fun isHidden(): Boolean  // apakah VenOS yang mengubahnya
    fun restore(): Boolean   // kembalikan setelan
    fun hideFailed()
    fun restoreFailed()
}
```

Implementasinya (`SettingsDeveloperMode`) menulis lewat `Settings.Global` dengan izin `WRITE_SECURE_SETTINGS`, dengan dua aturan:

- Simpan penanda ke preferensi **sebelum** mengubah setelan. Dengan begitu, setelan tetap dikembalikan di Home meskipun VenOS mati selama aplikasi terbuka.
- Jangan mengubah apa pun jika setelan sudah dalam kondisi yang diminta. Pilihan pengguna tidak boleh tertimpa.

### 3. Parameter konstruktor `AppLauncher`

```kotlin
internal class AppLauncher<A : Any>(
    ...
    private val needsBankingPause: (A) -> Boolean,
    private val needsAttendancePause: (A) -> Boolean,
    private val developerMode: DeveloperMode,
    private val pause: suspend (Long) -> Unit = { delay(it) },
)
```

Pengecek diterima sebagai lambda `(A) -> Boolean`. `AppLauncher` bersifat generik agar bisa dites tanpa `LauncherApp`.

### 4. Cabang di `launch()`

```kotlin
fun launch(app: A): Boolean {
    if (busy) return false
    if (needsBankingPause(app)) { ... }
    if (needsAttendancePause(app)) return openWithoutDeveloperMode(app)
    return opener.open(app)
}

private fun openWithoutDeveloperMode(app: A): Boolean {
    if (!developerMode.hide()) developerMode.hideFailed()
    waitingForDeparture = true
    val opened = opener.open(app)
    if (!opened) {
        waitingForDeparture = false
        restoreDeveloperMode()
    }
    return opened
}

private fun restoreDeveloperMode() {
    if (developerMode.isHidden() && !developerMode.restore()) developerMode.restoreFailed()
}
```

- `waitingForDeparture = true` wajib. Tanpa itu, `follow()` langsung mengembalikan setelan, karena VenOS masih di depan saat aplikasi baru mulai dibuka.
- Urutan cabang menentukan prioritas. Aplikasi yang terdaftar di dua daftar hanya terkena aturan yang dicek lebih dulu, dan aturan Bank selalu pertama.

### 5. Pemulihan di `follow()`

`LauncherShell` memanggil `follow()` setiap kali VenOS kembali tampil. Pemulihan diletakkan setelah pengecekan Home, fokus, dan layar terpisah:

```kotlin
if (!window.resumed || !window.focused || !onHome || starting || waitingForDeparture || window.multiWindow) {
    return
}
if (navigation.isPaused() && !navigation.resume()) navigation.resumeFailed()
restoreDeveloperMode()
```

### 6. Sambungan di `MainActivity`

Isi parameter baru di blok `appLauncher` dan tambahkan import-nya:

```kotlin
needsAttendancePause = { it.needsAttendancePause() },
developerMode = SettingsDeveloperMode(
    this,
    notifyHideFailed = { Toast.makeText(this, R.string.developer_mode_hide_failed, Toast.LENGTH_LONG).show() },
    notifyRestoreFailed = { Toast.makeText(this, R.string.developer_mode_restore_failed, Toast.LENGTH_LONG).show() },
),
```

Teks pesan gagal disimpan di `values/`, `values-en/`, dan `values-in/`, misalnya `developer_mode_strings.xml`.

### Tes

`AppLauncherTest` tidak bisa dikompilasi sampai parameter baru diisi.

- Buat fake yang mengimplementasikan antarmuka aksi dan mencatat setiap panggilan ke `events`, seperti kelas `Developer`.
- Isi parameter baru di fungsi `launcher()` dan di setiap pemanggilan konstruktor yang memakai urutan argumen. Sisipkan argumennya sebelum lambda `pause`.
- Uji empat hal:
  - aplikasi terbuka dengan setelan berubah;
  - setelan kembali di Home setelah `leftLauncher()`;
  - setelan langsung kembali jika aplikasi gagal dibuka;
  - kegagalan mengubah setelan dilaporkan.

### Verifikasi

1. Jalankan `./gradlew testDebugUnitTest lintDebug`.
2. Pasang dengan `bash scripts/install-debug.sh`.
3. Pantau setelannya dengan `adb shell settings get ...` selama aplikasi dibuka dan ditutup dengan jari.
4. Setelah itu, pastikan `adb logcat -s VenOSNav` menunjukkan `verify installed=2 ready=2`.
5. Catat perubahannya di `DEVELOPMENT_STATUS.md` dan `CHANGELOG.md`. Karena `MainActivity` ikut berubah, tambahkan juga baris log di `MAINACTIVITY_SPLIT.md`.
