# Udyneos Browser — Dokumen Desain

Tanggal: 2026-12-10
Package: `com.udyneos.browserm`
Platform: Android
Status: disetujui secara lisan ("Lanjut sampai jadi aplikasi, v0.1-beta"); diperbarui saat implementasi

## 1. Maksud dan alasan

Pemilik ingin browser Android pribadi yang **aman**, ber-**UI serius** (rapi, tegas, bukan template), mendukung **ekstensi Chrome**, dan berukuran **minimal**. Browser yang ada (Brave, Firefox, Kiwi) tidak memenuhi kombinasi ini: Brave dan Firefox besar, Firefox tidak menjalankan ekstensi Chrome apa adanya, Kiwi bukan jawaban "aman dan ringkas".

Ekstensi yang dipakai sehari-hari dan wajib jalan sejak rilis pertama: **YouTube downloader** dan **ad block**.

## 2. Tujuan

- Browsing sehari-hari yang cepat dengan banyak tab.
- Ad block dan blokir tracker bawaan, aktif di semua tab tanpa ekstensi.
- Download manager ala IDM: multi-koneksi (segmentasi), jeda/lanjut, antrean, pemulihan setelah koneksi putus.
- DNS aman (DoH/DoT) dengan pilihan penyedia.
- Video player bawaan untuk file hasil unduhan dan URL media.
- Runtime ekstensi yang menjalankan subset ekstensi Chrome (Manifest V3).
- APK sekitar 8–15 MB (target, bukan jaminan).
- UI Jetpack Compose dengan identitas visual sendiri.

## 3. Bukan tujuan

- Ekstensi Chrome penuh (semua API). Hanya subset di bagian 6.
- Mesin render sendiri. Tidak ada rencana memakai Servo atau membangun Chromium.
- Sinkronisasi akun lintas perangkat, kecuali diminta kemudian.
- Dukungan iOS atau desktop.
- Distribusi lewat Play Store pada tahap awal (lihat bagian 9).

## 4. Anti-tujuan (dianggap gagal walau secara teknis jalan)

- APK membengkak melewati sekitar 25 MB karena dependensi tak perlu.
- Telemetri atau pelacakan apa pun dikirim keluar tanpa persetujuan pengguna.
- Fitur lengkap tapi UI terasa seperti template bawaan.
- Ekstensi yang dibuka tapi diam-diam tidak bekerja tanpa pemberitahuan.

## 5. Pendekatan yang dipertimbangkan

| | Mesin | Ukuran | Ekstensi | Beban perawatan |
|---|---|---|---|---|
| **A (dipilih)** | WebView sistem + inti Rust | 8–15 MB | Subset buatan sendiri | Rendah (mesin diperbarui sistem) |
| B | GeckoView | 50–70 MB | WebExtension penuh (Firefox) | Sedang (patch mesin ditangani sendiri) |
| C | Chromium sendiri | 100 MB+ | Chrome penuh | Sangat tinggi |

Dipilih **A** oleh pemilik karena hanya A yang memenuhi "minimal" dan "aman" sekaligus. Konsekuensi yang diterima: dukungan ekstensi berupa subset. B tetap bisa jadi varian build terpisah di masa depan bila ekstensi penuh dibutuhkan.

## 6. Keputusan desain

Bagian berlabel **[Pemilik]** diputuskan pemilik. Berlabel **[Keputusan saya]** adalah usulan yang bisa dikoreksi.

### 6.1 Arsitektur

- **[Pemilik]** WebView sistem sebagai mesin render, inti Rust sebagai pusat logika.
- **[Keputusan saya]** Inti Rust dijembatani ke Kotlin dengan UniFFI. Satu pustaka `.so` per ABI (arm64-v8a utama; armeabi-v7a opsional menurut ukuran).
- **[Keputusan saya]** Lapisan Kotlin tipis: UI Compose, pengelola tab, jembatan WebView. Logika berat berada di Rust.

```
Compose UI ─ Tab/WebView manager (Kotlin)
                    │ shouldInterceptRequest, JS bridge
              UniFFI bridge
                    │
 ┌──────────┬───────┴─────┬───────────────┬────────────┐
 Adblock    DNS resolver  Download engine  Ext. runtime  Storage
 (adblock-  (hickory,     (tokio+reqwest,  (manifest,    (SQLite,
  rust)      DoH/DoT)     segmen+resume)   messaging)    terenkripsi)
```

