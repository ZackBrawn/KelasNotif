USE db_kelasnotif;

INSERT INTO courses (id, nama_matkul, dosen, semester) VALUES
    (1, 'Pemrograman Mobile', 'Budi Santoso, M.Kom.', 4),
    (2, 'Basis Data', 'Siti Aminah, M.T.', 3),
    (3, 'Pemrograman Web', 'Andi Wijaya, S.Kom.', 4);

INSERT INTO categories (id, nama) VALUES
    (1, 'Kuis'),
    (2, 'Laporan'),
    (3, 'Ujian'),
    (4, 'Proyek');

INSERT INTO schedules (id, course_id, hari, jam_mulai, ruang) VALUES
    (1, 1, WEEKDAY(NOW()) + 1, '08:00:00', 'Lab Mobile'),
    (2, 2, WEEKDAY(NOW()) + 1, '10:00:00', '201'),
    (3, 3, WEEKDAY(NOW()) + 2, '13:00:00', 'Lab Komputer');

INSERT INTO tasks (id, judul, deskripsi, deadline, status, course_id, category_id) VALUES
    (1, 'Membuat prototipe aplikasi', 'Rancang alur layar utama dan navigasi.', NOW() + INTERVAL 1 DAY, 'proses', 1, 4),
    (2, 'Latihan normalisasi ERD', NULL, NOW() + INTERVAL 2 DAY, 'belum', 2, 1),
    (3, 'Laporan tugas besar', 'Laporan akhir praktikum pemrograman web.', NOW() + INTERVAL 3 DAY, 'belum', 3, 2),
    (4, 'Kuis pertemuan 5', NULL, NOW() - INTERVAL 2 DAY, 'belum', 2, 1),
    (5, 'Tugas dasar layout', 'Latihan membuat layout halaman.', NOW() - INTERVAL 7 DAY, 'selesai', 3, 2);
