# DongHive TV

Aplikasi Android TV (Leanback) untuk menonton donghua/anime di Google TV / Android TV, bisa dikontrol pakai remote (D-pad).

> **Penting (legal):** Aplikasi ini adalah *scraper* pihak ketiga. Sumber konten berasal dari situs publik pihak ketiga. Pastikan kamu mematuhi hukum/ToS yang berlaku di wilayahmu. Proyek ini tidak berafiliasi dengan Donghive/Anichin atau situs sumber mana pun.

## Fitur
- Berjalan di **Google TV / Android TV** (ada banner + `LEANBACK_LAUNCHER`), bisa disideload.
- Navigasi **remote/D-pad** (Leanback browse + tombol episode fokus).
- Multi-sumber (berdasarkan hasil analisis APK Donghive):
  - **Anichin** (donghua) ? scraping
  - **Kuronime** ? scraping
  - **Otakudesu** ? scraping
- Pencarian di semua sumber.
- Halaman detail + daftar episode.
- Pemutar video:
  - Coba ekstrak link langsung (mp4/m3u8) lalu putar dengan **ExoPlayer/Media3**.
  - Dukungan ekstraksi sederhana untuk embed: **ok.ru, mp4upload, dailymotion, rumble, archive, Google Drive** (best-effort).
  - Jika tidak bisa diekstrak (mis. youtube/embed lain), fallback ke **WebView player**.
- Metadata (opsional, bisa dikembangkan): Jikan/AniList.

## Sumber video/embed yang terdeteksi (dari analisis Donghive)
Host/embed yang bisa dipakai saat link-nya didapat dari sumber: `ok.ru`, `dailymotion`, `rumble`, `mp4upload`, `youtube`, `archivd.net`, `abyssplayer`, `player.animeku.org`, Google Drive, dll.  
Katalog/link episode diambil lewat scraping situs sumber (Anichin/Kuronime/Otakudesu).

## Build APK (GitHub Actions) ? tanpa Android Studio
1. Buat repo GitHub baru, upload semua isi folder proyek ini.
2. Buka tab **Actions** di repo -> jalankan workflow **Build Android TV APK** (atau push ke `main`).
3. Setelah selesai, download artifact **DongHiveTV-debug-apk** berisi `app-debug.apk`.

## Build lokal
```bash
./gradlew assembleDebug
```
APK ada di `app/build/outputs/apk/debug/app-debug.apk`.

## Instal ke Google TV
- Aktifkan Developer options & USB/Network debugging di Google TV.
- Sideload via `adb install app-debug.apk` atau kirim lewat "Send Files to TV".

## Catatan
- Scraper bisa rusak kalau struktur situs sumber berubah (normal untuk app scraping).
- Beberapa sumber/embed butuh WebView (DRM/anti-bot). Untuk produksi, tambahkan resolver server-side/lebih lengkap.