### 6.2 Keamanan

- **[Keputusan saya]** HTTPS-only secara bawaan, dengan peringatan jelas bila situs tidak mendukung.
- **[Keputusan saya]** Blokir tracker dan iklan bawaan memakai daftar filter (EasyList, EasyPrivacy) yang diperbarui berkala. Pembaruan daftar adalah satu-satunya koneksi keluar non-pengguna dan dapat dimatikan.
- **[Keputusan saya]** Tanpa telemetri. Mode privat tidak menyimpan riwayat, cookie, atau cache setelah ditutup.
- **[Keputusan saya]** Data lokal (riwayat, unduhan, pengaturan) disimpan di SQLite; kunci enkripsi di Android Keystore.

### 6.3 Ad block

- **[Keputusan saya]** Dua lapis. (1) Native: `adblock-rust` memfilter request di `shouldInterceptRequest`. (2) Kosmetik: injeksi CSS/JS untuk menyembunyikan elemen iklan.
- **[Keputusan saya]** Karena ad block native sudah ada, ekstensi ad block pihak ketiga bersifat opsional, bukan syarat.
- Batas yang diketahui: WebView tidak memberi akses ke request di dalam frame lintas-origin sedetail Chromium penuh. Sebagian iklan di dalam video YouTube tidak bisa diblokir lewat jalur ini.

### 6.4 DNS

- **[Keputusan saya]** Resolver DoH/DoT berbasis `hickory-dns` berjalan di proses aplikasi. Request halaman yang dicegat dipecahkan lewat resolver ini lalu diteruskan.
- **[Keputusan saya]** Penyedia bawaan dan opsi kustom bisa dipilih di Pengaturan.
- Batas yang diketahui: DNS hanya berlaku untuk lalu lintas browser ini, bukan seluruh perangkat.

### 6.5 Download manager (ala IDM)

- **[Keputusan saya]** Mesin Rust: bagi file menjadi beberapa segmen paralel (jumlah segmen dapat diatur), dukung `Range`, resume, antrean, batas kecepatan, dan retry.
- **[Keputusan saya]** Berjalan sebagai foreground service agar unduhan tidak dimatikan sistem.
- **[Keputusan saya]** Deteksi unduhan otomatis dari link file dan dari media yang terdeteksi di halaman.
- **[Keputusan saya]** Jika server tidak mendukung `Range`, fallback ke satu koneksi dan UI menjelaskannya.

### 6.6 Video player

- **[Keputusan saya]** Media3/ExoPlayer, tanpa libmpv pada tahap awal untuk menjaga ukuran. Dibuka dari daftar unduhan atau dari URL media. Mendukung putar latar belakang dan Picture-in-Picture.

### 6.7 Runtime ekstensi (subset MV3)

Prioritas pertama, sesuai kebutuhan pemilik:

- `manifest.json` MV3: `content_scripts`, `action` (popup), `permissions`, `host_permissions`.
- `chrome.runtime` (messaging), `chrome.storage` (local/sync lokal), `chrome.tabs` (subset).
- `chrome.downloads` dijembatani ke download manager Rust. Ini kebutuhan utama ekstensi YouTube downloader.
- `chrome.declarativeNetRequest` dijembatani ke mesin ad block, agar ekstensi ad block berbasis aturan bisa berjalan.
- Pemasangan: berkas ekstensi (`.crx` atau folder terbuka) dari penyimpanan. Pemasangan langsung dari Chrome Web Store tidak dijanjikan.
- Ekstensi yang memakai API yang belum didukung ditolak saat dipasang dengan pesan yang menyebut API mana yang kurang (sesuai anti-tujuan).

### 6.8 YouTube downloader

