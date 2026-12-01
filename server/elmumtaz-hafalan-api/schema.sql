-- Skema Database Baru untuk Aplikasi Hafalan Al-Qur'an & Mutun
-- Buat database BARU di cPanel -> MySQL Databases (jangan campur dengan database website utama),
-- lalu pilih database baru tersebut di phpMyAdmin dan jalankan / import file SQL ini.

SET NAMES utf8mb4;
SET time_zone = '+00:00';

CREATE TABLE IF NOT EXISTS `hafalan_surah_progress` (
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `hafalan_mutun_items` (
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `hafalan_mutun_sections` (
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Hanya menyimpan metadata & URL Google Drive (BUKAN file audio MP3)
CREATE TABLE IF NOT EXISTS `hafalan_drive_audios` (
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `hafalan_listening_prefs` (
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `hafalan_sync_meta` (
    `id` TINYINT NOT NULL DEFAULT 1,
    `last_synced_at` BIGINT NOT NULL DEFAULT 0,
    `last_device_label` VARCHAR(120) NOT NULL DEFAULT '',
    `payload_version` INT NOT NULL DEFAULT 1,
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `hafalan_users` (
    `id` INT NOT NULL AUTO_INCREMENT,
    `username` VARCHAR(64) NOT NULL,
    `password_hash` VARCHAR(255) NOT NULL,
    `created_at` BIGINT NOT NULL DEFAULT 0,
    `updated_at` BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uniq_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `hafalan_sessions` (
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
