# KelasNotif

Aplikasi Android (Kotlin) untuk manajemen tugas dan pengingat jadwal kuliah, dengan backend PHP + MySQL/MariaDB (`db_kelasnotif`).

## Fitur

- **Beranda**: ringkasan jumlah tugas (`belum`, `proses`, `selesai`), tugas terlambat, tugas 3 hari ke depan, jadwal kelas hari ini, tombol tes notifikasi.
- **Jadwal**: daftar kelas per hari (Senin–Minggu), tambah/ubah/hapus jadwal, impor CSV, kelola mata kuliah.
- **Tugas**: filter status/kategori/matkul, rentang tanggal, pencarian, chip `Semua / Hari ini / Minggu ini`, ubah status cepat `belum → proses → selesai`, kelola kategori.
- **Kalender**: grid bulanan dengan penanda kelas & tenggat, agenda per hari.
- **Notifikasi**: daftar pengingat aktif (terlambat, tenggat ≤ 3 hari, kelas hari ini), alarm pengingat kelas **1 jam sebelum kelas** (dijadwalkan ulang saat boot / setelah data jadwal dimuat).

## Struktur

```
app/                          Aplikasi Android (Kotlin, View + Material Components)
  src/main/java/com/kelasnotif/app/
    api/                      ApiClient (HttpURLConnection + org.json) & model
    notification/             AlarmScheduler, AlarmReceiver, BootReceiver, Notifier
    ui/                       Activity, Fragment, Adapter, Dialog
    util/DateUtil.kt          Format tanggal/jam & perhitungan alarm berikutnya
backend/
  public/index.php            REST API PHP (PDO MySQL), router satu file
  database/schema.sql         4 tabel: courses, categories, schedules, tasks
  database/seed.sql           Data contoh
run-db.bat / run-api.bat      Menjalankan MariaDB & backend di mesin ini
```

## Backend

Base URL default aplikasi: `http://127.0.0.1:8000/` (`BuildConfig.API_BASE_URL` di `app/build.gradle.kts`).

### Menjalankan di mesin ini

```bat
run-db.bat      :: MariaDB di 127.0.0.1:3306 (data: D:\kn-tools\mariadb-data)
run-api.bat     :: PHP built-in server di http://127.0.0.1:8000
```

Inisialisasi database (cukup sekali; `run-db.bat` harus sudah jalan):

```bat
cd backend\database
"D:\kn-tools\mariadb\mariadb-11.4.5-winx64\bin\mariadb.exe" -h 127.0.0.1 -u root < schema.sql
"D:\kn-tools\mariadb\mariadb-11.4.5-winx64\bin\mariadb.exe" -h 127.0.0.1 -u root < seed.sql
```

### Menjalankan dengan PHP/MySQL lain (XAMPP, Laragon, dll.)

- Impor `backend/database/schema.sql` lalu `seed.sql` ke MySQL/MariaDB.
- Arahkan document root ke `backend/public`, atau jalankan:
  `php -S 127.0.0.1:8000 -t backend/public backend/public/index.php`
- Konfigurasi koneksi lewat environment variable: `DB_HOST` (default `127.0.0.1`), `DB_PORT` (`3306`), `DB_NAME` (`db_kelasnotif`), `DB_USER` (`root`), `DB_PASS` (kosong). Ekstensi PHP: `pdo_mysql`.

### Endpoint

| Method | Path | Keterangan |
| --- | --- | --- |
| GET | `/api/summary` | `counts`, `overdue`, `upcoming_3_days`, `today_schedules` |
| GET/POST | `/api/courses` | daftar / tambah matkul |
| PUT/DELETE | `/api/courses/{id}` | ubah / hapus (ditolak 409 bila masih ada tugas) |
| GET/POST | `/api/categories` | daftar / tambah kategori (nama unik) |
| PUT/DELETE | `/api/categories/{id}` | ubah / hapus (ditolak 409 bila masih dipakai tugas) |
| GET | `/api/tasks?course_id=&category_id=&status=` | daftar tugas + `nama_matkul`, `nama_kategori`, `is_overdue` |
| POST/PUT/DELETE | `/api/tasks`, `/api/tasks/{id}` | CRUD tugas |
| GET/POST | `/api/schedules` | daftar (join matkul & dosen) / tambah jadwal |
| PUT/DELETE | `/api/schedules/{id}` | ubah / hapus jadwal |
| POST | `/api/schedules/import-csv` | body `{"csv":"..."}`; kolom `course_id` atau `nama_matkul`, `hari`, `jam_mulai`, `ruang` (header opsional) |

Format respons: `{"data": ...}` untuk data, `{"message": "..."}` untuk aksi/error. `hari`: 1=Senin … 7=Minggu. `is_overdue` = `deadline < NOW()` dan status bukan `selesai`.

## Android

### Build

Toolchain portabel di `D:\kn-tools` (JDK 17, Gradle 8.11.1, Android SDK 35, `local.properties` menunjuk ke `D:\kn-tools\android-sdk`).

```bat
set JAVA_HOME=D:\kn-tools\jdk17\jdk-17.0.21.1+2
set ANDROID_HOME=D:\kn-tools\android-sdk
D:\kn-tools\gradle\gradle-8.11.1\bin\gradle.bat assembleDebug
```

APK: `app\build\outputs\apk\debug\app-debug.apk`.

### Instal & koneksi lewat kabel USB

```bat
set ADB=D:\kn-tools\platform-tools\platform-tools\adb.exe
%ADB% devices
%ADB% install -r app\build\outputs\apk\debug\app-debug.apk
%ADB% reverse tcp:8000 tcp:8000
```

`adb reverse` meneruskan `127.0.0.1:8000` di HP ke backend di komputer, jadi HP tidak perlu satu Wi-Fi. Ulangi `adb reverse` setiap kali kabel dicabut/dipasang ulang atau adb di-restart. Jika `install` gagal karena signature berbeda dari aplikasi lama, uninstall dulu: `%ADB% uninstall com.kelasnotif.app` (data lokal aplikasi lama ikut terhapus).

## Catatan

- APK debug ditandatangani debug keystore; untuk rilis ganti signing config dan `API_BASE_URL` (mis. IP server) di `app/build.gradle.kts`.
- Backend memakai HTTP tanpa autentikasi, hanya untuk pengujian lokal.
- Beberapa perangkat membatasi notifikasi/AlarmManager; aplikasi meminta izin `POST_NOTIFICATIONS` dan menampilkan petunjuk bila izin alarm tepat waktu belum aktif.