- Catatan konstruksi: ekstraksi tautan media YouTube sering rusak karena YouTube mengubah pemutarnya. Ini tidak bisa dijamin stabil. Karena itu logika ekstraksi diletakkan di ekstensi/modul yang dapat diganti, bukan di inti browser.
- **[Keputusan saya]** Inti browser hanya menyediakan jembatan (`chrome.downloads` ke download manager). Ekstraksi spesifik YouTube dipasang sebagai ekstensi terpisah.
- Catatan: unduhan dari YouTube melanggar ketentuan layanannya dan Chrome Web Store tidak menerima ekstensi sejenis, sehingga ekstensi semacam ini harus dipasang manual (sideload). Pemilik bertanggung jawab atas penggunaannya.

### 6.9 UI

- **[Keputusan saya]** Compose, bilah alamat dan navigasi di bawah (terjangkau satu tangan), pengalih tab berupa kartu, halaman unduhan dan pengaturan yang tegas dan konsisten.
- Arah visual terperinci (tipografi, palet, komponen) ditetapkan di tahap desain UI memakai panduan desain frontend, dan menjadi bagian rencana implementasi.
- **[Keputusan saya]** Mode gelap dan terang mengikuti sistem.

## 7. Tahapan (urutan usulan)

1. Fondasi: proyek Android, tab, navigasi, UI inti, pengaturan dasar.
2. Inti Rust + UniFFI: ad block native, HTTPS-only, mode privat.
3. DNS aman.
4. Download manager + halaman unduhan.
5. Video player.
6. Runtime ekstensi: manifest, content script, messaging, storage, `downloads`, `declarativeNetRequest`.
7. Pemasangan ekstensi YouTube downloader dan ad block sebagai uji penerimaan.
8. Pemolesan UI, pengukuran ukuran APK, pengerasan keamanan.

## 8. Kriteria sukses

- Ekstensi YouTube downloader (milik pemilik) terpasang dan dapat memulai unduhan lewat download manager.
- Ad block native memblokir iklan umum di situs uji tanpa ekstensi.
- Unduhan multi-segmen lebih cepat dari satu koneksi pada server yang mendukung `Range`, dan dapat dilanjutkan setelah koneksi putus.
- APK rilis arm64 berukuran sekitar 8–15 MB.
- Tidak ada koneksi keluar selain yang diminta pengguna dan pembaruan daftar filter.

## 9. Diserahkan kepada pembangun

- Pemilihan versi pustaka dan alat build (Gradle, cargo-ndk).
- Strategi penyimpanan skema SQLite.
- Cara tepat mengintegrasikan resolver DNS ke alur request WebView.
- Detail antarmuka JS bridge untuk runtime ekstensi.
- Strategi penandatanganan APK dan distribusi (sideload/F-Droid-style); Play Store tidak diwajibkan.


## 10. Perubahan keputusan saat implementasi (v0.1-beta)

- **DNS lewat proxy lokal, bukan `shouldInterceptRequest`.** `shouldInterceptRequest` tidak melihat isi POST, jadi tidak bisa meneruskan semua trafik. Inti Rust menjalankan proxy HTTP/CONNECT di 127.0.0.1 yang me-resolve nama lewat DoH, dan WebView diarahkan ke sana lewat `ProxyController`. Hanya aktif bila DNS bukan "System". Konsekuensi: aplikasi lain di perangkat yang sama bisa memakai proxy loopback itu.
- **minSdk 29** (bukan 26): menyimpan ke folder Downloads publik memakai MediaStore.
- **Mode privat** memakai profil WebView terpisah (`MULTI_PROFILE`), dihapus saat tab privat terakhir ditutup. Bila WebView perangkat tidak mendukung, opsi privat disembunyikan.
- **Ad block**: daftar bawaan kecil + tombol "Update now" untuk EasyList dan EasyPrivacy. Tidak ada koneksi otomatis.
- **Ekstensi** (subset): content script, popup, `storage`, `downloads.download`, `tabs.query/create`, `scripting.executeScript`. Tanpa background service worker, tanpa `declarativeNetRequest`/`webRequest`, tanpa fetch lintas-origin istimewa. Content script berjalan di dunia halaman (bukan isolated world).
- **Ekstensi YouTube downloader dan ad block pilihan pemilik belum diuji**: manifest dan sumbernya belum diberikan. Instalasi menampilkan peringatan untuk API yang tidak didukung.
- **Belum ada**: pemulihan tab setelah restart, pencarian di halaman, pembangunan APK di lingkungan ini (SDK Android tidak tersedia; build dilakukan di CI).
