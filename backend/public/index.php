<?php
declare(strict_types=1);

// KelasNotif REST API (PHP + PDO MySQL). Satu file router, dijalankan dengan:
//   php -S 127.0.0.1:8000 -t backend/public backend/public/index.php

ini_set('display_errors', '0');
date_default_timezone_set('Asia/Jakarta');
header('Content-Type: application/json; charset=utf-8');
header('Access-Control-Allow-Origin: *');
header('Access-Control-Allow-Methods: GET, POST, PUT, DELETE, OPTIONS');
header('Access-Control-Allow-Headers: Content-Type, Accept');

if ($_SERVER['REQUEST_METHOD'] === 'OPTIONS') {
    http_response_code(204);
    exit;
}

final class ApiError extends Exception
{
    public function __construct(string $message, public readonly int $status = 400)
    {
        parent::__construct($message);
    }
}

function db(): PDO
{
    static $pdo = null;
    if ($pdo === null) {
        $host = getenv('DB_HOST') ?: '127.0.0.1';
        $port = getenv('DB_PORT') ?: '3306';
        $name = getenv('DB_NAME') ?: 'db_kelasnotif';
        $user = getenv('DB_USER') ?: 'root';
        $pass = getenv('DB_PASS') ?: '';
        $pdo = new PDO(
            "mysql:host={$host};port={$port};dbname={$name};charset=utf8mb4",
            $user,
            $pass,
            [
                PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
                PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
                PDO::ATTR_EMULATE_PREPARES => false,
            ]
        );
        $pdo->exec("SET time_zone = '+07:00'");
    }
    return $pdo;
}

