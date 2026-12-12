# Fluid VPN

Aplikasi VPN Android khusus **Hysteria2**. UI gelap dengan panel kaca (fluid glass) dan
tombol orb. Inti tunnel memakai **sing-box** (`libbox`) yang dibangun otomatis di GitHub Actions.

## Fitur

- Satu profil Hysteria2: server, port, password, SNI, lewati verifikasi TLS.
- Impor tautan `hysteria2://` atau `hy2://`.
- Tombol orb: menyambung / memutus.
- Status, server, protokol, dan durasi sesi.
- Notifikasi foreground saat VPN aktif.
- Ikon dan latar bergaya liquid glass, tanpa aset gambar berat.

## Build

1. Buka tab **Actions** lalu pilih **Build APK**.
2. Klik **Run workflow** (atau cukup push ke `main`).
3. Setelah selesai, unduh artefak **fluid-vpn-apk**.

Workflow melakukan tiga hal:

1. Membangun `libbox.aar` (sing-box v1.12.9, `android/arm64`, tag `with_quic` untuk Hysteria2).
2. Memasang AAR ke `app/libs/libbox.aar`.
3. Menjalankan `gradle assembleDebug` dan mengunggah `fluid-vpn-arm64.apk`.

APK hanya untuk **arm64-v8a** (Infinix Hot 60 Pro memakai chip ARM64). Untuk arsitektur lain,
ubah `-target android/arm64` menjadi `android/arm64,android/arm` di workflow dan `abiFilters`
di `app/build.gradle.kts`.

## Catatan

- Aplikasi memakai `VpnService` Android, jadi Android menampilkan dialog izin VPN saat
  pertama kali menyambung.
- Build lokal butuh Android SDK, NDK r27, Go 1.23, dan `app/libs/libbox.aar` (lihat workflow).
- DNS di dalam tunnel memakai `https://1.1.1.1/dns-query`. Nama host server di-resolve
  lewat `8.8.8.8` di luar tunnel agar tidak terjadi loop.
