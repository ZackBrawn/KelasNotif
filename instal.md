# Panduan Instalasi Pertama Kali (setelah clone dari GitHub)

Panduan ini untuk Windows 10/11 64-bit. Setelah clone, folder belum punya `local.properties`, APK, database, maupun data MariaDB — semuanya dibuat di langkah berikut.

> Catatan: file `local.properties`, `build/`, `.gradle/`, `.kotlin/`, dan `*.apk` ada di `.gitignore`, jadi tidak ikut dari GitHub. Script `run-db.bat` dan `run-api.bat` memakai path tool portabel di `D:\kn-tools`; kalau lokasi tool di komputermu lain, ubah path di script itu atau pakai perintah manual di bawah.

## 1. Prasyarat

| Kebutuhan | Versi yang dipakai/diuji | Unduhan |
| --- | --- | --- |
| JDK | 17 (Temurin) | https://adoptium.net/temurin/releases/?version=17 |
| Gradle | 8.11.1 (minimal 8.9 untuk AGP 8.7.3) | https://services.gradle.org/distributions/gradle-8.11.1-bin.zip |
| Android SDK Command-line Tools | terbaru | https://developer.android.com/studio#command-tools |
| Platform Tools (adb) | terbaru | https://developer.android.com/tools/releases/platform-tools |
| PHP | 8.1+ (diuji 8.4 NTS x64) dengan `pdo_mysql` dan `mbstring` | https://windows.php.net/download/ |
| MySQL / MariaDB | MariaDB 11.4 (diuji) atau MySQL 8 / XAMPP / Laragon | https://mariadb.org/download/ |
| Git | terbaru | https://git-scm.com/download/win |

Opsional: HP Android 8.0+ (minSdk 26) dengan **Opsi pengembang → Debugging USB** aktif dan kabel data.

Ekstrak tool ke folder tanpa spasi, mis. `D:\kn-tools` dengan struktur:

```
D:\kn-tools\
  jdk17\jdk-17.x.x\bin\java.exe
  gradle\gradle-8.11.1\bin\gradle.bat
  android-sdk\
  php\php.exe
  php\php.ini
  platform-tools\platform-tools\adb.exe
  mariadb\mariadb-11.4.5-winx64\bin\...
```

## 2. Clone repository

```bat
git clone <URL-REPO-GITHUB> KelasNotif
cd KelasNotif
```

## 3. Siapkan Android SDK

1. Ekstrak `commandlinetools-win-*.zip` ke `D:\kn-tools\android-sdk\cmdline-tools\latest` (di dalamnya harus ada `bin\sdkmanager.bat`).
2. Set environment untuk jendela command prompt saat ini, lalu terima lisensi dan pasang paket yang dibutuhkan:

```bat
set JAVA_HOME=D:\kn-tools\jdk17\jdk-17.0.21.1+2
set ANDROID_HOME=D:\kn-tools\android-sdk
set ANDROID_SDK_ROOT=%ANDROID_HOME%

%ANDROID_HOME%\cmdline-tools\latest\bin\sdkmanager.bat --licenses
%ANDROID_HOME%\cmdline-tools\latest\bin\sdkmanager.bat "platforms;android-35" "build-tools;35.0.0" "build-tools;34.0.0" "platform-tools"
```

3. Buat `local.properties` di root project (tidak ikut git, wajib dibuat manual):

```properties
sdk.dir=D\:\\kn-tools\\android-sdk
```

Ganti path sesuai lokasi SDK-mu (contoh lain: `sdk.dir=C\:\\Android\\Sdk`).

## 4. Siapkan database MySQL/MariaDB

Jalankan MySQL/MariaDB di `127.0.0.1:3306`, lalu impor skema dan data contoh dari root project:

```bat
mysql -h 127.0.0.1 -P 3306 -u root < backend\database\schema.sql
mysql -h 127.0.0.1 -P 3306 -u root < backend\database\seed.sql
```

- `schema.sql` membuat database `db_kelasnotif` dan 4 tabel: `courses`, `categories`, `schedules`, `tasks`.
- `seed.sql` opsional (data contoh). Cukup dijalankan **sekali**; jika dijalankan ulang akan gagal `Duplicate entry` karena id-nya tetap.
- Jika root memakai password atau user lain, sesuaikan dengan environment variable di langkah 5.

