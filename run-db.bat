@echo off
rem Menjalankan MariaDB lokal (data di D:\kn-tools\mariadb-data, port 3306).
"D:\kn-tools\mariadb\mariadb-11.4.5-winx64\bin\mariadbd.exe" --datadir="D:\kn-tools\mariadb-data" --port=3306 --bind-address=127.0.0.1 --console
