# Meetary

Aplikasi Android native (Kotlin + Jetpack Compose + Material 3) untuk merekam atau mengimpor audio rapat, memotong audio per segmen (chunk), memprosesnya di latar belakang dengan Google AI Studio (Gemini API), dan menyusun ringkasan editorial terstruktur.

## Fitur Lengkap
- **Rekaman Mikrofon Berbasis Segmen + Deteksi Hening**: Foreground service merekam AAC 16kHz mono (`.m4a`) dan memutar segmen otomatis tiap 1, 2, 3, atau 5 menit, dilengkapi tombol kirim segmen manual dan deteksi hening otomatis untuk menghemat token.
- **Impor File Audio Rapat**: Mendukung impor file audio (M4A, MP3, WAV, OGG, FLAC), otomatis memecah file panjang menjadi segmen lalu memasukkannya ke antrean Gemini yang sama.
- **Template Ringkasan & Kamus Istilah**: Pilihan template (Rapat Umum, Daily Standup, Wawancara, Rapat Klien, Kuliah / Seminar) serta Kamus Istilah & Nama Peserta agar ejaan nama dan akronim akurat.
- **Penanda Momen (Bookmarks)**: Tandai momen penting beserta catatan singkat langsung saat merekam; momen ini diprioritaskan pada ringkasan akhir.
- **Ringkasan Editorial, Transkrip Penuh, Tanya Rapat & Pemutar Audio**:
  - Edit manual Ikhtisar, Keputusan Utama, dan tambah/hapus Action Items.
  - Tab **Transkrip** penuh per segmen dengan pencarian kata.
  - Tab **Tanya Rapat** untuk tanya jawab berbasis konteks rapat ke Gemini.
  - Pemutar audio langsung per segmen di tab **Segmen** (bila opsi simpan file audio aktif).
- **Ekspor, Kalender, Pengingat & Lintas Rapat**:
  - Ekspor file Markdown (`.md`) dan **PDF Editorial** (Warm Paper & Ink A4).
  - Tag proyek pada rapat, filter tag di Beranda, dan halaman **Tugas Belum Selesai** lintas rapat.
  - Pengingat lokal via WorkManager serta integrasi cepat ke aplikasi Kalender Android.
- **Privasi, Token & Backup Terenkripsi**:
  - Kunci API Google AI Studio terenkripsi via Android Keystore (AES-256-GCM) + tombol Uji Koneksi.
  - Pencatatan pemakaian token nyata dari `usageMetadata` Gemini (per rapat, bulanan, dan total).
  - Kunci aplikasi biometrik (sidik jari / wajah / PIN perangkat).
  - Ekspor dan pemulihan cadangan lokal terenkripsi (`.meetary.enc`, PBKDF2-HMAC-SHA256 + AES-256-GCM).
- **Dwibahasa & Tema Penuh**: Bahasa Indonesia & English instan serta tema Warm Paper Light dan Warm Charcoal Dark.

## Build & Pengujian

```bash
cd /home/wildan/Personal/ATOL/meetary
JAVA_HOME=/usr/lib/jvm/java-1.17.0-openjdk-amd64 ./gradlew testDebugUnitTest assembleDebug
```

APK debug dihasilkan di `app/build/outputs/apk/debug/app-debug.apk`.