function ok(array $payload, int $status = 200): never
{
    http_response_code($status);
    echo json_encode($payload, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    exit;
}

function body(): array
{
    $raw = file_get_contents('php://input');
    if ($raw === false || trim($raw) === '') {
        return [];
    }
    $data = json_decode($raw, true);
    if (!is_array($data)) {
        throw new ApiError('Body JSON tidak valid.', 400);
    }
    return $data;
}

function str_field(array $data, string $key, int $max, bool $required): ?string
{
    $value = $data[$key] ?? null;
    if ($value === null) {
        if ($required) {
            throw new ApiError("Field {$key} wajib diisi.");
        }
        return null;
    }
    if (!is_string($value)) {
        throw new ApiError("Field {$key} harus berupa teks.");
    }
    $value = trim($value);
    if ($value === '') {
        if ($required) {
            throw new ApiError("Field {$key} wajib diisi.");
        }
        return null;
    }
    if (mb_strlen($value) > $max) {
        throw new ApiError("Field {$key} maksimal {$max} karakter.");
    }
    return $value;
}

function int_field(array $data, string $key, bool $required, ?int $min = null, ?int $max = null): ?int
{
    $value = $data[$key] ?? null;
    if ($value === null || $value === '') {
        if ($required) {
            throw new ApiError("Field {$key} wajib diisi.");
        }
        return null;
    }
    if (is_int($value)) {
        $int = $value;
    } elseif (is_string($value) && preg_match('/^\d+$/', trim($value))) {
        $int = (int) trim($value);
    } else {
        throw new ApiError("Field {$key} harus berupa angka bulat.");
    }
    if (($min !== null && $int < $min) || ($max !== null && $int > $max)) {
        throw new ApiError("Field {$key} di luar rentang yang diizinkan.");
    }
    return $int;
}

function normalize_time(string $value): string
{
    $value = trim($value);
    if (preg_match('/^([01]\d|2[0-3]):([0-5]\d)(?::([0-5]\d))?$/', $value, $m)) {
        return sprintf('%02d:%02d:%02d', (int) $m[1], (int) $m[2], (int) ($m[3] ?? 0));
    }
    throw new ApiError('Format jam_mulai harus HH:MM atau HH:MM:SS.');
}

function normalize_deadline(string $value): string
{
    $value = trim($value);
    foreach (['Y-m-d H:i:s', 'Y-m-d H:i', 'Y-m-d\TH:i:s', 'Y-m-d\TH:i'] as $format) {
        $dt = DateTimeImmutable::createFromFormat('!' . $format, $value);
        if ($dt !== false && $dt->format($format) === $value) {
            return $dt->format('Y-m-d H:i:s');
        }
    }
    throw new ApiError('Format deadline harus YYYY-MM-DD HH:MM:SS.');
}

function day_number(mixed $value): int
{
    $names = ['senin' => 1, 'selasa' => 2, 'rabu' => 3, 'kamis' => 4, 'jumat' => 5, 'sabtu' => 6, 'minggu' => 7];
    if (is_int($value) || (is_string($value) && preg_match('/^[1-7]$/', trim($value)))) {
        return (int) $value;
    }
    if (is_string($value)) {
        $key = strtolower(trim($value));
        if (isset($names[$key])) {
            return $names[$key];
        }
    }
    throw new ApiError('Field hari harus 1-7 (1=Senin ... 7=Minggu).');
}

const TASK_SELECT = "SELECT t.id, t.judul, t.deskripsi, t.deadline, t.status, t.course_id, t.category_id,
        c.nama_matkul, k.nama AS nama_kategori,
        (t.deadline < NOW() AND t.status <> 'selesai') AS is_overdue
    FROM tasks t
    JOIN courses c ON c.id = t.course_id
    JOIN categories k ON k.id = t.category_id";

function task_row(array $row): array
{
    return [
        'id' => (int) $row['id'],
        'judul' => $row['judul'],
        'deskripsi' => $row['deskripsi'],
        'deadline' => $row['deadline'],
        'status' => $row['status'],
        'course_id' => (int) $row['course_id'],
        'category_id' => (int) $row['category_id'],
        'nama_matkul' => $row['nama_matkul'],
        'nama_kategori' => $row['nama_kategori'],
        'is_overdue' => (bool) $row['is_overdue'],
    ];
}

function find_task(int $id): array
{
    $stmt = db()->prepare(TASK_SELECT . ' WHERE t.id = ?');
    $stmt->execute([$id]);
    $row = $stmt->fetch();
    if (!$row) {
        throw new ApiError('Tugas tidak ditemukan.', 404);
    }
    return task_row($row);
}

const SCHEDULE_SELECT = "SELECT s.id, s.course_id, s.hari, s.jam_mulai, s.ruang, c.nama_matkul, c.dosen
    FROM schedules s
    JOIN courses c ON c.id = s.course_id";

function schedule_row(array $row): array
{
    return [
        'id' => (int) $row['id'],
        'course_id' => (int) $row['course_id'],
        'hari' => (int) $row['hari'],
        'jam_mulai' => $row['jam_mulai'],
        'ruang' => $row['ruang'],
        'nama_matkul' => $row['nama_matkul'],
        'dosen' => $row['dosen'],
    ];
}

function find_schedule(int $id): array
{
    $stmt = db()->prepare(SCHEDULE_SELECT . ' WHERE s.id = ?');
    $stmt->execute([$id]);
    $row = $stmt->fetch();
    if (!$row) {
        throw new ApiError('Jadwal tidak ditemukan.', 404);
    }
    return schedule_row($row);
}

function course_row(array $row): array
{
    return [
        'id' => (int) $row['id'],
        'nama_matkul' => $row['nama_matkul'],
        'dosen' => $row['dosen'],
        'semester' => $row['semester'] === null ? null : (int) $row['semester'],
    ];
}

function require_course(int $id): void
{
    $stmt = db()->prepare('SELECT id FROM courses WHERE id = ?');
    $stmt->execute([$id]);
    if (!$stmt->fetch()) {
        throw new ApiError('Mata kuliah tidak ditemukan.', 404);
    }
}

function require_category(int $id): void
{
    $stmt = db()->prepare('SELECT id FROM categories WHERE id = ?');
    $stmt->execute([$id]);
    if (!$stmt->fetch()) {
        throw new ApiError('Kategori tidak ditemukan.', 404);
    }
}

function constraint_error(PDOException $e, string $fallback): never
{
    if ($e->getCode() === '23000') {
        throw new ApiError($fallback, 409);
    }
    throw $e;
}

// ---------- Courses ----------

function list_courses(): never
{
    $rows = db()->query('SELECT id, nama_matkul, dosen, semester FROM courses ORDER BY nama_matkul, id')->fetchAll();
    ok(['data' => array_map('course_row', $rows)]);
}

function save_course(?int $id): never
{
    $data = body();
    $nama = str_field($data, 'nama_matkul', 100, true);
    $dosen = str_field($data, 'dosen', 100, false);
    $semester = int_field($data, 'semester', false, 1, 14);
    $isNew = $id === null;
    if ($isNew) {
        $stmt = db()->prepare('INSERT INTO courses (nama_matkul, dosen, semester) VALUES (?, ?, ?)');
        $stmt->execute([$nama, $dosen, $semester]);
        $id = (int) db()->lastInsertId();
        $status = 201;
    } else {
        $stmt = db()->prepare('UPDATE courses SET nama_matkul = ?, dosen = ?, semester = ? WHERE id = ?');
        $stmt->execute([$nama, $dosen, $semester, $id]);
        if ($stmt->rowCount() === 0) {
            require_course($id);
        }
        $status = 200;
    }
    $stmt = db()->prepare('SELECT id, nama_matkul, dosen, semester FROM courses WHERE id = ?');
    $stmt->execute([$id]);
    ok(['data' => course_row($stmt->fetch()), 'message' => 'Matkul tersimpan.'], $status);
}

function delete_course(int $id): never
{
    require_course($id);
    try {
        $stmt = db()->prepare('DELETE FROM courses WHERE id = ?');
        $stmt->execute([$id]);
    } catch (PDOException $e) {
        constraint_error($e, 'Matkul masih punya tugas. Hapus tugas terkait dulu.');
    }
    ok(['message' => 'Matkul dihapus.']);
}

// ---------- Categories ----------

function list_categories(): never
{
    $rows = db()->query('SELECT id, nama FROM categories ORDER BY nama, id')->fetchAll();
    ok(['data' => array_map(fn ($r) => ['id' => (int) $r['id'], 'nama' => $r['nama']], $rows)]);
}

function save_category(?int $id): never
{
    $data = body();
    $nama = str_field($data, 'nama', 50, true);
    try {
        if ($id === null) {
            $stmt = db()->prepare('INSERT INTO categories (nama) VALUES (?)');
            $stmt->execute([$nama]);
            $id = (int) db()->lastInsertId();
            $status = 201;
        } else {
            $stmt = db()->prepare('UPDATE categories SET nama = ? WHERE id = ?');
            $stmt->execute([$nama, $id]);
            if ($stmt->rowCount() === 0) {
                require_category($id);
            }
            $status = 200;
        }
    } catch (PDOException $e) {
        constraint_error($e, 'Kategori dengan nama itu sudah ada.');
    }
    ok(['data' => ['id' => $id, 'nama' => $nama]], $status);
}

function delete_category(int $id): never
{
    require_category($id);
    try {
        $stmt = db()->prepare('DELETE FROM categories WHERE id = ?');
        $stmt->execute([$id]);
    } catch (PDOException $e) {
        constraint_error($e, 'Kategori masih dipakai tugas. Hapus tugas terkait dulu.');
    }
    ok(['message' => 'Kategori dihapus.']);
}

// ---------- Tasks ----------

function list_tasks(): never
{
    $where = [];
    $params = [];
    if (isset($_GET['course_id']) && $_GET['course_id'] !== '') {
        $where[] = 't.course_id = ?';
        $params[] = int_field($_GET, 'course_id', true, 1);
    }
    if (isset($_GET['category_id']) && $_GET['category_id'] !== '') {
        $where[] = 't.category_id = ?';
        $params[] = int_field($_GET, 'category_id', true, 1);
    }
    if (isset($_GET['status']) && $_GET['status'] !== '') {
        $status = (string) $_GET['status'];
        if (!in_array($status, ['belum', 'proses', 'selesai'], true)) {
            throw new ApiError('Status harus belum, proses, atau selesai.');
        }
        $where[] = 't.status = ?';
        $params[] = $status;
    }
    $sql = TASK_SELECT . ($where ? ' WHERE ' . implode(' AND ', $where) : '') . ' ORDER BY t.deadline ASC, t.id ASC';
    $stmt = db()->prepare($sql);
    $stmt->execute($params);
    ok(['data' => array_map('task_row', $stmt->fetchAll())]);
}

function save_task(?int $id): never
{
    $data = body();
    $judul = str_field($data, 'judul', 150, true);
    $deskripsi = str_field($data, 'deskripsi', 5000, false);
    $deadline = normalize_deadline((string) ($data['deadline'] ?? ''));
    $status = $data['status'] ?? 'belum';
    if (!in_array($status, ['belum', 'proses', 'selesai'], true)) {
        throw new ApiError('Status harus belum, proses, atau selesai.');
    }
    $courseId = int_field($data, 'course_id', true, 1);
    $categoryId = int_field($data, 'category_id', true, 1);
    require_course($courseId);
    require_category($categoryId);
    if ($id === null) {
        $stmt = db()->prepare('INSERT INTO tasks (judul, deskripsi, deadline, status, course_id, category_id) VALUES (?, ?, ?, ?, ?, ?)');
        $stmt->execute([$judul, $deskripsi, $deadline, $status, $courseId, $categoryId]);
        $id = (int) db()->lastInsertId();
        $statusCode = 201;
    } else {
        $stmt = db()->prepare('UPDATE tasks SET judul = ?, deskripsi = ?, deadline = ?, status = ?, course_id = ?, category_id = ? WHERE id = ?');
        $stmt->execute([$judul, $deskripsi, $deadline, $status, $courseId, $categoryId, $id]);
        if ($stmt->rowCount() === 0) {
            find_task($id);
        }
        $statusCode = 200;
    }
    ok(['data' => find_task($id), 'message' => 'Tugas tersimpan.'], $statusCode);
}

function delete_task(int $id): never
{
    find_task($id);
    $stmt = db()->prepare('DELETE FROM tasks WHERE id = ?');
    $stmt->execute([$id]);
    ok(['message' => 'Tugas dihapus.']);
}

// ---------- Schedules ----------

function list_schedules(): never
{
    $rows = db()->query(SCHEDULE_SELECT . ' ORDER BY s.hari ASC, s.jam_mulai ASC, s.id ASC')->fetchAll();
    ok(['data' => array_map('schedule_row', $rows)]);
}

function save_schedule(?int $id): never
{
    $data = body();
    $courseId = int_field($data, 'course_id', true, 1);
    $hari = day_number($data['hari'] ?? null);
    $jam = normalize_time((string) ($data['jam_mulai'] ?? ''));
    $ruang = str_field($data, 'ruang', 50, false);
    require_course($courseId);
    if ($id === null) {
        $stmt = db()->prepare('INSERT INTO schedules (course_id, hari, jam_mulai, ruang) VALUES (?, ?, ?, ?)');
        $stmt->execute([$courseId, $hari, $jam, $ruang]);
        $id = (int) db()->lastInsertId();
        $statusCode = 201;
    } else {
        $stmt = db()->prepare('UPDATE schedules SET course_id = ?, hari = ?, jam_mulai = ?, ruang = ? WHERE id = ?');
        $stmt->execute([$courseId, $hari, $jam, $ruang, $id]);
        if ($stmt->rowCount() === 0) {
            find_schedule($id);
        }
        $statusCode = 200;
    }
    ok(['data' => find_schedule($id), 'message' => 'Jadwal tersimpan.'], $statusCode);
}

function delete_schedule(int $id): never
{
    find_schedule($id);
    $stmt = db()->prepare('DELETE FROM schedules WHERE id = ?');
    $stmt->execute([$id]);
    ok(['message' => 'Jadwal dihapus.']);
}

function import_schedules_csv(): never
{
    $data = body();
    $csv = is_string($data['csv'] ?? null) ? $data['csv'] : '';
    $csv = preg_replace('/^\xEF\xBB\xBF/', '', $csv);
    $lines = preg_split('/\r\n|\n|\r/', trim($csv));
    if (!$lines || (count($lines) === 1 && trim($lines[0]) === '')) {
        throw new ApiError('CSV kosong.');
    }
    $rows = array_map('str_getcsv', $lines);
    $header = array_map(fn ($h) => strtolower(trim((string) $h)), $rows[0]);
    $hasHeader = in_array('hari', $header, true) || in_array('nama_matkul', $header, true) || in_array('course_id', $header, true) || in_array('jam_mulai', $header, true);
    $col = function (string $name) use ($hasHeader, $header): ?int {
        if (!$hasHeader) {
            return null;
        }
        $idx = array_search($name, $header, true);
        return $idx === false ? null : $idx;
    };
    if (!$hasHeader) {
        $header = ['nama_matkul', 'hari', 'jam_mulai', 'ruang'];
        $col = fn (string $name) => array_search($name, $header, true);
    }
    $dataRows = $hasHeader ? array_slice($rows, 1) : $rows;
    $pdo = db();
    $pdo->beginTransaction();
    $imported = 0;
    $courses = [];
    foreach ($pdo->query('SELECT id, nama_matkul FROM courses')->fetchAll() as $c) {
        $courses[strtolower(trim($c['nama_matkul']))] = (int) $c['id'];
    }
    try {
        foreach ($dataRows as $lineNo => $r) {
            if (count(array_filter($r, fn ($v) => trim((string) $v) !== '')) === 0) {
                continue;
            }
            $get = function (string $name) use ($col, $r): string {
                $idx = $col($name);
                return ($idx !== null && $idx !== false && isset($r[$idx])) ? trim((string) $r[$idx]) : '';
            };
            try {
                $courseIdCol = $get('course_id');
                $namaCol = $get('nama_matkul');
                if ($courseIdCol !== '' && ctype_digit($courseIdCol)) {
                    $courseId = (int) $courseIdCol;
                    require_course($courseId);
                } elseif ($namaCol !== '') {
                    $key = strtolower($namaCol);
                    if (!isset($courses[$key])) {
                        $ins = $pdo->prepare('INSERT INTO courses (nama_matkul) VALUES (?)');
                        $ins->execute([$namaCol]);
                        $courses[$key] = (int) $pdo->lastInsertId();
                    }
                    $courseId = $courses[$key];
                } else {
                    throw new ApiError('course_id atau nama_matkul wajib diisi.');
                }
                $hari = day_number($get('hari'));
                $jam = normalize_time($get('jam_mulai'));
            } catch (ApiError $e) {
                throw new ApiError('Baris ' . ($lineNo + ($hasHeader ? 2 : 1)) . ': ' . $e->getMessage());
            }
            $ruang = $get('ruang');
            $ins = $pdo->prepare('INSERT INTO schedules (course_id, hari, jam_mulai, ruang) VALUES (?, ?, ?, ?)');
            $ins->execute([$courseId, $hari, $jam, $ruang === '' ? null : $ruang]);
            $imported++;
        }
        $pdo->commit();
    } catch (Throwable $e) {
        $pdo->rollBack();
        throw $e;
    }
    ok(['message' => "Berhasil mengimpor {$imported} jadwal."]);
}

// ---------- Summary ----------

function summary(): never
{
    $pdo = db();
    $counts = ['belum' => 0, 'proses' => 0, 'selesai' => 0];
    foreach ($pdo->query('SELECT status, COUNT(*) AS n FROM tasks GROUP BY status')->fetchAll() as $r) {
        $counts[$r['status']] = (int) $r['n'];
    }
    $overdue = (int) $pdo->query("SELECT COUNT(*) FROM tasks WHERE deadline < NOW() AND status <> 'selesai'")->fetchColumn();
    $stmt = $pdo->query(TASK_SELECT . " WHERE t.status <> 'selesai' AND t.deadline >= NOW() AND t.deadline <= NOW() + INTERVAL 3 DAY ORDER BY t.deadline ASC, t.id ASC");
    $upcoming = array_map('task_row', $stmt->fetchAll());
    $day = (int) date('N');
    $stmt = $pdo->prepare(SCHEDULE_SELECT . ' WHERE s.hari = ? ORDER BY s.jam_mulai ASC, s.id ASC');
    $stmt->execute([$day]);
    $today = array_map('schedule_row', $stmt->fetchAll());
    ok(['data' => [
        'counts' => $counts,
        'overdue' => $overdue,
        'upcoming_3_days' => $upcoming,
        'today_schedules' => $today,
    ]]);
}

// ---------- Router ----------

try {
    $method = $_SERVER['REQUEST_METHOD'];
    $path = parse_url($_SERVER['REQUEST_URI'], PHP_URL_PATH) ?: '/';
    $path = rtrim($path, '/') ?: '/';

    if ($path === '/' || $path === '/health') {
        ok(['message' => 'KelasNotif API', 'status' => 'ok']);
    }

    $id = null;
    if (preg_match('#^/api/(courses|categories|tasks|schedules)/(\d+)$#', $path, $m)) {
        $resource = $m[1];
        $id = (int) $m[2];
    } elseif (preg_match('#^/api/(courses|categories|tasks|schedules|summary)$#', $path, $m)) {
        $resource = $m[1];
    } elseif ($path === '/api/schedules/import-csv') {
        $resource = 'import-csv';
    } else {
        throw new ApiError('Endpoint tidak ditemukan.', 404);
    }

    if ($method === 'GET') {
        match (true) {
            $resource === 'summary' && $id === null => summary(),
            $resource === 'courses' && $id === null => list_courses(),
            $resource === 'categories' && $id === null => list_categories(),
            $resource === 'tasks' && $id === null => list_tasks(),
            $resource === 'schedules' && $id === null => list_schedules(),
            default => throw new ApiError('Metode tidak diizinkan.', 405),
        };
    } elseif ($method === 'POST') {
        match (true) {
            $resource === 'courses' && $id === null => save_course(null),
            $resource === 'categories' && $id === null => save_category(null),
            $resource === 'tasks' && $id === null => save_task(null),
            $resource === 'schedules' && $id === null => save_schedule(null),
            $resource === 'import-csv' => import_schedules_csv(),
            default => throw new ApiError('Metode tidak diizinkan.', 405),
        };
    } elseif ($method === 'PUT') {
        if ($id === null) {
            throw new ApiError('Metode tidak diizinkan.', 405);
        }
        match ($resource) {
            'courses' => save_course($id),
            'categories' => save_category($id),
            'tasks' => save_task($id),
            'schedules' => save_schedule($id),
            default => throw new ApiError('Metode tidak diizinkan.', 405),
        };
    } elseif ($method === 'DELETE') {
        if ($id === null) {
            throw new ApiError('Metode tidak diizinkan.', 405);
        }
        match ($resource) {
            'courses' => delete_course($id),
            'categories' => delete_category($id),
            'tasks' => delete_task($id),
            'schedules' => delete_schedule($id),
            default => throw new ApiError('Metode tidak diizinkan.', 405),
        };
    } else {
        throw new ApiError('Metode tidak diizinkan.', 405);
    }
} catch (ApiError $e) {
    ok(['message' => $e->getMessage()], $e->status);
} catch (PDOException $e) {
    error_log('DB error: ' . $e->getMessage());
    ok(['message' => 'Terjadi kesalahan database.'], 500);
} catch (Throwable $e) {
    error_log('Server error: ' . $e->getMessage());
    ok(['message' => 'Terjadi kesalahan server.'], 500);
}