Pakai MariaDB portabel (seperti di mesin pengembang)? Inisialisasi data dir sekali saja, lalu jalankan:

```bat
mkdir D:\kn-tools\mariadb-data
D:\kn-tools\mariadb\mariadb-11.4.5-winx64\bin\mariadb-install-db.exe --datadir=D:\kn-tools\mariadb-data --password=""

rem jalankan server (biarkan jendela ini terbuka)
run-db.bat
```

Setelah `run-db.bat` jalan, impor memakai:

```bat
D:\kn-tools\mariadb\mariadb-11.4.5-winx64\bin\mariadb.exe -h 127.0.0.1 -P 3306 -u root < backend\database\schema.sql
D:\kn-tools\mariadb\mariadb-11.4.5-winx64\bin\mariadb.exe -h 127.0.0.1 -P 3306 -u root < backend\database\seed.sql
```

## 5. Siapkan dan jalankan backend PHP

1. Aktifkan ekstensi PHP di `php.ini` (buat `D:\kn-tools\php\php.ini` bila memakai PHP zip portabel):

```ini
extension_dir = "D:/kn-tools/php/ext"
extension = pdo_mysql
extension = mysqli
extension = mbstring
date.timezone = Asia/Jakarta
```

Cek dengan `php -m`, harus muncul `pdo_mysql` dan `mbstring`.

2. Jalankan API di jendela command prompt **terpisah** dari database:

```bat
rem opsional bila password/koneksi berbeda dari default (root, tanpa password, port 3306)
set DB_HOST=127.0.0.1
set DB_PORT=3306
set DB_NAME=db_kelasnotif
set DB_USER=root
set DB_PASS=

rem pilih salah satu:
run-api.bat
"D:\kn-tools\php\php.exe" -S 127.0.0.1:8000 -t backend\public backend\public\index.php
```

Di PowerShell gunakan `$env:DB_PASS="..."` sebagai pengganti `set`.

3. Uji dari komputer:

```bat
curl http://127.0.0.1:8000/api/summary
```

Harus membalas JSON berisi `"data":{"counts":{...}}`. Jika muncul `{"message":"Terjadi kesalahan database."}`, cek MariaDB/MySQL menyala, skema sudah diimpor, dan kredensial DB benar.

## 6. Build APK

Dari root project:

```bat
set JAVA_HOME=D:\kn-tools\jdk17\jdk-17.0.21.1+2
set ANDROID_HOME=D:\kn-tools\android-sdk
D:\kn-tools\gradle\gradle-8.11.1\bin\gradle.bat assembleDebug
```

APK ada di `app\build\outputs\apk\debug\app-debug.apk`.

Opsional: buat Gradle Wrapper agar ke depan cukup `gradlew.bat assembleDebug` (tanpa perlu Gradle global):

```bat
D:\kn-tools\gradle\gradle-8.11.1\bin\gradle.bat wrapper --gradle-version 8.11.1
```

Build pertama mengunduh dependency dari Google Maven/Maven Central (butuh internet) dan bisa memakan beberapa menit.

## 7. Instal ke HP lewat kabel USB

1. Di HP: **Setelan → Tentang ponsel → ketuk Versi build 7×** untuk mengaktifkan Opsi pengembang, lalu aktifkan **Debugging USB**.
2. Sambungkan kabel USB, pilih mode **File transfer/MTP** bila diminta, dan setujui dialog **Izinkan debugging USB** (centang "Selalu izinkan dari komputer ini").
3. Cek koneksi dan pasang APK:

```bat
set ADB=D:\kn-tools\platform-tools\platform-tools\adb.exe

%ADB% devices
rem harus muncul "<serial>  device" (bukan "unauthorized" atau "offline")

%ADB% install -r app\build\outputs\apk\debug\app-debug.apk
```

Jika gagal `INSTALL_FAILED_UPDATE_INCOMPATIBLE` (signature berbeda dari versi lama yang terpasang), hapus dulu aplikasi lama — data lokalnya ikut terhapus:

