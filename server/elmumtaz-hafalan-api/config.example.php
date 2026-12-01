<?php
// Salin file ini menjadi config.php di folder public_html/hafalan-api/ pada cPanel Anda.
// Isi kredensial sesuai database BARU yang dibuat di cPanel -> MySQL Databases.

return [
    'db_host' => 'localhost',
    'db_port' => 3306,
    'db_name' => 'usernamecpanel_hafalan',
    'db_user' => 'usernamecpanel_hafalan_user',
    'db_pass' => 'PASSWORD_DATABASE_BARU_ANDA',

    // Token pengaman API agar tidak sembarang orang/bot mengubah data MySQL Anda.
    // Masukkan token yang sama di pengaturan "Sinkronisasi MySQL" pada aplikasi Android.
    'api_token' => 'GANTI_DENGAN_TOKEN_RAHASIA_MINIMAL_16_KARAKTER',
];
