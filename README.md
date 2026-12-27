# Kalender Hijriah

## Build di GitHub
1. Buat repo publik `udyneo2/KalenderHijriah`, unggah seluruh isi folder ini ke branch `main` (termasuk `.github`).
2. Di Settings > Secrets and variables > Actions, isi `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
3. Tab Actions > "Build APK". Artifact `KalenderHijriah-release` berisi APK bertanda tangan dan `mapping.txt`.
4. Terbitkan rilis: push tag `v1.1.0`. Tombol Cek Pembaruan membaca rilis ini.

## Build lokal
    ./gradlew assembleDebug
    KEYSTORE_FILE=/path/release.keystore KEYSTORE_PASSWORD=... KEY_ALIAS=... KEY_PASSWORD=... ./gradlew assembleRelease
Butuh JDK 17+ dan Android SDK 35.

## Catatan
- `app/debug.keystore` hanya untuk debug. Versi debug memakai id `.debug`, jadi bisa terpasang bersama versi release.
- Kunci release jangan pernah masuk repo. Kalau hilang, pengguna harus uninstall untuk pindah ke versi baru.
- Sumber tanggal: AlAdhan API, metode Umm al-Qura. Bisa berbeda dari penetapan Kemenag, karena itu ada koreksi -3 sampai +3 hari.

## Sumber data
- Jadwal sholat: AlAdhan API.
- Al-Qur'an: api.alquran.cloud (teks Uthmani, terjemahan id.indonesian, transliterasi, murottal Alafasy).
- Doa dan dzikir: fitrahive/dua-dhikr (lisensi MIT, ada di assets/dua/LICENSE).

## Versi 1.1.0
Tampilan mengikuti prototipe: 5 tab (Kalender, Sholat, Qur'an, Fitur, Settings), palet Sage & Warm Stone, font Inter (lisensi OFL di assets/licenses), ikon sendiri. APK ini belum pernah dikompilasi di luar GitHub Actions.

## Status
Phase 1: onboarding, tanggal ganda + koreksi, kalender, hari besar, puasa sunnah, pengaturan, cek pembaruan.
Phase 2: jadwal sholat, koreksi menit, catatan sholat, kompas kiblat, Al-Qur'an, doa dan dzikir, tasbih.
Belum: notifikasi adzan, mode senyap, tafsir, asbabun nuzul, Asmaul Husna.
Phase 3: konverter, zakat dan fidyah, kebiasaan, jurnal, perlengkapan haji/umrah, cadangan, kunci PIN, widget, sepertiga malam, sistem animasi.
Belum: biometrik, waris, sirah/kisah, hadits, kuis, Asmaul Husna, bahasa Inggris, notifikasi adzan.
