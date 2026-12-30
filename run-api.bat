@echo off
rem Menjalankan backend PHP di http://127.0.0.1:8000 (butuh MariaDB dari run-db.bat).
cd /d "%~dp0"
"D:\kn-tools\php\php.exe" -S 127.0.0.1:8000 -t backend\public backend\public\index.php
