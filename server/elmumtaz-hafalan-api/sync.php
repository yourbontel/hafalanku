<?php
declare(strict_types=1);

header('Content-Type: application/json; charset=utf-8');
header('Cache-Control: no-store, no-cache, must-revalidate');

function respond(int $statusCode, array $payload): void
{
    http_response_code($statusCode);
    echo json_encode($payload, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    exit;
}

$configPath = __DIR__ . '/config.php';
if (!file_exists($configPath)) {
    respond(500, [
        'ok' => false,
        'error' => 'File config.php belum dibuat. Salin config.example.php menjadi config.php dan isi kredensial MySQL.',
    ]);
}

$config = require $configPath;
$expectedToken = (string)($config['api_token'] ?? '');
if ($expectedToken === '' || strpos($expectedToken, 'GANTI_DENGAN_TOKEN') !== false) {
    respond(500, [
        'ok' => false,
        'error' => 'api_token di config.php belum diganti.',
    ]);
}

function getHeaderValue(string $headerName): string
{
    $serverKey = 'HTTP_' . strtoupper(str_replace('-', '_', $headerName));
    if (!empty($_SERVER[$serverKey])) {
        return trim((string)$_SERVER[$serverKey]);
    }
    if (function_exists('getallheaders')) {
        foreach (getallheaders() as $key => $value) {
            if (strcasecmp((string)$key, $headerName) === 0) {
                return trim((string)$value);
            }
        }
    }
    return '';
}

$providedToken = getHeaderValue('X-Api-Key');
if (!hash_equals($expectedToken, $providedToken)) {
    respond(401, [
        'ok' => false,
        'error' => 'Token API tidak valid. Pastikan Token Sinkronisasi di aplikasi sama dengan api_token di config.php.',
    ]);
}

try {
    $dsn = sprintf(
        'mysql:host=%s;port=%d;dbname=%s;charset=utf8mb4',
        $config['db_host'] ?? 'localhost',
        (int)($config['db_port'] ?? 3306),
        $config['db_name'] ?? ''
    );
    $pdo = new PDO($dsn, (string)$config['db_user'], (string)$config['db_pass'], [
        PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
        PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
        PDO::ATTR_EMULATE_PREPARES => false,
    ]);
} catch (Throwable $e) {
    respond(500, [
        'ok' => false,
        'error' => 'Gagal terhubung ke MySQL: ' . $e->getMessage(),
    ]);
}

function ensureSchema(PDO $pdo): void
{
    $pdo->exec("CREATE TABLE IF NOT EXISTS `hafalan_surah_progress` (
        `surah_number` INT NOT NULL,
        `name_latin` VARCHAR(100) NOT NULL,
        `name_arabic` VARCHAR(100) NOT NULL,
        `meaning_id` VARCHAR(150) NOT NULL,
        `total_verses` INT NOT NULL,
        `juz_start` INT NOT NULL,
        `juz_end` INT NOT NULL,
        `page_start` INT NOT NULL,
        `page_end` INT NOT NULL,
        `memorized_verses` INT NOT NULL DEFAULT 0,
        `status` VARCHAR(32) NOT NULL DEFAULT 'NOT_STARTED',
        `last_reviewed_at` BIGINT NULL DEFAULT NULL,
        `review_count` INT NOT NULL DEFAULT 0,
        `notes` TEXT NOT NULL,
        PRIMARY KEY (`surah_number`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci");

    $pdo->exec("CREATE TABLE IF NOT EXISTS `hafalan_mutun_items` (
        `id` BIGINT NOT NULL,
        `title` VARCHAR(255) NOT NULL,
        `author` VARCHAR(255) NOT NULL DEFAULT '',
        `category` VARCHAR(100) NOT NULL DEFAULT 'Umum',
        `unit_label` VARCHAR(50) NOT NULL DEFAULT 'Bait',
        `total_units` INT NOT NULL DEFAULT 1,
        `memorized_units` INT NOT NULL DEFAULT 0,
        `status` VARCHAR(32) NOT NULL DEFAULT 'NOT_STARTED',
        `last_reviewed_at` BIGINT NULL DEFAULT NULL,
        `review_count` INT NOT NULL DEFAULT 0,
        `notes` TEXT NOT NULL,
        `created_at` BIGINT NOT NULL DEFAULT 0,
        PRIMARY KEY (`id`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci");

    $pdo->exec("CREATE TABLE IF NOT EXISTS `hafalan_mutun_sections` (
        `id` BIGINT NOT NULL,
        `mutun_id` BIGINT NOT NULL,
        `order_index` INT NOT NULL DEFAULT 0,
        `title` VARCHAR(255) NOT NULL,
        `unit_range_label` VARCHAR(100) NOT NULL DEFAULT '',
        `is_completed` TINYINT(1) NOT NULL DEFAULT 0,
        `notes` TEXT NOT NULL,
        PRIMARY KEY (`id`),
        KEY `idx_mutun_id` (`mutun_id`),
        CONSTRAINT `fk_mutun_section_item`
            FOREIGN KEY (`mutun_id`) REFERENCES `hafalan_mutun_items` (`id`)
            ON DELETE CASCADE
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci");

    $pdo->exec("CREATE TABLE IF NOT EXISTS `hafalan_drive_audios` (
        `id` BIGINT NOT NULL,
        `title` VARCHAR(255) NOT NULL,
        `reciter_or_source` VARCHAR(255) NOT NULL DEFAULT '',
        `original_url` TEXT NOT NULL,
        `drive_file_id` VARCHAR(255) NOT NULL,
        `stream_url` TEXT NOT NULL,
        `target_type` VARCHAR(32) NOT NULL DEFAULT 'GENERAL',
        `surah_number` INT NULL DEFAULT NULL,
        `mutun_id` BIGINT NULL DEFAULT NULL,
        `last_played_position_ms` BIGINT NOT NULL DEFAULT 0,
        `created_at` BIGINT NOT NULL DEFAULT 0,
        PRIMARY KEY (`id`),
        KEY `idx_surah_number` (`surah_number`),
        KEY `idx_mutun_id` (`mutun_id`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci");

    $pdo->exec("CREATE TABLE IF NOT EXISTS `hafalan_listening_prefs` (
        `id` TINYINT NOT NULL DEFAULT 1,
        `min_hafalan_surah` INT NOT NULL DEFAULT 1,
        `max_hafalan_surah` INT NOT NULL DEFAULT 9,
        `auto_advance_playlist` TINYINT(1) NOT NULL DEFAULT 1,
        `sequential_lock_enabled` TINYINT(1) NOT NULL DEFAULT 1,
        `keep_screen_on_driving` TINYINT(1) NOT NULL DEFAULT 0,
        `quran_cycle_count` INT NOT NULL DEFAULT 0,
        `mutun_cycle_count` INT NOT NULL DEFAULT 0,
        `last_active_audio_id` BIGINT NULL DEFAULT NULL,
        `completed_audio_ids_json` LONGTEXT NOT NULL,
        `audio_play_counts_json` LONGTEXT NOT NULL,
        `audio_positions_ms_json` LONGTEXT NOT NULL,
        `belajar_mutun_progress_json` LONGTEXT NULL,
        `updated_at` BIGINT NOT NULL DEFAULT 0,
        PRIMARY KEY (`id`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci");

    $pdo->exec("CREATE TABLE IF NOT EXISTS `hafalan_sync_meta` (
        `id` TINYINT NOT NULL DEFAULT 1,
        `last_synced_at` BIGINT NOT NULL DEFAULT 0,
        `last_device_label` VARCHAR(120) NOT NULL DEFAULT '',
        `payload_version` INT NOT NULL DEFAULT 1,
        PRIMARY KEY (`id`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci");

    $pdo->exec("CREATE TABLE IF NOT EXISTS `hafalan_users` (
        `id` INT NOT NULL AUTO_INCREMENT,
        `username` VARCHAR(64) NOT NULL,
        `password_hash` VARCHAR(255) NOT NULL,
        `created_at` BIGINT NOT NULL DEFAULT 0,
        `updated_at` BIGINT NOT NULL DEFAULT 0,
        PRIMARY KEY (`id`),
        UNIQUE KEY `uniq_username` (`username`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci");

    $pdo->exec("CREATE TABLE IF NOT EXISTS `hafalan_sessions` (
        `token_hash` CHAR(64) NOT NULL,
        `user_id` INT NOT NULL,
        `device_label` VARCHAR(120) NOT NULL DEFAULT '',
        `created_at` BIGINT NOT NULL DEFAULT 0,
        `last_used_at` BIGINT NOT NULL DEFAULT 0,
        PRIMARY KEY (`token_hash`),
        KEY `idx_user_id` (`user_id`),
        CONSTRAINT `fk_session_user`
            FOREIGN KEY (`user_id`) REFERENCES `hafalan_users` (`id`)
            ON DELETE CASCADE
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci");

    $colSeq = $pdo->query("SHOW COLUMNS FROM `hafalan_listening_prefs` LIKE 'sequential_lock_enabled'")->fetch();
    if (!$colSeq) {
        $pdo->exec("ALTER TABLE `hafalan_listening_prefs` ADD COLUMN `sequential_lock_enabled` TINYINT(1) NOT NULL DEFAULT 1 AFTER `auto_advance_playlist`");
    }

    $colBelajar = $pdo->query("SHOW COLUMNS FROM `hafalan_listening_prefs` LIKE 'belajar_mutun_progress_json'")->fetch();
    if (!$colBelajar) {
        $pdo->exec("ALTER TABLE `hafalan_listening_prefs` ADD COLUMN `belajar_mutun_progress_json` LONGTEXT NULL AFTER `audio_positions_ms_json`");
    }
}

ensureSchema($pdo);

function readJsonBody(): array
{
    $raw = file_get_contents('php://input');
    $data = json_decode((string)$raw, true);
    if (!is_array($data)) {
        respond(400, ['ok' => false, 'error' => 'Payload JSON tidak valid.']);
    }
    return $data;
}

function createSessionToken(PDO $pdo, int $userId, string $deviceLabel): string
{
    $rawToken = bin2hex(random_bytes(32));
    $tokenHash = hash('sha256', $rawToken);
    $nowMs = (int)round(microtime(true) * 1000);
    $stmt = $pdo->prepare(
        'INSERT INTO hafalan_sessions (token_hash, user_id, device_label, created_at, last_used_at)
         VALUES (:token_hash, :user_id, :device_label, :created_at, :last_used_at)'
    );
    $stmt->execute([
        ':token_hash' => $tokenHash,
        ':user_id' => $userId,
        ':device_label' => substr($deviceLabel, 0, 120),
        ':created_at' => $nowMs,
        ':last_used_at' => $nowMs,
    ]);
    return $rawToken;
}

function requireSession(PDO $pdo): array
{
    $rawToken = getHeaderValue('X-Session-Token');
    if ($rawToken === '') {
        respond(401, ['ok' => false, 'error' => 'Sesi login tidak ditemukan. Silakan masuk kembali.']);
    }
    $tokenHash = hash('sha256', $rawToken);
    $stmt = $pdo->prepare(
        'SELECT s.token_hash, u.id AS user_id, u.username, u.password_hash
         FROM hafalan_sessions s
         INNER JOIN hafalan_users u ON u.id = s.user_id
         WHERE s.token_hash = :token_hash
         LIMIT 1'
    );
    $stmt->execute([':token_hash' => $tokenHash]);
    $row = $stmt->fetch();
    if (!$row) {
        respond(401, ['ok' => false, 'error' => 'Sesi login sudah berakhir. Silakan masuk ulang.']);
    }
    $nowMs = (int)round(microtime(true) * 1000);
    $upd = $pdo->prepare('UPDATE hafalan_sessions SET last_used_at = :now_ms WHERE token_hash = :token_hash');
    $upd->execute([':now_ms' => $nowMs, ':token_hash' => $tokenHash]);
    return $row;
}

$method = strtoupper($_SERVER['REQUEST_METHOD'] ?? 'GET');
$action = strtolower((string)($_GET['action'] ?? ''));

if ($method === 'GET' && $action === 'auth_status') {
    $userCount = (int)$pdo->query('SELECT COUNT(*) FROM hafalan_users')->fetchColumn();
    respond(200, [
        'ok' => true,
        'hasAccount' => $userCount > 0,
    ]);
}

if ($method === 'POST' && $action === 'setup_owner') {
    $userCount = (int)$pdo->query('SELECT COUNT(*) FROM hafalan_users')->fetchColumn();
    if ($userCount > 0) {
        respond(403, ['ok' => false, 'error' => 'Akun pribadi sudah dibuat. Silakan login menggunakan username & password Anda.']);
    }
    $data = readJsonBody();
    $username = trim((string)($data['username'] ?? ''));
    $password = (string)($data['password'] ?? '');
    $deviceLabel = trim((string)($data['deviceLabel'] ?? 'Android'));

    if (strlen($username) < 3 || strlen($username) > 64) {
        respond(400, ['ok' => false, 'error' => 'Username minimal 3 karakter.']);
    }
    if (strlen($password) < 4) {
        respond(400, ['ok' => false, 'error' => 'Password minimal 4 karakter.']);
    }

    $nowMs = (int)round(microtime(true) * 1000);
    $hash = password_hash($password, PASSWORD_DEFAULT);
    $stmt = $pdo->prepare(
        'INSERT INTO hafalan_users (username, password_hash, created_at, updated_at)
         VALUES (:username, :password_hash, :created_at, :updated_at)'
    );
    $stmt->execute([
        ':username' => $username,
        ':password_hash' => $hash,
        ':created_at' => $nowMs,
        ':updated_at' => $nowMs,
    ]);
    $userId = (int)$pdo->lastInsertId();
    $sessionToken = createSessionToken($pdo, $userId, $deviceLabel !== '' ? $deviceLabel : 'Android');

    respond(200, [
        'ok' => true,
        'username' => $username,
        'sessionToken' => $sessionToken,
    ]);
}

if ($method === 'POST' && $action === 'login') {
    $data = readJsonBody();
    $username = trim((string)($data['username'] ?? ''));
    $password = (string)($data['password'] ?? '');
    $deviceLabel = trim((string)($data['deviceLabel'] ?? 'Android'));

    if ($username === '' || $password === '') {
        respond(400, ['ok' => false, 'error' => 'Username dan password wajib diisi.']);
    }

    $stmt = $pdo->prepare('SELECT id, username, password_hash FROM hafalan_users WHERE username = :username LIMIT 1');
    $stmt->execute([':username' => $username]);
    $user = $stmt->fetch();
    if (!$user || !password_verify($password, (string)$user['password_hash'])) {
        respond(401, ['ok' => false, 'error' => 'Username atau password salah.']);
    }

    $sessionToken = createSessionToken($pdo, (int)$user['id'], $deviceLabel !== '' ? $deviceLabel : 'Android');
    respond(200, [
        'ok' => true,
        'username' => (string)$user['username'],
        'sessionToken' => $sessionToken,
    ]);
}

if ($method === 'POST' && $action === 'logout') {
    $rawToken = getHeaderValue('X-Session-Token');
    if ($rawToken !== '') {
        $stmt = $pdo->prepare('DELETE FROM hafalan_sessions WHERE token_hash = :token_hash');
        $stmt->execute([':token_hash' => hash('sha256', $rawToken)]);
    }
    respond(200, ['ok' => true]);
}

if ($method === 'POST' && $action === 'change_password') {
    $session = requireSession($pdo);
    $data = readJsonBody();
    $currentPassword = (string)($data['currentPassword'] ?? '');
    $newPassword = (string)($data['newPassword'] ?? '');
    $newUsername = trim((string)($data['newUsername'] ?? ''));

    if (!password_verify($currentPassword, (string)$session['password_hash'])) {
        respond(401, ['ok' => false, 'error' => 'Password saat ini tidak sesuai.']);
    }
    if (strlen($newPassword) < 4) {
        respond(400, ['ok' => false, 'error' => 'Password baru minimal 4 karakter.']);
    }

    $finalUsername = $newUsername !== '' ? $newUsername : (string)$session['username'];
    if (strlen($finalUsername) < 3 || strlen($finalUsername) > 64) {
        respond(400, ['ok' => false, 'error' => 'Username minimal 3 karakter.']);
    }

    $nowMs = (int)round(microtime(true) * 1000);
    $stmt = $pdo->prepare(
        'UPDATE hafalan_users SET username = :username, password_hash = :password_hash, updated_at = :updated_at WHERE id = :id'
    );
    $stmt->execute([
        ':username' => $finalUsername,
        ':password_hash' => password_hash($newPassword, PASSWORD_DEFAULT),
        ':updated_at' => $nowMs,
        ':id' => (int)$session['user_id'],
    ]);

    respond(200, [
        'ok' => true,
        'username' => $finalUsername,
    ]);
}

if ($method === 'GET' && $action === 'ping') {
    $meta = $pdo->query('SELECT last_synced_at, last_device_label, payload_version FROM hafalan_sync_meta WHERE id = 1')->fetch();
    $surahCount = (int)$pdo->query('SELECT COUNT(*) FROM hafalan_surah_progress')->fetchColumn();
    $mutunCount = (int)$pdo->query('SELECT COUNT(*) FROM hafalan_mutun_items')->fetchColumn();
    $audioCount = (int)$pdo->query('SELECT COUNT(*) FROM hafalan_drive_audios')->fetchColumn();

    respond(200, [
        'ok' => true,
        'lastSyncedAt' => $meta ? (int)$meta['last_synced_at'] : 0,
        'lastDeviceLabel' => $meta ? (string)$meta['last_device_label'] : '',
        'counts' => [
            'surahs' => $surahCount,
            'mutunItems' => $mutunCount,
            'driveAudios' => $audioCount,
        ],
    ]);
}

function fetchHttpsText(string $url): string
{
    if (function_exists('curl_init')) {
        $ch = curl_init($url);
        curl_setopt_array($ch, [
            CURLOPT_RETURNTRANSFER => true,
            CURLOPT_FOLLOWLOCATION => true,
            CURLOPT_TIMEOUT => 20,
            CURLOPT_CONNECTTIMEOUT => 10,
            CURLOPT_SSL_VERIFYPEER => true,
            CURLOPT_SSL_VERIFYHOST => 2,
            CURLOPT_USERAGENT => 'ElMumtaz-Hafalan-Deploy/1.0',
        ]);
        $body = curl_exec($ch);
        $httpCode = (int)curl_getinfo($ch, CURLINFO_HTTP_CODE);
        $err = curl_error($ch);
        curl_close($ch);
        if ($body === false || $httpCode < 200 || $httpCode >= 300) {
            throw new RuntimeException("Gagal mengunduh dari GitHub (HTTP $httpCode): $err");
        }
        return (string)$body;
    }

    $ctx = stream_context_create([
        'http' => [
            'method' => 'GET',
            'timeout' => 20,
            'header' => "User-Agent: ElMumtaz-Hafalan-Deploy/1.0\r\n",
        ],
        'ssl' => [
            'verify_peer' => true,
            'verify_peer_name' => true,
        ],
    ]);
    $body = @file_get_contents($url, false, $ctx);
    if ($body === false) {
        throw new RuntimeException('Gagal mengunduh dari GitHub via file_get_contents.');
    }
    return (string)$body;
}

if ($method === 'POST' && $action === 'self_update') {
    $data = readJsonBody();
    $expectedSha256 = strtolower(trim((string)($data['expectedSha256'] ?? '')));

    $sourceSyncUrl = 'https://raw.githubusercontent.com/yourbontel/hafalanku/main/server/elmumtaz-hafalan-api/sync.php';
    $sourceSchemaUrl = 'https://raw.githubusercontent.com/yourbontel/hafalanku/main/server/elmumtaz-hafalan-api/schema.sql';

    try {
        $newSyncContent = fetchHttpsText($sourceSyncUrl);
        if (
            strlen($newSyncContent) < 5000 ||
            strpos($newSyncContent, '<?php') !== 0 ||
            strpos($newSyncContent, 'function ensureSchema') === false
        ) {
            respond(502, ['ok' => false, 'error' => 'Konten sync.php dari GitHub tidak valid.']);
        }

        $actualSha256 = hash('sha256', $newSyncContent);
        if ($expectedSha256 !== '' && !hash_equals($expectedSha256, $actualSha256)) {
            respond(409, [
                'ok' => false,
                'error' => 'Checksum sync.php dari GitHub belum cocok (mungkin CDN raw GitHub masih cache).',
                'expectedSha256' => $expectedSha256,
                'actualSha256' => $actualSha256,
            ]);
        }

        $tmpSync = __DIR__ . '/sync.php.tmp';
        $targetSync = __DIR__ . '/sync.php';
        if (file_put_contents($tmpSync, $newSyncContent, LOCK_EX) === false) {
            respond(500, ['ok' => false, 'error' => 'Gagal menulis file sementara sync.php.tmp (cek izin folder).']);
        }
        if (!rename($tmpSync, $targetSync)) {
            @unlink($tmpSync);
            respond(500, ['ok' => false, 'error' => 'Gagal mengganti sync.php secara atomik.']);
        }

        // Best-effort update schema.sql reference file too
        try {
            $newSchema = fetchHttpsText($sourceSchemaUrl);
            if ($newSchema !== '' && strpos($newSchema, 'CREATE TABLE') !== false) {
                @file_put_contents(__DIR__ . '/schema.sql', $newSchema, LOCK_EX);
            }
        } catch (Throwable $ignored) {
        }

        respond(200, [
            'ok' => true,
            'updatedBytes' => strlen($newSyncContent),
            'sha256' => $actualSha256,
        ]);
    } catch (Throwable $e) {
        respond(502, ['ok' => false, 'error' => $e->getMessage()]);
    }
}

if ($method === 'GET' && ($action === '' || $action === 'pull')) {
    requireSession($pdo);
    $meta = $pdo->query('SELECT last_synced_at, last_device_label, payload_version FROM hafalan_sync_meta WHERE id = 1')->fetch();

    $surahs = [];
    foreach ($pdo->query('SELECT * FROM hafalan_surah_progress ORDER BY surah_number ASC') as $row) {
        $surahs[] = [
            'surahNumber' => (int)$row['surah_number'],
            'nameLatin' => (string)$row['name_latin'],
            'nameArabic' => (string)$row['name_arabic'],
            'meaningId' => (string)$row['meaning_id'],
            'totalVerses' => (int)$row['total_verses'],
            'juzStart' => (int)$row['juz_start'],
            'juzEnd' => (int)$row['juz_end'],
            'pageStart' => (int)$row['page_start'],
            'pageEnd' => (int)$row['page_end'],
            'memorizedVerses' => (int)$row['memorized_verses'],
            'status' => (string)$row['status'],
            'lastReviewedAt' => $row['last_reviewed_at'] !== null ? (int)$row['last_reviewed_at'] : null,
            'reviewCount' => (int)$row['review_count'],
            'notes' => (string)$row['notes'],
        ];
    }

    $mutunItems = [];
    foreach ($pdo->query('SELECT * FROM hafalan_mutun_items ORDER BY created_at ASC, id ASC') as $row) {
        $mutunItems[] = [
            'id' => (int)$row['id'],
            'title' => (string)$row['title'],
            'author' => (string)$row['author'],
            'category' => (string)$row['category'],
            'unitLabel' => (string)$row['unit_label'],
            'totalUnits' => (int)$row['total_units'],
            'memorizedUnits' => (int)$row['memorized_units'],
            'status' => (string)$row['status'],
            'lastReviewedAt' => $row['last_reviewed_at'] !== null ? (int)$row['last_reviewed_at'] : null,
            'reviewCount' => (int)$row['review_count'],
            'notes' => (string)$row['notes'],
            'createdAt' => (int)$row['created_at'],
        ];
    }

    $mutunSections = [];
    foreach ($pdo->query('SELECT * FROM hafalan_mutun_sections ORDER BY mutun_id ASC, order_index ASC, id ASC') as $row) {
        $mutunSections[] = [
            'id' => (int)$row['id'],
            'mutunId' => (int)$row['mutun_id'],
            'orderIndex' => (int)$row['order_index'],
            'title' => (string)$row['title'],
            'unitRangeLabel' => (string)$row['unit_range_label'],
            'isCompleted' => ((int)$row['is_completed']) === 1,
            'notes' => (string)$row['notes'],
        ];
    }

    $driveAudios = [];
    foreach ($pdo->query('SELECT * FROM hafalan_drive_audios ORDER BY created_at DESC, id DESC') as $row) {
        $driveAudios[] = [
            'id' => (int)$row['id'],
            'title' => (string)$row['title'],
            'reciterOrSource' => (string)$row['reciter_or_source'],
            'originalUrl' => (string)$row['original_url'],
            'driveFileId' => (string)$row['drive_file_id'],
            'streamUrl' => (string)$row['stream_url'],
            'targetType' => (string)$row['target_type'],
            'surahNumber' => $row['surah_number'] !== null ? (int)$row['surah_number'] : null,
            'mutunId' => $row['mutun_id'] !== null ? (int)$row['mutun_id'] : null,
            'lastPlayedPositionMs' => (int)$row['last_played_position_ms'],
            'createdAt' => (int)$row['created_at'],
        ];
    }

    $prefsRow = $pdo->query('SELECT * FROM hafalan_listening_prefs WHERE id = 1')->fetch();
    $listeningPrefs = null;
    if ($prefsRow) {
        $completedIds = json_decode((string)$prefsRow['completed_audio_ids_json'], true);
        $playCounts = json_decode((string)$prefsRow['audio_play_counts_json'], true);
        $positionsMs = json_decode((string)$prefsRow['audio_positions_ms_json'], true);
        $belajarMutun = isset($prefsRow['belajar_mutun_progress_json']) && $prefsRow['belajar_mutun_progress_json'] !== ''
            ? json_decode((string)$prefsRow['belajar_mutun_progress_json'], true)
            : null;
        $listeningPrefs = [
            'minHafalanSurah' => (int)$prefsRow['min_hafalan_surah'],
            'maxHafalanSurah' => (int)$prefsRow['max_hafalan_surah'],
            'autoAdvancePlaylist' => ((int)$prefsRow['auto_advance_playlist']) === 1,
            'sequentialLockEnabled' => !isset($prefsRow['sequential_lock_enabled']) || ((int)$prefsRow['sequential_lock_enabled']) === 1,
            'keepScreenOnInDrivingMode' => ((int)$prefsRow['keep_screen_on_driving']) === 1,
            'quranCycleCount' => (int)$prefsRow['quran_cycle_count'],
            'mutunCycleCount' => (int)$prefsRow['mutun_cycle_count'],
            'lastActiveAudioId' => $prefsRow['last_active_audio_id'] !== null ? (int)$prefsRow['last_active_audio_id'] : null,
            'completedAudioIds' => is_array($completedIds) ? array_values(array_map('intval', $completedIds)) : [],
            'audioPlayCounts' => (is_array($playCounts) && !empty($playCounts)) ? $playCounts : new stdClass(),
            'audioPositionsMs' => (is_array($positionsMs) && !empty($positionsMs)) ? $positionsMs : new stdClass(),
            'belajarMutunProgress' => is_array($belajarMutun) ? $belajarMutun : new stdClass(),
        ];
    }

    respond(200, [
        'ok' => true,
        'hasData' => !empty($surahs) || !empty($mutunItems) || !empty($driveAudios) || $listeningPrefs !== null,
        'lastSyncedAt' => $meta ? (int)$meta['last_synced_at'] : 0,
        'lastDeviceLabel' => $meta ? (string)$meta['last_device_label'] : '',
        'payloadVersion' => $meta ? (int)$meta['payload_version'] : 1,
        'surahs' => $surahs,
        'mutunItems' => $mutunItems,
        'mutunSections' => $mutunSections,
        'driveAudios' => $driveAudios,
        'listeningPrefs' => $listeningPrefs,
    ]);
}

if ($method === 'POST' && ($action === '' || $action === 'push')) {
    requireSession($pdo);
    $data = readJsonBody();

    $nowMs = (int)round(microtime(true) * 1000);
    $syncedAt = isset($data['syncedAt']) ? (int)$data['syncedAt'] : $nowMs;
    if ($syncedAt <= 0) {
        $syncedAt = $nowMs;
    }
    $deviceLabel = substr((string)($data['deviceLabel'] ?? 'Android'), 0, 120);
    $payloadVersion = (int)($data['payloadVersion'] ?? 1);

    $surahs = is_array($data['surahs'] ?? null) ? $data['surahs'] : [];
    $mutunItems = is_array($data['mutunItems'] ?? null) ? $data['mutunItems'] : [];
    $mutunSections = is_array($data['mutunSections'] ?? null) ? $data['mutunSections'] : [];
    $driveAudios = is_array($data['driveAudios'] ?? null) ? $data['driveAudios'] : [];
    $prefs = is_array($data['listeningPrefs'] ?? null) ? $data['listeningPrefs'] : null;

    try {
        $pdo->beginTransaction();

        if (!empty($surahs)) {
            $pdo->exec('DELETE FROM hafalan_surah_progress');
            $stmtSurah = $pdo->prepare(
                'INSERT INTO hafalan_surah_progress (
                    surah_number, name_latin, name_arabic, meaning_id, total_verses,
                    juz_start, juz_end, page_start, page_end, memorized_verses,
                    status, last_reviewed_at, review_count, notes
                ) VALUES (
                    :surah_number, :name_latin, :name_arabic, :meaning_id, :total_verses,
                    :juz_start, :juz_end, :page_start, :page_end, :memorized_verses,
                    :status, :last_reviewed_at, :review_count, :notes
                )'
            );
            foreach ($surahs as $s) {
                $stmtSurah->execute([
                    ':surah_number' => (int)$s['surahNumber'],
                    ':name_latin' => (string)$s['nameLatin'],
                    ':name_arabic' => (string)$s['nameArabic'],
                    ':meaning_id' => (string)$s['meaningId'],
                    ':total_verses' => (int)$s['totalVerses'],
                    ':juz_start' => (int)$s['juzStart'],
                    ':juz_end' => (int)$s['juzEnd'],
                    ':page_start' => (int)$s['pageStart'],
                    ':page_end' => (int)$s['pageEnd'],
                    ':memorized_verses' => (int)($s['memorizedVerses'] ?? 0),
                    ':status' => (string)($s['status'] ?? 'NOT_STARTED'),
                    ':last_reviewed_at' => isset($s['lastReviewedAt']) && $s['lastReviewedAt'] !== null ? (int)$s['lastReviewedAt'] : null,
                    ':review_count' => (int)($s['reviewCount'] ?? 0),
                    ':notes' => (string)($s['notes'] ?? ''),
                ]);
            }
        }

        $pdo->exec('DELETE FROM hafalan_mutun_sections');
        $pdo->exec('DELETE FROM hafalan_mutun_items');

        if (!empty($mutunItems)) {
            $stmtMutun = $pdo->prepare(
                'INSERT INTO hafalan_mutun_items (
                    id, title, author, category, unit_label, total_units,
                    memorized_units, status, last_reviewed_at, review_count, notes, created_at
                ) VALUES (
                    :id, :title, :author, :category, :unit_label, :total_units,
                    :memorized_units, :status, :last_reviewed_at, :review_count, :notes, :created_at
                )'
            );
            foreach ($mutunItems as $m) {
                $stmtMutun->execute([
                    ':id' => (int)$m['id'],
                    ':title' => (string)$m['title'],
                    ':author' => (string)($m['author'] ?? ''),
                    ':category' => (string)($m['category'] ?? 'Umum'),
                    ':unit_label' => (string)($m['unitLabel'] ?? 'Bait'),
                    ':total_units' => (int)($m['totalUnits'] ?? 1),
                    ':memorized_units' => (int)($m['memorizedUnits'] ?? 0),
                    ':status' => (string)($m['status'] ?? 'NOT_STARTED'),
                    ':last_reviewed_at' => isset($m['lastReviewedAt']) && $m['lastReviewedAt'] !== null ? (int)$m['lastReviewedAt'] : null,
                    ':review_count' => (int)($m['reviewCount'] ?? 0),
                    ':notes' => (string)($m['notes'] ?? ''),
                    ':created_at' => (int)($m['createdAt'] ?? 0),
                ]);
            }
        }

        if (!empty($mutunSections)) {
            $stmtSection = $pdo->prepare(
                'INSERT INTO hafalan_mutun_sections (
                    id, mutun_id, order_index, title, unit_range_label, is_completed, notes
                ) VALUES (
                    :id, :mutun_id, :order_index, :title, :unit_range_label, :is_completed, :notes
                )'
            );
            foreach ($mutunSections as $sec) {
                $stmtSection->execute([
                    ':id' => (int)$sec['id'],
                    ':mutun_id' => (int)$sec['mutunId'],
                    ':order_index' => (int)($sec['orderIndex'] ?? 0),
                    ':title' => (string)$sec['title'],
                    ':unit_range_label' => (string)($sec['unitRangeLabel'] ?? ''),
                    ':is_completed' => !empty($sec['isCompleted']) ? 1 : 0,
                    ':notes' => (string)($sec['notes'] ?? ''),
                ]);
            }
        }

        $pdo->exec('DELETE FROM hafalan_drive_audios');
        if (!empty($driveAudios)) {
            $stmtAudio = $pdo->prepare(
                'INSERT INTO hafalan_drive_audios (
                    id, title, reciter_or_source, original_url, drive_file_id, stream_url,
                    target_type, surah_number, mutun_id, last_played_position_ms, created_at
                ) VALUES (
                    :id, :title, :reciter_or_source, :original_url, :drive_file_id, :stream_url,
                    :target_type, :surah_number, :mutun_id, :last_played_position_ms, :created_at
                )'
            );
            foreach ($driveAudios as $a) {
                $stmtAudio->execute([
                    ':id' => (int)$a['id'],
                    ':title' => (string)$a['title'],
                    ':reciter_or_source' => (string)($a['reciterOrSource'] ?? ''),
                    ':original_url' => (string)($a['originalUrl'] ?? ''),
                    ':drive_file_id' => (string)($a['driveFileId'] ?? ''),
                    ':stream_url' => (string)($a['streamUrl'] ?? ''),
                    ':target_type' => (string)($a['targetType'] ?? 'GENERAL'),
                    ':surah_number' => isset($a['surahNumber']) && $a['surahNumber'] !== null ? (int)$a['surahNumber'] : null,
                    ':mutun_id' => isset($a['mutunId']) && $a['mutunId'] !== null ? (int)$a['mutunId'] : null,
                    ':last_played_position_ms' => (int)($a['lastPlayedPositionMs'] ?? 0),
                    ':created_at' => (int)($a['createdAt'] ?? 0),
                ]);
            }
        }

        if ($prefs !== null) {
            $stmtPrefs = $pdo->prepare(
                'INSERT INTO hafalan_listening_prefs (
                    id, min_hafalan_surah, max_hafalan_surah, auto_advance_playlist, sequential_lock_enabled,
                    keep_screen_on_driving, quran_cycle_count, mutun_cycle_count,
                    last_active_audio_id, completed_audio_ids_json, audio_play_counts_json,
                    audio_positions_ms_json, belajar_mutun_progress_json, updated_at
                ) VALUES (
                    1, :min_hafalan_surah, :max_hafalan_surah, :auto_advance_playlist, :sequential_lock_enabled,
                    :keep_screen_on_driving, :quran_cycle_count, :mutun_cycle_count,
                    :last_active_audio_id, :completed_audio_ids_json, :audio_play_counts_json,
                    :audio_positions_ms_json, :belajar_mutun_progress_json, :updated_at
                ) ON DUPLICATE KEY UPDATE
                    min_hafalan_surah = VALUES(min_hafalan_surah),
                    max_hafalan_surah = VALUES(max_hafalan_surah),
                    auto_advance_playlist = VALUES(auto_advance_playlist),
                    sequential_lock_enabled = VALUES(sequential_lock_enabled),
                    keep_screen_on_driving = VALUES(keep_screen_on_driving),
                    quran_cycle_count = VALUES(quran_cycle_count),
                    mutun_cycle_count = VALUES(mutun_cycle_count),
                    last_active_audio_id = VALUES(last_active_audio_id),
                    completed_audio_ids_json = VALUES(completed_audio_ids_json),
                    audio_play_counts_json = VALUES(audio_play_counts_json),
                    audio_positions_ms_json = VALUES(audio_positions_ms_json),
                    belajar_mutun_progress_json = VALUES(belajar_mutun_progress_json),
                    updated_at = VALUES(updated_at)'
            );
            $stmtPrefs->execute([
                ':min_hafalan_surah' => (int)($prefs['minHafalanSurah'] ?? 1),
                ':max_hafalan_surah' => (int)($prefs['maxHafalanSurah'] ?? 9),
                ':auto_advance_playlist' => !empty($prefs['autoAdvancePlaylist']) ? 1 : 0,
                ':sequential_lock_enabled' => !array_key_exists('sequentialLockEnabled', $prefs) || !empty($prefs['sequentialLockEnabled']) ? 1 : 0,
                ':keep_screen_on_driving' => !empty($prefs['keepScreenOnInDrivingMode']) ? 1 : 0,
                ':quran_cycle_count' => (int)($prefs['quranCycleCount'] ?? 0),
                ':mutun_cycle_count' => (int)($prefs['mutunCycleCount'] ?? 0),
                ':last_active_audio_id' => isset($prefs['lastActiveAudioId']) && $prefs['lastActiveAudioId'] !== null ? (int)$prefs['lastActiveAudioId'] : null,
                ':completed_audio_ids_json' => json_encode($prefs['completedAudioIds'] ?? []),
                ':audio_play_counts_json' => json_encode($prefs['audioPlayCounts'] ?? new stdClass()),
                ':audio_positions_ms_json' => json_encode($prefs['audioPositionsMs'] ?? new stdClass()),
                ':belajar_mutun_progress_json' => json_encode($prefs['belajarMutunProgress'] ?? new stdClass(), JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES),
                ':updated_at' => $syncedAt,
            ]);
        }

        $stmtMeta = $pdo->prepare(
            'INSERT INTO hafalan_sync_meta (id, last_synced_at, last_device_label, payload_version)
             VALUES (1, :last_synced_at, :last_device_label, :payload_version)
             ON DUPLICATE KEY UPDATE
                last_synced_at = VALUES(last_synced_at),
                last_device_label = VALUES(last_device_label),
                payload_version = VALUES(payload_version)'
        );
        $stmtMeta->execute([
            ':last_synced_at' => $syncedAt,
            ':last_device_label' => $deviceLabel,
            ':payload_version' => $payloadVersion,
        ]);

        $pdo->commit();

        respond(200, [
            'ok' => true,
            'lastSyncedAt' => $syncedAt,
            'counts' => [
                'surahs' => count($surahs),
                'mutunItems' => count($mutunItems),
                'mutunSections' => count($mutunSections),
                'driveAudios' => count($driveAudios),
            ],
        ]);
    } catch (Throwable $e) {
        if ($pdo->inTransaction()) {
            $pdo->rollBack();
        }
        respond(500, [
            'ok' => false,
            'error' => 'Gagal menyimpan ke MySQL: ' . $e->getMessage(),
        ]);
    }
}

respond(405, ['ok' => false, 'error' => 'Method atau action tidak didukung.']);
