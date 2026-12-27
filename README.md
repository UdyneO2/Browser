# Kalender Hijriah

## Build di GitHub
1. Buat repo publik `udyneo2/KalenderHijriah`, unggah seluruh isi folder ini ke branch `main` (termasuk folder `.github`).
2. Buka tab Actions, tunggu "Build APK" selesai, unduh artifact `KalenderHijriah-debug`.
3. Rilis untuk tombol Cek Pembaruan: naikkan `versionCode` dan `versionName`, lalu push tag, misalnya `v1.0.1`.

## Build lokal
    ./gradlew assembleDebug
Butuh JDK 17+ dan Android SDK 35.

## Catatan
- `app/debug.keystore` sengaja ikut repo supaya update bisa menimpa versi lama. Siapa pun bisa memakainya, jadi jangan untuk release.
- APK release belum ditandatangani (disiapkan belakangan).
- Sumber tanggal: AlAdhan API, metode Umm al-Qura. Bisa berbeda dari penetapan Kemenag, karena itu ada koreksi -3 sampai +3 hari.

## Sumber data
- Jadwal sholat: AlAdhan API.
- Al-Qur'an: api.alquran.cloud (teks Uthmani, terjemahan id.indonesian, transliterasi, murottal Alafasy).
- Doa dan dzikir: fitrahive/dua-dhikr (lisensi MIT, ada di assets/dua/LICENSE).

## Status
Phase 1: onboarding, tanggal ganda + koreksi, kalender, hari besar, puasa sunnah, pengaturan, cek pembaruan.
Phase 2: jadwal sholat, koreksi menit, catatan sholat, kompas kiblat, Al-Qur'an, doa dan dzikir, tasbih.
Belum: notifikasi adzan, mode senyap, tafsir, asbabun nuzul, Asmaul Husna.
Phase 3: konverter, zakat dan fidyah, kebiasaan, jurnal, perlengkapan haji/umrah, cadangan, kunci PIN, widget, sepertiga malam, sistem animasi.
Belum: biometrik, waris, sirah/kisah, hadits, kuis, Asmaul Husna, bahasa Inggris, notifikasi adzan.
