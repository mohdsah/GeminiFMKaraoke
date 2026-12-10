# GEMINIFM Karaoke Studio v2.1

Baharu dalam v2.1: daftar & log masuk, mod Tetamu (lihat sahaja), langganan (diaktifkan admin),
muat naik pintar untuk pelanggan: MP3 + lirik teks/PDF → masa lirik LRC dijana automatik + editor TAP,
kelulusan lagu oleh admin, storan lagu peribadi (hanya pengguna log masuk boleh main).


Ciri: lirik ikut masa lagu, mikrofon dengan gema, kawalan aras vokal, equalizer 5 jalur,
carian & kategori, muat turun untuk offline, mod online/offline, Bluetooth, playlist & antrian,
rakaman persembahan, dan Panel Admin (Tetapan > Panel Admin) untuk urus koleksi lagu online.

Backend: Supabase projek `geminifm-media` (jadual `songs`, `admins`, bucket storan `songs`).
Untuk tambah admin lain: masukkan emel ke jadual `admins` dalam Supabase.

---

GEMINIFM Karaoke Studio - Projek Android (APK)
==============================================

CARA 1: Bina APK di GitHub (tidak perlu pasang apa-apa)
1. Daftar / log masuk di github.com
2. Buat repository baharu (New repository), contoh nama: geminifm-karaoke
3. Tekan "uploading an existing file", seret SEMUA isi folder ini
   (termasuk folder .github, gradle, app) dan tekan "Commit changes".
   Nota: folder .github tersembunyi pada sesetengah komputer - pastikan ia turut dimuat naik.
4. Buka tab "Actions". Proses "Bina APK" akan berjalan sendiri (kira-kira 3-5 minit).
5. Bila siap (tanda hijau), klik proses itu > bahagian "Artifacts" >
   muat turun "GEMINIFM-Karaoke-APK". Buka zip, dapatkan fail .apk.
6. Hantar .apk ke telefon, buka, dan benarkan "Pasang dari sumber tidak diketahui".

CARA 2: Android Studio
1. Buka Android Studio > Open > pilih folder ini.
2. Tunggu Gradle sync siap.
3. Menu Build > Build App Bundle(s) / APK(s) > Build APK(s).
4. APK berada di app/build/outputs/apk/

Kemas kini aplikasi
- Semua reka bentuk & fungsi ada dalam app/src/main/assets/index.html
- Untuk versi baharu, tukar versionCode & versionName dalam app/build.gradle

Nota
- APK ini ditandatangani dengan kunci debug: sesuai untuk dipasang sendiri
  dan dikongsi. Untuk Google Play Store, anda perlu kunci tandatangan sendiri.
- Fon khas dimuat dari internet; tanpa internet aplikasi tetap berfungsi
  dengan fon biasa.
- Memerlukan Android 8.0 ke atas.
