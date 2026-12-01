# Panduan Pemasangan Database MySQL & API di cPanel (elmumtaz.web-id.id)

Panduan ini **100% terpisah** dari website utama Anda (`https://elmumtaz.web-id.id/`) sehingga tidak akan mengubah atau merusak file maupun database website yang sudah berjalan.

## 1. Buat Database MySQL Baru di cPanel
1. Login ke **cPanel** hosting `elmumtaz.web-id.id`.
2. Buka menu **MySQL® Databases**.
3. Pada bagian **Create New Database**, buat database baru, misalnya: `hafalan_progress` (cPanel akan memberi prefix seperti `username_hafalan_progress`).
4. Pada bagian **MySQL Users -> Add New User**, buat user baru dan password yang kuat.
5. Pada bagian **Add User To Database**, hubungkan user baru ke database baru tersebut dan centang **ALL PRIVILEGES**.

## 2. Import Tabel (`schema.sql`) di phpMyAdmin
1. Buka **phpMyAdmin** dari cPanel.
2. Di panel sebelah kiri, klik **database baru** yang barusan Anda buat (jangan klik database website lama Anda).
3. Buka tab **Import**, pilih file `schema.sql`, lalu klik **Go / Kirim**.
4. Pastikan 6 tabel berikut berhasil dibuat:
   - `hafalan_surah_progress`
   - `hafalan_mutun_items`
   - `hafalan_mutun_sections`
   - `hafalan_drive_audios` (hanya menyimpan URL/metadata link, bukan file MP3)
   - `hafalan_listening_prefs`
   - `hafalan_sync_meta`

## 3. Upload API ke Folder Khusus (`public_html/hafalan-api/`)
1. Buka **File Manager** di cPanel, masuk ke `public_html/`.
2. Buat folder baru bernama `hafalan-api` (jadi URL-nya: `https://elmumtaz.web-id.id/hafalan-api/`).
3. Upload file berikut ke dalam `public_html/hafalan-api/`:
   - `sync.php`
   - `.htaccess`
   - `config.example.php` -> lalu **Rename** atau salin menjadi `config.php`
4. Edit `config.php` dan isi:
   - `db_name`: nama database baru dari Langkah 1
   - `db_user`: username database baru dari Langkah 1
   - `db_pass`: password user database baru
   - `api_token`: buat token rahasia acak (minimal 16 karakter, contoh: `elmumtaz_hafalan_98421aBcXyZ`)

## 4. Hubungkan dari Aplikasi Android
1. Buka tab **Hafalan Saya** di aplikasi.
2. Pada kartu **Backup & Sinkronisasi MySQL**:
   - **URL Endpoint**: `https://elmumtaz.web-id.id/hafalan-api/sync.php` (sudah terisi default)
   - **Token API**: isi sama persis dengan `api_token` di `config.php`
3. Klik **Tes Koneksi**, lalu klik **Simpan ke MySQL** (atau aktifkan **Auto-Sync** agar setiap perubahan progres otomatis tersimpan ke MySQL).

## 5. Deploy Otomatis via HTTPS dari GitHub Actions (Tanpa FTP)
Workflow `.github/workflows/deploy-ftp.yml` (*Deploy Server API via HTTPS*) akan otomatis memperbarui `sync.php` dan `schema.sql` di server melalui endpoint aman `POST ?action=self_update` menggunakan `MYSQL_SYNC_TOKEN` setiap kali ada perubahan di folder ini (atau saat dijalankan manual lewat tab **Actions**).

- **Syarat sekali di awal:** unggah `sync.php` terbaru **1 kali saja** lewat FileZilla / File Manager cPanel agar endpoint `self_update` aktif di server. Setelah itu, semua pembaruan `sync.php` ke depannya langsung otomatis lewat HTTPS tanpa perlu membuka FTP lagi.
- File `config.php` di server tidak pernah disentuh atau ditimpa oleh proses ini.