```bat
%ADB% uninstall com.kelasnotif.app
%ADB% install app\build\outputs\apk\debug\app-debug.apk
```

4. Teruskan port backend ke HP:

```bat
%ADB% reverse tcp:8000 tcp:8000
%ADB% reverse --list
```

`adb reverse` membuat `127.0.0.1:8000` di HP mengarah ke backend di komputer lewat kabel. **Ulangi `adb reverse tcp:8000 tcp:8000` setiap kali kabel dicabut-pasang atau adb di-restart.**

5. Buka aplikasi di HP (ikon **KelasNotif**), atau lewat perintah:

```bat
%ADB% shell am start -n com.kelasnotif.app/.ui.MainActivity
```

6. Izin yang perlu diaktifkan:
   - **Notifikasi** (Android 13+): pilih Izinkan saat aplikasi meminta, atau `%ADB% shell pm grant com.kelasnotif.app android.permission.POST_NOTIFICATIONS`.
   - **Alarm & pengingat** (Android 12+): Setelan → Aplikasi → KelasNotif → Alarm & pengingat, agar pengingat kelas 1 jam sebelum kelas tepat waktu.

## 8. Uji cepat

- Tab **Beranda** menampilkan jam, ringkasan, kelas hari ini, dan tugas mendesak dari data seed.
- Tab **Jadwal**: 3 kelas contoh, tombol **Matkul** untuk kelola mata kuliah, **Impor CSV**.
- Tab **Tugas**: daftar tugas, filter, tombol status/ubah/hapus, FAB tambah tugas.
- Tab **Kalender**: grid bulan dengan penanda kelas/tenggat dan agenda harian.
- Ikon **lonceng** di Beranda membuka daftar notifikasi; tombol **Tes Notifikasi Sekarang** di Beranda mengirim notifikasi uji.

Jika layar menampilkan pesan *"Tidak bisa terhubung ke server (http://127.0.0.1:8000/)..."*, berarti backend belum menyala atau `adb reverse` belum aktif.

## 9. Alternatif tanpa kabel (satu jaringan Wi-Fi)

Base URL default memakai `127.0.0.1:8000` (khusus `adb reverse`). Untuk mengakses lewat Wi-Fi/LAN:

1. Ubah `API_BASE_URL` di `app/build.gradle.kts` menjadi `http://<IP-IP-ROUTER-KOMPUTER>:8000/`.
2. Jalankan backend dengan bind ke semua interface: `php -S 0.0.0.0:8000 -t backend/public backend/public/index.php` (izinkan port 8000 di Windows Firewall).
3. Build ulang APK lalu instal ulang.

## 10. Masalah umum

| Gejala | Penyebab & solusi |
| --- | --- |
| `SDK location not found` | `local.properties` belum ada / `sdk.dir` salah. |
| Gradle gagal mengunduh komponen SDK | Jalankan `sdkmanager.bat --licenses` lalu `sdkmanager.bat` seperti langkah 3. |
| `JAVA_HOME is not set` / versi Java salah | Set `JAVA_HOME` ke folder JDK 17 (bukan folder `bin`). |
| `adb` tidak menemukan HP | Cek kabel data, mode USB, izin debugging USB; coba `adb kill-server` lalu `adb devices`. |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | Uninstall dulu `com.kelasnotif.app` (langkah 7). |
| Aplikasi bilang tidak bisa terhubung ke server | Pastikan `run-api.bat` jalan di komputer (`curl http://127.0.0.1:8000/api/summary`), lalu jalankan ulang `adb reverse tcp:8000 tcp:8000`. |
| `{"message":"Terjadi kesalahan database."}` | MySQL/MariaDB mati, `db_kelasnotif` belum diimpor, atau `DB_USER`/`DB_PASS`/`DB_PORT` salah. |
| `could not find driver` di PHP | Ekstensi `pdo_mysql` belum aktif di `php.ini`. |
| Seed gagal `Duplicate entry` | Database sudah pernah di-seed; lewati langkah seed. |
| Notifikasi kelas tidak muncul | Aktifkan izin Notifikasi dan Alarm & pengingat; beberapa merek HP juga perlu mengecualikan aplikasi dari optimasi baterai. |
