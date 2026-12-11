# Udyneos Browser (0.1.1-beta)

Browser Android dengan inti Rust. Package: `com.udyneos.browser`.

- **Mesin halaman**: Android System WebView (diperbarui lewat Play Store).
- **Inti Rust** (`core/`): ad block (`adblock-rust`), DNS-over-HTTPS (`hickory-resolver`), proxy DNS lokal,
  download manager multi-segmen dengan pause/resume (`tokio` + `reqwest`), dijembatani ke Kotlin lewat UniFFI.
- **UI Kotlin + Jetpack Compose** (`app/`): tab, bilah alamat di bawah, unduhan, bookmark/riwayat, pengaturan,
  pemutar video (Media3), ekstensi Chrome (subset, eksperimental).

Dokumen desain: [`udyneos-browser-design.md`](udyneos-browser-design.md). Rencana berikutnya: [`plan.md`](plan.md). Riwayat versi: [`CHANGELOG.md`](CHANGELOG.md).

## Membangun APK

APK dibangun di CI (GitHub Actions): push ke GitHub, lalu ambil artefak `udyneos-browser-<versi>.apk`
dari tab Actions (workflow *Build APK*, bisa juga dijalankan manual).

Lokal (butuh JDK 17, Android SDK + NDK 27, Rust, `cargo-ndk`, Gradle 8.14):

```bash
rustup target add aarch64-linux-android
cargo install cargo-ndk --locked
export ANDROID_NDK_HOME=$ANDROID_HOME/ndk/27.2.12479018
./scripts/build-core.sh          # .so arm64 + binding Kotlin
gradle assembleRelease           # app/build/outputs/apk/release/
```

APK beta ditandatangani dengan kunci debug supaya bisa langsung dipasang. Ganti dengan keystore sendiri sebelum dirilis.

## Tes inti Rust

```bash
cd core && cargo test      # 12 tes unit + 8 tes integrasi (server lokal dengan Range, pause/resume, restart, proxy)
```

## Batasan yang diketahui (beta)

- Iklan di dalam video YouTube tidak bisa diblokir lewat WebView.
- Ekstensi: hanya subset API Chrome; tanpa background service worker. Berlaku untuk tab yang dibuka setelah instalasi.
- Proxy DNS lokal terbuka bagi aplikasi lain di perangkat yang sama (hanya loopback).
- Aturan status dukungan ekstensi dites lewat `tools/SupportCheck.kt` (Kotlin murni, bisa dijalankan tanpa Android).
- Kode Kotlin ditulis tanpa Android SDK di tangan: kompilasi pertama di CI mungkin memunculkan beberapa galat kecil.
